package ru.csu.iit.master2026.oot.hw02legacy;
import org.junit.jupiter.api.extension.ExtendWith;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ExtendWith(FixedClockExtension.class)
public @interface FixedClock { String value(); }
