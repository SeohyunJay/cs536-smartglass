package com.seohyun.smartglassstream.assistant;

/** Received immutable JPEG; timestamp is PHONE receive time, not glasses capture time. */
public final class FrameSnapshot {
    private final byte[] jpeg;
    public final long id, receivedElapsedMs;
    public final int rotation;
    private String fingerprint;
    public FrameSnapshot(byte[] immutableJpeg, long id, int rotation, long receivedElapsedMs) {
        this.jpeg=immutableJpeg; this.id=id; this.rotation=rotation; this.receivedElapsedMs=receivedElapsedMs;
    }
    public boolean fresh(long now) { return now>=receivedElapsedMs && now-receivedElapsedMs<=3000; }
    public byte[] copyJpeg() { return jpeg.clone(); }
    public synchronized String fingerprint() {
        if(fingerprint==null)try {
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(jpeg);
            StringBuilder text=new StringBuilder();for(byte b:digest)text.append(String.format("%02x",b & 255));
            fingerprint=text.toString();
        } catch(java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        return fingerprint;
    }
}
