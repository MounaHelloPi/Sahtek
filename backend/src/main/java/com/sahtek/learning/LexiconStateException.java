package com.sahtek.learning;

/** Relecture impossible : candidate absente, déjà traitée, ou seuils de promotion non atteints. */
public class LexiconStateException extends RuntimeException {
    public LexiconStateException(String message) {
        super(message);
    }
}
