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
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;

/** Benzer fotoğraflar ekranı, sahte galeriyle. 1, 2, 3 birbirine benzer; 4 ile 5 de; 6 yalnızdır, 9 favoridir. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34}, shadows = FakeGallery.Requests.class, qualifiers = "tr-w400dp-h800dp")
public class SimilarActivityTest {
    private static final long DAY = 86_400_000L;
    private FakeGallery gallery;
    private SimilarActivity screen;

    @Before public void open() {
        gallery = FakeGallery.install();
        Looks looks = new Looks(RuntimeEnvironment.getApplication());
        java.util.ArrayList<Sieve.Item> items = new java.util.ArrayList<>();
        long[][] photos = {{1, 5_000_000, 0}, {2, 3_000_000, 1}, {3, 4_000_000, 3}, {4, 900_000, ~0L}, {5, 800_000, ~0L}, {6, 1_000_000, 0xFFFFFFFFL}, {9, 7_000_000, 0}};
        for (long[] photo : photos) {
            gallery.add(photo[0], photo[1], photo[0], photo[0] == 9);
            Sieve.Item item = new Sieve.Item(photo[0], photo[1], photo[0] * DAY, "");
            items.add(item);
            looks.remember(item, new Look(photo[2], 0, 0x808080, 1000, false));
        }
        looks.save(items);
        start();
    }

    private void start() {
        screen = Robolectric.buildActivity(SimilarActivity.class).setup().get();
        until(() -> text(R.string.similar_searching) == null);
    }

    @Test public void nothingIsMarkedUntilSomethingIsPicked() {
        assertNotNull("üçü birlikte sorulmadı", starts("Bu 3 fotoğraf"));
        View drop = text(R.string.similar_pick);
        assertFalse(drop.isEnabled());
        drop.performClick();
        idle();
        assertNotNull("seçmeden ilerledi", starts("Bu 3 fotoğraf"));
        assertTrue(gallery.requests.isEmpty());
    }

    @Test public void theOthersAreMovedTogether() {
        pick(1);
        tap("Diğer 2 fotoğrafı ayır");
        assertNotNull(starts("Bu 2 fotoğraf"));
        pick(4);
        tap("Diğer 1 fotoğrafı ayır");
        assertNotNull(text(R.string.similar_done));
        assertTrue("sormadan istek gitti", gallery.requests.isEmpty());
        starts("3 fotoğrafı çöpe taşı").performClick();
        assertEquals(1, gallery.requests.size());
        assertEquals(Set.of(2L, 3L, 5L), Set.copyOf(gallery.requests.get(0)));
        gallery.trash(List.of(2L, 3L, 5L));
        shadowOf(screen).callOnActivityResult(1, Activity.RESULT_OK, null);
        until(() -> starts("3 fotoğrafı çöpe taşı") == null);
        assertFalse(text(R.string.undo).isShown());
    }

    @Test public void pickingEverythingOrNothingCannotDrop() {
        pick(1);
        pick(1);
        assertFalse(text(R.string.similar_pick).isEnabled());
        pick(1);
        pick(2);
        pick(3);
        assertFalse(text(R.string.similar_pick).isEnabled());
    }

    @Test public void keepAllIsRememberedAndUndoForgetsIt() {
        tap(screen.getString(R.string.similar_keep_all));
        assertEquals(Set.of(1L, 2L, 3L), new Store(screen).compared());
        tap(screen.getString(R.string.undo));
        assertNotNull(starts("Bu 3 fotoğraf"));
        assertTrue(new Store(screen).compared().isEmpty());
        tap(screen.getString(R.string.similar_keep_all));
        screen.finish();
        start();
        assertNotNull("karar verilen grup yeniden soruldu", starts("Bu 2 fotoğraf"));
        tap(screen.getString(R.string.similar_keep_all));
        tap(screen.getString(R.string.similar_again));
        until(() -> starts("Bu 3 fotoğraf") != null);
    }

    @Test public void leavingAsksAboutWhatWasPickedOut() {
        pick(2);
        tap("Diğer 2 fotoğrafı ayır");
        screen.onBackPressed();
        assertFalse(screen.isFinishing());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertTrue(screen.isFinishing() && gallery.requests.isEmpty());
        start();
        assertNotNull("taşınmayan grup yeniden sorulmadı", starts("Bu 3 fotoğraf"));
    }

    @Test public void screenshotsAreLeftOut() {
        gallery.folder(2, "Screenshots");
        screen.finish();
        start();
        assertNull(starts("Bu 3 fotoğraf"));
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void readsPixelsOfARealBitmap() {
        int[] pixels = new int[64 * 48];
        for (int i = 0; i < pixels.length; i++) pixels[i] = 0xFF000000 | (i % 64) * 4 << 16 | (i / 64) * 5 << 8 | 40;
        Look expected = Look.of(pixels, 64, 48), got = Looks.look(Bitmap.createBitmap(pixels, 64, 48, Bitmap.Config.ARGB_8888));
        assertEquals(expected.across, got.across);
        assertEquals(expected.down, got.down);
        assertEquals(expected.colour, got.colour);
        assertNull(Looks.look(null));
    }

    // Yardımcılar

    private void pick(long id) {
        View cell = find(view -> view.isClickable() && view.getContentDescription() != null && view.getContentDescription().toString().startsWith("Klasör " + id + ","));
        assertNotNull(id + " ekranda yok", cell);
        cell.performClick();
        idle();
    }

    private void tap(String label) {
        View button = find(view -> view.isClickable() && view instanceof TextView && ((TextView) view).getText().toString().equals(label));
        assertNotNull(label + " düğmesi yok", button);
        assertTrue(button.isEnabled());
        button.performClick();
        idle();
    }

    private View text(int id) { return find(view -> view instanceof TextView && ((TextView) view).getText().toString().equals(screen.getString(id))); }

    private View starts(String text) { return find(view -> view.isShown() && view instanceof TextView && ((TextView) view).getText().toString().startsWith(text)); }

    private View find(Predicate<View> wanted) { return find(screen.getWindow().getDecorView(), wanted); }

    private static View find(View view, Predicate<View> wanted) {
        if (wanted.test(view)) return view;
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                View found = find(((ViewGroup) view).getChildAt(i), wanted);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void idle() { shadowOf(Looper.getMainLooper()).idle(); }

    private static void until(java.util.function.BooleanSupplier done) {
        long end = System.nanoTime() + 10_000_000_000L;
        for (idle(); !done.getAsBoolean(); idle()) {
            assertTrue("10 saniyede olmadı", System.nanoTime() < end);
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }
}
