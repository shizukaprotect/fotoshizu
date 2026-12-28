// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Size;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** MediaStore sorguları. Hepsi arka plan iş parçacığından çağrılır. */
final class Gallery {
    private static final String[] COLUMNS = {
        MediaStore.MediaColumns._ID, MediaStore.MediaColumns.BUCKET_ID, MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DATE_ADDED,
        MediaStore.MediaColumns.DATE_EXPIRES
    };

    /** Dosyası, galeriye düşmesinden en az bu kadar saniye önce yazılmış fotoğraf yeni sayılmaz. */
    private static final long OLD = 24 * 60 * 60;

    private Gallery() {}

    /**
     * Verilen andan (saniye) sonra galeriye düşenler, eskiden yeniye.
     * DATE_ADDED galeriye kayıt anıdır, çekim anı değil: hafıza kartı takılınca ya da yedek kopyalanınca
     * eski fotoğraflar da "yeni" görünür. Dosyanın kendi tarihi eskiyse sorulmaz.
     */
    static List<Photo> since(Context context, long second) {
        Bundle query = new Bundle();
        query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION,
            MediaStore.MediaColumns.DATE_ADDED + ">=? AND " + MediaStore.MediaColumns.DATE_MODIFIED + ">=?");
        query.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
            new String[] {String.valueOf(second), String.valueOf(second - OLD)});
        query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStore.MediaColumns._ID + " ASC");
        return read(context, query, Integer.MAX_VALUE);
    }

    /** Virgülle ayrılmış kimliklerden hâlâ galeride duranlar, eskiden yeniye. */
    static List<Photo> byIds(Context context, String ids) {
        Bundle query = new Bundle();
        query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, MediaStore.MediaColumns._ID + " IN (" + ids + ")");
        query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStore.MediaColumns._ID + " ASC");
        return read(context, query, Integer.MAX_VALUE);
    }

    /** Çöp kutusundakiler, en son silinen önce. */
    static List<Photo> trashed(Context context, int limit) {
        Bundle query = new Bundle();
        query.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
        query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStore.MediaColumns.DATE_EXPIRES + " DESC");
        return read(context, query, limit);
    }

    /** Verilenlerden şu an çöp kutusunda (trashed) ya da galeride olanlar. Bakılamadıysa null. */
    static Set<Long> found(Context context, long[] ids, boolean trashed) {
        Bundle query = new Bundle();
        query.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, trashed ? MediaStore.MATCH_ONLY : MediaStore.MATCH_EXCLUDE);
        query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION,
            MediaStore.MediaColumns._ID + " IN " + Arrays.toString(ids).replace('[', '(').replace(']', ')'));
        try (Cursor c = context.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            new String[] {MediaStore.MediaColumns._ID}, query, null)) {
            if (c == null) return null;
            Set<Long> found = new HashSet<>();
            while (c.moveToNext()) found.add(c.getLong(0));
            return found;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Klasör kimliği -> adı. */
    static Map<String, String> folders(Context context) {
        Bundle query = new Bundle();
        query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, MediaStore.MediaColumns.BUCKET_DISPLAY_NAME + " ASC");
        Map<String, String> folders = new LinkedHashMap<>();
        for (Photo photo : read(context, query, Integer.MAX_VALUE)) folders.putIfAbsent(photo.bucket, photo.folder);
        return folders;
    }

    /** Temizlikte sorulacaklar: favoriler ve çöp kutusundakiler dışında bütün fotoğraflar. */
    static List<Sieve.Item> items(Context context) {
        Bundle query = new Bundle();
        query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, MediaStore.MediaColumns.IS_FAVORITE + "=0");
        List<Sieve.Item> items = new ArrayList<>();
        String[] columns = {
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
        };
        try (Cursor c = context.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, columns, query, null)) {
            while (c != null && c.moveToNext()) {
                long when = c.getLong(2) > 0 ? c.getLong(2) : c.getLong(3) * 1000; // çekim anı yazmayan görseller var
                items.add(new Sieve.Item(c.getLong(0), c.getLong(1), when, c.isNull(4) ? context.getString(R.string.gallery) : c.getString(4)));
            }
        } catch (RuntimeException e) {
            return items; // izin geri alınmış olabilir
        }
        return items;
    }

    static Bitmap thumbnail(Context context, long id, int size) {
        try {
            return context.getContentResolver().loadThumbnail(Photo.uri(id), new Size(size, size), null);
        } catch (Exception e) {
            return null; // önizleme olmadan da sorulabilir
        }
    }

    private static List<Photo> read(Context context, Bundle query, int limit) {
        List<Photo> photos = new ArrayList<>();
        try (Cursor c = context.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, COLUMNS, query, null)) {
            while (c != null && photos.size() < limit && c.moveToNext()) {
                String folder = c.isNull(2) ? context.getString(R.string.gallery) : c.getString(2);
                photos.add(new Photo(c.getLong(0), c.getString(1), folder, c.getString(3), c.getLong(4), c.getLong(5)));
            }
        } catch (RuntimeException e) {
            return photos; // izin geri alınmış olabilir
        }
        return photos;
    }
}
