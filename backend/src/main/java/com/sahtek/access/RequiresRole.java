package com.sahtek.access;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Rôle minimal pour appeler un endpoint, vérifié côté serveur par {@link AccessInterceptor}. Posée sur la classe
 * ou sur la méthode (la méthode prime). Sans cette annotation, l'endpoint est public (vitrine, caisse).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface RequiresRole {
    Role value();
}
