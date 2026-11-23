package com.seohyun.smartglassstream.assistant;

import android.graphics.*;
import android.util.Base64;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** No provider API key on Android. Development transport is USB adb reverse. */
public final class ProxyAiAnalyzer implements AiAnalyzer {
    private final String token;
    private volatile HttpURLConnection active;
    private volatile boolean cancelled;
    public long requestBytes, responseBytes, responseReceivedMs, validatedMs;
    public String model="unknown";
    private java.util.List<String> recent=java.util.Collections.emptyList();
    public ProxyAiAnalyzer(String token) { this.token=token.trim(); }
    public ProxyAiAnalyzer(String token, java.util.List<String> recent) {
        this(token);this.recent=new java.util.ArrayList<>(recent);
    }
    @Override public AnalysisResult analyze(TaskDefinition task, TaskStateManager.Ticket ticket, FrameSnapshot frame) throws Exception {
        if(token.length()<24)throw new IOException("Enter the local proxy token (not the OpenAI API key).");
        byte[] jpeg=frame.copyJpeg();
        BitmapFactory.Options dimensions=new BitmapFactory.Options();dimensions.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,dimensions);
        if(dimensions.outWidth<=0 || dimensions.outHeight<=0 || (long)dimensions.outWidth*dimensions.outHeight>4000000)
            throw new IOException("Invalid image dimensions");
        if(frame.rotation!=0 || Math.max(dimensions.outWidth,dimensions.outHeight)>960) {
            Bitmap bitmap=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length);
            if(bitmap==null)throw new IOException("Invalid captured JPEG");
            Bitmap rotated=null;
            try {
                Matrix matrix=new Matrix(); matrix.postRotate(frame.rotation);
                float scale=Math.min(1f,960f/Math.max(bitmap.getWidth(),bitmap.getHeight()));matrix.postScale(scale,scale);
                rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                if(!rotated.compress(Bitmap.CompressFormat.JPEG,85,out))throw new IOException("JPEG rotation failed");
                jpeg=out.toByteArray();
            } finally { if(rotated!=null && rotated!=bitmap)rotated.recycle(); bitmap.recycle(); }
        }
        JSONObject body=new JSONObject(); TaskDefinition.Step step=task.steps.get(ticket.stepIndex);
        body.put("request_id",ticket.requestId); body.put("task_id",task.id); body.put("step_id",step.id);
        body.put("step_number",step.number); body.put("image_base64",Base64.encodeToString(jpeg,Base64.NO_WRAP));
        body.put("frame_id",frame.id); body.put("frame_received_elapsed_ms",frame.receivedElapsedMs);
        body.put("recent_observations",new JSONArray(recent));
        String json=post("/analyze",body);model=new JSONObject(json).optString("model","unknown");
        AnalysisResult result=parse(json,ticket.requestId,step.id);
        validatedMs=android.os.SystemClock.elapsedRealtime();return result;
    }
    public String ask(TaskDefinition task, int index, String question) throws Exception {
        String requestId=java.util.UUID.randomUUID().toString();TaskDefinition.Step step=task.steps.get(index);
        JSONObject body=new JSONObject();body.put("request_id",requestId);body.put("task_id",task.id);
        body.put("step_id",step.id);body.put("step_number",step.number);body.put("question",question);
        body.put("recent_observations",new JSONArray(recent));
        JSONObject response=new JSONObject(post("/ask",body));
        if(!requestId.equals(response.get("request_id"))||!step.id.equals(response.get("step_id")))throw new IOException("Mismatched answer");
        JSONObject result=response.getJSONObject("result");
        if(result.length()!=1||!(result.get("answer") instanceof String))throw new IOException("Invalid answer");
        String answer=result.getString("answer");
        if(answer.trim().isEmpty()||answer.length()>2000)throw new IOException("Invalid answer length");
        return answer;
    }
    private String post(String endpoint, JSONObject body) throws Exception {
        if(token.length()<24)throw new IOException("Enter the local proxy token.");
        HttpURLConnection connection=(HttpURLConnection)new URL("http://127.0.0.1:8765"+endpoint).openConnection(Proxy.NO_PROXY);
        active=connection;
        try {
            if(cancelled)throw new IOException("Check cancelled");
            connection.setConnectTimeout(5000); connection.setReadTimeout(45000);
            connection.setRequestMethod("POST"); connection.setDoOutput(true);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Content-Type","application/json");
            connection.setRequestProperty("Authorization","Bearer "+token);
            byte[] payload=body.toString().getBytes(StandardCharsets.UTF_8);
            requestBytes=payload.length;
            connection.setFixedLengthStreamingMode(payload.length);
            try(OutputStream out=connection.getOutputStream()) { out.write(payload); }
            int code=connection.getResponseCode();
            if(code!=200)throw new IOException("Inference proxy HTTP "+code+". Check proxy terminal, token, API key and USB forwarding.");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream input=connection.getInputStream()) {
                byte[] buffer=new byte[2048];int n;
                while((n=input.read(buffer))!=-1) {
                    if(out.size()+n>32768)throw new IOException("Oversized analysis response");
                    out.write(buffer,0,n);
                }
            }
            if(cancelled)throw new IOException("Check cancelled");
            responseBytes=out.size();responseReceivedMs=android.os.SystemClock.elapsedRealtime();
            return out.toString("UTF-8");
        } finally { connection.disconnect(); active=null; }
    }
    public static AnalysisResult parse(String json, String requestId, String stepId) throws Exception {
        JSONObject root=new JSONObject(json);
        if(!requestId.equals(root.get("request_id")) || !stepId.equals(root.get("step_id")))
            throw new IOException("Mismatched analysis response");
        JSONObject result=root.getJSONObject("result");
        if(result.length()!=6)throw new IOException("Unexpected analysis fields");
        for(String key:new String[]{"status","observed_state","feedback","suggested_action"})
            if(!(result.get(key) instanceof String))throw new IOException("Invalid field: "+key);
        if(!(result.get("step_completed") instanceof Boolean)||!(result.get("all_criteria_visible") instanceof Boolean))
            throw new IOException("Invalid completion flags");
        return AnalysisResult.validated(AnalysisResult.Status.valueOf(result.getString("status")),
                result.getBoolean("step_completed"),result.getBoolean("all_criteria_visible"),
                result.getString("observed_state"),result.getString("feedback"),result.getString("suggested_action"));
    }
    @Override public void cancel() {
        cancelled=true;
        HttpURLConnection connection=active;
        if(connection!=null)connection.disconnect();
    }
}
