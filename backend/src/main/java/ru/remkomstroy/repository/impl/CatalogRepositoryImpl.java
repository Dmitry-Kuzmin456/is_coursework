package ru.remkomstroy.repository.impl;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import ru.remkomstroy.repository.interfaces.CatalogRepository;

import java.util.List;
import java.util.Set;

@ApplicationScoped
public class CatalogRepositoryImpl implements CatalogRepository {

    @Inject SqlQueries db;

    @Override
    public List<ItemRow> facilities() {
        return items(db.rows("SELECT id,name FROM s466402.c_facilities ORDER BY id"));
    }

    @Override
    public List<ItemRow> workTypes() {
        return items(db.rows("SELECT id,name FROM s466402.c_work_types ORDER BY id"));
    }

    @Override
    public List<ItemRow> contractors() {
        return items(db.rows("SELECT id,company_name FROM s466402.c_contractors ORDER BY id"));
    }

    @Override
    public List<ElementRow> elements(long facility) {
        return db
                .rows(
                        """
                        SELECT id,name,facility_id,parent_id FROM s466402.c_facility_elements
                        WHERE facility_id=?1 ORDER BY id
                        """,
                        facility)
                .stream()
                .map(
                        row ->
                                new ElementRow(
                                        id(row[0]),
                                        (String) row[1],
                                        id(row[2]),
                                        row[3] == null ? null : id(row[3])))
                .toList();
    }

    @Override
    public long addFacility(String name, String kind, String address) {
        return db.number(
                """
                INSERT INTO s466402.c_facilities(name,kind,address) VALUES (?1,?2,?3) RETURNING id
                """,
                name,
                kind,
                address);
    }

    @Override
    public long addElement(long facility, Long parent, String name, String kind, String location) {
        return db.number(
                """
                INSERT INTO s466402.c_facility_elements(facility_id,parent_id,name,element_type,location)
                VALUES (?1,CAST(?2 AS bigint),?3,?4,CAST(?5 AS text)) RETURNING id
                """,
                facility,
                parent,
                name,
                kind,
                location);
    }

    @Override
    public boolean facilityExists(long id) {
        return db.number("SELECT count(*) FROM s466402.c_facilities WHERE id=?1", id) == 1;
    }

    @Override
    public long addType(String name) {
        var ids =
                db.values(
                        """
                        INSERT INTO s466402.c_work_types(name) VALUES (?1) ON CONFLICT(name) DO NOTHING RETURNING id
                        """,
                        name);
        return ids.isEmpty() ? 0 : id(ids.getFirst());
    }

    @Override
    public long addContractor(String name) {
        return db.number(
                """
                INSERT INTO s466402.c_contractors(company_name,status) VALUES (?1,'ACTIVE') RETURNING id
                """,
                name);
    }

    @Override
    public boolean updateContractor(long contractor, String status, Set<Long> types) {
        int changed =
                db.update(
                        """
                        UPDATE s466402.c_contractors SET status=CAST(?2 AS s466402.c_contractor_status) WHERE id=?1
                        """,
                        contractor,
                        status);
        if (changed == 1) {
            db.update(
                    "DELETE FROM s466402.c_contractor_work_types WHERE contractor_id=?1",
                    contractor);
            for (long type : types) {
                db.update(
                        """
                        INSERT INTO s466402.c_contractor_work_types(contractor_id,work_type_id) VALUES (?1,?2)
                        """,
                        contractor,
                        type);
            }
        }
        return changed == 1;
    }

    @Override
    public void addRepresentative(long actor, long contractor) {
        db.update(
                """
                INSERT INTO s466402.c_company_representatives(user_id,contractor_id,is_primary)
                VALUES (?1,?2,true) ON CONFLICT (user_id) DO UPDATE SET contractor_id=excluded.contractor_id
                """,
                actor,
                contractor);
    }

    @Override
    public boolean grantRole(long actor, String role) {
        return db.update(
                        """
                        INSERT INTO s466402.c_user_roles(user_id,role_id)
                        SELECT ?1,id FROM s466402.c_roles WHERE name=?2 ON CONFLICT DO NOTHING
                        """,
                        actor,
                        role)
                == 1;
    }

    @Override
    public boolean userExists(long actor) {
        return db.number("SELECT count(*) FROM s466402.c_app_users WHERE id=?1", actor) == 1;
    }

    @Override
    public void saveRule(long trigger, long required, String position) {
        db.update("LOCK TABLE s466402.c_work_type_rules IN SHARE ROW EXCLUSIVE MODE");
        db.update(
                """
                INSERT INTO s466402.c_work_type_rules(trigger_type_id,required_type_id,position)
                VALUES (?1,?2,?3) ON CONFLICT(trigger_type_id,required_type_id) DO UPDATE SET position=excluded.position
                """,
                trigger,
                required,
                position);
    }

    private List<ItemRow> items(List<Object[]> rows) {
        return rows.stream().map(row -> new ItemRow(id(row[0]), (String) row[1])).toList();
    }

    private static long id(Object value) {
        return ((Number) value).longValue();
    }
}
