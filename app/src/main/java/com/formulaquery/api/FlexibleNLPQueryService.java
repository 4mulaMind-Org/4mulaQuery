package com.formulaquery.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FlexibleNLPQueryService {

    private static final String OLLAMA_URL = "http://localhost:11434/api/chat";
    private static final String OLLAMA_MODEL = "llama3"; // Ya jo bhi model tum use kar rahe ho

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public static class Condition {
        public String field;
        public String op;
        public String value;
    }

    public static class FlexibleNLPResult {
        public String command;
        public String logic = "AND";
        public List<Condition> conditions = new ArrayList<>();
        public String reason;
    }

    // TRANSLATE: Ab isko sample data pass hoga taaki AI context samajh sake
    public FlexibleNLPResult translate(
            List<String> datasetSchema,
            List<Map<String, String>> sampleData,
            String userQuery
    ) throws Exception {

        String systemPrompt = buildSystemPrompt(datasetSchema, sampleData);

        Map<String, String> sysMsg = new HashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", systemPrompt);

        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", userQuery);

        Map<String, Object> body = new HashMap<>();
        body.put("model", OLLAMA_MODEL);
        body.put("messages", List.of(sysMsg, userMsg));
        body.put("stream", false);
        body.put("format", "json");

        String requestBody = mapper.writeValueAsString(body);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Ollama API error: " + response.statusCode() + " " + response.body());
        }

        JsonNode root = mapper.readTree(response.body());
        String rawText = root.path("message").path("content").asText();
        String cleanJson = stripCodeFences(rawText);
        JsonNode parsed = mapper.readTree(cleanJson);

        FlexibleNLPResult result = new FlexibleNLPResult();
        result.command = parsed.path("command").asText();
        result.logic = parsed.hasNonNull("logic") ? parsed.get("logic").asText() : "AND";
        result.reason = parsed.hasNonNull("reason") ? parsed.get("reason").asText() : null;

        if (parsed.has("conditions") && parsed.get("conditions").isArray()) {
            for (JsonNode c : parsed.get("conditions")) {
                Condition cond = new Condition();
                cond.field = c.path("field").asText();
                cond.op = c.path("op").asText();
                cond.value = c.path("value").asText();
                result.conditions.add(cond);
            }
        }

        return result;
    }

    // APPLY FILTER: 3-Layer Protection (Standard + Number Parsing + Fallback)
    public List<Map<String, String>> applyFilter(
            FlexibleNLPResult result,
            List<Map<String, String>> records
    ) {
        if ("ALL".equals(result.command) || result.conditions.isEmpty()) {
            return records;
        }

        List<Map<String, String>> matched = new ArrayList<>();
        boolean isAnd = "AND".equalsIgnoreCase(result.logic);

        // Layer 1 & 2: Standard Filter with Universal Number Parser
        for (Map<String, String> record : records) {
            boolean overall = isAnd;
            for (Condition c : result.conditions) {
                boolean condResult = evaluateCondition(record.get(c.field), c.op, c.value);
                overall = isAnd ? (overall && condResult) : (overall || condResult);
            }
            if (overall) matched.add(record);
        }

        // Layer 3: SMART FALLBACK - Agar AI galat column chune aur 0 results aayein
        if (matched.isEmpty()) {
            Set<Map<String, String>> fallbackMatches = new LinkedHashSet<>();
            for (Condition c : result.conditions) {
                if (c.value == null || c.value.isEmpty()) continue;
                String searchValue = c.value.toLowerCase().trim();
                for (Map<String, String> record : records) {
                    for (String val : record.values()) {
                        if (val != null && val.toLowerCase().contains(searchValue)) {
                            fallbackMatches.add(record);
                            break;
                        }
                    }
                }
            }
            matched.addAll(fallbackMatches);
        }

        return matched;
    }

    private boolean evaluateCondition(String actual, String op, String expected) {
        if (actual == null) return false;

        Double numA = parseNumber(actual);
        Double numE = parseNumber(expected);

        if (numA != null && numE != null) {
            return switch (op) {
                case "=" -> Math.abs(numA - numE) < 0.001;
                case "!=" -> Math.abs(numA - numE) >= 0.001;
                case ">" -> numA > numE;
                case "<" -> numA < numE;
                case ">=" -> numA >= numE;
                case "<=" -> numA <= numE;
                default -> false;
            };
        }

        String a = actual.trim().toLowerCase();
        String e = expected.trim().toLowerCase();

        return switch (op) {
            case "=" -> a.equals(e);
            case "!=" -> !a.equals(e);
            case "contains" -> a.contains(e);
            default -> false;
        };
    }

    private Double parseNumber(String s) {
        if (s == null || s.isEmpty()) return null;
        String cleaned = s.replaceAll("[^0-9.\\-]", "");
        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("-")) return null;
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // DYNAMIC PROMPT: Sample Data dekh kar AI khud logic banayega
    private String buildSystemPrompt(List<String> schema, List<Map<String, String>> samples) {
        String sampleJson = "[]";
        try {
            sampleJson = mapper.writeValueAsString(samples.subList(0, Math.min(3, samples.size())));
        } catch (Exception e) {}

        return """
            You are a Universal Database Query Translator.
            Your job is to convert natural language into a JSON filter.

            AVAILABLE COLUMNS:
            %s

            SAMPLE DATA (Study this carefully to understand what each column holds):
            %s

            ALLOWED COMMANDS:
              1. FILTER -> requires "conditions": a list of {field, op, value} and "logic": "AND" or "OR"
              2. ALL -> return everything
              3. UNSUPPORTED -> if impossible

            ALLOWED OPERATORS: =, !=, >, <, >=, <=, contains

            HOW TO CHOOSE THE RIGHT COLUMN:
            1. Read the user's query.
            2. Look at the SAMPLE DATA to see which column contains the text or numbers the user is asking about.
            3. Use the "contains" operator for text matching.
            4. If the user explicitly asks for a comparison ("greater than", "less than", "above", "under"), use mathematical operators (>, <).

            Respond with ONLY valid JSON:
            {"command": "FILTER|ALL|UNSUPPORTED", "logic": "AND|OR", "conditions": [{"field":"...","op":"...","value":"..."}], "reason": null}
            """.formatted(String.join(", ", schema), sampleJson);
    }

    private String stripCodeFences(String text) {
        Matcher m = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```").matcher(text);
        return m.find() ? m.group(1).trim() : text.trim();
    }
}