package ru.csu.iit.master2026.oot.hw02legacy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Напоминания о возврате: завтра, сегодня и при просрочке; штраф ограничен залогом. */
public class ReturnReminder {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private final Clock clock;
    private final RentalSource rentals;
    private final Mailer mailer;

    public ReturnReminder() {
        this(Clock.systemDefaultZone(), RentalDatabase.getInstance()::findActive,
                new SmtpMailer("smtp.rental.example", 25)::send);
    }

    public ReturnReminder(Clock clock, RentalSource rentals, Mailer mailer) {
        this.clock = Objects.requireNonNull(clock);
        this.rentals = Objects.requireNonNull(rentals);
        this.mailer = Objects.requireNonNull(mailer);
    }

    public int run() {
        LocalDate today = LocalDate.now(clock);
        int sent = 0;
        for (Rental rental : rentals.findActive()) {
            long overdue = ChronoUnit.DAYS.between(rental.due(), today);
            String text;
            if (overdue == -1) {
                text = "Завтра последний день: верните «" + rental.item() + "» до " + rental.due().format(DATE) + ".";
            } else if (overdue == 0) {
                text = "Сегодня последний день: верните «" + rental.item() + "».";
            } else if (overdue > 0) {
                long fine = Math.min(Math.multiplyExact(rental.dailyFineKopecks(), overdue), rental.depositKopecks());
                text = "Просрочка " + overdue + " дн. по «" + rental.item() + "»: штраф "
                        + "%d.%02d руб.".formatted(fine / 100, fine % 100);
                if (fine == rental.depositKopecks()) text += " Залог удержан полностью.";
            } else {
                continue;
            }
            mailer.send(rental.email(), text);
            sent++;
        }
        return sent;
    }
}
