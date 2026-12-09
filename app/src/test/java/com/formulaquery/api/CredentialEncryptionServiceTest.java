package com.formulaquery.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CredentialEncryptionServiceTest {

    @Test
    void refusesToEncryptWithoutAConfiguredKey() {
        CredentialEncryptionService service = new CredentialEncryptionService("");

        assertFalse(service.isConfigured());
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> service.encrypt("database-password")
        );
        assertTrue(error.getMessage().contains("DB_CONN_ENCRYPTION_KEY"));
    }

    @Test
    void encryptsAndDecryptsWithAConfiguredKey() throws Exception {
        CredentialEncryptionService service =
                new CredentialEncryptionService("a-long-random-secret-for-testing");

        String encrypted = service.encrypt("database-password");

        assertTrue(service.isConfigured());
        assertNotEquals("database-password", encrypted);
        assertEquals("database-password", service.decrypt(encrypted));
    }
}
