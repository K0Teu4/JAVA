package ru.csu.iit.master2026.oot.hw02orderflow.app;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Остановленные часы для тестов: «сегодня» в тесте одно и то же в любой день запуска. */
final class TestClocks {

    static final ZoneId CHELYABINSK = ZoneId.of("Asia/Yekaterinburg");

    static final Clock DEC_10 = at("2026-12-10T10:00:00+05:00");
    static final Clock DEC_31_LAST_MINUTE = at("2026-12-31T23:59:00+05:00");
    static final Clock JAN_1 = at("2027-01-01T00:00:00+05:00");

    private TestClocks() {
    }

    static Clock at(String isoDateTime) {
        return Clock.fixed(Instant.parse(isoDateTime), CHELYABINSK);
    }
}
