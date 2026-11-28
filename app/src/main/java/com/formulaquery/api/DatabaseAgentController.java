package com.formulaquery.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/agent")
public class DatabaseAgentController {

    private final EngineService engineService;
    private final String apiToken;

    public DatabaseAgentController(
            EngineService engineService,
            @Value("${fourmulaquery.agent.api-token:}") String apiToken
    ) {
        this.engineService = engineService;
        this.apiToken = apiToken;
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam int id,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        ResponseEntity<Map<String, Object>> authFailure = authorize(authorization);
        if (authFailure != null) {
            return authFailure;
        }
        if (id < 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "id must be non-negative."
            ));
        }
        return execute("search," + id);
    }

    @GetMapping("/all")
    public ResponseEntity<Map<String, Object>> all(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        ResponseEntity<Map<String, Object>> authFailure = authorize(authorization);
        if (authFailure != null) {
            return authFailure;
        }
        return execute("all");
    }

    private ResponseEntity<Map<String, Object>> execute(String command) {
        String output = engineService.executeCommand(command);
        if (output.startsWith("> Bridge Error:")) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                    "success", false,
                    "error", output
            ));
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "result", output
        ));
    }

    private ResponseEntity<Map<String, Object>> authorize(
            String authorization
    ) {
        if (apiToken.length() < 32) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "success", false,
                    "error", "FOURMULAQUERY_AGENT_API_TOKEN is not securely configured."
            ));
        }

        String prefix = "Bearer ";
        if (authorization == null || !authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return unauthorized();
        }
        String suppliedToken = authorization.substring(prefix.length()).trim();
        if (!MessageDigest.isEqual(
                suppliedToken.getBytes(StandardCharsets.UTF_8),
                apiToken.getBytes(StandardCharsets.UTF_8)
        )) {
            return unauthorized();
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "success", false,
                "error", "Valid bearer token required."
        ));
    }

}
