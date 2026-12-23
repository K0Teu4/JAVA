package ru.csu.iit.master2026.oot.hw02di;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Небольшой контейнер внедрения зависимостей.
 *
 * <p>Контейнер читает методы {@link Bean} конфигурационных классов, создаёт singleton-бины
 * при инициализации и prototype-бины при каждом запросе или внедрении. Зависимости
 * разрешаются по объявленному типу результата метода.</p>
 */
public final class MiniContext {

    private final Map<String, BeanDefinition> definitions = new LinkedHashMap<>();
    private final Map<String, Object> singletons = new LinkedHashMap<>();
    private final List<BeanPostProcessor> postProcessors = new ArrayList<>();
    private final Deque<String> creationPath = new ArrayDeque<>();

    public MiniContext(Class<?>... configs) {
        Objects.requireNonNull(configs, "configs");
        if (configs.length == 0) {
            throw new IllegalArgumentException("Нужно передать хотя бы один класс конфигурации");
        }

        registerDefinitions(configs);
        createPostProcessors();
        createSingletons();
    }

    /**
     * Возвращает единственный бин указанного типа или его подтипа.
     * Для prototype создаётся новый экземпляр при каждом вызове.
     */
    public synchronized <T> T getBean(Class<T> type) {
        Objects.requireNonNull(type, "type");
        List<NamedBean> candidates = findCandidates(type);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("Нет бина типа " + type.getSimpleName());
        }
        if (candidates.size() > 1) {
            throw new IllegalStateException("Найдено несколько бинов типа " + type.getSimpleName()
                    + ": " + candidates.stream().map(NamedBean::name).toList());
        }
        return type.cast(candidates.get(0).instance());
    }

    private void registerDefinitions(Class<?>... configs) {
        for (Class<?> configClass : configs) {
            Objects.requireNonNull(configClass, "Класс конфигурации не может быть null");
            Object config = instantiateConfig(configClass);
            Method[] methods = configClass.getDeclaredMethods();
            Arrays.sort(methods, Comparator.comparing(Method::getName));
            for (Method method : methods) {
                if (!method.isAnnotationPresent(Bean.class)) {
                    continue;
                }
                if (method.getReturnType() == void.class) {
                    throw new IllegalArgumentException("@Bean-метод должен возвращать объект: " + method);
                }
                String name = method.getName();
                BeanDefinition definition = new BeanDefinition(
                        name, config, method, method.getReturnType(),
                        method.isAnnotationPresent(Prototype.class));
                if (definitions.putIfAbsent(name, definition) != null) {
                    throw new IllegalStateException("Повторяется имя бина: " + name);
                }
            }
        }
        if (definitions.isEmpty()) {
            throw new IllegalStateException("В конфигурациях не найдено ни одного метода @Bean");
        }
    }

    private Object instantiateConfig(Class<?> configClass) {
        try {
            var constructor = configClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Не удалось создать конфигурацию " + configClass.getName()
                    + ": нужен конструктор без параметров", unwrap(e));
        }
    }

    private void createPostProcessors() {
        List<BeanDefinition> processors = definitions.values().stream()
                .filter(definition -> BeanPostProcessor.class.isAssignableFrom(definition.beanType()))
                .toList();

        for (BeanDefinition definition : processors) {
            if (definition.prototype()) {
                throw new IllegalStateException("BeanPostProcessor должен быть singleton: " + definition.name());
            }
            Object instance = create(definition, false);
            if (!(instance instanceof BeanPostProcessor processor)) {
                throw new IllegalStateException("Бин " + definition.name()
                        + " объявлен как BeanPostProcessor, но не реализует этот интерфейс");
            }
            singletons.put(definition.name(), instance);
            postProcessors.add(processor);
        }
    }

    private void createSingletons() {
        for (BeanDefinition definition : definitions.values()) {
            if (!definition.prototype()
                    && !BeanPostProcessor.class.isAssignableFrom(definition.beanType())) {
                getOrCreateSingleton(definition);
            }
        }
    }

    private List<NamedBean> findCandidates(Class<?> requestedType) {
        List<NamedBean> result = new ArrayList<>();
        for (BeanDefinition definition : definitions.values()) {
            if (!requestedType.isAssignableFrom(definition.beanType())) {
                continue;
            }
            Object instance = definition.prototype()
                    ? create(definition, true)
                    : getOrCreateSingleton(definition);
            if (requestedType.isInstance(instance)) {
                result.add(new NamedBean(definition.name(), instance));
            }
        }
        return result;
    }

    private Object resolveDependency(Class<?> dependencyType) {
        List<NamedBean> candidates = findCandidates(dependencyType);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("Нет бина типа " + dependencyType.getSimpleName());
        }
        if (candidates.size() > 1) {
            throw new IllegalStateException("Найдено несколько бинов типа "
                    + dependencyType.getSimpleName() + ": "
                    + candidates.stream().map(NamedBean::name).toList());
        }
        return candidates.get(0).instance();
    }

    private Object getOrCreateSingleton(BeanDefinition definition) {
        Object existing = singletons.get(definition.name());
        if (existing != null) {
            return existing;
        }
        Object created = create(definition, true);
        singletons.put(definition.name(), created);
        return created;
    }

    private Object create(BeanDefinition definition, boolean applyPostProcessors) {
        if (creationPath.contains(definition.name())) {
            List<String> cycle = new ArrayList<>();
            boolean include = false;
            for (String name : creationPath) {
                if (name.equals(definition.name())) {
                    include = true;
                }
                if (include) {
                    cycle.add(name);
                }
            }
            cycle.add(definition.name());
            throw new IllegalStateException("Цикл зависимостей: " + String.join(" → ", cycle));
        }

        creationPath.addLast(definition.name());
        try {
            Method factory = definition.factoryMethod();
            Class<?>[] parameterTypes = factory.getParameterTypes();
            Object[] arguments = new Object[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                if (BeanPostProcessor.class.isAssignableFrom(definition.beanType())
                        && !BeanPostProcessor.class.isAssignableFrom(parameterTypes[i])) {
                    throw new IllegalStateException("BeanPostProcessor " + definition.name()
                            + " не должен зависеть от обычного бина " + parameterTypes[i].getSimpleName());
                }
                arguments[i] = resolveDependency(parameterTypes[i]);
            }

            Object bean = invokeFactory(definition, arguments);
            if (bean == null) {
                throw new IllegalStateException("@Bean-метод " + definition.name() + " вернул null");
            }
            if (applyPostProcessors) {
                for (BeanPostProcessor processor : postProcessors) {
                    bean = processor.afterInit(bean, definition.name());
                    if (bean == null) {
                        throw new IllegalStateException("BeanPostProcessor вернул null для бина "
                                + definition.name());
                    }
                }
            }
            return bean;
        } finally {
            creationPath.removeLast();
        }
    }

    private Object invokeFactory(BeanDefinition definition, Object[] arguments) {
        try {
            Method method = definition.factoryMethod();
            method.setAccessible(true);
            Object config = Modifier.isStatic(method.getModifiers()) ? null : definition.config();
            return method.invoke(config, arguments);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Ошибка создания бина " + definition.name(), cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Не удалось создать бин " + definition.name(), e);
        }
    }

    private static Throwable unwrap(ReflectiveOperationException exception) {
        return exception instanceof InvocationTargetException invocation && invocation.getCause() != null
                ? invocation.getCause() : exception;
    }

    private record BeanDefinition(
            String name,
            Object config,
            Method factoryMethod,
            Class<?> beanType,
            boolean prototype) {
    }

    private record NamedBean(String name, Object instance) {
    }
}
