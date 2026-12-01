package com.litetube.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Talks to an Invidious server (open-source YouTube front end) using its JSON API. */
final class Api {
    private Api() {}

    /** Public servers change often. If none work, set your own in Settings. */
    static final String[] DEFAULTS = {
            "https://yewtu.be",
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://yt.artemislena.eu"
    };

    /** Last server that answered. */
    static volatile String active;

    static final class Stream {
        String url;
        String label;
        int itag;
    }

    static final class Details {
        String title;
        String author;
        List<Stream> streams = new ArrayList<>();
    }

    static String get(Context c, String path) throws IOException {
        List<String> bases = new ArrayList<>();
        if (active != null) bases.add(active);
        String mine = Prefs.instance(c);
        if (!bases.contains(mine)) bases.add(mine);
        for (String d : DEFAULTS) if (!bases.contains(d)) bases.add(d);

        IOException last = null;
        boolean relaxed = Prefs.compat(c);
        for (String b : bases) {
            try {
                String r = Net.getString(b + path, relaxed).trim();
                if (r.startsWith("[") || r.startsWith("{")) {
                    active = b;
                    return r;
                }
                last = new IOException("Bad reply from " + b);
            } catch (IOException e) {
                last = e;
            }
        }
        throw last != null ? last : new IOException("No server available");
    }

    static List<Video> parseList(String json) throws Exception {
        List<Video> out = new ArrayList<>();
        JSONArray arr = new JSONArray(json);
        String base = active == null ? DEFAULTS[0] : active;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (!"video".equals(o.optString("type", "video"))) continue;
            String id = o.optString("videoId", "");
            if (id.isEmpty()) continue;
            Video v = new Video();
            v.id = id;
            v.title = o.optString("title", "");
            v.author = o.optString("author", "");
            v.views = o.optLong("viewCount", 0);
            v.length = o.optInt("lengthSeconds", 0);
            v.thumb = base + "/vi/" + id + "/mqdefault.jpg";
            out.add(v);
        }
        return out;
    }

    static Details details(Context c, String id) throws Exception {
        // local=true makes the server proxy the video, which is required because
        // direct Google links are locked to the server's IP address.
        String json = get(c, "/api/v1/videos/" + id + "?local=true&fields=title,author,formatStreams");
        JSONObject o = new JSONObject(json);
        Details d = new Details();
        d.title = o.optString("title", "");
        d.author = o.optString("author", "");
        String base = active == null ? DEFAULTS[0] : active;
        JSONArray fs = o.optJSONArray("formatStreams");
        if (fs != null) {
            for (int i = 0; i < fs.length(); i++) {
                JSONObject f = fs.optJSONObject(i);
                if (f == null) continue;
                String type = f.optString("type", "");
                String container = f.optString("container", "");
                if (!(type.startsWith("video/mp4") || container.equals("mp4"))) continue;
                String u = f.optString("url", "");
                if (u.isEmpty()) continue;
                if (u.startsWith("/")) u = base + u;
                Stream s = new Stream();
                s.url = u;
                s.itag = f.optInt("itag", 0);
                String q = f.optString("qualityLabel", f.optString("quality", ""));
                s.label = q.isEmpty() ? "Auto" : q;
                d.streams.add(s);
            }
        }
        if (d.streams.isEmpty()) throw new IOException("No playable stream found");
        return d;
    }
}
