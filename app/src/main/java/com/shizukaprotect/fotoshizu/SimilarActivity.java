// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Birbirine çok benzeyen fotoğrafları yan yana gösterir ve hangisinin kalacağını sorar. Hiçbiri baştan
 * silinecek diye işaretli gelmez: kalacak olan seçilmeden diğerleri ayrılamaz.
 */
public final class SimilarActivity extends TidyActivity {
    private static final int PREVIEW = 480;

    private final Twins twins = new Twins();
    /** Ekrandaki gruptan kalsın diye seçilenler. */
    private final Set<Long> picked = new HashSet<>();
    private Set<Long> seen;
    private boolean ready;
    private TextView progress;
    /** Kullanıcı aramanın bitmesini beklemeden bulunanlara bakmak istedi. */
    private volatile boolean enough;
    /** Ekrandaki grubun sırası; geride kalan grubun önizlemeleri boşuna hazırlanmasın. */
    private volatile int shown;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        seen = store.compared();
        search();
    }

    @Override Basket basket() { return twins; }

    private void search() {
        ready = enough = false;
        draw();
        background.execute(() -> {
            List<Sieve.Item> items = Gallery.items(this);
            // Aynı uygulamanın ekran görüntüleri içerikleri farklıyken de benzer görünür.
            items.removeIf(item -> item.folder.toLowerCase(Locale.ROOT).contains("screenshot"));
            items.sort(Comparator.comparingLong((Sieve.Item item) -> item.when).reversed());
            Looks looks = new Looks(this);
            Map<Long, Look> found = new HashMap<>();
            for (int i = 0; i < items.size() && !enough && !Thread.interrupted(); i++) {
                Look look = looks.of(items.get(i));
                if (look != null) found.put(items.get(i).id, look);
                if (i % 25 == 0) progress(i, items.size());
            }
            looks.save(items);
            List<List<Sieve.Item>> groups = Twins.group(items, found);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                twins.fill(groups, seen);
                ready = true;
                draw();
            });
        });
    }

    private void progress(int done, int all) {
        runOnUiThread(() -> { if (!ready && progress != null) progress.setText(getString(R.string.similar_progress, done, all)); });
    }

    @Override void draw() {
        shown++;
        picked.clear();
        root.removeAllViews();
        int left = twins.left();
        root.addView(header(getString(R.string.similar_title), ready && left > 0 ? getResources().getQuantityString(R.plurals.similar_left, left, left) : null));
        root.addView(ui.line());
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(16));
        root.addView(body, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        List<Sieve.Item> group = ready ? twins.current() : null;
        if (group != null) group(body, group);
        else rest(body);
        if (ready) decided(body);
    }

    private void group(LinearLayout body, List<Sieve.Item> group) {
        body.addView(ui.label(getResources().getQuantityString(R.plurals.similar_ask, group.size(), group.size()), getString(R.string.similar_ask_note)));
        Button drop = ui.button(getString(R.string.similar_pick), Ui.PANEL, Ui.EDGE, Ui.BAD, v -> choose(new HashSet<>(picked)));
        drop.setEnabled(false);
        drop.setAlpha(0.5f);

        LinearLayout grid = ui.column();
        Sieve.Item largest = Twins.largest(group);
        LinearLayout row = null;
        for (int i = 0; i < group.size(); i++) {
            if (i % 2 == 0) {
                row = ui.row();
                row.setGravity(Gravity.TOP);
                grid.addView(row, ui.size(Ui.FILL, Ui.WRAP, 0, 0, i == 0 ? 0 : 10));
            }
            row.addView(cell(group.get(i), group.get(i) == largest, group.size(), drop), ui.size(0, Ui.WRAP, 1, i % 2 == 0 ? 0 : 10, 0));
        }
        if (group.size() % 2 == 1) row.addView(new View(this), ui.size(0, 1, 1, 10, 0));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);
        body.addView(scroll, ui.size(Ui.FILL, 0, 1, 0, 12));

        LinearLayout buttons = ui.row();
        buttons.addView(drop, ui.size(0, ui.dp(56), 1, 0, 0));
        Set<Long> all = new HashSet<>();
        for (Sieve.Item item : group) all.add(item.id);
        buttons.addView(ui.button(getString(R.string.similar_keep_all), Ui.ACCENT, 0, Ui.ON_ACCENT, v -> choose(all)), ui.size(0, ui.dp(56), 1, 10, 0));
        body.addView(buttons, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 12));
    }

    private View cell(Sieve.Item item, boolean largest, int of, Button drop) {
        LinearLayout cell = ui.panel(0);
        ImageView picture = ui.cover(0, 0);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setBackgroundColor(Ui.WELL);
        cell.addView(picture, new LinearLayout.LayoutParams(Ui.FILL, ui.dp(180)));
        String when = DateUtils.formatDateTime(this, item.when, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_ALL);
        String size = Formatter.formatShortFileSize(this, item.bytes);
        LinearLayout label = ui.label(largest ? getString(R.string.similar_largest, size) : size, when + " · " + item.folder);
        TextView mark = ui.text(getString(R.string.similar_stays), 14, Ui.GOOD, true);
        mark.setGravity(Gravity.CENTER_VERTICAL);
        mark.setVisibility(View.INVISIBLE);
        label.addView(mark);
        label.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(10));
        cell.addView(label);
        cell.setFocusable(true);
        cell.setContentDescription(item.folder + ", " + when + ", " + size);
        cell.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(CheckBox.class.getName());
                info.setCheckable(true);
                info.setChecked(picked.contains(item.id));
            }
        });
        cell.setOnClickListener(v -> {
            if (!picked.remove(item.id)) picked.add(item.id);
            boolean stays = picked.contains(item.id);
            cell.setBackground(ui.box(stays ? Ui.TINT : Ui.PANEL, stays ? Ui.ACCENT : Ui.LINE, 18));
            mark.setVisibility(stays ? View.VISIBLE : View.INVISIBLE);
            int others = of - picked.size();
            boolean can = !picked.isEmpty() && others > 0;
            drop.setEnabled(can);
            drop.setAlpha(can ? 1 : 0.5f);
            drop.setText(can ? getResources().getQuantityString(R.plurals.similar_drop, others, others) : getString(R.string.similar_pick));
        });
        int turn = shown;
        background.execute(() -> {
            if (turn != shown) return;
            Bitmap bitmap = Gallery.thumbnail(this, item.id, PREVIEW);
            runOnUiThread(() -> Ui.show(picture, bitmap));
        });
        return cell;
    }

    private void choose(Set<Long> keep) {
        if (twins.current() == null || keep.isEmpty()) return;
        twins.choose(keep, seen);
        store.compared(seen);
        draw();
    }

    @Override void takeBack() {
        twins.undo(seen);
        store.compared(seen);
        draw();
    }

    /** Aranırken ya da sorulacak grup kalmayınca görünen yazı. */
    private void rest(LinearLayout body) {
        LinearLayout panel = ui.panel(18);
        progress = null;
        if (!ready) {
            panel.addView(ui.label(getString(R.string.similar_searching), getString(R.string.similar_searching_note)));
            panel.addView(progress = ui.text("", 14, Ui.SOFT, true), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
            panel.addView(ui.button(getString(R.string.similar_enough), 0, Ui.EDGE, Ui.INK, v -> enough = true), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        } else {
            panel.addView(ui.label(getString(R.string.similar_done), getString(R.string.similar_done_note)));
            if (!seen.isEmpty()) panel.addView(ui.button(getString(R.string.similar_again), 0, Ui.EDGE, Ui.INK, v -> {
                seen.clear();
                store.compared(seen);
                search();
            }), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        }
        body.addView(panel, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 12));
        body.addView(new View(this), new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
    }
}
