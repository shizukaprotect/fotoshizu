// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.app.PendingIntent;
import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowContentResolver;
import org.robolectric.shadows.ShadowMediaStore;

/** Android'in galerisi yerine geçer: fotoğraflar bellekte durur, çöp kutusu istekleri yalnızca kaydedilir. */
public final class FakeGallery extends ContentProvider {
    /** Her istek için, taşınması istenen fotoğraflar. */
    final List<List<Long>> requests = new ArrayList<>();
    private static FakeGallery current;
    private SQLiteDatabase photos;

    static FakeGallery install() {
        FakeGallery gallery = new FakeGallery();
        gallery.photos = SQLiteDatabase.create(null);
        gallery.photos.execSQL("CREATE TABLE photos (_id INTEGER PRIMARY KEY, _size INTEGER, datetaken INTEGER, date_modified INTEGER, "
            + "date_added INTEGER, date_expires INTEGER, bucket_id TEXT, bucket_display_name TEXT, relative_path TEXT, is_favorite INTEGER, is_trashed INTEGER)");
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, gallery);
        current = gallery;
        return gallery;
    }

    FakeGallery add(long id, long bytes, long day, boolean favorite) {
        ContentValues row = new ContentValues();
        row.put("_id", id);
        row.put("_size", bytes);
        row.put("datetaken", day * 86_400_000L);
        row.put("bucket_id", "1");
        row.put("bucket_display_name", "Klasör " + id);
        row.put("is_favorite", favorite ? 1 : 0);
        row.put("is_trashed", 0);
        photos.insertOrThrow("photos", null, row);
        return this;
    }

    void folder(long id, String name) { photos.execSQL("UPDATE photos SET bucket_display_name=? WHERE _id=?", new Object[] {name, id}); }

    /** Kullanıcı isteği onaylamış ve Android bunları taşımış gibi yapar. */
    void trash(List<Long> ids) {
        for (long id : ids) photos.execSQL("UPDATE photos SET is_trashed=1 WHERE _id=" + id);
    }

    @Override public Cursor query(Uri uri, String[] columns, Bundle query, CancellationSignal signal) {
        Bundle args = query == null ? new Bundle() : query;
        boolean trashed = args.getInt(MediaStore.QUERY_ARG_MATCH_TRASHED) == MediaStore.MATCH_ONLY;
        String where = args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION);
        return photos.query("photos", columns, "is_trashed=" + (trashed ? 1 : 0) + (where == null ? "" : " AND (" + where + ")"),
            args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), null, null, args.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER));
    }

    /** Robolectric çöp kutusu isteğini taklit etmez; istek buradan sahte galeriye gelir. */
    @Implements(MediaStore.class)
    public static class Requests extends ShadowMediaStore {
        @Implementation protected static PendingIntent createTrashRequest(ContentResolver resolver, Collection<Uri> uris, boolean trash) {
            if (!trash) throw new AssertionError("bu ekran çöpten geri almaz");
            List<Long> ids = new ArrayList<>();
            for (Uri uri : uris) ids.add(ContentUris.parseId(uri));
            current.requests.add(ids);
            return PendingIntent.getActivity(RuntimeEnvironment.getApplication(), 0, new Intent("onay"), PendingIntent.FLAG_IMMUTABLE);
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) { throw new UnsupportedOperationException(); }
    @Override public String getType(Uri uri) { return "image/jpeg"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new AssertionError("fotoğraf doğrudan silinemez"); }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { throw new AssertionError("fotoğraf doğrudan değiştirilemez"); }
}
