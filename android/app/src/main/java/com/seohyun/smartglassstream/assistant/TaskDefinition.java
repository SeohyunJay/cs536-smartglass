package com.seohyun.smartglassstream.assistant;

import java.util.*;

public final class TaskDefinition {
    public final String id, name, context;
    public final List<Step> steps;
    public TaskDefinition(String id, String name, String context, List<Step> steps) {
        if (steps.isEmpty()) throw new IllegalArgumentException("Task needs steps");
        this.id = id; this.name = name; this.context = context;
        this.steps = Collections.unmodifiableList(new ArrayList<>(steps));
    }
    public static final class Step {
        public final String id, instruction, expected, evidence, incorrectStates, referenceImage;
        public final int number;
        public Step(String id, int number, String instruction, String expected, String evidence,
                    String incorrectStates, String referenceImage) {
            this.id = id; this.number = number; this.instruction = instruction; this.expected = expected;
            this.evidence = evidence; this.incorrectStates = incorrectStates; this.referenceImage = referenceImage;
        }
    }
}
