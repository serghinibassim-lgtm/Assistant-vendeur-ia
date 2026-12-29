package com.bassim.assistantvendeuria.ai;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiServiceOrderGuardTest {

    @Test
    void blocksHallucinatedOrderNumberWithoutToolCall() {
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Commande confirmee ! Numero : ORD-836316", false, false)).isTrue();
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Numero de commande: ORD-7F3A2B1C", false, false)).isTrue();
    }

    @Test
    void blocksConfirmationClaimWithoutSuccessfulConfirmTool() {
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Votre commande a bien ete creee.", false, true)).isTrue();
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Commande confirme avec succes !", false, false)).isTrue();
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "تم تأكيد الطلب بنجاح", false, false)).isTrue();
    }

    @Test
    void allowsVerifiedOrderConfirmation() {
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Votre commande ORD-E804F965 a bien ete creee.", true, true)).isFalse();
    }

    @Test
    void allowsOrderStatusLookup() {
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Votre commande ORD-TECH-008 est en attente.", false, true)).isFalse();
        assertThat(AiService.isUnverifiedOrderConfirmation(
                "Je vais verifier votre commande.", false, false)).isFalse();
    }
}
