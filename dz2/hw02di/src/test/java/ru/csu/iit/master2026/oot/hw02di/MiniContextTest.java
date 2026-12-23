package ru.csu.iit.master2026.oot.hw02di;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MiniContextTest {

    record Token() {
    }

    record Holder(Token token) {
    }

    static class PrototypeConfig {
        @Bean
        @Prototype
        Token token() {
            return new Token();
        }

        @Bean
        Holder holder(Token token) {
            return new Holder(token);
        }
    }

    @Test
    void prototypeСоздаётсяПриКаждомЗапросеИВнедрении() {
        MiniContext context = new MiniContext(PrototypeConfig.class);

        Token first = context.getBean(Token.class);
        Token second = context.getBean(Token.class);
        Holder holder = context.getBean(Holder.class);

        assertThat(first).isNotSameAs(second);
        assertThat(holder.token()).isNotSameAs(first);
        assertThat(context.getBean(Holder.class)).isSameAs(holder);
        assertThat(context.getBean(Holder.class).token()).isSameAs(holder.token());
    }

    static class AmbiguousConfig {
        @Bean
        String firstName() {
            return "first";
        }

        @Bean
        String secondName() {
            return "second";
        }
    }

    @Test
    void неоднозначныйТипСодержитИменаВсехКандидатов() {
        MiniContext context = new MiniContext(AmbiguousConfig.class);

        assertThatThrownBy(() -> context.getBean(String.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("firstName")
                .hasMessageContaining("secondName");
    }

    static class EmptyConfig {
        @Bean
        String message() {
            return "hello";
        }
    }

    @Test
    void отсутствиеБинаСодержитТребуемоеИмяТипа() {
        MiniContext context = new MiniContext(EmptyConfig.class);

        assertThatThrownBy(() -> context.getBean(Integer.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Нет бина типа Integer");
    }

    record Left(Right right) {
    }

    record Right(Left left) {
    }

    static class CycleConfig {
        @Bean
        Left left(Right right) {
            return new Left(right);
        }

        @Bean
        Right right(Left left) {
            return new Right(left);
        }
    }

    @Test
    void циклЗависимостейПоказываетПолныйПуть() {
        assertThatThrownBy(() -> new MiniContext(CycleConfig.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("left → right → left");
    }

    interface PriceService {
        int price(String sku);
    }

    @Logged
    static class WarehousePriceService implements PriceService {
        @Override
        public int price(String sku) {
            return 250;
        }
    }

    static class RecordingPostProcessor implements BeanPostProcessor {
        private final List<String> processed = new ArrayList<>();
        private final List<String> invocations = new ArrayList<>();

        @Override
        public Object afterInit(Object bean, String name) {
            processed.add(name);
            if (!bean.getClass().isAnnotationPresent(Logged.class)) {
                return bean;
            }
            return Proxy.newProxyInstance(bean.getClass().getClassLoader(),
                    bean.getClass().getInterfaces(), (proxy, method, args) -> {
                        invocations.add(method.getName());
                        try {
                            return method.invoke(bean, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    });
        }
    }

    static class PostProcessorConfig {
        @Bean
        RecordingPostProcessor recordingPostProcessor() {
            return new RecordingPostProcessor();
        }

        @Bean
        WarehousePriceService prices() {
            return new WarehousePriceService();
        }
    }

    @Test
    void postProcessorСоздаётсяПервымИЗаменяетБинПрокси() {
        MiniContext context = new MiniContext(PostProcessorConfig.class);
        RecordingPostProcessor processor = context.getBean(RecordingPostProcessor.class);

        PriceService service = context.getBean(PriceService.class);
        assertThat(service.price("kettle")).isEqualTo(250);
        assertThat(processor.processed).contains("prices");
        assertThat(processor.invocations).containsExactly("price");

        assertThatThrownBy(() -> context.getBean(WarehousePriceService.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Нет бина типа WarehousePriceService");
    }

    static class FirstConfig {
        @Bean
        String duplicate() {
            return "first";
        }
    }

    static class SecondConfig {
        @Bean
        Integer duplicate() {
            return 2;
        }
    }

    @Test
    void повторяющиесяИменаБиновЗапрещены() {
        assertThatThrownBy(() -> new MiniContext(FirstConfig.class, SecondConfig.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Повторяется имя бина: duplicate");
    }
}

class MiniContextLoggingPostProcessorTest {

    interface Greeting {
        String greet(String name);
    }

    @Logged
    static class GreetingService implements Greeting {
        @Override
        public String greet(String name) {
            return "Hello, " + name;
        }
    }

    static class LoggingConfig {
        @Bean
        LoggingPostProcessor loggingPostProcessor() {
            return new LoggingPostProcessor();
        }

        @Bean
        GreetingService greetingService() {
            return new GreetingService();
        }
    }

    @org.junit.jupiter.api.Test
    void loggedБинЗаменяетсяJdkПроксиИНаходитсяПоИнтерфейсу() {
        MiniContext context = new MiniContext(LoggingConfig.class);

        assertThat(context.getBean(Greeting.class).greet("Dmitry"))
                .isEqualTo("Hello, Dmitry");
        assertThat(context.getBean(LoggingPostProcessor.class).log())
                .containsExactly("greet(Dmitry)");
        assertThatThrownBy(() -> context.getBean(GreetingService.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Нет бина типа GreetingService");
    }
}
