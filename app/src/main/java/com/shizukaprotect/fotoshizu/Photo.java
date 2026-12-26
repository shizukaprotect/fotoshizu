// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.ContentUris;
import android.net.Uri;
import android.provider.MediaStore;
import java.util.List;
import java.util.Locale;

/** Galerideki bir fotoğraf. */
final class Photo {
    final long id;
    final String bucket, folder, path;
    final long added; // saniye
    /** Çöp kutusundaysa Android'in kalıcı sileceği an, saniye. */
    final long expires;

    Photo(long id, String bucket, String folder, String path, long added, long expires) {
        this.id = id;
        this.bucket = bucket == null ? "" : bucket;
        this.folder = folder;
        this.path = path == null ? "" : path;
        this.added = added;
        this.expires = expires;
    }

    Uri uri() { return uri(id); }

    static Uri uri(long id) { return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id); }

    /** Kamera uygulamaları DCIM'e yazar; bazı telefonlar ekran görüntüsünü de oraya koyar. */
    boolean fromCamera() {
        String lower = path.toLowerCase(Locale.ROOT);
        return lower.startsWith("dcim/") && !lower.contains("screenshot");
    }

    static long[] ids(List<Photo> photos) {
        long[] ids = new long[photos.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = photos.get(i).id;
        return ids;
    }
}
