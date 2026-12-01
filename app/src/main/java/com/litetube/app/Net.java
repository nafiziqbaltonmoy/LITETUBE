package com.litetube.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

final class Net {
    private Net() {}

    private static SSLSocketFactory factory;
    private static final HostnameVerifier ANY_HOST = new HostnameVerifier() {
        @Override public boolean verify(String hostname, SSLSession session) { return true; }
    };

    private static synchronized SSLSocketFactory relaxedFactory() throws IOException {
        if (factory == null) {
            try {
                TrustManager[] tm = new TrustManager[]{new X509TrustManager() {
                    @Override public void checkClientTrusted(X509Certificate[] c, String a) {}
                    @Override public void checkServerTrusted(X509Certificate[] c, String a) {}
                    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                }};
                SSLContext ctx = SSLContext.getInstance("TLS");
                ctx.init(null, tm, new SecureRandom());
                factory = ctx.getSocketFactory();
            } catch (Exception e) {
                throw new IOException("SSL init failed: " + e);
            }
        }
        return factory;
    }

    static HttpURLConnection open(String url, boolean relaxed) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (relaxed && c instanceof HttpsURLConnection) {
            ((HttpsURLConnection) c).setSSLSocketFactory(relaxedFactory());
            ((HttpsURLConnection) c).setHostnameVerifier(ANY_HOST);
        }
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 5.1) LiteTube/1.0");
        return c;
    }

    static String getString(String url, boolean relaxed) throws IOException {
        HttpURLConnection c = open(url, relaxed);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
