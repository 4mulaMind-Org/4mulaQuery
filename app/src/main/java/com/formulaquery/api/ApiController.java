package com.formulaquery.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;

/**
 * ============================================================================
 *                              ApiController
 * ============================================================================
 *
 * ApiController is the primary REST controller of the FormulaQuery backend.
 * 
 * Author  : FormulaMind
 * Project : FormulaQuery
 * ============================================================================
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    @Autowired
    private EngineService engineService;

    @Autowired
    private UserStore userStore;

    @Autowired
    private FlexibleRecordRepository flexibleRecordRepository;

    @Autowired
    private FlexibleNLPQueryService flexibleNLPQueryService;

    @Autowired
    private ChatDataService chatDataService;

    @Autowired 
    private ScreenshotToCsvService screenshotToCsvService;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private NLPQueryService nlpQueryService;

    // =========================================================================
    // DATABASE OPERATIONS
    // =========================================================================

    @GetMapping("/insert")
    public ResponseEntity<String> insert(
            @RequestParam int id,
            @RequestParam String name,
            @RequestParam String email) {
        String result = engineService.executeCommand("insert," + id + "," + name + "," + email);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public ResponseEntity<String> search(@RequestParam int id) {
        String result = engineService.executeCommand("search," + id);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/delete")
    public ResponseEntity<String> delete(@RequestParam int id) {
        String result = engineService.executeCommand("delete," + id);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/all")
    public ResponseEntity<String> all() {
        String result = engineService.executeCommand("all");
        return ResponseEntity.ok(result);
    }

    // =========================================================================
    // NLP QUERY (Basic)
    // =========================================================================

    @PostMapping("/nlp-query")
    public ResponseEntity<Map<String, Object>> nlpQuery(
            @RequestBody Map<String, String> body) {

        Map<String, Object> res = new HashMap<>();
        String userQuery = body.get("query");

        if (userQuery == null || userQuery.trim().isEmpty()) {
            res.put("success", false);
            res.put("message", "query field is required");
            return ResponseEntity.badRequest().body(res);
        }

        try {
            NLPQueryService.NLPResult result = nlpQueryService.translate(userQuery);

            if ("UNSUPPORTED".equals(result.command)) {
                res.put("success", false);
                res.put("supported", false);
                res.put("message", result.reason);
                return ResponseEntity.ok(res);
            }

            String engineOutput = engineService.executeCommand(result.engineCommand);

            res.put("success", true);
            res.put("supported", true);
            res.put("generatedCommand", result.engineCommand);
            res.put("result", engineOutput);

            return ResponseEntity.ok(res);

        } catch (IllegalArgumentException e) {
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);

        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "NLP translation failed: " + e.getMessage());
            return ResponseEntity.status(500).body(res);
        }
    }

    // =========================================================================
    // QUERY LOGS
    // =========================================================================

    @GetMapping("/logs")
    public ResponseEntity<Map<String, Object>> logs() {
        QueryLogger logger = engineService.getQueryLogger();
        List<QueryLog> sessionLogs = logger.getSessionLogs();
        
        Map<String, Object> res = new HashMap<>();
        res.put("totalQueries", logger.getTotalLogs());
        res.put("logs", sessionLogs);
        
        double avgTime = sessionLogs.stream()
            .mapToLong(QueryLog::getExecutionTimeMs)
            .average().orElse(0);
        res.put("avgExecTime", avgTime);
        
        long successCount = sessionLogs.stream()
            .filter(QueryLog::isSuccess)
            .count();
        double successRate = sessionLogs.isEmpty() ? 0 :
            (successCount * 100.0) / sessionLogs.size();
        res.put("successRate", successRate);
        
        Map<String, Long> typeCounts = sessionLogs.stream()
            .collect(java.util.stream.Collectors.groupingBy(
                log -> log.getType().toString(),
                java.util.stream.Collectors.counting()
            ));
        res.put("typeCounts", typeCounts);
        
        Map<String, Double> avgTimePerType = sessionLogs.stream()
            .collect(java.util.stream.Collectors.groupingBy(
                log -> log.getType().toString(),
                java.util.stream.Collectors.averagingLong(QueryLog::getExecutionTimeMs)
            ));
        res.put("avgTimePerType", avgTimePerType);

        List<Map<String, Object>> recentLogs = sessionLogs.stream()
            .limit(20)
            .map(log -> {
                Map<String, Object> m = new HashMap<>();
                m.put("type", log.getType().toString());
                m.put("ms", log.getExecutionTimeMs());
                m.put("success", log.isSuccess());
                m.put("timestamp", log.getTimestamp());
                return m;
            })
            .collect(java.util.stream.Collectors.toList());
        res.put("recentLogs", recentLogs);
        
        return ResponseEntity.ok(res);
    }

    // =========================================================================
    // USER AUTHENTICATION
    // =========================================================================

    @PostMapping("/auth/register")
    public Map<String, Object> register(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        String name = body.get("name");
        String email = body.get("email");
        String password = body.get("password");

        if (userStore.existsByEmail(email)) {
            res.put("success", false);
            res.put("message", "Email already registered!");
            return res;
        }

        userStore.register(name, email, password);
        res.put("success", true);
        res.put("message", "Account created!");
        return res;
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        String email = body.get("email");
        String password = body.get("password");

        Optional<User> user = userStore.login(email, password);

        if (user.isPresent()) {
            res.put("success", true);
            res.put("name", user.get().getName());
            res.put("email", user.get().getEmail());
            res.put("message", "Login successful!");
        } else {
            res.put("success", false);
            res.put("message", "Invalid email or password!");
        }
        return res;
    }

    @PostMapping("/auth/forgot")
    public Map<String, Object> forgotPassword(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        String email = body.get("email");

        if (!userStore.existsByEmail(email)) {
            res.put("success", false);
            res.put("message", "Email not registered!");
            return res;
        }

        String otp = String.format("%06d", new Random().nextInt(999999));
        userStore.saveOtp(email, otp);
        sendOtpEmail(email, otp);

        res.put("success", true);
        res.put("message", "OTP sent to your email!");
        return res;
    }

    @PostMapping("/auth/reset")
    public Map<String, Object> resetPassword(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        boolean ok = userStore.resetPassword(
                body.get("email"),
                body.get("otp"),
                body.get("password")
        );
        res.put("success", ok);
        res.put("message", ok ? "Password reset successfully!" : "Invalid or expired OTP!");
        return res;
    }

    // =========================================================================
    // FILE IMPORTS (CSV & SCREENSHOT)
    // =========================================================================

    @PostMapping("/import/csv")
    public Map<String, Object> importCsv(@RequestParam("file") MultipartFile file) {
        Map<String, Object> res = new HashMap<>();
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()));
            String headerLine = reader.readLine(); 
            String[] headers = headerLine.split(",");
            
            int imported = 0;
            int failed = 0;
            String line;
            int id = (int)(System.currentTimeMillis() % 100000);
            
            while ((line = reader.readLine()) != null) {
                String[] values = line.split(",");
                if (values.length >= 1) {
                    String name = values[0].trim();
                    String email = name.toLowerCase().replaceAll("\\s+", "") + "@data.csv";
                    String result = engineService.executeCommand("insert," + id + "," + name + "," + email);
                    if (result.contains("Error")) failed++;
                    else imported++;
                    id++;
                }
            }
            
            res.put("success", true);
            res.put("imported", imported);
            res.put("failed", failed);
            res.put("message", imported + " rows imported!");
            
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "Error: " + e.getMessage());
        }
        return res;
    }

    @PostMapping("/import/screenshot")
    public Map<String, Object> importScreenshot(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "datasetName", required = false) String datasetName) {
    
        Map<String, Object> res = new HashMap<>();
    
        try {
            String mimeType = file.getContentType();
            if (mimeType == null || !mimeType.startsWith("image/")) {
                res.put("success", false);
                res.put("message", "Please upload an image file (PNG or JPEG).");
                return res;
            }
    
            // FIXED: Passing file directly to the updated service
            ScreenshotToCsvService.ExtractionResult extraction = screenshotToCsvService.extract(file);
    
            if (!extraction.tableFound || extraction.rows.isEmpty()) {
                res.put("success", true);
                res.put("dataset", null);
                res.put("imported", 0);
                res.put("type", extraction.type);
                res.put("description", extraction.description);
                res.put("message", extraction.description != null && !extraction.description.isEmpty()
                        ? extraction.description
                        : "No structured data could be detected in this image.");
                return res;
            }
    
            String fileName = datasetName != null && !datasetName.trim().isEmpty()
                    ? datasetName.trim()
                    : file.getOriginalFilename() == null
                        ? "screenshot_import"
                        : file.getOriginalFilename().replaceAll("\\.[a-zA-Z0-9]+$", "");
    
            flexibleRecordRepository.deleteByDatasetName(fileName);
    
            int imported = 0;
            for (Map<String, String> row : extraction.rows) {
                flexibleRecordRepository.save(new FlexibleRecord(fileName, row));
                imported++;
            }
    
            res.put("success", true);
            res.put("dataset", fileName);
            res.put("imported", imported);
            res.put("columns", extraction.headers.size());
            res.put("headers", extraction.headers);
            res.put("type", extraction.type);
            res.put("description", extraction.description);
            res.put("preview", extraction.rows.size() > 20 ? extraction.rows.subList(0, 20) : extraction.rows);
            res.put("message", imported + " rows extracted (detected: " + extraction.type + ") and imported!");
    
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "Extraction failed: " + e.getMessage());
        }
    
        return res;
    }

    @PostMapping("/import/flexible")
    public Map<String, Object> importFlexible(@RequestParam("file") MultipartFile file) {
        Map<String, Object> res = new HashMap<>();
        try {
            String fileName = file.getOriginalFilename().replace(".csv", "");
            BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()));
            
            String headerLine = reader.readLine();
            String[] headers = headerLine.split(",");
            
            flexibleRecordRepository.deleteByDatasetName(fileName);
            
            int imported = 0;
            String line;
            
            while ((line = reader.readLine()) != null) {
                String[] values = line.split(",", -1);
                Map<String, String> fields = new LinkedHashMap<>();
                
                for (int i = 0; i < headers.length; i++) {
                    String value = i < values.length ? values[i].trim() : "";
                    fields.put(headers[i].trim(), value);
                }
                
                flexibleRecordRepository.save(new FlexibleRecord(fileName, fields));
                imported++;
            }
            
            res.put("success", true);
            res.put("imported", imported);
            res.put("dataset", fileName);
            res.put("columns", headers.length);
            res.put("message", imported + " rows imported!");
            
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "Error: " + e.getMessage());
        }
        return res;
    }

    // =========================================================================
    // DATASET OPERATIONS (NLP QUERY & CHAT)
    // =========================================================================

    @GetMapping("/datasets")
    public Map<String, Object> getDatasets() {
        Map<String, Object> res = new HashMap<>();
        List<FlexibleRecord> all = flexibleRecordRepository.findAll();
        List<String> datasets = all.stream()
            .map(FlexibleRecord::getDatasetName)
            .distinct()
            .collect(java.util.stream.Collectors.toList());
        res.put("datasets", datasets);
        return res;
    }

    @GetMapping("/dataset/{name}")
    public Map<String, Object> getDataset(@PathVariable String name) {
        Map<String, Object> res = new HashMap<>();
        List<FlexibleRecord> records = flexibleRecordRepository.findByDatasetName(name);
        res.put("dataset", name);
        res.put("total", records.size());
        res.put("records", records.stream()
            .map(FlexibleRecord::getFields)
            .collect(java.util.stream.Collectors.toList()));
        return res;
    }

    @PostMapping("/dataset/{name}/nlp-query")
    public Map<String, Object> runDatasetNLPQuery(
            @PathVariable String name,
            @RequestBody Map<String, String> body
    ) {
        Map<String, Object> response = new HashMap<>();
        String query = body.get("query");

        try {
            List<FlexibleRecord> flexibleRecords = flexibleRecordRepository.findByDatasetName(name);
            List<Map<String, String>> records = new ArrayList<>();
            for (FlexibleRecord fr : flexibleRecords) {
                records.add(fr.getFields()); // FIXED: getRecordData() replaced with getFields()
            }

            if (records.isEmpty()) {
                response.put("success", false);
                response.put("message", "Dataset is empty.");
                return response;
            }

            List<String> schema = new ArrayList<>(records.get(0).keySet());
            List<Map<String, String>> samples = records.subList(0, Math.min(3, records.size()));

            FlexibleNLPQueryService.FlexibleNLPResult nlpResult = 
                    flexibleNLPQueryService.translate(schema, samples, query);

            if ("UNSUPPORTED".equals(nlpResult.command)) {
                response.put("success", true);
                response.put("supported", false);
                response.put("message", nlpResult.reason);
                return response;
            }

            List<Map<String, String>> matched = 
                    flexibleNLPQueryService.applyFilter(nlpResult, records);

            response.put("success", true);
            response.put("supported", true);
            response.put("total", matched.size());
            
            List<Map<String, String>> conditionsList = new ArrayList<>();
            for (FlexibleNLPQueryService.Condition c : nlpResult.conditions) {
                Map<String, String> condMap = new HashMap<>();
                condMap.put("field", c.field);
                condMap.put("op", c.op);
                condMap.put("value", c.value);
                conditionsList.add(condMap);
            }
            response.put("conditions", conditionsList);
            response.put("records", matched.size() > 50 ? matched.subList(0, 50) : matched);

            return response;
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "NLP Error: " + e.getMessage());
            return response;
        }
    }

    @PostMapping("/dataset/{name}/chat")
    public ResponseEntity<Map<String, Object>> datasetChat(
            @PathVariable String name,
            @RequestBody Map<String, Object> body) {
    
        Map<String, Object> res = new HashMap<>();
        String message = (String) body.get("message");
    
        if (message == null || message.trim().isEmpty()) {
            res.put("success", false);
            res.put("message", "message field is required");
            return ResponseEntity.badRequest().body(res);
        }
    
        List<FlexibleRecord> records = flexibleRecordRepository.findByDatasetName(name);
    
        if (records.isEmpty()) {
            res.put("success", false);
            res.put("message", "Dataset '" + name + "' not found or has no records.");
            return ResponseEntity.badRequest().body(res);
        }
    
        List<String> schema = new ArrayList<>(records.get(0).getFields().keySet());
        List<Map<String, String>> fieldMaps = records.stream()
                .map(FlexibleRecord::getFields)
                .collect(java.util.stream.Collectors.toList());
    
        List<ChatDataService.ChatTurn> history = new ArrayList<>();
        Object rawHistory = body.get("history");
        if (rawHistory instanceof List<?> historyList) {
            for (Object item : historyList) {
                if (item instanceof Map<?, ?> m) {
                    ChatDataService.ChatTurn turn = new ChatDataService.ChatTurn();
                    turn.role = String.valueOf(m.get("role"));
                    turn.text = String.valueOf(m.get("text"));
                    history.add(turn);
                }
            }
        }
    
        if (history.size() > 6) {
            history = history.subList(history.size() - 6, history.size());
        }
    
        try {
            ChatDataService.ChatResponse chatResponse =
                    chatDataService.chat(schema, history, message, fieldMaps);
    
            res.put("success", true);
            res.put("supported", chatResponse.supported);
            res.put("reply", chatResponse.reply);
    
            if (chatResponse.supported) {
                res.put("command", chatResponse.command);
                res.put("matchedCount", chatResponse.matchedCount);
                res.put("computedValue", chatResponse.computedValue);
                res.put("records", chatResponse.matchedRecords);
            }
            return ResponseEntity.ok(res);
    
        } catch (IllegalArgumentException e) {
            res.put("success", false);
            res.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(res);
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "Chat failed: " + e.getMessage());
            return ResponseEntity.status(500).body(res);
        }
    }

    // =========================================================================
    // EMAIL SERVICE
    // =========================================================================

    private void sendOtpEmail(String to, String otp) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject("4mulaQuery — Password Reset OTP");
            message.setText(
                    "Your OTP is : " + otp +
                    "\n\nThis OTP is valid for 10 minutes." +
                    "\n\nDo not share this OTP with anyone." +
                    "\n\nRegards," +
                    "\n4mulaQuery" +
                    "\nIntelligent Database Engine"
            );
            mailSender.send(message);
            System.out.println("[Mail] OTP sent to : " + to);
        } catch (Exception e) {
            System.err.println("[Mail] Failed : " + e.getMessage());
        }
    }
}