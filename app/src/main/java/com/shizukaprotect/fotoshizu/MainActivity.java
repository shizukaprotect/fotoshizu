// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int HOME = 0, SETTINGS = 1, ACCESS = 2;
    /** Ana sayfada gösterilen en çok çöp kutusu fotoğrafı. */
    private static final int LISTED = 30;
    /** Android'in tek istekte kabul ettiği en çok fotoğraf. */
    private static final int REQUEST_LIMIT = 2000;

    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private Ui ui;
    private Store store;
    private LinearLayout root;
    private int page;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        store = new Store(this);
        root = ui.column();
        root.setBackgroundColor(Ui.BG);
        setContentView(root);
        page = saved != null ? saved.getInt("page") : Access.ready(this) ? HOME : ACCESS;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", page);
    }

    @Override protected void onResume() {
        super.onResume();
        if (store.on() && Access.ready(this)) WatchService.start(this);
        draw(); // izinler ayarlardan değişmiş olabilir
    }

    @Override protected void onDestroy() {
        background.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (page == HOME || !Access.ready(this)) super.onBackPressed();
        else go(page == ACCESS ? SETTINGS : HOME);
    }

    private void go(int next) {
        page = next;
        draw();
    }

    private boolean watching() { return store.on() && Access.ready(this); }

    private void draw() {
        root.removeAllViews();
        root.addView(header());
        root.addView(ui.line());
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
        if (page == HOME) home(body);
        else if (page == SETTINGS) settings(body);
        else access(body);
        if (page != ACCESS || Access.ready(this)) {
            root.addView(ui.line());
            root.addView(tabs());
        }
    }

    private View header() {
        LinearLayout header = ui.row();
        header.setBackgroundColor(Ui.PANEL);
        header.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        ImageView icon = ui.cover(30, 9);
        icon.setImageResource(R.mipmap.ic_launcher);
        header.addView(icon);
        String[] titles = {"FotoShizu", getString(R.string.settings), getString(R.string.permissions)};
        header.addView(ui.text(titles[page], 19, Ui.INK, true), ui.size(0, Ui.WRAP, 1, 10, 0));
        boolean on = watching();
        TextView state = ui.text(getString(on ? R.string.state_on : R.string.state_off), 14, on ? Ui.GOOD : Ui.MUTED, true);
        state.setBackground(ui.box(Ui.WELL, Ui.LINE, 99));
        state.setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5));
        header.addView(state);
        return header;
    }

    private View tabs() {
        LinearLayout tabs = ui.row();
        tabs.setBackgroundColor(Ui.PANEL);
        tabs.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6));
        String[] names = {getString(R.string.photos), getString(R.string.settings)};
        for (int i = 0; i < names.length; i++) {
            int target = i;
            boolean here = page == i || (i == SETTINGS && page == ACCESS);
            Button tab = ui.button(names[i], here ? Ui.TINT : 0, here ? Ui.ACCENT : 0, here ? Ui.SOFT : Ui.MUTED, v -> go(target));
            tab.setSelected(here);
            tabs.addView(tab, ui.size(0, ui.dp(52), 1, i == 0 ? 0 : 4, 0));
        }
        return tabs;
    }

    // Ana sayfa

    private void home(LinearLayout body) {
        boolean on = watching();
        LinearLayout hero = ui.panel(18);
        ImageView shizu = new ImageView(this);
        shizu.setImageResource(on ? R.drawable.shizu : R.drawable.shizu_uyuyor);
        shizu.setContentDescription(getString(on ? R.string.shizu_awake : R.string.shizu_asleep));
        LinearLayout.LayoutParams size = ui.size(ui.dp(250), ui.dp(90), 0, 0, 0);
        size.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(shizu, size);

        LinearLayout row = ui.row();
        row.addView(ui.label(getString(on ? R.string.on_watch : R.string.shizu_asleep), getString(on ? R.string.on_watch_note : R.string.asleep_note)), ui.size(0, Ui.WRAP, 1, 0, 0));
        Switch power = ui.toggle(getString(R.string.power), on);
        power.setOnCheckedChangeListener((view, checked) -> {
            store.on(checked);
            if (!checked) WatchService.stop(this);
            else if (Access.ready(this)) WatchService.start(this);
            root.post(() -> go(checked && !Access.ready(this) ? ACCESS : HOME));
        });
        row.addView(power);
        hero.addView(row, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 14));
        body.addView(hero);

        LinearLayout clean = ui.panel(18);
        clean.addView(ui.label(getString(R.string.clean_title), getString(R.string.clean_note)));
        clean.addView(ui.button(getString(R.string.clean_start), Ui.TINT, Ui.ACCENT, Ui.SOFT, v -> {
            if (Access.photos(this)) startActivity(new Intent(this, CleanActivity.class));
            else go(ACCESS);
        }), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        clean.addView(ui.button(getString(R.string.similar_start), 0, Ui.EDGE, Ui.INK, v -> {
            if (Access.photos(this)) startActivity(new Intent(this, SimilarActivity.class));
            else go(ACCESS);
        }), ui.size(Ui.FILL, ui.dp(48), 0, 0, 10));
        body.addView(clean, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 14));

        LinearLayout share = ui.panel(18);
        share.addView(ui.label(getString(R.string.share_title), getString(R.string.share_about)));
        share.addView(ui.button(getString(R.string.share_pick), Ui.TINT, Ui.ACCENT, Ui.SOFT, v ->
            startActivity(new Intent(this, ShareActivity.class))), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        body.addView(share, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 14));

        LinearLayout head = ui.row();
        head.setMinimumHeight(ui.dp(48)); // düğme sonradan gelince liste kaymasın
        head.addView(ui.text(getString(R.string.in_trash), 15, Ui.MUTED, true), ui.size(0, Ui.WRAP, 1, 0, 0));
        Button empty = ui.button(getString(R.string.empty_trash), 0, Ui.EDGE, Ui.BAD, v -> emptyTrash());
        empty.setContentDescription(getString(R.string.empty_trash_long));
        empty.setVisibility(View.GONE);
        head.addView(empty, ui.size(Ui.WRAP, ui.dp(48), 0, 10, 0));
        body.addView(head, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 14));
        LinearLayout list = ui.panel(0);
        body.addView(list, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
        background.execute(() -> {
            List<Photo> photos = Gallery.trashed(this, LISTED + 1); // fazladan biri: gösterilmeyen var mı
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!photos.isEmpty()) empty.setVisibility(View.VISIBLE);
                trash(list, photos);
            });
        });
    }

    private void trash(LinearLayout list, List<Photo> photos) {
        boolean more = photos.size() > LISTED;
        for (Photo photo : more ? photos.subList(0, LISTED) : photos) {
            LinearLayout row = ui.row();
            row.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
            ImageView cover = ui.cover(56, 10);
            row.addView(cover);
            CharSequence when = DateUtils.getRelativeDateTimeString(this, photo.added * 1000, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0);
            Button restore = ui.button(getString(R.string.restore), 0, Ui.EDGE, Ui.INK, v ->
                startActivity(TrashActivity.intent(this, new long[] {photo.id}, false)));
            Button delete = ui.button(getString(R.string.delete), 0, Ui.EDGE, Ui.BAD, v -> confirmDelete(List.of(photo), false));
            // Listedeki düğmelerin hepsi aynı okunmasın.
            restore.setContentDescription(getString(R.string.restore_which, photo.folder, when));
            delete.setContentDescription(getString(R.string.delete_which, photo.folder, when));
            LinearLayout buttons = ui.row();
            buttons.addView(restore, ui.size(0, ui.dp(48), 1, 0, 0));
            buttons.addView(delete, ui.size(0, ui.dp(48), 1, 8, 0));
            LinearLayout side = ui.label(photo.folder, timeLeft(photo));
            side.addView(buttons, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 8));
            row.addView(side, ui.size(0, Ui.WRAP, 1, 14, 0));
            list.addView(row);
            list.addView(ui.line());
            background.execute(() -> {
                Bitmap bitmap = Gallery.thumbnail(this, photo.id, 192);
                runOnUiThread(() -> Ui.show(cover, bitmap));
            });
        }
        String text = getString(photos.isEmpty() ? R.string.trash_empty : R.string.trash_note);
        if (more) text = getResources().getQuantityString(R.plurals.trash_more, LISTED, LISTED) + "\n" + text;
        TextView note = ui.text(text, 14, Ui.MUTED, false);
        note.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        list.addView(note);
    }

    /** Çöp kutusunda tek başına bir tarih, silinme günü sanılır; bu yüzden kalan süre yazılır. */
    private String timeLeft(Photo photo) {
        if (photo.expires == 0) return "";
        long day = DateUtils.DAY_IN_MILLIS / 1000;
        long rest = photo.expires - System.currentTimeMillis() / 1000;
        if (rest <= 0) return getString(R.string.trash_soon);
        int days = (int) ((rest + day - 1) / day);
        return getResources().getQuantityString(R.plurals.trash_days, days, days);
    }

    private void emptyTrash() {
        background.execute(() -> {
            // Listede görünmeyenler de sayılsın diye çöp kutusuna yeniden bakılır.
            List<Photo> photos = Gallery.trashed(this, REQUEST_LIMIT);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (photos.isEmpty()) draw();
                else confirmDelete(photos, true);
            });
        });
    }

    /** Medya yönetimi izni varken Android kalıcı silmede de onay istemez; bu yüzden burada hep sorulur. */
    private void confirmDelete(List<Photo> photos, boolean all) {
        int count = photos.size();
        new AlertDialog.Builder(this)
            .setTitle(count == 1 ? getString(R.string.delete_forever_one) : getResources().getQuantityString(R.plurals.delete_forever, count, count))
            .setMessage(getString(all ? R.string.delete_forever_all_note : R.string.delete_forever_note))
            .setPositiveButton(getString(R.string.delete_forever_yes), (dialog, which) -> deleteForever(photos))
            .setNegativeButton(getString(R.string.cancel), null)
            .show();
    }

    private void deleteForever(List<Photo> photos) {
        try {
            List<Uri> uris = new ArrayList<>();
            for (Photo photo : photos) uris.add(Photo.uri(photo.id));
            PendingIntent request = MediaStore.createDeleteRequest(getContentResolver(), uris);
            // Bitince onResume listeyi yeniler; silinmeyen kaldıysa listede görünür.
            startIntentSenderForResult(request.getIntentSender(), 3, null, 0, 0, 0);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.delete_failed), Toast.LENGTH_LONG).show();
            draw();
        }
    }

    // Ayarlar

    private void settings(LinearLayout body) {
        body.addView(time());
        body.addView(source(), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 16));
        body.addView(place(), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 16));
        Button access = ui.button(getString(R.string.access_button), Ui.PANEL, Ui.EDGE, Ui.INK, v -> go(ACCESS));
        body.addView(access, ui.size(Ui.FILL, ui.dp(56), 0, 0, 16));
    }

    private View time() {
        LinearLayout panel = ui.panel(18);
        LinearLayout head = ui.row();
        head.addView(ui.text(getString(R.string.wait_time), 17, Ui.INK, true), ui.size(0, Ui.WRAP, 1, 0, 0));
        TextView value = ui.text("", 22, Ui.SOFT, true);
        head.addView(value);
        panel.addView(head);

        SeekBar bar = new SeekBar(this);
        bar.setContentDescription(getString(R.string.wait_time_seconds));
        bar.setMin(2);
        bar.setMax(30);
        bar.setProgress(store.seconds());
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.ACCENT));
        panel.addView(bar, ui.size(Ui.FILL, ui.dp(48), 0, 0, 4));

        Runnable refresh = () -> {
            value.setText(store.forever() ? getString(R.string.no_limit) : getString(R.string.seconds, store.seconds()));
            bar.setEnabled(!store.forever());
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar view, int progress, boolean user) {
                if (user) store.seconds(progress);
                refresh.run();
            }
            @Override public void onStartTrackingTouch(SeekBar view) {}
            @Override public void onStopTrackingTouch(SeekBar view) {}
        });

        LinearLayout row = ui.row();
        row.addView(ui.text(getString(R.string.wait_forever), 16, Ui.INK, false), ui.size(0, Ui.WRAP, 1, 0, 0));
        Switch forever = ui.toggle(getString(R.string.wait_forever), store.forever());
        forever.setOnCheckedChangeListener((view, checked) -> {
            store.forever(checked);
            refresh.run();
        });
        row.addView(forever);
        panel.addView(row);
        refresh.run();
        return panel;
    }

    private View source() {
        LinearLayout panel = ui.panel(18);
        panel.addView(ui.text(getString(R.string.source_title), 17, Ui.INK, true));
        String[][] choices = {
            {Store.ALL, getString(R.string.source_all), getString(R.string.source_all_note)},
            {Store.CAMERA, getString(R.string.source_camera), getString(R.string.source_camera_note)},
            {Store.FOLDERS, getString(R.string.source_folders), getString(R.string.source_folders_note)}
        };
        for (String[] choice : choices) {
            boolean picked = store.source().equals(choice[0]);
            LinearLayout option = ui.label(choice[1], choice[2]);
            option.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
            option.setBackground(ui.press(ui.box(picked ? Ui.TINT : Ui.PANEL, picked ? Ui.ACCENT : Ui.EDGE, 12), 12));
            Ui.choice(option, picked);
            option.setOnClickListener(v -> {
                store.source(choice[0]);
                draw();
                if (choice[0].equals(Store.FOLDERS)) folders();
            });
            panel.addView(option, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
        }
        return panel;
    }

    private void folders() {
        background.execute(() -> {
            Map<String, String> folders = Gallery.folders(this);
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) folders(folders); });
        });
    }

    private void folders(Map<String, String> folders) {
        if (folders.isEmpty()) {
            Toast.makeText(this, getString(R.string.no_folders), Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> ids = new ArrayList<>(folders.keySet());
        Set<String> muted = store.muted();
        boolean[] open = new boolean[ids.size()];
        for (int i = 0; i < open.length; i++) open[i] = !muted.contains(ids.get(i));
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.folders_title))
            .setMultiChoiceItems(folders.values().toArray(new String[0]), open, (dialog, which, checked) -> {
                if (checked) muted.remove(ids.get(which)); else muted.add(ids.get(which));
            })
            .setPositiveButton(getString(R.string.save), (dialog, which) -> store.muted(muted))
            .setNegativeButton(getString(R.string.cancel), null)
            .show();
    }

    private View place() {
        LinearLayout panel = ui.panel(18);
        panel.addView(ui.text(getString(R.string.place_title), 17, Ui.INK, true));
        LinearLayout row = ui.row();
        String[] names = {getString(R.string.left), getString(R.string.center), getString(R.string.right)};
        for (int i = 0; i < names.length; i++) {
            int target = i;
            boolean here = store.place() == i;
            Button button = ui.button(names[i], here ? Ui.ACCENT : Ui.WELL, here ? 0 : Ui.LINE, here ? Ui.ON_ACCENT : Ui.MUTED, v -> {
                store.place(target);
                draw();
            });
            Ui.choice(button, here);
            row.addView(button, ui.size(0, ui.dp(48), 1, i == 0 ? 0 : 6, 0));
        }
        panel.addView(row, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 12));
        panel.addView(ui.text(getString(R.string.place_note), 14, Ui.MUTED, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
        return panel;
    }

    // İzinler

    private void access(LinearLayout body) {
        body.addView(ui.text(getString(R.string.access_title), 24, Ui.INK, true));
        body.addView(ui.text(getString(R.string.access_note), 16, Ui.MUTED, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 6));

        LinearLayout needed = ui.panel(0);
        permission(needed, getString(R.string.photos_permission), getString(R.string.photos_why), Access.photos(this), this::askPhotos);
        permission(needed, getString(R.string.overlay_permission), getString(R.string.overlay_why), Access.overlay(this), () -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        if (Build.VERSION.SDK_INT >= 31) {
            permission(needed, getString(R.string.media_permission), getString(R.string.media_why), Access.media(this), () -> open(Settings.ACTION_REQUEST_MANAGE_MEDIA));
        }
        if (Build.VERSION.SDK_INT >= 33) {
            permission(needed, getString(R.string.notifications_permission), getString(R.string.notifications_why), Access.notifications(this), () -> requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 2));
        }
        body.addView(needed, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 16));

        body.addView(ui.text(getString(R.string.limits_title), 15, Ui.MUTED, true), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 22));
        LinearLayout limits = ui.panel(0);
        permission(limits, getString(R.string.battery_limit), getString(R.string.battery_why), Access.battery(this), () -> open(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS));
        permission(limits, getString(R.string.unused_limit), getString(R.string.unused_why), Access.unrestricted(this), this::details);
        body.addView(limits, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));

        LinearLayout help = ui.panel(16);
        help.addView(ui.label(getString(R.string.grey_title), getString(R.string.grey_note)));
        help.addView(ui.button(getString(R.string.open_app_settings), 0, Ui.EDGE, Ui.INK, v -> details()), ui.size(Ui.FILL, ui.dp(48), 0, 0, 12));
        body.addView(help, ui.size(Ui.FILL, Ui.WRAP, 0, 0, 16));

        boolean ready = Access.ready(this);
        Button start = ui.button(getString(ready ? (store.on() ? R.string.done : R.string.start_watching) : R.string.required_first), ready ? Ui.ACCENT : Ui.PANEL, ready ? 0 : Ui.LINE, ready ? Ui.ON_ACCENT : Ui.MUTED, v -> {
            store.on(true);
            WatchService.start(this);
            go(HOME);
        });
        start.setEnabled(ready);
        body.addView(start, ui.size(Ui.FILL, ui.dp(54), 0, 0, 16));
    }

    private void permission(LinearLayout list, String name, String why, boolean granted, Runnable ask) {
        if (list.getChildCount() > 0) list.addView(ui.line());
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        row.addView(ui.label(name, why), ui.size(0, Ui.WRAP, 1, 0, 0));
        if (granted) row.addView(ui.text(getString(R.string.granted), 15, Ui.GOOD, true), ui.size(Ui.WRAP, Ui.WRAP, 0, 12, 0));
        else row.addView(ui.button(getString(R.string.turn_on), Ui.TINT, Ui.ACCENT, Ui.SOFT, v -> ask.run()), ui.size(Ui.WRAP, ui.dp(48), 0, 12, 0));
        list.addView(row);
    }

    private void askPhotos() {
        List<String> names = new ArrayList<>();
        names.add(Access.photoPermission());
        if (Build.VERSION.SDK_INT >= 34) names.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        requestPermissions(names.toArray(new String[0]), 1);
    }

    @Override public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        super.onRequestPermissionsResult(request, names, results);
        if (request == 1 && names.length > 0 && !Access.photos(this)) {
            Toast.makeText(this, getString(R.string.allow_all_needed), Toast.LENGTH_LONG).show();
            // Android bir daha sormuyorsa izin yalnızca uygulama ayarlarından açılır.
            if (!shouldShowRequestPermissionRationale(Access.photoPermission())) details();
        }
        if (request == 2 && names.length > 0 && !Access.notifications(this)
            && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) details();
        draw();
    }

    private void details() { open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS); }

    private void open(String action) {
        try {
            startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException e) {
            if (!action.equals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)) details();
        }
    }
}
