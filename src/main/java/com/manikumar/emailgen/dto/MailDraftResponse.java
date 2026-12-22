package com.manikumar.emailgen.dto;

public class MailDraftResponse {

    private String subject;
    private String body;
    private long responseTimeMs;

    public MailDraftResponse(String subject, String body, long responseTimeMs) {
        this.subject = subject;
        this.body = body;
        this.responseTimeMs = responseTimeMs;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public long getResponseTimeMs() {
        return responseTimeMs;
    }
}