// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Telefon açılınca ve uygulama güncellenince nöbete geri döner. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        if (new Store(context).on() && Access.ready(context)) WatchService.start(context);
    }
}
