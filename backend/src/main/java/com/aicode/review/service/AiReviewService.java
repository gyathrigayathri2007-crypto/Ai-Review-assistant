package com.aicode.review.service;

import com.aicode.review.entity.ReviewFinding;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sends source code to an LLM (OpenAI Chat Completions API by default, but
 * any OpenAI-compatible endpoint works by changing openai.api.url) and asks
 * for a structured JSON code review, per the project's suggested prompt.
 */
@Service
public class AiReviewService {

    @Value("${openai.api.key}")
    private String apiKey;

    @Value("${openai.api.url}")
    private String apiUrl;

    @Value("${openai.model}")
    private String model;

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public record AiReviewResult(
            int qualityScore,
            String summary,
            List<ReviewFinding> findings,
            String rawResponse
    ) {}

    private static final String SYSTEM_PROMPT = """
            You are a Senior Java Software Engineer performing a code review.
            Review the submitted Java code and respond with ONLY a valid JSON object
            (no markdown fences, no commentary) with this exact shape:
            {
              "qualityScore": <integer 0-100>,
              "summary": "<2-4 sentence overall summary>",
              "findings": [
                {
                  "severity": "CRITICAL|HIGH|MEDIUM|LOW|INFO",
                  "issue": "<short title of the issue>",
                  "explanation": "<why this is a problem>",
                  "suggestion": "<concrete fix or refactor>",
                  "fileName": "<file this applies to, or empty string>",
                  "lineNumber": <integer or 0 if unknown>
                }
              ]
            }
            Cover: bugs, security vulnerabilities, code smells, performance issues,
            best practices, refactoring opportunities, and naming improvements.
            """;

    public AiReviewResult reviewCode(List<File> javaFiles) {
        if (apiKey == null || apiKey.isBlank()) {
            return new AiReviewResult(0, "AI review skipped: no OPENAI_API_KEY configured.",
                    List.of(), null);
        }

        String combinedCode = buildCombinedSource(javaFiles);

        try {
            String requestBody = mapper.writeValueAsString(buildRequestPayload(combinedCode));

            Request request = new Request.Builder()
                    .url(apiUrl)
                    .addHeader("Authorization", "Bearer " + apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(requestBody, MediaType.parse("application/json")))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return new AiReviewResult(0, "AI review failed: HTTP " + response.code(), List.of(), null);
                }
                String responseBody = response.body().string();
                return parseAiResponse(responseBody);
            }
        } catch (IOException e) {
            return new AiReviewResult(0, "AI review failed: " + e.getMessage(), List.of(), null);
        }
    }

    private Object buildRequestPayload(String code) {
        return java.util.Map.of(
                "model", model,
                "temperature", 0.2,
                "response_format", java.util.Map.of("type", "json_object"),
                "messages", List.of(
                        java.util.Map.of("role", "system", "content", SYSTEM_PROMPT),
                        java.util.Map.of("role", "user", "content",
                                "Review the following Java code:\n\n" + truncate(code, 40_000))
                )
        );
    }

    private AiReviewResult parseAiResponse(String rawApiResponse) throws IOException {
        JsonNode root = mapper.readTree(rawApiResponse);
        String content = root.path("choices").path(0).path("message").path("content").asText("{}");

        JsonNode parsed = mapper.readTree(content);
        int score = parsed.path("qualityScore").asInt(0);
        String summary = parsed.path("summary").asText("No summary provided.");

        List<ReviewFinding> findings = new ArrayList<>();
        for (JsonNode f : parsed.path("findings")) {
            findings.add(ReviewFinding.builder()
                    .severity(f.path("severity").asText("INFO"))
                    .issue(f.path("issue").asText("Unnamed issue"))
                    .explanation(f.path("explanation").asText(""))
                    .suggestion(f.path("suggestion").asText(""))
                    .fileName(f.path("fileName").asText(""))
                    .lineNumber(f.path("lineNumber").asInt(0))
                    .source("AI")
                    .build());
        }

        return new AiReviewResult(score, summary, findings, content);
    }

    private String buildCombinedSource(List<File> javaFiles) {
        StringBuilder sb = new StringBuilder();
        for (File f : javaFiles) {
            try {
                sb.append("// ===== FILE: ").append(f.getName()).append(" =====\n");
                sb.append(Files.readString(f.toPath()));
                sb.append("\n\n");
            } catch (IOException ignored) {
                // skip unreadable file
            }
        }
        return sb.toString();
    }

    private String truncate(String s, int maxChars) {
        return s.length() <= maxChars ? s : s.substring(0, maxChars) + "\n// ... truncated ...";
    }
}
