package ru.csu.iit.master2026.oot.hw02orderflow.app;

public class NotificationFailedException extends RuntimeException {
    public NotificationFailedException(String message) { super(message); }
    public NotificationFailedException(String message, Throwable cause) { super(message, cause); }
}
