package com.seohyun.smartglassstream.assistant;

public interface AiAnalyzer {
    AnalysisResult analyze(TaskDefinition task, TaskStateManager.Ticket ticket, FrameSnapshot frame) throws Exception;
    default void cancel() { }
}
