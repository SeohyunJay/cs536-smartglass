package com.seohyun.smartglassstream.assistant;

public final class AnalysisResult {
    public enum Status { completed, incomplete, possible_error, uncertain }
    public final Status status;
    public final String observedState, feedback, suggestedAction;
    public AnalysisResult(Status status, String observedState, String feedback, String suggestedAction) {
        if (status == null) throw new IllegalArgumentException("Missing status");
        this.status = status;
        this.observedState = validate(observedState); this.feedback = validate(feedback);
        this.suggestedAction = validate(suggestedAction);
    }
    public static AnalysisResult validated(Status status, boolean completed, boolean evidence,
            String observed, String feedback, String action) {
        if (completed!=(status==Status.completed) || (completed && !evidence))
            throw new IllegalArgumentException("Contradictory completion/evidence fields");
        return new AnalysisResult(status,observed,feedback,action);
    }
    private static String validate(String value) {
        if (value == null || value.trim().isEmpty() || value.length() > 2000)
            throw new IllegalArgumentException("Invalid analysis text");
        return value;
    }
}
