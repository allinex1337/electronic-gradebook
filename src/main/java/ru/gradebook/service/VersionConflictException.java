package ru.gradebook.service;

public class VersionConflictException extends RuntimeException {
    public VersionConflictException() {
        super("Ведомость уже изменилась. Обновите страницу и повторите действие.");
    }
}
