package com.bassim.assistantvendeuria.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Migration legere : l'ancien champ customers.whatsapp_number est copie vers
 * phone_number lorsqu'il existe encore en base (ddl-auto=update ne le supprime pas).
 * Operation idempotente, sans perte de donnees.
 */
@Component
public class CustomerPhoneMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CustomerPhoneMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public CustomerPhoneMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer legacyColumn = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = current_schema() AND table_name = 'customers' "
                        + "AND column_name = 'whatsapp_number'",
                Integer.class
        );
        if (legacyColumn == null || legacyColumn == 0) {
            return;
        }

        int updated = jdbcTemplate.update(
                "UPDATE customers SET phone_number = whatsapp_number "
                        + "WHERE phone_number IS NULL AND whatsapp_number IS NOT NULL"
        );
        if (updated > 0) {
            log.info("Migration clients : {} numero(s) WhatsApp copie(s) vers phone_number", updated);
        }
    }
}
