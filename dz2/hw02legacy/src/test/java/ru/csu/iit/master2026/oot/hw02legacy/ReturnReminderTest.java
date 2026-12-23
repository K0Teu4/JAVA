package ru.csu.iit.master2026.oot.hw02legacy;

import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ReturnReminderTest {
    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void вещь_со_сроком_завтра_одно_напоминание(Clock clock) {
        Rental rental = new Rental("Палатка", "anna@example.ru", LocalDate.of(2026, 12, 11), 15000, 45000);
        List<String> sent = new ArrayList<>();
        RentalSource source = () -> List.of(rental); // stub
        Mailer mailer = (to, text) -> sent.add(to + "|" + text); // spy
        assertThat(new ReturnReminder(clock, source, mailer).run()).isEqualTo(1);
        assertThat(sent).containsExactly("anna@example.ru|Завтра последний день: верните «Палатка» до 11.12.2026.");
    }

    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void просрочка_ограничена_залогом(Clock clock) {
        Rental rental = new Rental("Палатка", "a@b.ru", LocalDate.of(2026, 12, 7), 15000, 45000);
        List<String> sent = new ArrayList<>();
        int count = new ReturnReminder(clock, () -> List.of(rental), (to, text) -> sent.add(text)).run();
        assertThat(count).isEqualTo(1);
        assertThat(sent.getFirst()).isEqualTo("Просрочка 3 дн. по «Палатка»: штраф 450.00 руб. Залог удержан полностью.");
    }

    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void отправка_проверяется_моком(Clock clock) {
        Rental rental = new Rental("Книга", "reader@example.ru", LocalDate.of(2026, 12, 10), 100, 1000);
        Mailer mailer = mock(Mailer.class);
        ReturnReminder reminder = new ReturnReminder(clock, () -> List.of(rental), mailer);
        assertThat(reminder.run()).isEqualTo(1);
        verify(mailer).send("reader@example.ru", "Сегодня последний день: верните «Книга».");
        verifyNoMoreInteractions(mailer);
    }
}
