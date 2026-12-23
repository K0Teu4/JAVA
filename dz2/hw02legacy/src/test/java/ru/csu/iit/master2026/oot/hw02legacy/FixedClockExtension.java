package ru.csu.iit.master2026.oot.hw02legacy;
import org.junit.jupiter.api.extension.*;
import java.lang.reflect.AnnotatedElement;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

public final class FixedClockExtension implements ParameterResolver {
    @Override public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == Clock.class;
    }
    @Override public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        Optional<FixedClock> annotation = context.getTestMethod()
                .map(method -> method.getAnnotation(FixedClock.class));
        if (annotation.isEmpty()) {
            annotation = context.getTestClass().map(type -> type.getAnnotation(FixedClock.class));
        }
        FixedClock fixed = annotation.orElseThrow(() ->
                new ParameterResolutionException("Для параметра Clock укажите @FixedClock на тесте или классе"));
        try {
            OffsetDateTime dateTime = OffsetDateTime.parse(fixed.value());
            return Clock.fixed(dateTime.toInstant(), dateTime.getOffset());
        } catch (RuntimeException ex) {
            throw new ParameterResolutionException("Некорректное значение @FixedClock: " + fixed.value(), ex);
        }
    }
}
