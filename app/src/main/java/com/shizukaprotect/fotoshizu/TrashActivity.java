// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.List;

/** Fotoğrafı çöp kutusuna taşır ya da geri alır. Medya yönetimi izni varsa ekranda bir şey görünmez. */
public final class TrashActivity extends Activity {
    private static final String IDS = "ids", TRASH = "trash";

    static Intent intent(Context context, long[] ids, boolean trash) {
        return new Intent(context, TrashActivity.class).putExtra(IDS, ids).putExtra(TRASH, trash)
            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) return; // istek zaten sürüyor
        try {
            List<Uri> uris = new ArrayList<>();
            for (long id : getIntent().getLongArrayExtra(IDS)) uris.add(Photo.uri(id));
            PendingIntent request = MediaStore.createTrashRequest(getContentResolver(), uris, trash());
            startIntentSenderForResult(request.getIntentSender(), 1, null, 0, 0, 0);
        } catch (Exception e) {
            done(false);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        done(result == RESULT_OK);
    }

    private boolean trash() { return getIntent().getBooleanExtra(TRASH, true); }

    private void done(boolean ok) {
        WatchService.finished(getIntent().getLongArrayExtra(IDS), trash(), ok);
        finish();
        overridePendingTransition(0, 0);
    }
}
