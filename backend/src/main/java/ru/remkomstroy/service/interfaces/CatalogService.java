package ru.remkomstroy.service.interfaces;

import java.util.List;

public interface CatalogService {
    record Facility(String name, String kind, String address) {}

    record Element(String name, String kind, Long parentId, String location) {}

    record Contractor(String name, String status, List<Long> workTypeIds, Long representativeId) {}

    record Rule(Long triggerTypeId, Long requiredTypeId, String position) {}

    record Item(long id, String name) {}

    record ElementView(long id, String name, long facilityId, Long parentId) {}

    List<Item> facilities();

    List<Item> workTypes();

    List<Item> contractors();

    List<ElementView> elements(long facility);

    long createFacility(String login, Facility command);

    long addElement(String login, long facility, Element command);

    long addWorkType(String login, String name);

    long createContractor(String login, Contractor command);

    void updateContractor(String login, long id, Contractor command);

    void grantRole(String login, long user, String role);

    void saveRule(String login, Rule command);
}
