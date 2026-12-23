package io.mosiland.citizen.service;

/** Only predefined, non-sensitive diagnostics reach the employee screen. */
public final class EmployeeException extends RuntimeException {
    public EmployeeException(String message) { super(message); }
}
