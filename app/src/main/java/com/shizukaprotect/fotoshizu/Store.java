// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

/** Ayarlar. */
final class Store {
    static final String ALL = "all", CAMERA = "camera", FOLDERS = "folders";

    private final SharedPreferences prefs;

    Store(Context context) { prefs = context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE); }

    boolean on() { return prefs.getBoolean("on", false); }
    void on(boolean value) { prefs.edit().putBoolean("on", value).apply(); }

    int seconds() { return prefs.getInt("seconds", 6); }
    void seconds(int value) { prefs.edit().putInt("seconds", value).apply(); }

    /** Süre dolmaz, ada kullanıcı seçene kadar durur. */
    boolean forever() { return prefs.getBoolean("forever", false); }
    void forever(boolean value) { prefs.edit().putBoolean("forever", value).apply(); }

    String source() { return prefs.getString("source", ALL); }
    void source(String value) { prefs.edit().putString("source", value).apply(); }

    /** 0 sol, 1 orta, 2 sağ. */
    int place() { return prefs.getInt("place", 1); }
    void place(int value) { prefs.edit().putInt("place", value).apply(); }

    /** Adanın açılmayacağı klasörler; yeni klasörler kendiliğinden açık sayılır. */
    Set<String> muted() { return new HashSet<>(prefs.getStringSet("muted", new HashSet<>())); }
    void muted(Set<String> value) { prefs.edit().putStringSet("muted", new HashSet<>(value)).apply(); }

    /** Sorulmuş ya da sorulacak, henüz karara bağlanmamış fotoğrafların kimlikleri, virgülle ayrılmış. */
    String waiting() { return prefs.getString("waiting", ""); }
    void waiting(String value) { prefs.edit().putString("waiting", value).apply(); }

    boolean wants(Photo photo) {
        switch (source()) {
            case CAMERA: return photo.fromCamera();
            case FOLDERS: return !muted().contains(photo.bucket);
            default: return true;
        }
    }
}
