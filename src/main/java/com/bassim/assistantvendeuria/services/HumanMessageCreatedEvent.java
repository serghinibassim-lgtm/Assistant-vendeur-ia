package com.bassim.assistantvendeuria.services;

/**
 * Evenement publie apres l'enregistrement d'un message d'un vendeur humain.
 * Le listener Telegram se charge de la livraison au client (apres commit).
 */
public record HumanMessageCreatedEvent(Long conversationId, String chatId, String content) {
}
