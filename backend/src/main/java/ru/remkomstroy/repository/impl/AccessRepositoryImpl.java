package ru.remkomstroy.repository.impl;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import ru.remkomstroy.repository.interfaces.AccessRepository;

import java.util.List;
import java.util.OptionalLong;

@ApplicationScoped
public class AccessRepositoryImpl implements AccessRepository {
    @PersistenceContext(unitName = "remkomstroy")
    EntityManager entities;

    @Override
    public OptionalLong actorWithRole(String login, String role) {
        List<?> users =
                entities.createNativeQuery(
                                """
                                SELECT u.id
                                FROM s466402.c_app_users u
                                WHERE u.email = :login
                                  AND 1 = (SELECT COUNT(*) FROM s466402.c_app_users WHERE email = :login)
                                  AND EXISTS (
                                      SELECT 1
                                      FROM s466402.c_user_roles ur
                                      JOIN s466402.c_roles r ON r.id = ur.role_id
                                      WHERE ur.user_id = u.id AND r.name = :role
                                  )
                                """)
                        .setParameter("login", login)
                        .setParameter("role", role)
                        .setMaxResults(2)
                        .getResultList();
        return users.size() == 1
                ? OptionalLong.of(((Number) users.getFirst()).longValue())
                : OptionalLong.empty();
    }

    @Override
    public boolean mayViewProject(String login, long projectId) {
        List<?> matches =
                entities.createNativeQuery(
                                """
                                SELECT u.id FROM s466402.c_app_users u
                                WHERE u.email=:login
                                  AND 1=(SELECT count(*) FROM s466402.c_app_users WHERE email=:login)
                                  AND (EXISTS (
                                      SELECT 1 FROM s466402.c_user_roles ur
                                      JOIN s466402.c_roles r ON r.id=ur.role_id
                                      WHERE ur.user_id=u.id AND r.name IN ('ADMIN','EXPERT')
                                  ) OR EXISTS (
                                      SELECT 1 FROM s466402.c_company_representatives representative
                                      JOIN s466402.c_contractors c ON c.id=representative.contractor_id AND c.status='ACTIVE'
                                      WHERE representative.user_id=u.id AND (
                                        EXISTS (SELECT 1 FROM s466402.c_repair_works w
                                                WHERE w.project_id=:projectId AND w.contractor_id=c.id)
                                        OR EXISTS (SELECT 1 FROM s466402.c_tenders t
                                                   JOIN s466402.c_tender_invitations i ON i.tender_id=t.id
                                                   WHERE t.project_id=:projectId AND i.contractor_id=c.id)
                                      )
                                  ))
                                """)
                        .setParameter("login", login)
                        .setParameter("projectId", projectId)
                        .getResultList();
        return !matches.isEmpty();
    }

    @Override
    public OptionalLong activeContractor(long actorId) {
        List<?> companies =
                entities.createNativeQuery(
                                """
                                SELECT r.contractor_id
                                FROM s466402.c_company_representatives r
                                JOIN s466402.c_contractors c ON c.id = r.contractor_id
                                WHERE r.user_id = :userId AND c.status = 'ACTIVE'
                                """)
                        .setParameter("userId", actorId)
                        .getResultList();
        return companies.isEmpty()
                ? OptionalLong.empty()
                : OptionalLong.of(((Number) companies.getFirst()).longValue());
    }
}
