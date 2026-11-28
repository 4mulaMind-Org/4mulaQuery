package com.formulaquery.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class ScreenshotToCsvService {

    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String OLLAMA_MODEL = "llava"; // Fast aur reliable model

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(120)) 
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public static class ExtractionResult {
        public String description = "";
        public String type = "TABLE";
        public List<String> headers = new ArrayList<>();
        public List<Map<String, String>> rows = new ArrayList<>();
        public boolean tableFound;
    }

    public ExtractionResult extract(MultipartFile file) throws Exception {
        byte[] imageBytes = file.getBytes();
        String base64Image = Base64.getEncoder().encodeToString(imageBytes);

                String prompt = """
                    You are an expert Data Extractor AI. Your task is to extract data from the image into a JSON array.

                    Analyze the image carefully (it could be an Amazon/e-commerce page, a receipt, or a table).

                    CRITICAL RULES:
                    1. DO NOT use generic names like "column_name_1" or "value1" for keys.
                    2. Use the actual column headers you see in the image (e.g., "Item", "Price", "Brand", "Rating", "Discount").
                    3. If you see products (like soap, shampoo, coffee), extract their actual names and prices.
                    4. If the image is just a general scene (not a table), extract the objects you see (e.g., "Object": "Chair", "Count": "1").

                    Respond with ONLY valid JSON in exactly this format:
                    {
                    "description": "Short 1-line summary of what the image is",
                    "type": "TABLE",
                    "rows": [
                        {"Item": "Tata Salt", "Price": "₹30", "Weight": "1 kg"},
                        {"Item": "Fortune Oil", "Price": "₹211", "Weight": "1 L"}
                    ]
                    }
                    """;

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", OLLAMA_MODEL);
        body.put("prompt", prompt);
        body.put("images", List.of(base64Image));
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
        String rawText = root.path("response").asText();

        rawText = rawText.replaceAll("```json", "").replaceAll("```", "").trim();
        JsonNode parsed = mapper.readTree(rawText);

        ExtractionResult result = new ExtractionResult();
        result.description = parsed.hasNonNull("description") ? parsed.get("description").asText() : "";
        result.type = parsed.hasNonNull("type") ? parsed.get("type").asText() : "TABLE";

        JsonNode rowsNode = parsed.path("rows");

        if (rowsNode.isArray() && !rowsNode.isEmpty()) {
            result.tableFound = true;
            Iterator<String> firstRowKeys = rowsNode.get(0).fieldNames();
            while (firstRowKeys.hasNext()) {
                result.headers.add(firstRowKeys.next());
            }

            for (JsonNode rowNode : rowsNode) {
                Map<String, String> row = new LinkedHashMap<>();
                for (String header : result.headers) {
                    JsonNode val = rowNode.get(header);
                    row.put(header, (val == null || val.isNull()) ? "" : val.asText());
                }
                result.rows.add(row);
            }
        }
        return result;
    }
}