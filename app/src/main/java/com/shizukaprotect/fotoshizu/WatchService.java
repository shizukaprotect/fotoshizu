// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.widget.ImageView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Galeriyi izler, yeni fotoğraf düşünce adayı açar. */
public final class WatchService extends Service implements Island.Actions {
    private static final String CHANNEL = "nobet";
    /** Bir fotoğraf galeriye düştükten en çok bu kadar saniye sonra sorulur. */
    private static final long WINDOW = 600;
    /** İzin eksik bildirimi. */
    private static final int STOPPED = 2;

    private static WatchService running;

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private Store store;
    private Island island;
    private long startedAt;
    /** Kaçıncı soru. Ada yenilendiyse eskisinin önizlemeleri boşuna yüklenmez. */
    private volatile int round;

    // Yalnızca worker'da kullanılır.
    private final Set<Long> seen = new HashSet<>();

    // Yalnızca ana iş parçacığında kullanılır.
    private final List<Photo> pending = new ArrayList<>();
    /** Ekrandaki adanın sorduğu fotoğraflar. Düğmeler ve süre yalnızca bunlara işler. */
    private List<Photo> asked = new ArrayList<>();
    private boolean oneByOne;
    /** "Geri al"ın kapsadığı fotoğraflar: teklifin süresi dolana kadar çöp kutusuna taşınanların hepsi. */
    private final Set<Long> removed = new LinkedHashSet<>();
    /** Aynı sürede silinmek istenip taşınmayanların sayısı. */
    private int stuck;

    private final Runnable scan = this::scan;
    private ContentObserver observer;
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { ask(); }
    };

    static void start(Context context) {
        try {
            context.startForegroundService(new Intent(context, WatchService.class));
        } catch (RuntimeException e) {
            // Android arka planda başlatmaya izin vermediyse uygulama açılınca yeniden denenir.
        }
    }

    static void stop(Context context) { context.stopService(new Intent(context, WatchService.class)); }

    /** TrashActivity işini bitirince çağırır. */
    static void finished(long[] ids, boolean trash, boolean ok) {
        WatchService service = running;
        if (service == null) return;
        service.worker.post(() -> {
            // Android, bazı fotoğrafları taşıyamasa da isteği başarılı bildirir. Sonuca galeriden bakılır.
            Set<Long> found = Gallery.found(service, ids, trash);
            Set<Long> done = new LinkedHashSet<>();
            for (long id : ids) if (found == null ? ok : found.contains(id)) done.add(id);
            service.main.post(() -> { if (running == service) service.result(ids.length, trash, done); });
        });
    }

    @Override public void onCreate() {
        super.onCreate();
        running = this;
        store = new Store(this);
        island = new Island(this, store, this);
        startedAt = System.currentTimeMillis() / 1000;
        startForeground(1, notification());

        thread = new HandlerThread("galeri");
        thread.start();
        worker = new Handler(thread.getLooper());
        worker.post(this::recall);
        observer = new ContentObserver(worker) {
            @Override public void onChange(boolean self) {
                // Tek fotoğraf birkaç bildirim yollar; hepsi tek taramada toplanır.
                if (!worker.hasCallbacks(scan)) worker.postDelayed(scan, 250);
            }
        };
        getContentResolver().registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer);
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        // İzin geri alınınca Android süreci kapatıp servisi yeniden başlatır; o durumda hiçbir fotoğraf görülemez.
        if (!Access.ready(this)) {
            giveUp();
            return START_NOT_STICKY;
        }
        getSystemService(NotificationManager.class).cancel(STOPPED);
        return START_STICKY;
    }

    /** Nöbetteymiş gibi görünmek yerine durur ve nedenini söyler. İzin verilip uygulama açılınca nöbet yeniden başlar. */
    private void giveUp() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        getSystemService(NotificationManager.class).notify(STOPPED, new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(Ui.ACCENT)
            .setContentTitle(getString(R.string.stopped_title))
            .setContentText(getString(R.string.stopped_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build());
        stopSelf();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        running = null;
        getContentResolver().unregisterContentObserver(observer);
        unregisterReceiver(unlocked);
        thread.quitSafely();
        main.removeCallbacksAndMessages(null);
        store.waiting(""); // nöbet kapatıldı; süreç ölürse ya da telefon kapanırsa buraya gelinmez
        island.hide();
        super.onDestroy();
    }

    /** Süreç öldüğünde ya da telefon kapandığında cevap bekleyen fotoğraflar yeniden sorulur. worker'da çalışır. */
    private void recall() {
        String ids = store.waiting();
        if (ids.isEmpty()) return;
        List<Photo> left = new ArrayList<>();
        for (Photo photo : Gallery.byIds(this, ids)) {
            if (seen.add(photo.id) && store.wants(photo)) left.add(photo);
        }
        main.post(() -> {
            if (running != this || !Access.ready(this)) return;
            pending.addAll(left);
            remember();
            ask();
        });
    }

    private void remember() {
        StringBuilder ids = new StringBuilder();
        for (Photo photo : pending) ids.append(ids.length() == 0 ? "" : ",").append(photo.id);
        store.waiting(ids.toString());
    }

    /** worker'da çalışır. */
    private void scan() {
        long since = Math.max(startedAt, System.currentTimeMillis() / 1000 - WINDOW);
        List<Photo> fresh = new ArrayList<>();
        for (Photo photo : Gallery.since(this, since)) {
            if (seen.add(photo.id) && store.wants(photo)) fresh.add(photo);
        }
        if (!fresh.isEmpty()) main.post(() -> {
            if (running != this) return;
            if (!Access.ready(this)) {
                giveUp(); // üstte gösterme izni kapatılınca süreç kapanmaz, burada fark edilir
                return;
            }
            pending.addAll(fresh);
            remember();
            ask();
        });
    }

    private void ask() {
        if (pending.isEmpty()) return;
        // Kilit ekranının üstüne çıkılamaz; kilit açılınca sorulur. Açık kalan ada yeni gelenleri
        // göstermediği için kaldırılır, yoksa kilit açılınca eski soruyla karşılaşılır.
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            asked = new ArrayList<>();
            island.hide();
            return;
        }
        asked = new ArrayList<>(oneByOne ? pending.subList(0, 1) : pending);
        List<ImageView> covers = island.ask(asked.size(), asked.size() > 1);
        if (covers == null) {
            pending.clear();
            asked = new ArrayList<>();
            oneByOne = false;
            remember();
            return;
        }
        int turn = round + 1;
        round = turn;
        for (int i = 0; i < covers.size(); i++) {
            long id = asked.get(asked.size() - 1 - i).id;
            ImageView cover = covers.get(i);
            worker.post(() -> {
                if (turn != round) return;
                Bitmap bitmap = Gallery.thumbnail(this, id, 256);
                main.post(() -> Ui.show(cover, bitmap));
            });
        }
    }

    /** Sorulan fotoğraflar karara bağlandı. */
    private List<Photo> answered() {
        List<Photo> photos = asked;
        asked = new ArrayList<>();
        pending.removeAll(photos);
        remember();
        return photos;
    }

    @Override public void remove() {
        if (asked.isEmpty()) return;
        // Ada, etkinlik başlatılana kadar ekranda kalmalı: Android 15 bunu şart koşuyor.
        open(Photo.ids(answered()), true);
        island.hide();
    }

    /** "Tut"a basıldı ya da süre doldu. */
    @Override public void keep() {
        if (asked.isEmpty()) {
            island.hide();
            return;
        }
        answered();
        if (pending.isEmpty()) finishRound(false);
        else ask();
    }

    @Override public void oneByOne() {
        oneByOne = true;
        ask();
    }

    @Override public void undo() {
        long[] ids = new long[removed.size()];
        int i = 0;
        for (long id : removed) ids[i++] = id;
        forget();
        if (ids.length > 0) open(ids, false);
        island.hide();
    }

    /** "Geri al" kullanıldı ya da süresi doldu. */
    @Override public void forget() {
        removed.clear();
        stuck = 0;
    }

    private void open(long[] ids, boolean trash) {
        try {
            startActivity(TrashActivity.intent(this, ids, trash).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        } catch (RuntimeException e) {
            finished(ids, trash, false);
        }
    }

    /** done: isteğin gerçekten yerine geldiği fotoğraflar. */
    private void result(int count, boolean trash, Set<Long> done) {
        int failed = count - done.size();
        if (trash) {
            removed.addAll(done);
            stuck += failed;
        } else {
            removed.removeAll(done); // ana sayfadan geri alınmış olabilir
        }
        if (!pending.isEmpty()) {
            ask();
            return;
        }
        if (trash) {
            finishRound(true);
            return;
        }
        oneByOne = false;
        forget(); // haber, ekrandaki "Geri al" teklifinin yerine geçer
        if (failed > 0) island.say(getResources().getQuantityString(R.plurals.not_restored, failed, failed), Ui.BAD);
        else island.say(getString(R.string.restored), Ui.GOOD);
    }

    /** Bekleyen fotoğraf kalmadı: arada silinenler de söylenir ve geri alınabilir. */
    private void finishRound(boolean deletedLast) {
        oneByOne = false;
        String failed = stuck == 0 ? "" : getResources().getQuantityString(R.plurals.not_deleted, stuck, stuck);
        int count = removed.size();
        if (count > 0) {
            // Son fotoğrafa "Tut" denmişse sayısız "taşındı" o fotoğraf için söylenmiş gibi olurdu.
            String text = deletedLast && count == 1 && stuck == 0 ? getString(R.string.trashed)
                : getResources().getQuantityString(R.plurals.trashed_many, count, count);
            island.deleted(stuck == 0 ? text : text + "\n" + failed);
        } else if (stuck > 0) {
            stuck = 0;
            island.say(failed, Ui.BAD);
        } else {
            island.say(getString(R.string.kept), Ui.GOOD);
        }
    }

    private Notification notification() {
        NotificationChannel channel = new NotificationChannel(CHANNEL, getString(R.string.channel), NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(Ui.ACCENT)
            .setContentTitle(getString(R.string.on_watch))
            .setContentText(getString(R.string.on_watch_note))
            .setContentIntent(open)
            .setOngoing(true)
            .build();
    }
}
