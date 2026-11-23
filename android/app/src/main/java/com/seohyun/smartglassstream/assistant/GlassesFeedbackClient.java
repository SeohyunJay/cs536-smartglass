package com.seohyun.smartglassstream.assistant;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** Latest-only display updates, on a worker independent of streaming and AI. */
public final class GlassesFeedbackClient implements AutoCloseable {
    private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
    private volatile HttpURLConnection active;
    private volatile long generation;
    public void send(String host,String code,String message,java.util.function.Consumer<String> done) {
        long version=generation;
        worker.execute(() -> {
            if(version!=generation)return;
            HttpURLConnection connection=null;
            try {
                connection=(HttpURLConnection)new URL("http://"+host+":8081/instruction").openConnection(Proxy.NO_PROXY);
                active=connection;if(version!=generation)return;
                connection.setConnectTimeout(1000);connection.setReadTimeout(1500);
                connection.setInstanceFollowRedirects(false);connection.setRequestMethod("POST");connection.setDoOutput(true);
                connection.setRequestProperty("X-Pair-Code",code);
                connection.setRequestProperty("Content-Type","text/plain; charset=utf-8");
                byte[] body=message.substring(0,Math.min(500,message.length())).getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(body.length);
                try(java.io.OutputStream out=connection.getOutputStream()){out.write(body);}
                int status=connection.getResponseCode();
                if(version==generation)done.accept(status==200?"sent":"HTTP "+status+" (check glasses display code)");
            } catch(Exception error) { if(version==generation)done.accept("unavailable: "+error.getClass().getSimpleName()); }
            finally {if(connection!=null)connection.disconnect();active=null;}
        });
    }
    public void cancel(){generation++;worker.getQueue().clear();HttpURLConnection c=active;if(c!=null)c.disconnect();}
    public void close(){cancel();worker.shutdownNow();}
}
