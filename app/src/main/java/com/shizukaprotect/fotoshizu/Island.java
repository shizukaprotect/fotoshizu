// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Ön kameranın hemen altında açılan ada. Yalnızca ana iş parçacığından kullanılır. */
final class Island {
    interface Actions {
        void remove();
        void keep();
        void oneByOne();
        void undo();
        void forget();
    }

    private static final int TICK = 50;
    /** Ada açılırken ya da içeriği değişirken parmağın altına gelen düğme basılmış sayılmasın. */
    private static final int GUARD = 400;
    /** Adaya sığan önizleme. Daha çok fotoğraf varsa hepsi görülemez ve "Hepsini sil" ikinci dokunuş ister. */
    private static final int COVERS = 5;

    private final Context context;
    /** Metinler servisten alınır; pencere bağlamı uygulamaya seçilen dili bilmeyebilir. */
    private final Resources texts;
    private final WindowManager windows;
    private final Ui ui;
    private final Store store;
    private final Actions actions;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View shown;
    private Runnable tick;
    private long shownAt;
    /** Görünmeyenleri de silen ilk dokunuş yapıldı. */
    private boolean sure;

    Island(Context service, Store store, Actions actions) {
        texts = service.getResources();
        Display display = service.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        context = service.createDisplayContext(display)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        windows = context.getSystemService(WindowManager.class);
        ui = new Ui(context);
        this.store = store;
        this.actions = actions;
    }

    /** Önizlemelerin konacağı yerleri en yeni fotoğraftan başlayarak döndürür; ada açılamadıysa null. */
    List<ImageView> ask(int count, boolean canSplit) {
        LinearLayout card = ui.column();
        card.setBackground(ui.box(Ui.BG, Ui.EDGE, 28));
        card.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));

        LinearLayout head = ui.row();
        List<ImageView> covers = new ArrayList<>();
        if (count == 1) {
            ImageView cover = ui.cover(56, 14);
            cover.setContentDescription(texts.getString(R.string.new_photo));
            head.addView(cover);
            covers.add(cover);
        }
        String title = count == 1 ? texts.getString(R.string.keep_this) : texts.getQuantityString(R.plurals.keep_these, count, count);
        LinearLayout words = ui.label(title, texts.getString(store.forever() ? R.string.waits_for_you : R.string.kept_if_ignored));
        head.addView(words, ui.size(0, Ui.WRAP, 1, count == 1 ? 12 : 0, 0));
        TextView left = ui.text("", 15, Ui.SOFT, true);
        left.setBackground(ui.box(Ui.TINT, 0, 99));
        left.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4));
        head.addView(left, ui.size(Ui.WRAP, Ui.WRAP, 0, 8, 0));
        card.addView(head);
        if (count > 1) card.addView(strip(count, covers), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
        card.setAccessibilityPaneTitle(((TextView) words.getChildAt(0)).getText()); // ada açılınca okunur

        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.MUTED));
        bar.setMax(1000);
        bar.setProgress(1000);
        card.addView(bar, ui.size(Ui.FILL, ui.dp(10), 0, 0, 10));
        // Saniyede 20 kez değişir; ekran okuyucunun sözünü kesmesin.
        left.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        LinearLayout buttons = ui.row();
        Button remove = ui.button(texts.getString(count == 1 ? R.string.delete : R.string.delete_all), Ui.PANEL, Ui.BAD, Ui.BAD, v -> {
            if (!ready()) return;
            // Medya yönetimi izni yoksa sayıyı ve onayı zaten Android sorar.
            if (count <= COVERS || sure || !Access.media(context)) {
                actions.remove();
                return;
            }
            sure = true;
            shownAt = SystemClock.uptimeMillis(); // çift dokunuş onay sayılmasın
            String again = texts.getString(R.string.tap_again);
            ((Button) v).setText(texts.getQuantityString(R.plurals.delete_these, count, count));
            ((TextView) words.getChildAt(1)).setText(again);
            card.setAccessibilityPaneTitle(again);
            if (tick != null) countDown(patience(store.seconds() * 1000), left, bar);
        });
        Button keep = ui.button(texts.getString(count == 1 ? R.string.keep : R.string.keep_all), Ui.ACCENT, 0, Ui.ON_ACCENT, v -> { if (ready()) actions.keep(); });
        buttons.addView(remove, ui.size(0, ui.dp(50), 1, 0, 0));
        buttons.addView(keep, ui.size(0, ui.dp(50), 1, 10, 0));
        card.addView(buttons, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));

        if (canSplit) {
            Button split = ui.button(texts.getString(R.string.one_by_one), 0, 0, Ui.SOFT, v -> { if (ready()) actions.oneByOne(); });
            card.addView(split, ui.size(Ui.FILL, ui.dp(48), 0, 0, 4));
        }

        if (!show(card, 366)) return null;
        if (store.forever()) {
            left.setVisibility(View.GONE);
            bar.setVisibility(View.GONE);
        } else {
            countDown(patience(store.seconds() * 1000), left, bar);
        }
        return covers;
    }

    /** Birden çok fotoğrafın önizlemeleri; sığmayanların sayısı sonda yazar. */
    private LinearLayout strip(int count, List<ImageView> covers) {
        LinearLayout strip = ui.row();
        int visible = count > COVERS ? COVERS - 1 : count;
        for (int i = 0; i < visible; i++) {
            ImageView cover = ui.cover(48, 10);
            strip.addView(cover, ui.size(ui.dp(48), ui.dp(48), 0, i == 0 ? 0 : 6, 0));
            covers.add(cover);
        }
        if (count > visible) {
            TextView more = ui.text("+" + (count - visible), 15, Ui.SOFT, true);
            more.setGravity(Gravity.CENTER);
            more.setBackground(ui.box(Ui.TINT, 0, 10));
            more.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // sayı başlıkta okunur
            strip.addView(more, ui.size(ui.dp(48), ui.dp(48), 0, 6, 0));
        }
        return strip;
    }

    /** Süresi dolunca "Geri al" teklifi biter; yeni fotoğraf araya girerse teklif sonraya kalır. */
    void deleted(String message) {
        LinearLayout pill = pill();
        pill.addView(ui.text(message, 15, Ui.INK, true), ui.size(0, Ui.WRAP, 1, 14, 0));
        pill.addView(ui.button(texts.getString(R.string.undo), Ui.TINT, 0, Ui.SOFT, v -> actions.undo()));
        if (show(pill, 330)) hideAfter(4000, actions::forget);
    }

    void say(String message, int color) {
        LinearLayout pill = pill();
        TextView text = ui.text(message, 15, color, true);
        text.setGravity(Gravity.CENTER);
        text.setMinHeight(ui.dp(36)); // uzun yazı ikinci satıra geçebilir
        pill.addView(text, ui.size(0, Ui.WRAP, 1, 8, 0));
        if (show(pill, 230)) hideAfter(1500, () -> {});
    }

    void hide() {
        if (tick != null) handler.removeCallbacks(tick);
        tick = null;
        if (shown != null) {
            try { windows.removeViewImmediate(shown); } catch (IllegalArgumentException e) { /* zaten kalkmış */ }
        }
        shown = null;
    }

    private boolean ready() { return SystemClock.uptimeMillis() - shownAt > GUARD; }

    private LinearLayout pill() {
        LinearLayout pill = ui.row();
        pill.setBackground(ui.box(Ui.BG, Ui.EDGE, 32));
        pill.setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7));
        return pill;
    }

    private void countDown(long total, TextView left, ProgressBar bar) {
        // Animasyon kullanılmaz: telefonda animasyonlar kapalıysa süre anında dolardı.
        if (tick != null) handler.removeCallbacks(tick);
        long end = SystemClock.uptimeMillis() + total;
        tick = new Runnable() {
            @Override public void run() {
                long rest = end - SystemClock.uptimeMillis();
                if (rest <= 0) {
                    actions.keep();
                    return;
                }
                left.setText(texts.getString(R.string.seconds, (rest + 999) / 1000));
                bar.setProgress((int) (rest * 1000 / total));
                handler.postDelayed(this, TICK);
            }
        };
        tick.run();
    }

    private void hideAfter(int millis, Runnable then) {
        tick = () -> {
            hide();
            then.run();
        };
        handler.postDelayed(tick, patience(millis));
    }

    /** Telefonun erişilebilirlik ayarında "işlem süresi" uzatılmışsa ona uyar, yoksa süre aynı kalır. */
    private int patience(int millis) {
        return context.getSystemService(AccessibilityManager.class).getRecommendedTimeoutMillis(
            millis, AccessibilityManager.FLAG_CONTENT_TEXT | AccessibilityManager.FLAG_CONTENT_CONTROLS);
    }

    private boolean show(View view, int width) {
        hide();
        WindowMetrics metrics = windows.getCurrentWindowMetrics();
        Rect bounds = metrics.getBounds();
        int top = metrics.getWindowInsets().getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            Math.min(ui.dp(width), bounds.width() - ui.dp(16)), Ui.WRAP,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT);
        int[] sides = {Gravity.LEFT, Gravity.CENTER_HORIZONTAL, Gravity.RIGHT};
        params.gravity = Gravity.TOP | sides[store.place()];
        params.x = store.place() == 1 ? 0 : ui.dp(8);
        params.y = top + ui.dp(4);
        params.setFitInsetsTypes(0); // yeri biz hesaplıyoruz
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        params.setTitle(texts.getString(R.string.island_window));
        try {
            windows.addView(view, params);
        } catch (RuntimeException e) {
            return false; // üstte gösterme izni geri alınmış
        }
        // Haber veren küçük adanın yazısı ilk parçasıdır.
        if (view.getAccessibilityPaneTitle() == null) view.setAccessibilityPaneTitle(((TextView) ((LinearLayout) view).getChildAt(0)).getText());
        shown = view;
        sure = false;
        shownAt = SystemClock.uptimeMillis();
        return true;
    }
}
