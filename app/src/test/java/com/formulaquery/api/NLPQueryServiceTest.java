package com.formulaquery.api;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NLPQueryServiceTest {

    @Test
    void sendsTheConfiguredBearerTokenTo4mulaMind() throws Exception {
        String token = "n".repeat(32);
        AtomicReference<String> receivedAuthorization = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/translate", exchange -> {
            receivedAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = """
                    {"command":"SEARCH","id":42,"username":null,"email":null,"reason":null}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        try {
            NLPQueryService service = new NLPQueryService();
            ReflectionTestUtils.setField(
                    service,
                    "nlpServerUrl",
                    "http://127.0.0.1:" + server.getAddress().getPort()
            );
            ReflectionTestUtils.setField(service, "nlpServerApiToken", token);

            NLPQueryService.NLPResult result = service.translate("find user 42");

            assertEquals("search,42", result.engineCommand);
            assertEquals("Bearer " + token, receivedAuthorization.get());
        } finally {
            server.stop(0);
        }
    }
}
