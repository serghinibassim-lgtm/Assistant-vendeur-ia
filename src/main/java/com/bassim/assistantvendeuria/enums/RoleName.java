package com.bassim.assistantvendeuria.enums;

/**
 * Roles disponibles dans l'application.
 * Note : les constantes sont sans prefixe "ROLE_" ; le prefixe est ajoute
 * par CustomUserDetailsService lors de la conversion en authorities.
 */
public enum RoleName {
    USER,
    ADMIN,
    SELLER
}