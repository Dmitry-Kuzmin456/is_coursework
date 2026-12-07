# Показ «РемКомСтрой» через Swagger

## Запуск

Запустите из корня проекта.

```sh
bash backend/demo/start.sh
```

Скрипт собирает бэкенд в Docker и выводит адрес [Swagger UI](http://127.0.0.1:18080/remkomstroy/swagger.html), когда приложение отвечает. Для запроса откройте нужную ручку, нажмите **Try it out**, заполните параметры и нажмите **Execute**.

В `POST /auth/sign-in` укажите email роли и пароль `Local-demo-only-42`. Скопируйте из ответа только `accessToken` и вставьте в **Authorize**. Удобно открыть три вкладки Swagger и войти в каждой под своей ролью.

| Роль | Email |
|---|---|
| Администратор | `admin@example.test` |
| Технический эксперт | `expert@example.test` |
| Подрядчик | `contractor@example.test` |

## Короткий показ на 2 минуты

На свежем стенде в проекте `1` укрепление проёма (`REINFORCE`) уже сдано. Работа по замене окна (`WINDOW`) назначена тому же подрядчику и ждёт приёмки укрепления.

| Кто | Что нажать | Что показать в ответе |
|---|---|---|
| Подрядчик | `GET /projects/{projectId}/ready-works` с `projectId=1` | В списке есть `MEASURE` и `PROTECT_SILL`. |
| Эксперт | `POST /projects/{projectId}/works/{workCode}/accept` с `projectId=1`, `workCode=REINFORCE`. Тело пустое. | `200`, `unlockedWorks: [2]`. Это ID работы `WINDOW`. |
| Подрядчик | Повторите `GET /projects/{projectId}/ready-works` с `projectId=1` | В списке появилась `WINDOW`. |

На этом можно остановиться и объяснить, что после приёмки предшественника сервер разрешил подрядчику следующий этап. Для показа начала работы вызовите `POST /projects/{projectId}/start/{workCode}` с `projectId=1`, `workCode=WINDOW`. Ожидается `204`.

## Полный показ четырёх прецедентов

Этот сценарий создаёт новый проект. Сохраняйте ID из ответов и подставляйте их в следующие запросы. `P` — ID проекта, `W` — числовой ID работы, `CODE` — код работы. Значения вроде `W` в JSON заменяйте числами без кавычек, а `DATE` — сегодняшней датой в формате `ГГГГ-ММ-ДД`.

### 1. Заявка и утверждение плана

1. **Администратор.** `POST /projects` с телом ниже. Ожидается `201`. Сохраните `projectId` как `P`, а из `graph.works[0]` — `id` как `W` и `code` как `CODE`.

   ```json
   {
     "name": "Показ · ремонт проёма",
     "defect": "Повреждён оконный проём",
     "priority": "NORMAL",
     "elementId": 2,
     "workTypeId": 1,
     "volume": 1,
     "estimatedDays": 2
   }
   ```

2. **Эксперт.** `POST /projects/{projectId}/plan/confirm`, `projectId=P`. Ожидается `204`.
3. **Администратор.** `POST /projects/{projectId}/plan/approve`, `projectId=P`. Покажите версию `1`, граф и расписание в ответе.

### 2. Тендер и назначение

1. **Администратор.** `POST /tenders/projects/{projectId}`, `projectId=P`. В `workIds` подставьте `W`. Дедлайн поставьте через две минуты. В консоли браузера его можно получить выражением `new Date(Date.now() + 120_000).toISOString()`. Сохраните `tenderId` как `T`.

   ```json
   {"name":"Ремонт проёма","workIds":[W],"deadline":"DEADLINE"}
   ```

2. **Подрядчик.** `GET /tenders/invitations`. Покажите лот `T` в списке. Затем `POST /tenders/{id}/invitation`, `id=T`, тело `{"accepted":true}`. Ожидается `204`.
3. **Подрядчик.** `POST /tenders/{id}/bids`, `id=T`. Сохраните `bidId` как `B`.

   ```json
   {"price":30000,"durationDays":2,"startDate":"DATE","warrantyMonths":12}
   ```

4. **Администратор.** После истечения дедлайна выполните `POST /tenders/{id}/ranking`, `id=T`, тело `{}`. Покажите первое место в `results`. Пока приём предложений открыт, расчёт возвращает `409`.
5. **Администратор.** `GET /tenders/{id}/bids/{bidId}/preview`, `id=T`, `bidId=B`, чтобы показать прогноз графика. Затем `POST /tenders/{id}/winner`, `id=T`, тело `{"bidId":B}`.
6. **Подрядчик.** `GET /projects/{projectId}/ready-works`, `projectId=P`. Покажите, что `CODE` стал доступен. Выполните `POST /projects/{projectId}/start/{workCode}`, `projectId=P`, `workCode=CODE`.

### 3. Скрытый дефект и новая версия

1. **Подрядчик.** `POST /work-journal/projects/{projectId}/works/{workCode}/evidence`, `projectId=P`, `workCode=CODE`. Сохраните `evidenceId` как `F`. Для стенда подойдёт тестовое содержимое в Base64.

   ```json
   {"kind":"PHOTO","fileName":"defect.txt","mediaType":"text/plain","base64":"YQ=="}
   ```

2. **Подрядчик.** `POST /changes/projects/{projectId}/works/{workCode}`, `projectId=P`, `workCode=CODE`. Сохраните `requestId` как `R`.

   ```json
   {"description":"Трещина за откосом","elementId":2,"volume":1,"blocksWork":true,"photoIds":[F]}
   ```

3. **Эксперт.** `POST /changes/{id}/review`, `id=R`, тело `{"decision":"APPROVED","explanation":"Требуется усиление проёма"}`. Ожидается `204`.
4. **Администратор.** `POST /changes/{id}/publish`, `id=R`, тело ниже. Покажите `version: 2` и назначенного подрядчика. В `GET /projects/{projectId}/versions` для `P` будут версии `[1, 2]`.

   ```json
   {"workTypeId":1,"name":"Усилить проём","estimatedDays":1}
   ```

5. **Подрядчик.** `GET /projects/{projectId}/ready-works`, `projectId=P`. Возьмите код новой работы `CHANGE-R`, подставив номер запроса `R`. Запустите её через `POST /projects/{projectId}/start/{workCode}`. Исходная работа `CODE` уже была запущена на шаге 2.6. Её передают на приёмку после принятия дополнительной работы.

### 4. Приёмка и закрытие проекта

1. **Подрядчик.** Для дополнительной работы `CHANGE-R` сохраните запись через `POST /work-journal/projects/{projectId}/works/{workCode}/journal` с `projectId=P`.

   ```json
   {"performedOn":"DATE","description":"Работа выполнена","completedVolume":1}
   ```

2. **Подрядчик.** Три раза вызовите `POST /work-journal/projects/{projectId}/works/{workCode}/evidence` для той же работы. Отправьте тело из шага 3.1 с `kind` равным `PHOTO`, `ACT` и `TEST_REPORT` по очереди. Сохраните три `evidenceId`. Вызовите `POST /projects/{projectId}/works/{workCode}/submit` с `projectId=P`, `workCode=CHANGE-R` и телом `{"evidenceIds":[F1,F2,F3]}`, подставив полученные числа.
3. **Эксперт.** Можно показать ветку доработки через `POST /projects/{projectId}/works/{workCode}/rework` для `CHANGE-R` с `{"remarks":"Повторить проверку крепежа","deadline":"DATE"}`. После `204` подрядчик повторно вызывает `submit` с теми же тремя ID. Для принятия вызовите `POST /projects/{projectId}/works/{workCode}/accept` для `CHANGE-R`. `readyToClose` ещё равен `false`.
4. **Подрядчик и эксперт.** Повторите запись журнала, загрузку трёх файлов, `submit` и `accept` для исходной работы `CODE`, используя **новые** ID материалов. В последнем `accept` ожидается `readyToClose: true`.
5. **Администратор.** `POST /projects/{projectId}/close`, `projectId=P`. Ожидается `204`. Затем `GET /monitoring/projects/{id}/status`, `id=P`. Покажите `status: COMPLETED`. Итоги и гарантию из предложения можно показать в `GET /monitoring/projects/{id}/completion`.

## Остановка и повторный показ

```sh
docker compose -f backend/demo/compose.yaml stop
```

`start.sh` продолжает работу с сохранённой базой. Чтобы повторить короткий показ на свежих данных, запустите отдельный проект Compose на свободном порту.

```sh
COMPOSE_PROJECT_NAME=remkomstroy-repeat REMKOMSTROY_PORT=18081 bash backend/demo/start.sh
```

Скрипт выведет адрес с портом `18081`. В Swagger оставьте выбранным сервер с относительным адресом `./api`. Остановить этот стенд можно через `docker compose -p remkomstroy-repeat -f backend/demo/compose.yaml stop`.
