package ru.csu.iit.master2026.oot.hw02di;

/**
 * Получает каждый созданный бин и может вернуть вместо него другой объект того же типа — например,
 * прокси. Бины-постпроцессоры контекст создаёт первыми.
 */
@FunctionalInterface
public interface BeanPostProcessor {

    Object afterInit(Object bean, String name);
}
