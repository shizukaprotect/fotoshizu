// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Galeride birikmiş fotoğrafları tek tek sorar. */
public final class CleanActivity extends TidyActivity {
    private static final int PREVIEW = 1080;

    private final Sieve sieve = new Sieve();
    private Set<Long> kept;
    private boolean ready;
    /** Ekrandaki fotoğraf; arka plandaki iş parçacığı da okur. */
    private volatile long shown;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        kept = store.kept();
        fill();
    }

    @Override Basket basket() { return sieve; }

    private void fill() {
        ready = false;
        draw();
        int order = store.order();
        background.execute(() -> {
            List<Sieve.Item> items = Gallery.items(this);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                sieve.fill(items, kept, order, new Random());
                ready = true;
                draw();
            });
        });
    }

    @Override void draw() {
        root.removeAllViews();
        int left = sieve.left();
        root.addView(header(getString(R.string.clean_title), ready && left > 0 ? getResources().getQuantityString(R.plurals.clean_left, left, left) : null));
        root.addView(ui.line());

        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(16));
        root.addView(body, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        body.addView(orders());
        Sieve.Item item = ready ? sieve.current() : null;
        if (item != null) card(body, item);
        else rest(body);
        if (ready) decided(body);
    }

    private View orders() {
        LinearLayout row = ui.row();
        String[] names = {getString(R.string.clean_mixed), getString(R.string.clean_oldest), getString(R.string.clean_largest)};
        for (int i = 0; i < names.length; i++) {
            int target = i;
            boolean here = store.order() == i;
            Button button = ui.button(names[i], here ? Ui.TINT : Ui.WELL, here ? Ui.ACCENT : Ui.LINE, here ? Ui.SOFT : Ui.MUTED, v -> {
                if (store.order() == target) return;
                store.order(target);
                fill();
            });
            button.setTextSize(14);
            button.setPadding(ui.dp(6), 0, ui.dp(6), 0);
            Ui.choice(button, here);
            row.addView(button, ui.size(0, ui.dp(48), 1, i == 0 ? 0 : 6, 0));
        }
        return row;
    }

    private void card(LinearLayout body, Sieve.Item item) {
        shown = item.id;
        LinearLayout card = ui.panel(0);
        ImageView picture = ui.cover(0, 0);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setBackgroundColor(Ui.WELL);
        String when = DateUtils.formatDateTime(this, item.when, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR);
        picture.setContentDescription(item.folder + ", " + when);
        card.addView(picture, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        LinearLayout label = ui.label(item.folder, when + " · " + Formatter.formatShortFileSize(this, item.bytes));
        label.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(12));
        card.addView(label);
        card.setOnTouchListener(new Swipe());
        body.addView(card, ui.size(Ui.FILL, 0, 1, 0, 12));

        LinearLayout buttons = ui.row();
        buttons.addView(ui.button(getString(R.string.delete), Ui.PANEL, Ui.EDGE, Ui.BAD, v -> decide(false)), ui.size(0, ui.dp(56), 1, 0, 0));
        buttons.addView(ui.button(getString(R.string.keep), Ui.ACCENT, 0, Ui.ON_ACCENT, v -> decide(true)), ui.size(0, ui.dp(56), 1, 10, 0));
        body.addView(buttons, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 12));

        background.execute(() -> {
            // Hızlı geçilen fotoğrafların önizlemesi boşuna hazırlanmasın.
            if (shown != item.id) return;
            Bitmap bitmap = Gallery.thumbnail(this, item.id, PREVIEW);
            runOnUiThread(() -> Ui.show(picture, bitmap));
        });
    }

    /** Sıra boşken ya da galeri okunurken görünen yazı. */
    private void rest(LinearLayout body) {
        LinearLayout panel = ui.panel(18);
        if (!ready) {
            panel.addView(ui.text(getString(R.string.clean_loading), 16, Ui.MUTED, false));
        } else {
            panel.addView(ui.label(getString(R.string.clean_done), getString(R.string.clean_done_note)));
            if (!kept.isEmpty()) panel.addView(ui.button(getString(R.string.clean_again), 0, Ui.EDGE, Ui.INK, v -> {
                kept.clear();
                store.kept(kept);
                fill();
            }), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        }
        body.addView(panel, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 12));
        body.addView(new View(this), new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
    }

    private void decide(boolean keep) {
        Sieve.Item item = sieve.current();
        if (item == null) return;
        if (keep) {
            sieve.keep();
            kept.add(item.id);
            store.kept(kept);
        } else {
            sieve.drop();
        }
        draw();
    }

    @Override void takeBack() {
        if (kept.remove(sieve.undo().id)) store.kept(kept);
        draw();
    }

    /** Sağa kaydırınca tutar, sola kaydırınca ayırır. Yarım kalan hareket kartı yerine döndürür. */
    private final class Swipe implements View.OnTouchListener {
        private float from;

        @Override public boolean onTouch(View card, MotionEvent event) {
            float way = event.getRawX() - from;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    from = event.getRawX();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    card.setTranslationX(way);
                    card.setAlpha(1 - Math.min(0.6f, Math.abs(way) / card.getWidth()));
                    return true;
                case MotionEvent.ACTION_UP:
                    if (Math.abs(way) > card.getWidth() / 3f) decide(way > 0);
                    else back(card);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    back(card);
                    return true;
                default:
                    return false;
            }
        }

        private void back(View card) { card.animate().translationX(0).alpha(1).setDuration(150); }
    }
}
