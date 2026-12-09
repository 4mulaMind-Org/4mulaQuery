package com.formulaquery.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExternalDbControllerTest {

    @Test
    void returnsServiceUnavailableWhenEncryptionKeyIsMissing() {
        ExternalDbController controller = new ExternalDbController();
        ReflectionTestUtils.setField(controller, "encryptionService",
                new CredentialEncryptionService(""));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                controller.addConnection(Map.of()).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                controller.listTables("connection-id").getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                controller.runQuery("connection-id", Map.of("query", "SELECT 1")).getStatusCode());
    }
}
