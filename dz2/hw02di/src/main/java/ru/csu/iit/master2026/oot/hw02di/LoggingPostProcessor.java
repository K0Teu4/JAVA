package ru.csu.iit.master2026.oot.hw02di;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Пример BeanPostProcessor: заменяет помеченные @Logged объекты JDK-прокси,
 * который записывает вызовы интерфейсных методов.
 */
public final class LoggingPostProcessor implements BeanPostProcessor {

    private final List<String> log = new ArrayList<>();

    @Override
    public Object afterInit(Object bean, String name) {
        if (!bean.getClass().isAnnotationPresent(Logged.class)) {
            return bean;
        }

        Class<?>[] interfaces = bean.getClass().getInterfaces();
        if (interfaces.length == 0) {
            throw new IllegalStateException("Для @Logged-бина " + name
                    + " нужен хотя бы один интерфейс для JDK-прокси");
        }

        return Proxy.newProxyInstance(bean.getClass().getClassLoader(), interfaces,
                (proxy, method, args) -> {
                    String arguments = args == null ? ""
                            : Arrays.stream(args).map(String::valueOf).collect(Collectors.joining(", "));
                    synchronized (log) {
                        log.add(method.getName() + "(" + arguments + ")");
                    }
                    try {
                        return method.invoke(bean, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    public List<String> log() {
        synchronized (log) {
            return List.copyOf(log);
        }
    }
}
