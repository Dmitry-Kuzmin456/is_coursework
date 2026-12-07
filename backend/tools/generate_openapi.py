#!/usr/bin/env python3
"""Generate the Swagger document from REST resources and their wire records."""

import argparse
import copy
import json
import re
from pathlib import Path


BACKEND = Path(__file__).resolve().parents[1]
JAVA = BACKEND / "src/main/java/ru/remkomstroy"
OUTPUT = BACKEND / "src/main/webapp/openapi.json"
SCHEMA_PREFIX = "#/components/schemas/"
TAG_NAMES = {
    "Acceptance": "Приёмка",
    "Auth": "Учётные записи",
    "Catalog": "Справочники",
    "ChangeRequest": "Скрытые дефекты",
    "Monitoring": "Мониторинг",
    "Repair": "План ремонта",
    "Tender": "Тендеры",
    "WorkJournal": "Журнал и материалы",
}
SUMMARIES = {
    "Acceptance": ("Принять работу", "Вернуть на доработку", "Передать на приёмку"),
    "Auth": ("Зарегистрироваться", "Получить Bearer-токен", "Запросить код восстановления",
             "Сменить пароль по коду", "Завершить сеанс"),
    "Catalog": ("Получить объекты", "Получить элементы объекта", "Получить виды работ",
                "Получить подрядчиков", "Добавить объект", "Добавить элемент", "Добавить вид работ",
                "Зарегистрировать подрядчика", "Обновить подрядчика", "Выдать роль",
                "Сохранить технологическое правило"),
    "ChangeRequest": ("Сообщить о дефекте", "Получить запросы проекта", "Рассмотреть запрос",
                      "Уточнить запрос", "Опубликовать новый план"),
    "Monitoring": ("Получить уведомления", "Прочитать уведомление", "Получить статус проекта",
                   "Получить итоги и гарантии", "Подать гарантийное обращение"),
    "Repair": ("Создать заявку и граф", "Получить план ремонта", "Получить версии плана",
               "Подтвердить состав работ", "Утвердить план", "Получить доступные работы",
               "Закрыть проект", "Начать работу"),
    "Tender": ("Открыть тендер", "Получить приглашения", "Пригласить подрядчиков",
               "Ответить на приглашение", "Подать или обновить предложение", "Рассчитать рейтинг",
               "Оценить назначение", "Выбрать победителя", "Отменить тендер", "Отказаться от назначения"),
    "WorkJournal": ("Получить журнал", "Добавить запись", "Загрузить материал", "Скачать материал"),
}
REQUIRED = {
    "AcceptanceHttp.Submission": ("evidenceIds",),
    "AuthHttp.RegistrationRequest": ("fullName", "email", "password"),
    "AuthHttp.Login": ("email", "password"),
    "AuthHttp.ResetRequest": ("email",),
    "AuthHttp.Reset": ("token", "password"),
    "CatalogHttp.ElementRequest": ("name", "kind"),
    "CatalogHttp.ContractorRequest": ("name", "workTypeIds"),
    "ChangeRequestHttp.DefectRequest": ("description", "elementId", "volume", "photoIds"),
    "ChangeRequestHttp.PublishRequest": ("workTypeId", "name", "estimatedDays"),
    "RepairHttp.CreateProjectRequest": ("name", "defect", "priority", "elementId",
                                       "workTypeId", "volume", "estimatedDays"),
    "TenderHttp.InvitationRequest": ("accepted",),
    "TenderHttp.Winner": ("bidId",),
    "WorkJournalHttp.EntryRequest": ("performedOn", "description"),
}
NULLABLE = {
    "CatalogHttp.ElementResponse": ("parentId",),
    "ChangeRequestHttp.ChangeResponse": ("explanation", "proposedVolume", "expertId"),
    "ChangeRequestHttp.PublishedResponse": ("contractorId",),
    "MonitoringHttp.WarrantyResponse": ("contractorId", "acceptedOn", "warrantyUntil"),
    "MonitoringHttp.ExecutionResponse": ("plannedStart", "plannedEnd", "startedAt", "finishedAt"),
    "PlanHttp.Work": ("contractorId",),
    "TenderHttp.InvitationResponse": ("reason",),
    "WorkJournalHttp.EntryResponse": ("volume", "materials"),
}
FIELD_RULES = {
    "AcceptanceHttp.Submission": {"evidenceIds": {"minItems": 1, "maxItems": 500}},
    "AuthHttp.RegistrationRequest": {"email": {"format": "email"},
                                     "password": {"minLength": 12, "maxLength": 256, "format": "password"}},
    "AuthHttp.Login": {"email": {"format": "email"}, "password": {"format": "password"}},
    "AuthHttp.Reset": {"token": {"pattern": "^[A-Za-z0-9_-]{43}$"},
                       "password": {"minLength": 12, "maxLength": 256, "format": "password"}},
    "CatalogHttp.ContractorRequest": {"status": {"enum": ["ACTIVE", "BLOCKED"]},
                                      "workTypeIds": {"minItems": 1, "maxItems": 500}},
    "CatalogHttp.RuleRequest": {"position": {"enum": ["BEFORE", "AFTER"]}},
    "ChangeRequestHttp.DecisionRequest": {"decision": {"enum": ["APPROVED", "REJECTED", "NEEDS_CLARIFICATION"]}},
    "RepairHttp.CreateProjectRequest": {"priority": {"enum": ["LOW", "NORMAL", "HIGH"]},
                                        "estimatedDays": {"minimum": 1, "maximum": 3650}},
    "TenderHttp.CreateTenderRequest": {"workIds": {"minItems": 1, "maxItems": 500}},
    "TenderHttp.OfferRequest": {"price": {"minimum": 0.01}, "durationDays": {"minimum": 1, "maximum": 3650},
                               "warrantyMonths": {"minimum": 0, "maximum": 600}},
    "WorkJournalHttp.UploadRequest": {"kind": {"enum": ["PHOTO", "ACT", "TEST_REPORT"]},
                                      "base64": {"format": "byte", "maxLength": 27_962_028}},
}
EXAMPLES = {
    "AcceptanceHttp.ReworkRequest": {"remarks": "Проверить крепёж", "deadline": "2027-01-15"},
    "AcceptanceHttp.Submission": {"evidenceIds": [1, 2, 3]},
    "AcceptanceHttp.AcceptanceResponse": {"projectId": 1, "versionNo": 1, "acceptedCount": 2,
                                          "remainingCount": 4, "readyToClose": False, "unlockedWorks": [2]},
    "AuthHttp.Login": {"email": "expert@example.test", "password": "Local-demo-only-42"},
    "AuthHttp.RegistrationRequest": {"fullName": "Анна Иванова", "email": "anna@example.test",
                                     "password": "Example-account-42"},
    "ChangeRequestHttp.DefectRequest": {"description": "На откосе обнаружена трещина",
                                      "elementId": 2, "volume": 1, "blocksWork": True, "photoIds": [1]},
    "RepairHttp.CreateProjectRequest": {"name": "Ремонт окна", "defect": "Повреждён откос",
                                         "priority": "NORMAL", "elementId": 2, "workTypeId": 1,
                                         "volume": 1, "estimatedDays": 2, "requestedFinishOn": "2027-02-01"},
    "TenderHttp.CreateTenderRequest": {"name": "Ремонт откоса", "workIds": [2],
                                       "deadline": "2027-01-15T10:00:00+03:00"},
    "TenderHttp.OfferRequest": {"price": 30000, "durationDays": 2,
                                "startDate": "2027-01-16", "warrantyMonths": 12},
    "WorkJournalHttp.UploadRequest": {"kind": "ACT", "fileName": "act.txt",
                                      "mediaType": "text/plain", "base64": "YWN0"},
}
SPECIAL_RESPONSES = {
    ("Auth", "register"): ("201", "AuthHttp.RegistrationResponse"),
    ("Repair", "create"): ("201", "RepairHttp.ProjectPlanResponse"),
    ("Acceptance", "returnForRework"): ("204", None),
    ("WorkJournal", "download"): ("200", "binary"),
}
RANK_WEIGHTS = {
    "type": "object",
    "description": "Ключи критериев: PRICE, DURATION, LATE, REWORK, WARRANTY. Пустой объект использует стандартные веса.",
    "properties": {key: {"type": "number", "minimum": 0, "exclusiveMinimum": True}
                   for key in ("PRICE", "DURATION", "LATE", "REWORK", "WARRANTY")},
    "additionalProperties": False,
    "example": {"PRICE": 40, "DURATION": 25, "LATE": 15, "REWORK": 15, "WARRANTY": 5},
}


def comma_separated(text):
    """Split Java declarations with generic types and parameter annotations."""
    angle = parentheses = start = 0
    for index, character in enumerate(text):
        if character == "<":
            angle += 1
        elif character == ">":
            angle -= 1
        elif character == "(":
            parentheses += 1
        elif character == ")":
            parentheses -= 1
        elif character == "," and angle == parentheses == 0:
            yield text[start:index].strip()
            start = index + 1
    if text[start:].strip():
        yield text[start:].strip()


def openapi_component_name(java_type):
    # Keep the published component names stable across Java class renames.
    return java_type.replace("_schema.", "Http.", 1)


def schema_of(java_type):
    simple = {
        "String": {"type": "string"},
        "long": {"type": "integer", "format": "int64"},
        "int": {"type": "integer", "format": "int32"},
        "boolean": {"type": "boolean"},
        "BigDecimal": {"type": "number"},
        "LocalDate": {"type": "string", "format": "date"},
        "Instant": {"type": "string", "format": "date-time"},
    }
    java_type = {"Long": "long", "Integer": "int", "Boolean": "boolean"}.get(java_type, java_type)
    if java_type in simple:
        return simple[java_type]
    if java_type.startswith("List<"):
        return {"type": "array", "items": schema_of(java_type[5:-1])}
    if java_type.startswith("Map<"):
        _, value = comma_separated(java_type[4:-1])
        return {"type": "object", "additionalProperties": schema_of(value)}
    if java_type == "binary":
        return {"type": "string", "format": "binary"}
    if re.fullmatch(r"[A-Za-z]+(?:_schema|Http)\.[A-Za-z]+", java_type):
        return {"$ref": SCHEMA_PREFIX + openapi_component_name(java_type)}
    raise ValueError(f"No OpenAPI schema for {java_type!r}")


def dto_schemas():
    schemas = {}
    for file in sorted((JAVA / "schema").glob("*_schema.java")):
        for record, declaration in re.findall(r"public record (\w+)\(([^)]*)\)", file.read_text()):
            name = openapi_component_name(f"{file.stem}.{record}")
            fields = [
                " ".join(field.split()).rsplit(" ", 1) for field in comma_separated(declaration)
            ]
            properties = {}
            for java_type, field in fields:
                property_schema = schema_of(java_type)
                property_schema.update(FIELD_RULES.get(name, {}).get(field, {}))
                if field in NULLABLE.get(name, ()):
                    property_schema["nullable"] = True
                properties[field] = property_schema
            required = REQUIRED.get(name, properties.keys() - set(NULLABLE.get(name, ())))
            schemas[name] = {
                "type": "object",
                "properties": properties,
                "required": sorted(required),
            }
            if name in EXAMPLES:
                schemas[name]["example"] = EXAMPLES[name]
    rules = schemas["ChangeRequestHttp.DefectRequest"]["properties"]
    schemas["ChangeRequestClarification"] = {
        "type": "object",
        "properties": {key: copy.deepcopy(rules[key]) for key in ("description", "volume", "blocksWork")},
        "required": ["description", "volume"],
        "example": {"description": "Уточнённая глубина трещины", "volume": 1, "blocksWork": True},
    }
    schemas["CatalogContractorUpdate"] = copy.deepcopy(schemas["CatalogHttp.ContractorRequest"])
    schemas["CatalogContractorUpdate"]["required"] = ["workTypeIds"]
    schemas["ApiError"] = {
        "type": "object",
        "properties": {"message": {"type": "string"}},
        "required": ["message"],
    }
    return schemas


def success_response(group, method, return_type):
    code, kind = SPECIAL_RESPONSES.get(
        (group, method), ("204", None) if return_type == "void" else ("200", return_type)
    )
    response = {"description": {"200": "Успешно", "201": "Создано", "204": "Выполнено"}[code]}
    if kind:
        media_type = "application/octet-stream" if kind == "binary" else "application/json"
        response["content"] = {media_type: {"schema": schema_of(kind)}}
    return code, response


def parameters_and_body(group, method, declaration):
    params, body = [], None
    for parameter in comma_separated(declaration):
        if parameter.startswith(("@Context ", "@HeaderParam(")):
            continue
        match = re.match(r'@(PathParam|QueryParam)\("([^"]+)"\)\s+(\S+)\s+\w+', parameter)
        if match:
            source, name, java_type = match.groups()
            schema = schema_of(java_type)
            if source == "PathParam" and java_type == "long":
                schema["minimum"] = 1
                schema["example"] = 2 if name == "bidId" else 1
            if name == "workCode":
                schema["example"] = "REINFORCE"
            if name == "role":
                schema["enum"] = ["ADMIN", "EXPERT", "CONTRACTOR"]
            params.append({
                "name": name,
                "in": "path" if source == "PathParam" else "query",
                "required": source == "PathParam",
                "schema": schema,
            })
            continue
        java_type, _ = " ".join(parameter.split()).rsplit(" ", 1)
        if (group, method) == ("Tender", "rank"):
            schema = RANK_WEIGHTS
            required = False
        elif (group, method) == ("ChangeRequest", "clarify"):
            schema = {"$ref": SCHEMA_PREFIX + "ChangeRequestClarification"}
            required = True
        elif (group, method) == ("Catalog", "updateContractor"):
            schema = {"$ref": SCHEMA_PREFIX + "CatalogContractorUpdate"}
            required = True
        else:
            schema = schema_of(java_type)
            required = True
        assert body is None, (group, method)
        body = {"required": required, "content": {"application/json": {"schema": schema}}}
    return params, body


def operations():
    endpoints = {}
    for file in sorted((JAVA / "api").glob("*Api.java")):
        group = file.stem.removesuffix("Api")
        text = file.read_text()
        root = re.search(r'^@Path\("([^"]+)"\)', text, re.M)[1]
        methods = re.findall(
            r"^((?:    @[^\n]+\n)+)    public ([\w.<>, ]+) (\w+)\((.*?)\) \{",
            text,
            re.M | re.S,
        )
        assert len(methods) == len(SUMMARIES[group]), file
        for summary, (annotations, return_type, method, declaration) in zip(SUMMARIES[group], methods):
            rest_method = re.search(r"@(GET|POST|PUT|DELETE|PATCH)\b", annotations)[1].lower()
            suffix = re.search(r'@Path\("([^"]+)"\)', annotations)
            path = root + (suffix[1] if suffix else "")
            params, body = parameters_and_body(group, method, declaration)
            assert set(re.findall(r"\{([^}]+)\}", path)) == {
                parameter["name"] for parameter in params if parameter["in"] == "path"
            }, path
            code, response = success_response(group, method, return_type)
            item = {
                "tags": [TAG_NAMES[group]], "summary": summary, "operationId": group.lower() + "_" + method,
                "responses": {code: response, "default": {
                    "description": "Ошибка запроса или состояния операции",
                    "content": {"application/json": {"schema": {"$ref": SCHEMA_PREFIX + "ApiError"}}},
                }},
            }
            if "@PublicEndpoint" in annotations:
                item["security"] = []
            if params:
                item["parameters"] = params
            if body:
                item["requestBody"] = body
            assert rest_method not in endpoints.setdefault(path, {}), (path, rest_method)
            endpoints[path][rest_method] = item
    return endpoints


def document():
    schemas = dto_schemas()
    spec = {
        "openapi": "3.0.3",
        "info": {
            "title": "РемКомСтрой — REST API",
            "version": "1.0.0",
            "description": "Контракты JSON третьего этапа. Получите accessToken через /auth/sign-in и передайте его в Authorize.",
        },
        "servers": [
            {"url": "./api", "description": "Сервер, на котором опубликована схема"},
            {"url": "http://127.0.0.1:18080/remkomstroy/api", "description": "Локальный стенд Docker Compose"},
        ],
        "security": [{"bearerAuth": []}],
        "tags": [{"name": label} for label in TAG_NAMES.values()],
        "paths": operations(),
        "components": {
            "securitySchemes": {"bearerAuth": {"type": "http", "scheme": "bearer"}},
            "schemas": schemas,
        },
    }
    encoded = json.dumps(spec, ensure_ascii=False, indent=2) + "\n"
    refs = re.findall(r'"\$ref": "#/components/schemas/([^"]+)"', encoded)
    assert set(refs) <= schemas.keys(), set(refs) - schemas.keys()
    return encoded


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="fail if the published contract is out of sync")
    args = parser.parse_args()
    rendered = document()
    if args.check:
        if OUTPUT.read_text() != rendered:
            raise SystemExit("OpenAPI is out of sync. Run backend/tools/generate_openapi.py.")
    else:
        OUTPUT.write_text(rendered, encoding="utf-8")


if __name__ == "__main__":
    main()
