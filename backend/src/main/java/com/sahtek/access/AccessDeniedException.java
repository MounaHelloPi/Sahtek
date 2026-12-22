package com.sahtek.access;

/** Le compte connecté n'a pas le rôle requis pour cette action (HTTP 403). */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
