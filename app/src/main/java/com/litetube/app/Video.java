package com.litetube.app;

final class Video {
    String id;
    String title;
    String author;
    String thumb;
    long views;
    int length;

    String meta() {
        StringBuilder sb = new StringBuilder();
        if (author != null && !author.isEmpty()) sb.append(author);
        if (views > 0) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(shortCount(views)).append(" views");
        }
        if (length > 0) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(duration(length));
        }
        return sb.toString();
    }

    static String shortCount(long n) {
        if (n < 1000) return String.valueOf(n);
        if (n < 1000000) return String.format("%.1fK", n / 1000.0);
        if (n < 1000000000L) return String.format("%.1fM", n / 1000000.0);
        return String.format("%.1fB", n / 1000000000.0);
    }

    static String duration(int s) {
        int h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, sec) : String.format("%d:%02d", m, sec);
    }
}
