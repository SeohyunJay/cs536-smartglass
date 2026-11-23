package com.seohyun.smartglassstream.assistant;

import android.content.Context;
import android.util.Log;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Serial disk I/O, no frames/credentials in logs or Android backups. */
public final class AssistantStorage implements AutoCloseable {
    private final File directory;
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    public final String sessionId = UUID.randomUUID().toString();
    public volatile String error;
    public AssistantStorage(Context context) {
        directory = new File(context.getNoBackupFilesDir(),"assistant");
        if (!directory.isDirectory() && !directory.mkdirs()) error="Cannot create assistant log directory";
    }
    public static TaskDefinition loadTask(Context context) throws Exception {
        try (InputStream input=context.getAssets().open("tasks/paper_airplane.json")) {
            JSONObject object=new JSONObject(read(input));
            List<TaskDefinition.Step> steps=new ArrayList<>();
            JSONArray list=object.getJSONArray("steps");
            for(int i=0;i<list.length();i++) {
                JSONObject s=list.getJSONObject(i);
                if(s.getInt("number")!=i+1)throw new IOException("Invalid task step order");
                steps.add(new TaskDefinition.Step(s.getString("id"),i+1,s.getString("instruction"),
                        s.getString("expected"),s.getString("evidence"),s.getString("incorrect_states"),
                        s.isNull("reference_image")?null:s.getString("reference_image")));
            }
            return new TaskDefinition(object.getString("id"),object.getString("name"),object.getString("context"),steps);
        }
    }
    private static String read(InputStream input) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); byte[] buffer=new byte[4096]; int n;
        while((n=input.read(buffer))!=-1)bytes.write(buffer,0,n);
        return bytes.toString("UTF-8");
    }
    public void restore(TaskStateManager manager) {
        File file=new File(directory,manager.task.id+".json");
        if(!file.exists())return;
        try(InputStream input=new AtomicFile(file).openRead()) {
            JSONObject saved=new JSONObject(read(input));
            JSONArray a=saved.getJSONArray("completed_at"), b=saved.getJSONArray("sources");
            long[] times=new long[a.length()]; String[] sources=new String[b.length()];
            for(int i=0;i<a.length();i++)times[i]=a.getLong(i);
            for(int i=0;i<b.length();i++)sources[i]=b.isNull(i)?null:b.getString(i);
            manager.restore(times,sources,saved.getBoolean("started"));
        } catch(Exception ex) { error="Saved progress could not be restored"; Log.w("TaskAssistant",error,ex); }
    }
    public void save(TaskStateManager manager) {
        JSONObject object=new JSONObject();
        try {
            object.put("started",manager.state()!=TaskStateManager.State.NOT_STARTED);
            object.put("completed_at",new JSONArray(manager.completedAt()));
            object.put("sources",new JSONArray(Arrays.asList(manager.completionSources())));
        } catch(JSONException ex) { throw new IllegalStateException(ex); }
        String payload=object.toString(); String taskId=manager.task.id;
        writer.execute(() -> {
            AtomicFile file=new AtomicFile(new File(directory,taskId+".json")); FileOutputStream output=null;
            try { output=file.startWrite(); output.write(payload.getBytes(StandardCharsets.UTF_8)); file.finishWrite(output); }
            catch(IOException ex) { file.failWrite(output); error="Progress could not be saved"; Log.e("TaskAssistant",error,ex); }
        });
    }
    public void log(String event, TaskStateManager manager, Object... extra) {
        JSONObject data=new JSONObject();
        try {
            data.put("event",event); data.put("wall_ms",System.currentTimeMillis());
            data.put("elapsed_ms",android.os.SystemClock.elapsedRealtime()); data.put("session_id",sessionId);
            data.put("task_id",manager.task.id); data.put("step_id",manager.step().id);
            data.put("step_number",manager.index()+1); data.put("state",manager.state().name());
            for(int i=0;i<extra.length;i+=2)data.put((String)extra[i],extra[i+1]==null?JSONObject.NULL:extra[i+1]);
        } catch(JSONException ex) { throw new IllegalStateException(ex); }
        String line=data.toString()+"\n";
        writer.execute(() -> {
            try(FileOutputStream output=new FileOutputStream(new File(directory,sessionId+".jsonl"),true)) {
                output.write(line.getBytes(StandardCharsets.UTF_8));
            } catch(IOException ex) { error="Evaluation log write failed"; Log.e("TaskAssistant",error,ex); }
        });
    }
    public String directory() { return directory.getAbsolutePath(); }
    public void export(Context context,android.net.Uri uri,java.util.function.Consumer<String> done) {
        writer.execute(()->{
            try(InputStream input=new FileInputStream(new File(directory,sessionId+".jsonl"));
                OutputStream output=context.getContentResolver().openOutputStream(uri,"wt")) {
                if(output==null)throw new IOException("No export destination");
                byte[] bytes=new byte[8192];int n;while((n=input.read(bytes))!=-1)output.write(bytes,0,n);
                done.accept("Session log exported. No camera images or credentials included.");
            }catch(IOException error){done.accept("Log export failed: "+error.getClass().getSimpleName());}
        });
    }
    @Override public void close() { writer.shutdown(); }
}
