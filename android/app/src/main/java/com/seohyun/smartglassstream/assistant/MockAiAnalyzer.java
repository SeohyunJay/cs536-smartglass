package com.seohyun.smartglassstream.assistant;

/** Explicit simulation. Does not inspect pixels or claim real visual recognition. */
public final class MockAiAnalyzer implements AiAnalyzer {
    private final AnalysisResult.Status outcome;
    private final boolean fail;
    public MockAiAnalyzer(AnalysisResult.Status outcome, boolean fail) { this.outcome=outcome; this.fail=fail; }
    @Override public AnalysisResult analyze(TaskDefinition task, TaskStateManager.Ticket ticket, FrameSnapshot frame) throws Exception {
        Thread.sleep(600);
        if (fail) throw new java.io.IOException("Simulated inference service failure");
        return new AnalysisResult(outcome,"MOCK: no image analysis performed.",
                "MOCK result: " + outcome,
                outcome==AnalysisResult.Status.uncertain ? "Hold the entire paper in view and try again." : "This is a simulated result for testing controls.");
    }
}
