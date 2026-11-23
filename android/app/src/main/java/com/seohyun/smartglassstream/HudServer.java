package com.seohyun.smartglassstream;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.function.Consumer;

/** Separate local instruction channel; the Part A JPEG endpoint is unchanged. */
final class HudServer implements AutoCloseable {
    private final ServerSocket server=new ServerSocket();
    private volatile Socket client;
    private volatile boolean closed;
    private final Consumer<String> display;
    final String code=String.format(java.util.Locale.US,"%06d",new SecureRandom().nextInt(1000000));
    HudServer(Consumer<String> display) throws IOException { this(8081,display); }
    HudServer(int port, Consumer<String> display) throws IOException {
        this.display=display;server.setReuseAddress(true);server.bind(new InetSocketAddress(port));
        Thread thread=new Thread(this::serve,"instruction-server");thread.setDaemon(true);thread.start();
    }
    int port() { return server.getLocalPort(); }
    private void serve() {
        while(!closed)try(Socket socket=server.accept()) {
            client=socket;if(closed)break;socket.setSoTimeout(1500);
            InputStream input=socket.getInputStream();ByteArrayOutputStream header=new ByteArrayOutputStream();
            int tail=0;
            while(header.size()<4096) { int b=input.read();if(b<0)break;header.write(b);tail=(tail<<8)|b;if(tail==0x0d0a0d0a)break; }
            String[] lines=header.toString("US-ASCII").split("\r\n");
            int length=0;String supplied="";boolean valid=lines.length>0&&lines[0].equals("POST /instruction HTTP/1.1");
            for(String line:lines) {
                int split=line.indexOf(':');if(split<0)continue;
                String name=line.substring(0,split).trim(), value=line.substring(split+1).trim();
                if(name.equalsIgnoreCase("Content-Length"))length=Integer.parseInt(value);
                if(name.equalsIgnoreCase("X-Pair-Code"))supplied=value;
                if(name.equalsIgnoreCase("Transfer-Encoding")||name.equalsIgnoreCase("Origin"))valid=false;
            }
            int status=valid&&length>0&&length<=1800?(code.equals(supplied)?200:403):400;
            if(status==200) {
                byte[] body=new byte[length];new DataInputStream(input).readFully(body);
                String message=new String(body,StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}&&[^\\n]]", "");
                if(!closed)display.accept(message);
            }
            String response="HTTP/1.1 "+status+" Result\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            socket.getOutputStream().write(response.getBytes(StandardCharsets.US_ASCII));
        } catch(IOException|IllegalArgumentException ignored) { } finally { client=null; }
    }
    public void close() {
        closed=true;try {server.close();}catch(IOException ignored){}
        Socket active=client;if(active!=null)try {active.close();}catch(IOException ignored){}
    }
}
