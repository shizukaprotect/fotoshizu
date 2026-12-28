// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Temiz paylaş ekranı: ne gelir, ne gider. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34}, qualifiers = "tr-w400dp-h800dp")
public class ShareActivityTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private ShareActivity screen;

    private Uri give(String name, byte[] bytes) {
        Uri uri = Uri.parse("content://baska.uygulama/" + name);
        shadowOf(context.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream(bytes));
        return uri;
    }

    private Intent open(Uri... uris) throws InterruptedException {
        Intent intent = new Intent(context, ShareActivity.class).setType("image/*");
        if (uris.length == 1) intent.setAction(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]);
        else intent.setAction(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(List.of(uris)));
        screen = Robolectric.buildActivity(ShareActivity.class, intent).setup().get();
        for (int i = 0; i < 500 && text("Kapat") == null; i++) {
            Thread.sleep(10);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertNotNull("bitmedi", text("Kapat"));
        return shadowOf(screen).getNextStartedActivity();
    }

    private static Intent inside(Intent chooser) {
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT);
    }

    private byte[] read(Uri uri) throws Exception {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) { return in.readAllBytes(); }
    }

    @Test public void theCopyIsCleanAndOnlyTheCopyIsShared() throws Exception {
        Uri source = give("IMG_20261228_1.jpg", StripTest.photo(6));
        Intent send = inside(open(source));
        Uri copy = send.getParcelableExtra(Intent.EXTRA_STREAM);
        assertEquals("com.shizukaprotect.fotoshizu.kopyalar", copy.getAuthority());
        assertEquals("foto-1.jpg", copy.getLastPathSegment()); // eski ad çekim gününü söylüyordu
        assertEquals("image/jpeg", send.getType());
        assertTrue((send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
        // JDK 17'de Robolectric dosya tanıtıcısını açamıyor; bu yüzden kopya diskten okunur.
        File file = new File(context.getCacheDir(), "temiz/" + String.join("/", copy.getPathSegments()));
        byte[] shared = java.nio.file.Files.readAllBytes(file.toPath());
        assertTrue(shared.length > 0);
        assertFalse(new String(shared, StandardCharsets.ISO_8859_1).contains(StripTest.SECRET));
        assertNotNull(text("Silinenler: konum, telefon bilgisi, tarih"));
    }

    @Test public void severalPhotosGoTogether() throws Exception {
        Intent send = inside(open(give("a", StripTest.photo(1)), give("b", StripTest.photo(3))));
        assertEquals(Intent.ACTION_SEND_MULTIPLE, send.getAction());
        assertEquals(2, send.getParcelableArrayListExtra(Intent.EXTRA_STREAM).size());
        ClipData clip = send.getClipData();
        assertEquals(2, clip.getItemCount()); // okuma izni hepsine verilir
        assertNotNull(text("2 fotoğraf hazır"));
    }

    @Test public void whatCannotBeCleanedIsNotShared() throws Exception {
        assertNull("kullanıcı görmeden açıldı", open(give("a", StripTest.photo(1)), give("b", StripTest.hex("ffd8ffe10004"))));
        assertNotNull(text("1 fotoğraf temizlenemedi, paylaşılmayacak."));
        text("Paylaş").performClick();
        Intent send = inside(shadowOf(screen).getNextStartedActivity());
        assertEquals(Intent.ACTION_SEND, send.getAction());
    }

    @Test public void ownFilesCannotBePulledOut() throws Exception {
        File own = new File(context.getFilesDir(), "gizli.jpg");
        java.nio.file.Files.write(own.toPath(), StripTest.photo(1));
        assertNull(open(Uri.fromFile(own)));
        assertNotNull(text("Paylaşılacak temiz fotoğraf yok"));
        for (String path : new String[] {"../gizli.jpg", "00000000-0000-0000-0000-000000000000/%2e%2e%2fgizli.jpg", "x/foto-1.jpg"}) {
            try {
                read(Uri.parse("content://com.shizukaprotect.fotoshizu.kopyalar/" + path));
            } catch (FileNotFoundException e) {
                continue;
            }
            throw new AssertionError(path);
        }
    }

    @Test public void withoutPhotosThePickerOpens() {
        Activity plain = Robolectric.buildActivity(ShareActivity.class).setup().get();
        assertEquals("image/*", shadowOf(plain).getNextStartedActivityForResult().intent.getType());
    }

    @Test public void oldCopiesAreRemoved() {
        File old = Copies.folder(context);
        assertTrue(old.setLastModified(System.currentTimeMillis() - 2 * 86_400_000L));
        File fresh = Copies.folder(context);
        Copies.folder(context);
        assertFalse(old.exists());
        assertTrue(fresh.exists());
    }

    private TextView text(String wanted) { return find(screen.findViewById(android.R.id.content), wanted); }

    private static TextView find(View view, String wanted) {
        if (view instanceof TextView && ((TextView) view).getText().toString().equals(wanted)) return (TextView) view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            TextView hit = find(((ViewGroup) view).getChildAt(i), wanted);
            if (hit != null) return hit;
        }
        return null;
    }
}
