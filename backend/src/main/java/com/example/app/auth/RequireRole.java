package com.example.app.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Označava endpoint (metodu ili cijeli controller) kojem smije pristupiti samo prijavljeni korisnik.
 *
 * <pre>
 * &#64;RequireRole                      – bilo koji prijavljeni korisnik
 * &#64;RequireRole(Role.ORGANIZER)      – samo Organizator
 * &#64;RequireRole(Role.ADMINISTRATOR)  – samo Administrator
 * </pre>
 *
 * Provjeru radi {@link AccessInterceptor}: neprijavljeni dobije 401, pogrešna uloga 403.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    /** Dopuštene uloge; prazno znači "bilo koji prijavljeni korisnik". */
    String[] value() default {};
}
