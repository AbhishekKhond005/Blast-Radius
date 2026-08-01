package com.blastradius.dto;

public class NotificationResponse {
    private boolean sent;
    private String message;

    public NotificationResponse() {}

    public NotificationResponse(boolean sent, String message) {
        this.sent = sent;
        this.message = message;
    }

    public boolean isSent() { return sent; }
    public String getMessage() { return message; }
}