package com.litetube.app;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("lt", Context.MODE_PRIVATE);
    }

    static String instance(Context c) {
        return sp(c).getString("instance", Api.DEFAULTS[0]);
    }

    static void setInstance(Context c, String s) {
        s = s == null ? "" : s.trim();
        if (s.isEmpty()) s = Api.DEFAULTS[0];
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        sp(c).edit().putString("instance", s).apply();
        Api.active = null;
    }

    /** Compatibility mode: old Android versions don't trust newer certificate authorities. */
    static boolean compat(Context c) {
        return sp(c).getBoolean("compat", true);
    }

    static void setCompat(Context c, boolean v) {
        sp(c).edit().putBoolean("compat", v).apply();
    }
}
