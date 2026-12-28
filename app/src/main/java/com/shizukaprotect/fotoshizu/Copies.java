// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.UUID;

/**
 * Temizlenmiş kopyaları, paylaşılan uygulamanın okuyabilmesi için sunar. Kopyalar uygulamanın geçici klasöründe
 * durur; yalnızca paylaşım sırasında izin verilen uygulama, yalnızca o dosyayı okuyabilir.
 */
public final class Copies extends ContentProvider {
    private static final long DAY = 24 * 60 * 60 * 1000;

    private static File home(Context context) { return new File(context.getCacheDir(), "temiz"); }

    /** Bir paylaşımın boş klasörü. Bir günden eski kopyalar bu sırada silinir. */
    static File folder(Context context) {
        File[] old = home(context).listFiles();
        if (old != null) for (File folder : old) if (Math.abs(System.currentTimeMillis() - folder.lastModified()) > DAY) delete(folder);
        File folder = new File(home(context), UUID.randomUUID().toString());
        folder.mkdirs();
        return folder;
    }

    static void delete(File folder) {
        File[] files = folder.listFiles();
        if (files != null) for (File file : files) file.delete();
        folder.delete();
    }

    static Uri uri(Context context, File file) {
        return new Uri.Builder().scheme("content").authority(context.getPackageName() + ".kopyalar")
            .appendPath(file.getParentFile().getName()).appendPath(file.getName()).build();
    }

    static String type(String name) {
        String end = name.substring(name.lastIndexOf('.') + 1);
        return "image/" + (end.equals("jpg") ? "jpeg" : end);
    }

    private File file(Uri uri) throws FileNotFoundException {
        List<String> path = uri.getPathSegments();
        // Adresle başka bir klasöre çıkılamasın.
        if (path.size() != 2 || !path.get(0).matches("[0-9a-f-]{36}") || !path.get(1).matches("foto-\\d{1,3}\\.(jpg|png|webp|gif)")) throw new FileNotFoundException();
        File file = new File(new File(home(getContext()), path.get(0)), path.get(1));
        if (!file.isFile()) throw new FileNotFoundException();
        return file;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!mode.equals("r")) throw new FileNotFoundException("yalnızca okunur");
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        try {
            return type(file(uri).getName());
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        String[] wanted = columns == null ? new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : columns;
        MatrixCursor cursor = new MatrixCursor(wanted);
        try {
            File file = file(uri);
            MatrixCursor.RowBuilder row = cursor.newRow();
            for (String name : wanted) row.add(name.equals(OpenableColumns.DISPLAY_NAME) ? file.getName() : name.equals(OpenableColumns.SIZE) ? file.length() : null);
        } catch (FileNotFoundException e) {
            return cursor;
        }
        return cursor;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { throw new UnsupportedOperationException(); }
}
