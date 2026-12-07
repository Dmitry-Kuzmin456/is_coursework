import base64
import datetime as dt
import json
import os
import time
import urllib.error
import urllib.request

base = f"http://127.0.0.1:{os.environ['REMKOMSTROY_PORT']}/remkomstroy/api"
date = dt.datetime.now(dt.timezone.utc).date().isoformat()
def call(role, method, path, body=None, expected=200, *, binary=False):
    url = base + path
    headers = {}
    if role and role.startswith("Bearer "):
        headers["Authorization"] = role
    elif role:
        headers["Authorization"] = "Basic " + base64.b64encode(
            f"{role}@example.test:Local-demo-only-42".encode()).decode()
    if body is not None:
        headers['Content-Type'] = 'application/json'
    request = urllib.request.Request(url,method=method,headers=headers,
                                     data=None if body is None else json.dumps(body).encode())
    try:
        with urllib.request.urlopen(request,timeout=10) as response:
            status, data = response.status, response.read()
            if binary:
                assert response.headers.get_content_type() == 'application/octet-stream'
    except urllib.error.HTTPError as error:
        status, data = error.code, error.read()
    assert status==expected,(role,method,path,status,data.decode(errors='replace'))
    if binary:
        return data
    return json.loads(data) if data else None

created=call('admin','POST','/projects',dict(name='Demo',defect='Ремонт проёма',
              priority='NORMAL',elementId=2,workTypeId=1,volume=1,estimatedDays=2),201)
project=created['projectId']
work_id=created['graph']['works'][0]['id']
code=created['graph']['works'][0]['code']
route=f'/projects/{project}'
work=route+f'/works/{code}'
call('admin','POST',route+'/plan/approve',expected=409)
call('expert','POST',route+'/plan/confirm',expected=204)
call('admin','POST',route+'/plan/approve')
deadline=dt.datetime.now(dt.timezone.utc)+dt.timedelta(seconds=5)
tender=call('admin','POST','/tenders'+route,dict(name='Работы',workIds=[work_id],deadline=deadline.isoformat()))['tenderId']
lot=f'/tenders/{tender}'
assert call('contractor','GET','/tenders/invitations')[0]['tenderId']==tender
call('contractor','POST',lot+'/invitation',dict(accepted=True),204)
bid=call('contractor','POST',lot+'/bids',dict(price=30000,durationDays=2,startDate=date,warrantyMonths=12))['bidId']
call('admin','POST',lot+'/ranking',{},409)
time.sleep(max(0,(deadline-dt.datetime.now(dt.timezone.utc)).total_seconds())+0.5)
ranks=call('admin','POST',lot+'/ranking',{})
assert ranks['results'][0]['input']['offer']['bidId']==bid
call('admin','GET',lot+f'/bids/{bid}/preview')
call('admin','POST',lot+'/winner',dict(bidId=bid))
assert [w['workCode'] for w in call('contractor','GET',route+'/ready-works')]==[code]
call('contractor','POST',route+'/start/'+code,expected=204)
photo=call('contractor','POST','/work-journal'+work+'/evidence',dict(kind='PHOTO',fileName='photo.jpg',mediaType='image/jpeg',base64='YQ=='))['evidenceId']
assert call('contractor', 'GET', f'/work-journal{work}/evidence/{photo}', binary=True) == b'a'
change=call('contractor','POST','/changes'+work,dict(description='Трещина',elementId=2,volume=1,blocksWork=True,photoIds=[photo]))['requestId']
call('expert','POST',f'/changes/{change}/review',dict(decision='APPROVED',explanation='Усилить'),204)
published=call('admin','POST',f'/changes/{change}/publish',dict(workTypeId=1,name='Дополнительная работа',estimatedDays=1))
assert published['version']==2 and published['contractorId']==1
assert call('admin','GET',route+'/versions')==[1,2]
extra=f'CHANGE-{change}'
assert [w['workCode'] for w in call('contractor','GET',route+'/ready-works')]==[extra]
extra_work=route+f'/works/{extra}'
call('contractor','POST',route+'/start/'+extra,expected=204)
def submit(path):
    call('contractor','POST','/work-journal'+path+'/journal',dict(performedOn=date,description='Выполнено',completedVolume=1))
    files=[call('contractor','POST','/work-journal'+path+'/evidence',dict(kind=kind,fileName='test',mediaType='text/plain',base64='YQ=='))['evidenceId']
           for kind in ('PHOTO','ACT','TEST_REPORT')]
    call('contractor','POST',path+'/submit',dict(evidenceIds=files))
    return files
files=submit(extra_work)
call('expert','POST',extra_work+'/rework',dict(remarks='Повторная проверка',deadline=date),204)
call('contractor','POST',extra_work+'/submit',dict(evidenceIds=files))
assert not call('expert','POST',extra_work+'/accept')['readyToClose']
submit(work)
assert call('expert','POST',work+'/accept')['readyToClose']
call('admin','POST',route+'/close',expected=204)

status=call('admin','GET',f'/monitoring/projects/{project}/status')
assert status['status']=='COMPLETED'
summary=call('admin','GET',f'/monitoring/projects/{project}/completion')
assert len(summary['warranties'])==2
assert call('admin','POST',f'/monitoring/projects/{project}/works/{code}/warranty-claims',
            dict(description='Гарантийный запрос'))['claimId']>0
print('U1 план и старт; U2 приглашение, предложения и выбор; U4 новая версия; U3 материалы, доработка, приёмка и закрытие')

second=call(None,'POST','/auth/register',dict(fullName='Второй подрядчик',email='new@example.test',
                                             password='example-pass-42'),201)['userId']
session=call(None,'POST','/auth/sign-in',dict(email='new@example.test',password='example-pass-42'))
token='Bearer '+session['accessToken']
assert session['idleTimeoutSeconds']==1800
call(token,'GET','/catalog/work-types')
new_type=call('admin','POST','/catalog/work-types',dict(name='Отдельная специализация'))['id']
call('admin','PUT','/catalog/contractors/2',dict(status='ACTIVE',workTypeIds=[new_type],representativeId=second),204)

legacy='/projects/1/works/MEASURE'
call('contractor','POST','/projects/1/start/MEASURE',expected=204)
photo=call('contractor','POST','/work-journal'+legacy+'/evidence',
           dict(kind='PHOTO',fileName='photo.jpg',mediaType='image/jpeg',base64='YQ=='))['evidenceId']
change=call('contractor','POST','/changes'+legacy,dict(description='Новая специализация',elementId=2,
                   volume=1,blocksWork=True,photoIds=[photo]))['requestId']
review=f'/changes/{change}/review'
publish=f'/changes/{change}/publish'
call('expert','POST',review,dict(decision='APPROVED',explanation='Нужна новая бригада'),204)
payload=dict(workTypeId=new_type,name='Дополнительная работа',estimatedDays=1)
call('admin','POST',publish,dict(payload,tenderDeadline='2020-01-01T00:00:00Z'),400)
assert call('admin','GET','/projects/1/versions')==[1]
published=call('admin','POST',publish,payload)
assert published['version']==2 and published.get('contractorId') is None
new_tender=published['openedTenders'][0]
assert any(item['tenderId']==new_tender for item in call(token,'GET','/tenders/invitations'))
call(token,'POST',f'/tenders/{new_tender}/invitation',dict(accepted=False,reason='Нет бригады'),204)
call('admin','POST',f'/tenders/{new_tender}/cancel',expected=204)
call(token,'POST','/auth/sign-out',expected=204)
call(token,'GET','/catalog/work-types',expected=401)
call(None,'POST','/auth/sign-in',dict(email='new@example.test',password='wrong'),401)
call('expert','PUT','/catalog/work-type-rules',dict(triggerTypeId=1,requiredTypeId=new_type,position='BEFORE'),204)
call('expert','PUT','/catalog/work-type-rules',dict(triggerTypeId=new_type,requiredTypeId=1,position='BEFORE'),409)
print('Дополнительно: откат публикации, новый тендер, отказ от приглашения, Bearer-сессия, защита от циклов')
