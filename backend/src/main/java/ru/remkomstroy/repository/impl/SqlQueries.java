package ru.remkomstroy.repository.impl;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

import java.util.List;

@ApplicationScoped
public class SqlQueries {
    @PersistenceContext(unitName = "remkomstroy")
    EntityManager entities;

    public List<Object[]> rows(String sql, Object... parameters) {
        List<?> results = query(sql, parameters).getResultList();
        return results.stream().map(Object[].class::cast).toList();
    }

    public List<?> values(String sql, Object... parameters) {
        return query(sql, parameters).getResultList();
    }

    public long number(String sql, Object... parameters) {
        return ((Number) query(sql, parameters).getSingleResult()).longValue();
    }

    public int update(String sql, Object... parameters) {
        return query(sql, parameters).executeUpdate();
    }

    private Query query(String sql, Object[] parameters) {
        Query query = entities.createNativeQuery(sql);
        for (int index = 0; index < parameters.length; index++) {
            query.setParameter(index + 1, parameters[index]);
        }
        return query;
    }
}
