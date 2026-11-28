package com.formulaquery.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatabaseAgentControllerTest {

    @Test
    void requiresAConfiguredTokenForEveryReadRequest() {
        DatabaseAgentController controller = new DatabaseAgentController(mock(EngineService.class), "");

        var response = controller.all(null);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
    }

    @Test
    void requiresTheConfiguredBearerTokenForRemoteRequests() {
        String token = "x".repeat(32);
        EngineService engineService = mock(EngineService.class);
        when(engineService.executeCommand("all")).thenReturn("rows");
        DatabaseAgentController controller = new DatabaseAgentController(engineService, token);

        var rejected = controller.all(null);
        var accepted = controller.all("Bearer " + token);

        assertEquals(HttpStatus.UNAUTHORIZED, rejected.getStatusCode());
        assertEquals(HttpStatus.OK, accepted.getStatusCode());
        assertEquals("rows", accepted.getBody().get("result"));
        verify(engineService).executeCommand("all");
    }

    @Test
    void rejectsNegativeRecordIds() {
        DatabaseAgentController controller = new DatabaseAgentController(
                mock(EngineService.class),
                "x".repeat(32)
        );

        var response = controller.search(-1, "Bearer " + "x".repeat(32));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}
