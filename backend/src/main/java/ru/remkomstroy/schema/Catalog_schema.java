package ru.remkomstroy.schema;

import java.util.List;

public final class Catalog_schema {
    private Catalog_schema() {}

    public record FacilityRequest(String name, String kind, String address) {}

    public record ElementRequest(String name, String kind, Long parentId, String location) {}

    public record ContractorRequest(
            String name, String status, List<Long> workTypeIds, Long representativeId) {}

    public record RuleRequest(Long triggerTypeId, Long requiredTypeId, String position) {}

    public record ItemResponse(long id, String name) {}

    public record ElementResponse(long id, String name, long facilityId, Long parentId) {}

    public record Name(String name) {}

    public record CreatedResponse(long id) {}
}
