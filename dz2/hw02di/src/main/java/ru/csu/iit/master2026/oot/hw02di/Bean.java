package ru.csu.iit.master2026.oot.hw02di;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Метод конфигурации создаёт бин. Имя бина — имя метода, тип — объявленный тип результата,
 * зависимости — параметры метода.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Bean {
}
