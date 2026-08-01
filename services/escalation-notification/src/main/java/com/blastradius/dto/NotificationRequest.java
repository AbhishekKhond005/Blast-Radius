package com.blastradius.dto;

public class NotificationRequest {
    private String type; // EMAIL, LOG, PAGER
    private String channel;
    private String recipient;
    private String subject;
    private String message;
    private Long incidentId;
    private int severity;

    public NotificationRequest() {}

    public String getType() { return type; }
    public String getChannel() { return channel; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getMessage() { return message; }
    public Long getIncidentId() { return incidentId; }
    public int getSeverity() { return severity; }

    public void setType(String type) { this.type = type; }
    public void setChannel(String channel) { this.channel = channel; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public void setSubject(String subject) { this.subject = subject; }
    public void setMessage(String message) { this.message = message; }
    public void setSeverity(int severity) { this.severity = severity; }
    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId != null ? Long.valueOf(incidentId) : null;
    }
}