// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.app.Activity;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fotoğrafların gizli bilgilerden arındırılmış kopyalarını paylaşır. Asıllarına dokunmaz. */
public final class ShareActivity extends Activity {
    static final int MOST = 100;
    private static final int BIGGEST = 150_000_000;
    /** Yeniden kaydedilen görselde en çok piksel; daha büyüğü belleğe sığmayabilir. */
    private static final double PIXELS = 24_000_000;

    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private final Set<Strip.Found> found = EnumSet.noneOf(Strip.Found.class);
    private final ArrayList<Uri> ready = new ArrayList<>();
    private Ui ui;
    private LinearLayout root;
    private int total, looked, failed, redrawn;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        root = ui.column();
        root.setBackgroundColor(Ui.BG);
        setContentView(root);
        String action = getIntent().getAction();
        if (Intent.ACTION_SEND.equals(action) || Intent.ACTION_SEND_MULTIPLE.equals(action)) start(sent(getIntent()));
        else if (saved == null) pick();
        draw();
    }

    @Override protected void onDestroy() {
        background.shutdownNow();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private static List<Uri> sent(Intent intent) {
        List<Uri> uris = new ArrayList<>();
        try {
            if (Intent.ACTION_SEND.equals(intent.getAction())) uris.add(intent.getParcelableExtra(Intent.EXTRA_STREAM));
            else {
                List<Uri> many = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (many != null) uris.addAll(many);
            }
        } catch (RuntimeException e) { // başka uygulamanın gönderdiği bozuk istek
            uris.clear();
        }
        return uris;
    }

    private void pick() {
        Intent intent;
        if (Build.VERSION.SDK_INT >= 33) {
            intent = new Intent(MediaStore.ACTION_PICK_IMAGES).putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, Math.min(MOST, MediaStore.getPickImagesMaxLimit()));
        } else {
            intent = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }
        try {
            startActivityForResult(intent.setType("image/*"), 1);
        } catch (RuntimeException e) {
            Toast.makeText(this, getString(R.string.share_no_picker), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 1) return;
        List<Uri> uris = new ArrayList<>();
        if (result == RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
            else uris.add(data.getData());
        }
        if (uris.isEmpty()) finish();
        else start(uris);
    }

    private void start(List<Uri> uris) {
        // Yalnızca content: başka uygulama file: ile bu uygulamanın kendi dosyasını gösteremesin.
        uris.removeIf(uri -> uri == null || !"content".equals(uri.getScheme()));
        List<Uri> some = new ArrayList<>(uris.subList(0, Math.min(MOST, uris.size())));
        total = uris.size();
        failed = total - some.size();
        looked = failed;
        draw();
        background.execute(() -> {
            File folder = Copies.folder(this);
            for (int i = 0; i < some.size(); i++) {
                Copy copy = copy(some.get(i), folder, i + 1);
                runOnUiThread(() -> add(copy));
            }
        });
    }

    private void add(Copy copy) {
        if (isDestroyed()) return;
        looked++;
        if (copy == null) failed++;
        else {
            ready.add(copy.uri);
            found.addAll(copy.found);
            if (copy.redrawn) redrawn++;
        }
        draw();
        // Temizlenemeyen varsa önce kullanıcı görsün.
        if (looked == total && failed == 0) share();
    }

    private static final class Copy {
        final Uri uri;
        final Set<Strip.Found> found;
        final boolean redrawn;

        Copy(Uri uri, Set<Strip.Found> found, boolean redrawn) {
            this.uri = uri;
            this.found = found;
            this.redrawn = redrawn;
        }
    }

    /** Temiz kopya; yapılamadıysa null. Temiz olduğu söylenemeyen bir dosya hiçbir zaman paylaşılmaz. */
    private Copy copy(Uri source, File folder, int number) {
        File file = null;
        try {
            byte[] bytes = read(source);
            ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length);
            Set<Strip.Found> found;
            boolean redrawn = false;
            try {
                found = Strip.clean(bytes, out);
            } catch (Strip.Unreadable e) { // HEIC, AVIF gibi biçimler ya da bozuk dosya
                bytes = redraw(bytes);
                out.reset();
                Strip.clean(bytes, out);
                found = EnumSet.noneOf(Strip.Found.class);
                redrawn = true;
            }
            // Dosya adı da çekim gününü söyler; bu yüzden yenisi verilir.
            file = new File(folder, "foto-" + number + "." + Strip.kind(bytes));
            try (OutputStream to = new FileOutputStream(file)) {
                out.writeTo(to);
            }
            return new Copy(Copies.uri(this, file), found, redrawn);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            if (file != null) file.delete();
            return null;
        }
    }

    private byte[] read(Uri source) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(source)) {
            if (in == null) throw new IOException("açılamadı");
            byte[] bytes = in.readNBytes(BIGGEST + 1);
            if (bytes.length > BIGGEST) throw new IOException("çok büyük");
            return bytes;
        }
    }

    /** Görseli çözüp yalnızca piksellerini yeniden kaydeder. */
    private static byte[] redraw(byte[] bytes) throws IOException {
        Bitmap picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), (decoder, info, source) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int width = info.getSize().getWidth(), height = info.getSize().getHeight();
            double scale = Math.sqrt(PIXELS / ((double) width * height));
            if (scale < 1) decoder.setTargetSize(Math.max(1, (int) (width * scale)), Math.max(1, (int) (height * scale)));
        });
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean done = picture.compress(picture.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 95, out);
        picture.recycle();
        if (!done) throw new IOException("kaydedilemedi");
        return out.toByteArray();
    }

    private void share() {
        if (ready.isEmpty()) return;
        String type = getContentResolver().getType(ready.get(0));
        for (Uri uri : ready) if (type == null || !type.equals(getContentResolver().getType(uri))) type = "image/*";
        Intent send = new Intent(ready.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE).setType(type);
        if (ready.size() == 1) send.putExtra(Intent.EXTRA_STREAM, ready.get(0));
        else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, ready);
        ClipData clip = ClipData.newRawUri(null, ready.get(0)); // okuma izni buradaki adreslere verilir
        for (Uri uri : ready.subList(1, ready.size())) clip.addItem(new ClipData.Item(uri));
        send.setClipData(clip);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, getString(R.string.share_title));
        chooser.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new ComponentName[] {new ComponentName(this, ShareActivity.class)});
        startActivity(chooser);
    }

    private void draw() {
        root.removeAllViews();
        LinearLayout header = ui.row();
        header.setBackgroundColor(Ui.PANEL);
        header.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        header.addView(ui.text(getString(R.string.share_title), 19, Ui.INK, true));
        root.addView(header);
        root.addView(ui.line());
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));

        LinearLayout panel = ui.panel(18);
        body.addView(panel);
        if (looked < total) {
            panel.addView(ui.label(getString(R.string.share_working), getString(R.string.share_progress, looked, total)));
            return;
        }
        int count = ready.size();
        panel.addView(ui.text(count == 0 ? getString(R.string.share_nothing) : getResources().getQuantityString(R.plurals.share_ready, count, count), 20, Ui.INK, true));
        if (count > 0) {
            panel.addView(ui.text(removed(), 16, Ui.INK, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 8));
            if (redrawn > 0) panel.addView(ui.text(getResources().getQuantityString(R.plurals.share_redrawn, redrawn, redrawn), 14, Ui.MUTED, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 8));
            panel.addView(ui.text(getString(R.string.share_note), 14, Ui.MUTED, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 8));
        }
        if (failed > 0) panel.addView(ui.text(getResources().getQuantityString(R.plurals.share_failed, failed, failed), 16, Ui.BAD, false), ui.size(Ui.FILL, Ui.WRAP, 0, 0, 10));
        if (count > 0) panel.addView(ui.button(getString(R.string.share_send), Ui.ACCENT, 0, Ui.ON_ACCENT, v -> share()), ui.size(Ui.FILL, ui.dp(54), 0, 0, 16));
        panel.addView(ui.button(getString(R.string.share_close), 0, Ui.EDGE, Ui.INK, v -> finish()), ui.size(Ui.FILL, ui.dp(48), 0, 0, 10));
    }

    private String removed() {
        int[] names = {R.string.share_place, R.string.share_device, R.string.share_date, R.string.share_attached, R.string.share_other};
        StringBuilder list = new StringBuilder();
        for (Strip.Found one : found) list.append(list.length() == 0 ? "" : ", ").append(getString(names[one.ordinal()]));
        if (list.length() == 0) return getString(redrawn > 0 ? R.string.share_all_gone : R.string.share_clean_already);
        return getString(R.string.share_removed, list);
    }
}
