package com.litetube.app;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;

/**
 * Tiny localhost HTTP proxy. Android 5's MediaPlayer can't open https links whose
 * certificate chain it doesn't know, so the app fetches the video itself and hands
 * the player a plain http://127.0.0.1 address. Supports Range requests (seeking).
 */
final class Proxy {
    private Proxy() {}

    private static ServerSocket server;

    static synchronized int start() throws IOException {
        if (server == null || server.isClosed()) {
            server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            final ServerSocket ss = server;
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    while (!ss.isClosed()) {
                        try {
                            final Socket s = ss.accept();
                            new Thread(new Runnable() {
                                @Override public void run() { handle(s); }
                            }).start();
                        } catch (IOException e) {
                            break;
                        }
                    }
                }
            }, "lt-proxy");
            t.setDaemon(true);
            t.start();
        }
        return server.getLocalPort();
    }

    static String wrap(String url) throws IOException {
        int port = start();
        try {
            return "http://127.0.0.1:" + port + "/?u=" + java.net.URLEncoder.encode(url, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IOException(e);
        }
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int ch;
        while ((ch = in.read()) != -1) {
            if (ch == '\n') break;
            if (ch != '\r') sb.append((char) ch);
            if (sb.length() > 16384) break;
        }
        return ch == -1 && sb.length() == 0 ? null : sb.toString();
    }

    private static void handle(Socket s) {
        HttpURLConnection c = null;
        try {
            s.setSoTimeout(30000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();

            String req = readLine(in);
            if (req == null) return;
            String range = null;
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                if (line.toLowerCase().startsWith("range:")) range = line.substring(6).trim();
            }

            String[] parts = req.split(" ");
            String method = parts[0];
            int i = req.indexOf("/?u=");
            int j = req.lastIndexOf(" HTTP");
            if (i < 0 || j < i) {
                out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());
                return;
            }
            String target = URLDecoder.decode(req.substring(i + 4, j), "UTF-8");

            c = Net.open(target, true);
            c.setReadTimeout(30000);
            if (range != null) c.setRequestProperty("Range", range);
            boolean head = "HEAD".equals(method);
            if (head) c.setRequestMethod("HEAD");

            int code = c.getResponseCode();
            StringBuilder h = new StringBuilder();
            h.append("HTTP/1.1 ").append(code).append(' ')
                    .append(c.getResponseMessage() == null ? "OK" : c.getResponseMessage()).append("\r\n");
            String ct = c.getHeaderField("Content-Type");
            String cl = c.getHeaderField("Content-Length");
            String cr = c.getHeaderField("Content-Range");
            if (ct != null) h.append("Content-Type: ").append(ct).append("\r\n");
            if (code >= 400) {
                h.append("Content-Length: 0\r\nConnection: close\r\n\r\n");
                out.write(h.toString().getBytes("ISO-8859-1"));
                out.flush();
                return;
            }
            if (cl != null) h.append("Content-Length: ").append(cl).append("\r\n");
            if (cr != null) h.append("Content-Range: ").append(cr).append("\r\n");
            h.append("Accept-Ranges: bytes\r\nConnection: close\r\n\r\n");
            out.write(h.toString().getBytes("ISO-8859-1"));

            if (!head) {
                InputStream body = c.getInputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = body.read(buf)) > 0) out.write(buf, 0, n);
                body.close();
            }
            out.flush();
        } catch (Exception ignored) {
            // player closed the connection (seek / stop) - normal
        } finally {
            if (c != null) c.disconnect();
            try { s.close(); } catch (IOException ignored) {}
        }
    }
}
