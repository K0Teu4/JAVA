package ru.csu.iit.master2026.oot.hw02di;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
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
