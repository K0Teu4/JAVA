package ru.csu.iit.master2026.oot.hw02di;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Вместе с {@link Bean}: новый объект на каждый getBean и на каждое внедрение. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Prototype {
}
