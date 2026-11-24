package com.bassim.assistantvendeuria.exception;

/**
 * Exception metier : levee lorsqu'une regle de gestion est violee
 * (ex: stock insuffisant, produit inactif, quantite invalide, ...).
 * Interceptee par GlobalExceptionHandler et renvoyee au client sous forme
 * de ProblemDetail (400 Bad Request).
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}