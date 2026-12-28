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
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

/** Eski fotoğrafları ayıklama ekranı, sahte galeriyle. Fotoğraflar "önce eskiler" sırasında 1, 2, 3 diye gelir. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34}, shadows = FakeGallery.Requests.class, qualifiers = "tr-w400dp-h800dp")
public class CleanActivityTest {
    private FakeGallery gallery;
    private CleanActivity screen;

    @Before public void open() {
        gallery = FakeGallery.install().add(1, 1_000_000, 10, false).add(2, 2_000_000, 20, false).add(3, 3_000_000, 30, false).add(9, 9_000_000, 5, true);
        new Store(RuntimeEnvironment.getApplication()).order(Sieve.OLDEST);
        start();
    }

    private void start() {
        screen = Robolectric.buildActivity(CleanActivity.class).setup().get();
        until(() -> text(R.string.clean_loading) == null);
    }

    @Test public void deleteOnlySetsAside() {
        assertEquals(1, asked());
        tap(R.string.delete);
        assertEquals(2, asked());
        tap(R.string.delete);
        assertEquals(3, asked());
        assertTrue("onaydan önce istek gitti", gallery.requests.isEmpty());
        assertNotNull(move(2));
    }

    @Test public void undoBringsThePhotoBack() {
        tap(R.string.delete);
        tap(R.string.keep);
        assertEquals(3, asked());
        tap(R.string.undo);
        assertEquals(2, asked());
        assertTrue("geri alınan karar unutulmadı", store().kept().isEmpty());
        tap(R.string.undo);
        assertEquals(1, asked());
        assertNull(move(1));
        assertFalse("geri alınacak karar kalmadı", text(R.string.undo).isShown());
    }

    @Test public void movesExactlyWhatWasSetAside() {
        tap(R.string.delete);
        tap(R.string.keep);
        tap(R.string.delete);
        move(2).performClick();
        assertEquals(List.of(List.of(1L, 3L)), gallery.requests);
        gallery.trash(List.of(1L, 3L));
        answer(Activity.RESULT_OK);
        until(() -> move(2) == null);
        assertEquals(plural(R.plurals.trashed_many, 2), ShadowToast.getTextOfLatestToast());
        assertFalse("taşınan buradan geri alınamaz", text(R.string.undo).isShown());
        assertNotNull(text(R.string.clean_done));
    }

    @Test public void refusedRequestKeepsTheChoice() throws Exception {
        tap(R.string.delete);
        move(1).performClick();
        assertEquals(List.of(List.of(1L)), gallery.requests);
        ShadowToast.reset();
        answer(Activity.RESULT_CANCELED);
        waitForBackground();
        assertNull("reddedilen istek sonuçlanmış gibi davranıldı", ShadowToast.getLatestToast());
        assertNotNull(move(1));
        tap(R.string.undo);
        assertEquals(1, asked());
    }

    /** Android taşıyamadığı fotoğraf olsa da isteği başarılı bildirir. */
    @Test public void photoThatWasNotMovedStaysInTheList() {
        tap(R.string.delete);
        tap(R.string.delete);
        move(2).performClick();
        gallery.trash(List.of(1L));
        answer(Activity.RESULT_OK);
        until(() -> move(1) != null);
        assertEquals(plural(R.plurals.not_deleted, 1), ShadowToast.getTextOfLatestToast());
        move(1).performClick();
        assertEquals(List.of(2L), gallery.requests.get(1));
    }

    @Test public void favouritesAndKeptPhotosAreNotAsked() {
        tap(R.string.keep);
        tap(R.string.delete);
        tap(R.string.keep);
        assertNotNull("favori soruldu", text(R.string.clean_done));
        screen.finish();
        start();
        assertEquals("yalnızca ayrılıp taşınmayan yeniden sorulur", 2, asked());
        tap(R.string.keep);
        tap(R.string.clean_again);
        until(() -> text(R.string.clean_loading) == null);
        assertEquals(1, asked());
    }

    @Test public void leavingWithPhotosSetAsideAsksFirst() {
        tap(R.string.delete);
        screen.onBackPressed();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dialog);
        assertFalse(screen.isFinishing());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertTrue(screen.isFinishing());
        assertTrue("taşımadan çıkınca istek gitti", gallery.requests.isEmpty());
    }

    @Test public void leavingWithMovingClosesTheScreen() {
        tap(R.string.delete);
        screen.onBackPressed();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals(List.of(List.of(1L)), gallery.requests);
        gallery.trash(List.of(1L));
        answer(Activity.RESULT_OK);
        until(() -> screen.isFinishing());
    }

    @Test public void leavingWithoutPhotosSetAsideJustCloses() {
        tap(R.string.keep);
        screen.onBackPressed();
        assertTrue(screen.isFinishing());
    }

    @Test public void swipes() {
        swipe(0.2f);
        assertEquals("kısa hareket karar sayıldı", 1, asked());
        swipe(-0.6f);
        assertEquals(2, asked());
        assertNotNull("sola kaydırınca ayrılmadı", move(1));
        swipe(0.6f);
        assertEquals(3, asked());
        assertEquals("sağa kaydırınca tutulmadı", java.util.Set.of(2L), store().kept());
    }

    @Test @Config(qualifiers = "en-w400dp-h800dp") public void english() {
        assertNotNull(find(view -> is(view, "Keep")));
        tap(R.string.delete);
        assertNotNull(find(view -> view instanceof TextView && ((TextView) view).getText().toString().startsWith("Move 1 photo to trash (")));
    }

    // Yardımcılar

    private Store store() { return new Store(screen); }

    /** Ekrandaki fotoğraf; klasörünün adından anlaşılır. */
    private long asked() {
        View folder = find(view -> view instanceof TextView && ((TextView) view).getText().toString().startsWith("Klasör "));
        assertNotNull("ekranda fotoğraf yok", folder);
        return Long.parseLong(((TextView) folder).getText().toString().substring(7));
    }

    private View text(int id) { return find(view -> is(view, screen.getString(id))); }

    private static boolean is(View view, String text) { return view instanceof TextView && ((TextView) view).getText().toString().equals(text); }

    private String plural(int id, int count) { return screen.getResources().getQuantityString(id, count, count); }

    /** "n fotoğrafı çöpe taşı" düğmesi; görünmüyorsa null. */
    private View move(int count) {
        return find(view -> view.isShown() && view instanceof TextView && ((TextView) view).getText().toString().startsWith(count + " fotoğrafı çöpe taşı"));
    }

    private void tap(int id) {
        View button = text(id);
        assertNotNull(screen.getString(id) + " düğmesi yok", button);
        assertTrue(button.performClick());
        idle();
    }

    private void answer(int result) {
        shadowOf(screen).callOnActivityResult(1, result, null);
        idle();
    }

    private void swipe(float part) {
        View folder = find(view -> view instanceof TextView && ((TextView) view).getText().toString().startsWith("Klasör "));
        View card = (View) folder.getParent().getParent();
        assertTrue("kart yerleşmedi", card.getWidth() > 0);
        float from = card.getWidth() / 2f, to = from + card.getWidth() * part;
        long time = SystemClock.uptimeMillis();
        for (float[] event : new float[][] {{MotionEvent.ACTION_DOWN, from}, {MotionEvent.ACTION_MOVE, to}, {MotionEvent.ACTION_UP, to}}) {
            MotionEvent motion = MotionEvent.obtain(time, time, (int) event[0], event[1], 20, 0);
            card.dispatchTouchEvent(motion);
            motion.recycle();
        }
        idle();
    }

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

    /** Arka plan işleri sırayla yürür: sona eklenen iş bitince öncekiler de bitmiştir. */
    private void waitForBackground() throws Exception {
        java.lang.reflect.Field field = CleanActivity.class.getDeclaredField("background");
        field.setAccessible(true);
        ((ExecutorService) field.get(screen)).submit(() -> { }).get(10, TimeUnit.SECONDS);
        idle();
    }

    /** Galeri arka planda okunur; sonucu ekrana gelene kadar beklenir. */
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
