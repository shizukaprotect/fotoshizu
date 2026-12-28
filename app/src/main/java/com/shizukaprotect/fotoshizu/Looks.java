// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Fotoğrafların görünüşleri (bkz. Look). Uygulamanın kendi dosyasında saklanır ki her açılışta yeniden hesaplanmasın. */
final class Looks {
    private static final int VERSION = 1;
    private static final int SIZE = 96;

    private static final class Entry {
        final long bytes, when;
        final Look look;

        Entry(long bytes, long when, Look look) {
            this.bytes = bytes;
            this.when = when;
            this.look = look;
        }
    }

    private final Context context;
    private final File file;
    private final Map<Long, Entry> known = new HashMap<>();

    Looks(Context context) {
        this.context = context;
        file = new File(context.getFilesDir(), "looks");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(context.openFileInput(file.getName())))) {
            if (in.readInt() != VERSION) return;
            for (int left = in.readInt(); left > 0; left--) {
                known.put(in.readLong(), new Entry(in.readLong(), in.readLong(),
                    new Look(in.readLong(), in.readLong(), in.readInt(), in.readInt(), in.readBoolean())));
            }
        } catch (IOException e) {
            // ilk açılış ya da yarım kalmış dosya: eksikler yeniden hesaplanır
        }
    }

    /** Fotoğraf değişmediyse saklanan, yoksa yeni hesaplanan. Önizlemesi okunamıyorsa null. */
    Look of(Sieve.Item item) {
        Entry entry = known.get(item.id);
        if (entry != null && entry.bytes == item.bytes && entry.when == item.when) return entry.look;
        Look look = look(Gallery.thumbnail(context, item.id, SIZE));
        if (look != null) remember(item, look);
        return look;
    }

    void remember(Sieve.Item item, Look look) { known.put(item.id, new Entry(item.bytes, item.when, look)); }

    static Look look(Bitmap bitmap) {
        if (bitmap == null || bitmap.getWidth() < 9 || bitmap.getHeight() < 9) return null;
        if (bitmap.getConfig() == Bitmap.Config.HARDWARE) bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false);
        int width = bitmap.getWidth(), height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        return Look.of(pixels, width, height);
    }

    /** Yalnızca hâlâ galeride olanları yazar. */
    void save(Collection<Sieve.Item> present) {
        File fresh = new File(file.getPath() + ".yeni");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(context.openFileOutput(fresh.getName(), Context.MODE_PRIVATE)))) {
            int count = 0;
            for (Sieve.Item item : present) if (known.containsKey(item.id)) count++;
            out.writeInt(VERSION);
            out.writeInt(count);
            for (Sieve.Item item : present) {
                Entry entry = known.get(item.id);
                if (entry == null) continue;
                out.writeLong(item.id);
                out.writeLong(entry.bytes);
                out.writeLong(entry.when);
                out.writeLong(entry.look.across);
                out.writeLong(entry.look.down);
                out.writeInt(entry.look.colour);
                out.writeInt(entry.look.shape);
                out.writeBoolean(entry.look.plain);
            }
        } catch (IOException e) {
            return; // yer kalmamış olabilir; gelecek sefer yeniden hesaplanır
        }
        fresh.renameTo(file);
    }
}
