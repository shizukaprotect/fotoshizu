// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.Settings;

/** Hangi izin verilmiş. */
final class Access {
    private Access() {}

    static String photoPermission() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    /** "Yalnızca seçilen fotoğraflar" yetmez, yeni düşeni göremeyiz. */
    static boolean photos(Context context) { return granted(context, photoPermission()); }

    static boolean overlay(Context context) { return Settings.canDrawOverlays(context); }

    static boolean notifications(Context context) {
        return Build.VERSION.SDK_INT < 33 || granted(context, Manifest.permission.POST_NOTIFICATIONS);
    }

    static boolean media(Context context) { return Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(context); }

    static boolean battery(Context context) {
        return context.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(context.getPackageName());
    }

    /** "Kullanılmayan uygulamayı duraklat" kapalı mı; açıkken Android izinleri aylar sonra geri alır. */
    static boolean unrestricted(Context context) { return context.getPackageManager().isAutoRevokeWhitelisted(); }

    /** Adanın çalışması için şart olanlar. */
    static boolean ready(Context context) { return photos(context) && overlay(context); }

    private static boolean granted(Context context, String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }
}
