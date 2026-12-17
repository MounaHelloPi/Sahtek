package com.sahtek.catalogstock;

public class UnknownPortionException extends RuntimeException {
    public UnknownPortionException(String portionId) {
        super("Portion inconnue : " + portionId);
    }
}
