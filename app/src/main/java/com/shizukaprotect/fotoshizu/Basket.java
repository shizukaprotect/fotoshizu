// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import java.util.Collection;

/** Silinmek üzere ayrılmış fotoğraflar. Ayırmak hiçbir dosyaya dokunmaz. */
interface Basket {
    int count();
    long bytes();
    /** Ayrılanlardan en çok bu kadarının kimliği. */
    long[] ids(int most);
    /** Çöp kutusuna taşınanlar listeden çıkar; buradan geri alınamazlar. */
    void moved(Collection<Long> ids);
    boolean canUndo();
}
