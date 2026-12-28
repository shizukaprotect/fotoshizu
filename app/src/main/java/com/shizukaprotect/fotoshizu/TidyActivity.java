// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.Formatter;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fotoğraf ayıklayan ekranların ortak yanı. "Sil" yalnızca ayırır: ayrılanlar, kullanıcı alttaki düğmeye
 * dokununca topluca çöp kutusuna taşınır. Ekran kapanırsa ayrılanlar galeride kalır.
 */
abstract class TidyActivity extends Activity {
    /** Android'in tek istekte kabul ettiği en çok fotoğraf. */
    private static final int REQUEST_LIMIT = 2000;

    final ExecutorService background = Executors.newSingleThreadExecutor();
    Ui ui;
    Store store;
    LinearLayout root;
    private long[] asked = {};
    private boolean leaving;

    abstract Basket basket();

    /** Ekranı baştan çizer. */
    abstract void draw();

    /** Son kararı geri alır; yalnızca basket().canUndo() iken çağrılır. */
    abstract void takeBack();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        store = new Store(this);
        root = ui.column();
        root.setBackgroundColor(Ui.BG);
        setContentView(root);
    }

    @Override protected void onDestroy() {
        background.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (basket().count() == 0) {
            super.onBackPressed();
            return;
        }
        int count = basket().count();
        new AlertDialog.Builder(this)
            .setTitle(getResources().getQuantityString(R.plurals.clean_leave, count, count))
            .setMessage(getString(R.string.clean_leave_note))
            .setPositiveButton(getString(R.string.clean_move_short), (dialog, which) -> {
                leaving = true;
                move();
            })
            .setNegativeButton(getString(R.string.clean_leave_yes), (dialog, which) -> finish())
            .setNeutralButton(getString(R.string.cancel), null)
            .show();
    }

    LinearLayout header(String title, String side) {
        LinearLayout header = ui.row();
        header.setBackgroundColor(Ui.PANEL);
        header.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        header.addView(ui.text(title, 19, Ui.INK, true), ui.size(0, Ui.WRAP, 1, 0, 0));
        if (side != null) header.addView(ui.text(side, 14, Ui.MUTED, true));
        return header;
    }

    /** Geri al ve çöp kutusuna taşı. Yerleri hep dolu durur ki ilk karardan sonra düğmeler kaymasın. */
    void decided(LinearLayout body) {
        int count = basket().count();
        LinearLayout row = ui.row();
        Button undo = ui.button(getString(R.string.undo), 0, Ui.EDGE, Ui.INK, v -> { if (basket().canUndo()) takeBack(); });
        undo.setVisibility(basket().canUndo() ? View.VISIBLE : View.INVISIBLE);
        row.addView(undo, ui.size(Ui.WRAP, ui.dp(52), 0, 0, 0));
        String size = Formatter.formatShortFileSize(this, basket().bytes());
        Button move = ui.button(count == 0 ? "" : getResources().getQuantityString(R.plurals.clean_move, count, count, size), Ui.TINT, Ui.ACCENT, Ui.SOFT, v -> move());
        move.setVisibility(count == 0 ? View.INVISIBLE : View.VISIBLE);
        row.addView(move, ui.size(0, ui.dp(52), 1, 10, 0));
        body.addView(row, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
    }

    private void move() {
        asked = basket().ids(REQUEST_LIMIT);
        try {
            List<Uri> uris = new ArrayList<>();
            for (long id : asked) uris.add(Photo.uri(id));
            PendingIntent request = MediaStore.createTrashRequest(getContentResolver(), uris, true);
            startIntentSenderForResult(request.getIntentSender(), 1, null, 0, 0, 0);
        } catch (Exception e) {
            leaving = false;
            Toast.makeText(this, getString(R.string.clean_failed), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK) { // onaylanmadı: ayrılanlar olduğu gibi durur
            leaving = false;
            return;
        }
        long[] ids = asked;
        background.execute(() -> {
            // Android, bazı fotoğrafları taşıyamasa da isteği başarılı bildirir. Sonuca galeriden bakılır.
            Set<Long> found = Gallery.found(this, ids, true);
            Set<Long> moved = new HashSet<>();
            for (long id : ids) if (found == null || found.contains(id)) moved.add(id);
            runOnUiThread(() -> { if (!isDestroyed()) moved(ids.length, moved); });
        });
    }

    private void moved(int count, Set<Long> done) {
        basket().moved(done);
        int failed = count - done.size();
        String text = failed > 0 ? getResources().getQuantityString(R.plurals.not_deleted, failed, failed)
            : count == 1 ? getString(R.string.trashed) : getResources().getQuantityString(R.plurals.trashed_many, count, count);
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
        if (leaving && basket().count() == 0) finish();
        leaving = false;
        draw();
    }
}
