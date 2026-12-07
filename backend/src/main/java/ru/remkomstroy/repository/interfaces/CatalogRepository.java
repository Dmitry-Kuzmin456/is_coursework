package ru.remkomstroy.repository.interfaces;

import java.util.List;
import java.util.Set;

public interface CatalogRepository {

    record ItemRow(long id, String name) {}

    record ElementRow(long id, String name, long facilityId, Long parentId) {}

    List<ItemRow> facilities();

    List<ItemRow> workTypes();

    List<ItemRow> contractors();

    List<ElementRow> elements(long facility);

    long addFacility(String name, String kind, String address);

    long addElement(long facility, Long parent, String name, String kind, String location);

    boolean facilityExists(long id);

    long addType(String name);

    long addContractor(String name);

    boolean updateContractor(long contractor, String status, Set<Long> types);

    void addRepresentative(long actor, long contractor);

    boolean grantRole(long actor, String role);

    boolean userExists(long actor);

    void saveRule(long trigger, long required, String position);
}
