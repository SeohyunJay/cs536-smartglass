package com.seohyun.smartglassstream;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public class FrameServerCheck {
    static byte[] request(String path) throws Exception {
        return request(path, "");
    }
    static byte[] request(String path, String etag) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", 8080)) {
            socket.setSoTimeout(4000);
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: localhost\r\nIf-None-Match: " + etag + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            return socket.getInputStream().readAllBytes();
        }
    }
    static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        String firstTag;
        try (FrameServer server = new FrameServer()) {
            check(new String(request("/frame.jpg"), StandardCharsets.ISO_8859_1).contains("503 Service"), "No-frame response");
            byte[] jpeg = {(byte)255, (byte)216, 10, 0, (byte)255, (byte)217};
            server.publish(jpeg, 90);
            byte[] response = request("/frame.jpg");
            String text = new String(response, StandardCharsets.ISO_8859_1);
            firstTag = text.split("ETag: ",2)[1].split("\r\n",2)[0];
            String repeat = new String(request("/frame.jpg", firstTag), StandardCharsets.ISO_8859_1);
            check(repeat.startsWith("HTTP/1.1 304") && repeat.endsWith("\r\n\r\n"), "Unchanged response has no body");
            int body = text.indexOf("\r\n\r\n") + 4;
            check(text.startsWith("HTTP/1.1 200"), "Success status");
            check(text.contains("X-Rotation: 90") && text.contains("X-Frame-Id: 1"), "Frame metadata");
            check(Arrays.equals(jpeg, Arrays.copyOfRange(response, body, response.length)), "Binary body intact");
            check(new String(request("/unknown"), StandardCharsets.ISO_8859_1).contains("404 Not Found"), "Unknown route");
            try (Socket disconnected = new Socket("127.0.0.1", 8080)) { }
            server.publish(new byte[]{1, 2, 3}, 0);
            check(new String(request("/frame.jpg"), StandardCharsets.ISO_8859_1).contains("X-Frame-Id: 2"), "Reconnect and latest frame");
            String updated = new String(request("/frame.jpg", firstTag), StandardCharsets.ISO_8859_1);
            check(updated.startsWith("HTTP/1.1 200"), "New frame invalidates validator");
            String currentTag = updated.split("ETag: ",2)[1].split("\r\n",2)[0];
            Thread.sleep(3100);
            check(new String(request("/frame.jpg", currentTag), StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 503"), "Matching validator cannot bypass freshness");
            check(new String(request("/frame.jpg", firstTag), StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 503"), "Stale conditional request rejected");
            check(new String(request("/frame.jpg"), StandardCharsets.ISO_8859_1).contains("503 Service"), "Stale frame unavailable");
        }
        try (FrameServer restarted = new FrameServer()) {
            check(new String(request("/frame.jpg"), StandardCharsets.ISO_8859_1).contains("503 Service"), "Port reused after close");
            restarted.publish(new byte[]{4,5},0);
            check(new String(request("/frame.jpg", firstTag), StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 200"), "Restart with reused frame ID gets new epoch");
        }
        System.out.println("PASS: empty, binary frame, metadata, route, reconnect, freshness, restart");
    }
}
