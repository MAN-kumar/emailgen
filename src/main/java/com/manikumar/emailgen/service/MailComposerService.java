package com.manikumar.emailgen.service;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.manikumar.emailgen.dto.MailDraftRequest;
import com.manikumar.emailgen.dto.MailDraftResponse;

@Service
public class MailComposerService {

    private static final Logger auditLogger = LoggerFactory.getLogger(MailComposerService.class);
    private static final String GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final RestClient httpClient;

    @Value("${ai.api.key:}")
    private String apiToken;

    @Value("${ai.api.model:gemini-2.5-flash}")
    private String modelId;

    public MailComposerService() {
        this.httpClient = RestClient.create();
    }

    @SuppressWarnings("unchecked")
    public MailDraftResponse craftTemplate(MailDraftRequest draftInput) {
        if (apiToken == null || apiToken.isBlank()) {
            throw new IllegalStateException("AI_API_KEY environment variable is not set");
        }

        String cleanPurpose = draftInput.getPurpose().trim();
        String cleanRecipient = draftInput.getRecipientName().trim();
        String cleanTone = draftInput.getTone().trim();
        String composedPrompt = buildPromptText(cleanPurpose, cleanRecipient, cleanTone);

        Map<String, Object> payloadMap = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", composedPrompt))
                )),
                "generationConfig", Map.of("temperature", 0.6)
        );

        String endpointPath = GEMINI_BASE + modelId.trim() + ":generateContent";
        long startedMillis = System.currentTimeMillis();
        long elapsedMillis;
        Map<String, Object> rawReply;

        try {
            rawReply = httpClient.post()
                    .uri(endpointPath)
                    .header("x-goog-api-key", apiToken.trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payloadMap)
                    .retrieve()
                    .body(Map.class);
        } finally {
            elapsedMillis = System.currentTimeMillis() - startedMillis;
            auditLogger.info("AI email call finished in {} ms (model: {})", elapsedMillis, modelId);
        }

        String replyText = pullTextFromReply(rawReply);
        String[] splitResult = parseDraftParts(replyText);

        return new MailDraftResponse(splitResult[0], splitResult[1], elapsedMillis);
    }

    private String buildPromptText(String cleanPurpose, String cleanRecipient, String cleanTone) {
        return "You are a helpful customer communication writer.\n"
                + "Write a short, customer-friendly email template using these details:\n"
                + "- Recipient Name: " + cleanRecipient + "\n"
                + "- Purpose: " + cleanPurpose + "\n"
                + "- Tone: " + cleanTone + "\n\n"
                + "Rules:\n"
                + "1. Keep the body concise (40 to 80 words).\n"
                + "2. Address the recipient naturally by name.\n"
                + "3. Match the requested tone throughout.\n"
                + "4. Do not use markdown formatting, asterisks, or extra notes.\n"
                + "5. Return the output strictly in this exact format:\n"
                + "SUBJECT: <short subject line>\n"
                + "BODY:\n"
                + "<email body text>";
    }

    private String pullTextFromReply(Map<String, Object> rawReply) {
        if (rawReply == null || !rawReply.containsKey("candidates")) {
            throw new IllegalStateException("AI service returned an empty response");
        }
        List<?> candidateRows = (List<?>) rawReply.get("candidates");
        if (candidateRows == null || candidateRows.isEmpty()) {
            throw new IllegalStateException("No email draft candidates returned by AI");
        }
        Map<?, ?> topCandidate = (Map<?, ?>) candidateRows.get(0);
        Map<?, ?> contentNode = (Map<?, ?>) topCandidate.get("content");
        List<?> partList = contentNode == null ? null : (List<?>) contentNode.get("parts");
        if (partList == null || partList.isEmpty()) {
            throw new IllegalStateException("AI candidate did not contain text parts");
        }
        Map<?, ?> firstPart = (Map<?, ?>) partList.get(0);
        Object generatedObj = firstPart.get("text");
        if (generatedObj == null || generatedObj.toString().isBlank()) {
            throw new IllegalStateException("AI returned blank email text");
        }
        return generatedObj.toString().trim();
    }

    private String[] parseDraftParts(String replyText) {
        String subjectLine = "Regarding Your Request";
        String bodyContent = replyText.trim();

        int markerSubj = replyText.indexOf("SUBJECT:");
        int markerBody = replyText.indexOf("BODY:");

        if (markerSubj != -1 && markerBody != -1 && markerBody > markerSubj) {
            subjectLine = replyText.substring(markerSubj + 8, markerBody).trim();
            bodyContent = replyText.substring(markerBody + 5).trim();
        }

        return new String[] { subjectLine, bodyContent };
    }
}