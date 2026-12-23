package ru.csu.iit.master2026.oot.hw02legacy;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Почта через SMTP-сервер. В учебном проекте сети нет — отправка всегда падает. */
public final class SmtpMailer {

    private final String host;
    private final int port;

    public SmtpMailer(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void send(String to, String text) {
        throw new UncheckedIOException(new IOException("Сеть недоступна: " + host + ":" + port));
    }
}
