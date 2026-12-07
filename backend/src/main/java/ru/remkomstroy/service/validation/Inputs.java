package ru.remkomstroy.service.validation;

import static ru.remkomstroy.model.WorkflowException.Kind.INVALID_INPUT;

import ru.remkomstroy.model.WorkflowException;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Inputs {
    private Inputs() {}

    public static <T> T require(T value) {
        if (value == null) {
            throw new WorkflowException(INVALID_INPUT, "Заполните обязательные поля");
        }
        return value;
    }

    public static String text(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max) {
            throw new WorkflowException(
                    INVALID_INPUT, "Укажите текст длиной от 1 до " + max + " символов");
        }
        return value.strip();
    }

    public static long id(Long id) {
        if (id == null || id < 1) {
            throw new WorkflowException(INVALID_INPUT, "Укажите положительный идентификатор");
        }
        return id;
    }

    public static BigDecimal positive(BigDecimal amount, int precision, int scale) {
        if (amount == null
                || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > scale
                || amount.compareTo(BigDecimal.TEN.pow(precision - scale)) >= 0) {
            throw new WorkflowException(INVALID_INPUT, "Недопустимое числовое значение");
        }
        return amount;
    }

    public static int days(Integer days) {
        if (days == null || days < 1 || days > 3650) {
            throw new WorkflowException(
                    INVALID_INPUT, "Укажите продолжительность от 1 до 3650 дней");
        }
        return days;
    }

    public static Set<Long> ids(List<Long> values) {
        require(values);
        if (values.isEmpty() || values.size() > 500) {
            throw new WorkflowException(
                    INVALID_INPUT, "Список должен содержать от 1 до 500 записей");
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Long value : values) {
            ids.add(id(value));
        }
        return ids;
    }
}
