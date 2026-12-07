# РемКомСтрой — бэкенд третьего этапа

В тестовой базе проект № 1 — ремонт окна. Работа `REINFORCE` («Укрепить проём») уже в статусе `ON_ACCEPTANCE`. Работа `WINDOW` («Заменить окно») назначена подрядчику и ждёт приёмки укрепления.

## Запуск

Из корня репозитория. Нужны Docker с Compose и `curl`. Java и Maven запускаются в контейнере.

```sh
bash backend/demo/start.sh
```

Скрипт собирает WAR, поднимает PostgreSQL и WildFly и выводит ссылку на Swagger UI. Для показа используйте [сценарий демонстрации](demo/swagger-demo.md). REST API доступен на `127.0.0.1:18080`. Локальные учётные записи `admin@example.test`, `expert@example.test` и `contractor@example.test` создаются с тестовым паролем `Local-demo-only-42`. Локальный Compose разрешает Basic для коротких примеров. Обычный вход выдаёт Bearer-токен:

```sh
curl -fsS http://127.0.0.1:18080/remkomstroy/api/auth/sign-in \
  -H 'Content-Type: application/json' \
  -d '{"email":"expert@example.test","password":"Local-demo-only-42"}'
```

Полученный `accessToken` передаётся в заголовке `Authorization: Bearer <accessToken>`. Сервер завершает сессию после 30 минут бездействия. Для доставки писем восстановления задайте `REMKOMSTROY_SMTP_HOST`, `REMKOMSTROY_SMTP_FROM` и при необходимости `REMKOMSTROY_SMTP_PORT`, `REMKOMSTROY_SMTP_USER`, `REMKOMSTROY_SMTP_PASSWORD`, `REMKOMSTROY_RESET_URL`. Для развёртывания используются HTTPS и обычные учётные данные, а настройка `REMKOMSTROY_DEMO_BASIC` предназначена для локального стенда.

## Три запроса

```sh
api=http://127.0.0.1:18080/remkomstroy/api/projects/1
expert=expert@example.test:Local-demo-only-42
contractor=contractor@example.test:Local-demo-only-42

# 1. Подрядчик проверяет, какие работы можно начать.
curl -fsS -u "$contractor" "$api/ready-works"

# 2. Эксперт принимает укрепление проёма.
curl -fsS -u "$expert" -X POST "$api/works/REINFORCE/accept"

# 3. Подрядчик повторно запрашивает доступные работы.
curl -fsS -u "$contractor" "$api/ready-works"
```

В первом ответе доступны `MEASURE` и `PROTECT_SILL`. Второй ответ содержит `unlockedWorks: [2]`. Это ID работы `WINDOW`, которая появляется в третьем ответе. `readyToClose` остаётся `false`, потому что в проекте ещё есть незавершённые работы.

### Как проходит второй запрос

1. [AcceptanceApi](src/main/java/ru/remkomstroy/api/AcceptanceApi.java) получает из URL проект `1` и код `REINFORCE`. Логин берётся из контекста WildFly.
2. [AcceptanceService](src/main/java/ru/remkomstroy/service/acceptance/AcceptanceService.java) открывает транзакцию. [AccessService](src/main/java/ru/remkomstroy/service/auth/AccessService.java) проверяет роль `EXPERT` через репозиторий.
3. [RepairRepository](src/main/java/ru/remkomstroy/repo/RepairRepository.java) блокирует проект через JPA и ищет работу в текущей версии. Сервис проверяет статус `ON_ACCEPTANCE`.
4. [Stage2Repository](src/main/java/ru/remkomstroy/repo/Stage2Repository.java) вызывает `accept_work_and_check_project` через `EntityManager.createNativeQuery`. Внутри PostgreSQL процедура `register_acceptance` обновляет статус и записывает результат. Функция собирает ID доступных преемников.
5. [AcceptanceService.AcceptanceSummary](src/main/java/ru/remkomstroy/service/acceptance/AcceptanceService.java) преобразуется в HTTP-ответ `Acceptance_schema.AcceptanceResponse`. При следующем запросе подрядчика функция `ready_repair_works` уже включает `WINDOW`.

### Ветка доработки

На исходном состоянии базы вместо второго запроса можно вызвать:

```sh
curl -fsS -u "$expert" -X POST "$api/works/REINFORCE/rework" \
  -H 'Content-Type: application/json' \
  -d '{"remarks":"Проверить крепёж","deadline":"2027-01-01"}'
```

Ответ — HTTP 204. Процедура `register_acceptance` сохраняет замечание и переводит укрепление в `REWORK`. Замена окна остаётся заблокированной. После доработки подрядчик может повторить запрос `POST /projects/{id}/works/{code}/submit` с комплектом материалов.

Команда `docker compose -f backend/demo/compose.yaml stop` остановит локальный стенд с сохранением данных.


## Маршруты для демонстрации

Пути указаны относительно `/remkomstroy/api`.

| Сценарий | Запросы |
|---|---|
| План ремонта | `POST /projects`, `POST /projects/{id}/plan/confirm`, `POST /projects/{id}/plan/approve`, `GET /projects/{id}/plan` |
| Тендер | `POST /tenders/projects/{projectId}`, `GET /tenders/invitations`, `POST /tenders/{id}/invitation`, `POST /tenders/{id}/bids`, `POST /tenders/{id}/ranking`, `POST /tenders/{id}/winner` |
| Выполнение и приёмка | `GET /projects/{id}/ready-works`, `POST /projects/{id}/start/{code}`, `POST /work-journal/projects/{id}/works/{code}/journal`, `POST /work-journal/projects/{id}/works/{code}/evidence`, `POST /projects/{id}/works/{code}/submit`, `POST /projects/{id}/works/{code}/accept`, `POST /projects/{id}/close` |
| Скрытый дефект | `POST /changes/projects/{id}/works/{code}`, `POST /changes/{id}/review`, `POST /changes/{id}/publish`, `GET /projects/{id}/versions` |
| Контроль | `GET /monitoring/projects/{id}/status`, `GET /monitoring/projects/{id}/completion`, `GET /monitoring/alerts` |
| Учётные записи | `POST /auth/register`, `POST /auth/sign-in`, `POST /auth/sign-out`, `POST /auth/password-reset/request`, `POST /auth/password-reset` |

Для переноса на базу второго этапа примените `003_stage3.sql`, `004_repair_workflow.sql`, `005_backend.sql` по очереди. Исходные операции PL/pgSQL вызываются через JPA. На существующей базе сначала зарегистрируйте администратора через REST API, затем выдайте роль из сессии владельца PostgreSQL:

```sql
INSERT INTO s466402.c_roles(name) VALUES ('ADMIN'), ('EXPERT'), ('CONTRACTOR')
ON CONFLICT DO NOTHING;

INSERT INTO s466402.c_user_roles(user_id, role_id)
SELECT u.id, r.id
FROM s466402.c_user_credentials c
JOIN s466402.c_app_users u ON u.id = c.user_id
JOIN s466402.c_roles r ON r.name = 'ADMIN'
WHERE c.login_email = 'ваш-администратор@example.org'
ON CONFLICT DO NOTHING;
```

Скрипт `06-accounts.sql` предназначен для тестовой базы Compose.

## Swagger и OpenAPI

После запуска стенда откройте [Swagger UI](http://127.0.0.1:18080/remkomstroy/swagger.html). Доступны 51 операция, схемы JSON, параметры пути и примеры запросов. Чтобы попробовать защищённую операцию:

1. Выполните `POST /auth/sign-in` с адресом `expert@example.test` и паролем из локального примера.
2. Скопируйте `accessToken` из ответа. В **Authorize** вставьте токен. Swagger добавит заголовок `Authorization: Bearer …`.
3. Для тестовой работы вызовите `POST /projects/{projectId}/works/{workCode}/accept` с `projectId=1` и `workCode=REINFORCE`.

[OpenAPI JSON](src/main/webapp/openapi.json) можно импортировать в Swagger. На запущенном стенде он доступен по адресу [локальной схемы](http://127.0.0.1:18080/remkomstroy/openapi.json). После изменения HTTP-типов или маршрутов запустите `python3 backend/tools/generate_openapi.py`. Ключ `--check` проверяет синхронизацию без записи файла.

## Структура бэкенда

| Пакет | Назначение | Пример |
|---|---|---|
| `api` | REST-ручки, авторизация HTTP-запросов и преобразование ответов | `RepairApi` |
| `schema` | Форматы HTTP-запросов и ответов, включая загрузку файлов | `WorkJournal_schema.UploadRequest` |
| `model` | Модель плана и сущности JPA | `Plan`, `RepairProjectEntity` |
| `repo` | Чтение и запись данных через JPA, вызовы PL/pgSQL | `RepairRepository`, `Stage2Repository` |
| `service` | Правила и транзакции бизнес-процессов | `RepairService` |

Внутри `service` пакет `plan` отвечает за заявки, планирование и изменения плана. `tender`, `acceptance`, `journal` и `monitoring` ведут тендеры, приёмку, журнал и контроль сроков. `auth` отвечает за вход и права, `catalog` — за справочники, `audit` — за журнал действий, `validation` — за общие проверки входных значений.

## Данные между слоями

| Граница | Тип данных | Пример |
|---|---|---|
| HTTP → REST | DTO в `schema` | `Acceptance_schema.ReworkRequest` принимает `remarks` и `deadline` из JSON. |
| REST → сервис | Команда приложения | `AcceptanceCommand.Rework` добавляет логин из сессии, ID проекта и код работы из URL. |
| Сервис → репозиторий | Входные данные репозитория | `Stage2Repository.ReworkDecision` получает числовые ID работы и эксперта, замечание и дату. Репозиторий связывает значения с параметрами PL/pgSQL. |
| Репозиторий → сервис → HTTP | Строка результата → результат сервиса → DTO ответа | `AcceptanceRow` содержит ID разблокированных работ из функции. Сервис учитывает блокирующие запросы и формирует `AcceptanceSummary`. `HttpMapper` создаёт `AcceptanceResponse` для JSON. |

Для вложений `WorkJournal_schema.UploadRequest.base64` содержит строку. Маппер декодирует её в `byte[]` для команды сервиса, а репозиторий передаёт байты в PostgreSQL.

## Сквозная проверка

```sh
mvn -f backend/pom.xml package
bash backend/demo/check.sh
```

Проверка создаёт отдельный стенд, проходит четыре сценария с ролями администратора, эксперта и подрядчика и удаляет временные контейнеры. Проверяются также откат публикации при ошибке, повторная приёмка, гарантийное обращение и завершение Bearer-сеанса.
