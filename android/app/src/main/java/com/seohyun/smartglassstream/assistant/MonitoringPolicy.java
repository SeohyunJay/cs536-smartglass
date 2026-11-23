package com.seohyun.smartglassstream.assistant;

/** Fixed interval baseline; exact duplicate images cannot supply new evidence. */
public final class MonitoringPolicy {
    private long nextAllowed, stepShownAt;
    private int confirmations;
    private String lastFingerprint;
    public void reset(long now) { confirmations=0; lastFingerprint=null; nextAllowed=now; stepShownAt=now; }
    public void stepChanged(long now) { confirmations=0; nextAllowed=now+5000; stepShownAt=now; }
    public boolean ready(long now, FrameSnapshot frame) {
        return now>=nextAllowed && frame!=null && frame.fresh(now) && frame.receivedElapsedMs>stepShownAt;
    }
    public boolean reserve(FrameSnapshot frame, long now, long intervalMs) {
        if (!ready(now,frame) || frame.fingerprint().equals(lastFingerprint)) return false;
        lastFingerprint=frame.fingerprint(); nextAllowed=now+Math.max(5000,intervalMs); return true;
    }
    public boolean observe(AnalysisResult result) {
        if(result.status==AnalysisResult.Status.completed)confirmations++; else confirmations=0;
        return confirmations>=2;
    }
    public void failed() { confirmations=0; }
    public int confirmations() { return confirmations; }
}
