package ru.csu.iit.master2026.oot.hw02legacy;

import java.util.List;

/** База проката. Одиночка: «так исторически сложилось». Без настоящей базы бросает исключение. */
public final class RentalDatabase {

    private static final RentalDatabase INSTANCE = new RentalDatabase("rental-db:5432");

    private final String address;

    private RentalDatabase(String address) {
        this.address = address;
    }

    public static RentalDatabase getInstance() {
        return INSTANCE;
    }

    /** Вещи, которые ещё не вернули. */
    public List<Rental> findActive() {
        throw new IllegalStateException("Нет подключения к базе " + address);
    }
}
