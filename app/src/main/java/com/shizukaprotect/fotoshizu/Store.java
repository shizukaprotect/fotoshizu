// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/** Ayarlar. */
final class Store {
    static final String ALL = "all", CAMERA = "camera", FOLDERS = "folders";

    private static final int KEPT = 20000;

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

    /** Temizlikte fotoğrafların sorulma sırası, bkz. Sieve. */
    int order() { return prefs.getInt("order", Sieve.MIXED); }
    void order(int value) { prefs.edit().putInt("order", value).apply(); }

    /** Temizlikte "Tut" denenlerin kimlikleri; bir daha sorulmazlar. Çok uzarsa en eskiler unutulur. */
    Set<Long> kept() { return ids("kept"); }
    void kept(Set<Long> value) { ids("kept", value); }

    /** Benzerler arasından kalanların kimlikleri; aynı grup bir daha sorulmaz. */
    Set<Long> compared() { return ids("compared"); }
    void compared(Set<Long> value) { ids("compared", value); }

    private Set<Long> ids(String name) {
        Set<Long> ids = new LinkedHashSet<>();
        for (String id : prefs.getString(name, "").split(",")) if (!id.isEmpty()) ids.add(Long.parseLong(id));
        return ids;
    }

    private void ids(String name, Set<Long> value) {
        for (Iterator<Long> oldest = value.iterator(); value.size() > KEPT; ) {
            oldest.next();
            oldest.remove();
        }
        StringBuilder text = new StringBuilder();
        for (long id : value) text.append(text.length() == 0 ? "" : ",").append(id);
        prefs.edit().putString(name, text.toString()).apply();
    }

    boolean wants(Photo photo) {
        switch (source()) {
            case CAMERA: return photo.fromCamera();
            case FOLDERS: return !muted().contains(photo.bucket);
            default: return true;
        }
    }
}
