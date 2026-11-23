package com.seohyun.smartglassstream.assistant;

import java.util.*;

/** Pure Java. Caller serializes transitions (Android uses its main thread). */
public final class TaskStateManager {
    public enum State { NOT_STARTED, ACTIVE, CHECKING, PAUSED, COMPLETED, ERROR }
    public final TaskDefinition task;
    private State state = State.NOT_STARTED;
    private int index;
    private long revision;
    private Ticket pending;
    private final long[] completedAt;
    private final String[] completionSource;
    public static final class Ticket {
        public final String requestId = UUID.randomUUID().toString();
        public final int stepIndex;
        public final long revision;
        private Ticket(int index, long revision) { this.stepIndex = index; this.revision = revision; }
    }
    public TaskStateManager(TaskDefinition task) {
        this.task = task; completedAt = new long[task.steps.size()];
        completionSource = new String[task.steps.size()];
    }
    public State state() { return state; }
    public int index() { return index; }
    public long revision() { return revision; }
    public TaskDefinition.Step step() { return task.steps.get(index); }
    public long[] completedAt() { return completedAt.clone(); }
    public String[] completionSources() { return completionSource.clone(); }
    public int completedCount() { int n=0; for (long t:completedAt) if(t>0)n++; return n; }
    private void invalidate() { revision++; pending = null; }
    public void start() { if (state == State.NOT_STARTED) { invalidate(); state = State.ACTIVE; } }
    public void reset() {
        invalidate(); index=0; Arrays.fill(completedAt,0); Arrays.fill(completionSource,null);
        state = State.NOT_STARTED;
    }
    public Ticket beginCheck() {
        if (state != State.ACTIVE && state != State.ERROR) return null;
        invalidate(); pending = new Ticket(index,revision); state=State.CHECKING; return pending;
    }
    public boolean accepts(Ticket ticket) {
        return ticket != null && pending == ticket && state == State.CHECKING
                && ticket.revision == revision && ticket.stepIndex == index;
    }
    public boolean apply(Ticket ticket, AnalysisResult result, long wallMillis) {
        return apply(ticket,result,wallMillis,"ai");
    }
    public boolean apply(Ticket ticket, AnalysisResult result, long wallMillis, String source) {
        return apply(ticket,result,wallMillis,source,true);
    }
    public boolean apply(Ticket ticket, AnalysisResult result, long wallMillis, String source, boolean allowAdvance) {
        if (!"ai".equals(source) && !"mock".equals(source)) throw new IllegalArgumentException("Invalid source");
        if (!accepts(ticket)) return false;
        invalidate(); state=State.ACTIVE;
        if (allowAdvance && result.status == AnalysisResult.Status.completed) advance(wallMillis,source);
        return true;
    }
    public boolean fail(Ticket ticket) {
        if (!accepts(ticket)) return false;
        invalidate(); state=State.ERROR; return true;
    }
    private void advance(long at, String source) {
        completedAt[index]=Math.max(1,at); completionSource[index]=source;
        if (index == task.steps.size()-1) state=State.COMPLETED;
        else { index++; state=State.ACTIVE; }
    }
    public void confirmManually(long at) {
        if (state == State.NOT_STARTED || state == State.PAUSED || state == State.COMPLETED) return;
        invalidate(); advance(at,"manual");
    }
    public void previous() {
        if (state == State.NOT_STARTED) return;
        boolean paused = state == State.PAUSED;
        if (state != State.COMPLETED && index > 0) index--;
        invalidate();
        for (int i=index;i<completedAt.length;i++) { completedAt[i]=0; completionSource[i]=null; }
        state = paused ? State.PAUSED : State.ACTIVE;
    }
    public void pause() {
        if (state==State.ACTIVE || state==State.CHECKING || state==State.ERROR) { invalidate(); state=State.PAUSED; }
    }
    public void resume() { if (state==State.PAUSED) { invalidate(); state=State.ACTIVE; } }
    /** Restore only completed prefix. In-flight requests never survive recreation. */
    public void restore(long[] times, String[] sources, boolean started) {
        reset();
        if (!started || times.length!=completedAt.length || sources.length!=times.length) return;
        int prefix=0;
        while(prefix<times.length && times[prefix]>0 && ("ai".equals(sources[prefix]) || "manual".equals(sources[prefix]) || "mock".equals(sources[prefix]))) {
            completedAt[prefix]=times[prefix]; completionSource[prefix]=sources[prefix]; prefix++;
        }
        index=Math.min(prefix,times.length-1);
        state=prefix==times.length ? State.COMPLETED : State.PAUSED;
    }
}
