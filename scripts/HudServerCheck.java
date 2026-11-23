package com.seohyun.smartglassstream;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
public class HudServerCheck {
    static String send(HudServer server,String code,String text) throws Exception {
        try(Socket socket=new Socket("127.0.0.1",server.port())){
            socket.setSoTimeout(3000);byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
            String header="POST /instruction HTTP/1.1\r\nX-Pair-Code: "+code+"\r\nContent-Length: "+bytes.length+"\r\n\r\n";
            socket.getOutputStream().write(header.getBytes(StandardCharsets.US_ASCII));socket.getOutputStream().write(bytes);
            return new String(socket.getInputStream().readAllBytes(),StandardCharsets.US_ASCII);
        }
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        AtomicReference<String> shown=new AtomicReference<>();
        try(HudServer server=new HudServer(0,shown::set)){
            check(send(server,"wrong","Step 1").startsWith("HTTP/1.1 403"));check(shown.get()==null);
            check(send(server,server.code,"Step 1\nFold lengthwise").startsWith("HTTP/1.1 200"));
            check(shown.get().equals("Step 1\nFold lengthwise"));
            check(send(server,server.code,"x".repeat(1801)).startsWith("HTTP/1.1 400"));
            check(send(server,server.code,"Paused").startsWith("HTTP/1.1 200"));check(shown.get().equals("Paused"));
        }
        System.out.println("PASS: HUD authorization, text delivery, size limit, subsequent update");
    }
}
