package com.seohyun.smartglassstream;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** One latest JPEG, no video queue. HTTP endpoint is for a trusted local hotspot. */
final class FrameServer implements Closeable {
    static final int PORT = 8080;
    private final ServerSocket server;
    private volatile boolean closed;
    private volatile Socket client;
    private volatile Frame latest;
    private long nextId;
    private final String epoch = java.util.UUID.randomUUID().toString();
    private static final class Frame {
        final byte[] jpeg;
        final int rotation;
        final long id;
        final long created = System.nanoTime();
        Frame(byte[] jpeg, int rotation, long id) { this.jpeg = jpeg; this.rotation = rotation; this.id = id; }
    }
    FrameServer() throws IOException {
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(PORT));
        Thread thread = new Thread(this::serve, "frame-http");
        thread.setDaemon(true);
        thread.start();
    }
    synchronized void publish(byte[] jpeg, int rotation) {
        if (!closed) latest = new Frame(jpeg, rotation, ++nextId);
    }
    private void serve() {
        while (!closed) {
            try (Socket socket = server.accept()) {
                client = socket;
                if (closed) break;
                socket.setSoTimeout(2000);
                // Bound the request header to avoid a client consuming unlimited memory.
                ByteArrayOutputStream request = new ByteArrayOutputStream();
                InputStream input = socket.getInputStream();
                int tail = 0;
                while (request.size() < 4096) {
                    int value = input.read();
                    if (value < 0) break;
                    request.write(value);
                    tail = (tail << 8) | value;
                    if (tail == 0x0d0a0d0a) break;
                }
                String[] lines = request.toString("US-ASCII").split("\r\n");
                String line = lines[0];
                String validator = "";
                for (String header : lines) {
                    int colon = header.indexOf(':');
                    if (colon > 0 && header.substring(0, colon).equalsIgnoreCase("If-None-Match"))
                        validator = header.substring(colon + 1).trim();
                }
                Frame frame = latest;
                if (frame != null && System.nanoTime() - frame.created > 3000000000L) frame = null;
                boolean valid = line.startsWith("GET /frame.jpg ");
                String etag = frame == null ? "" : "\"" + epoch + "-" + frame.id + "\"";
                boolean unchanged = valid && frame != null && etag.equals(validator);
                String code = !valid ? "404 Not Found" : frame == null ? "503 Service Unavailable" : unchanged ? "304 Not Modified" : "200 OK";
                byte[] body = valid && frame != null && !unchanged ? frame.jpeg : new byte[0];
                String headers = "HTTP/1.1 " + code + "\r\nContent-Type: image/jpeg\r\n" + (unchanged ? "" : "Content-Length: " + body.length + "\r\n")
                        + "Cache-Control: no-store\r\nConnection: close\r\n"
                        + (valid && frame != null ? "ETag: " + etag + "\r\nX-Frame-Id: " + frame.id + "\r\nX-Rotation: " + frame.rotation + "\r\n" : "")
                        + "\r\n";
                // Close slow readers after a bounded deadline; SO_TIMEOUT only covers reads.
                Thread watchdog = new Thread(() -> {
                    try { Thread.sleep(3000); socket.close(); }
                    catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
                    catch (IOException ignored) { }
                }, "frame-write-timeout");
                watchdog.setDaemon(true);
                watchdog.start();
                try {
                    socket.getOutputStream().write(headers.getBytes(StandardCharsets.US_ASCII));
                    socket.getOutputStream().write(body);
                    socket.getOutputStream().flush();
                } finally { watchdog.interrupt(); }
            } catch (IOException ignored) {
                // A disconnected client does not terminate the listening socket.
            } finally { client = null; }
        }
    }
    @Override public void close() {
        closed = true;
        try { server.close(); } catch (IOException ignored) { }
        Socket active = client;
        if (active != null) try { active.close(); } catch (IOException ignored) { }
        latest = null;
    }
}
