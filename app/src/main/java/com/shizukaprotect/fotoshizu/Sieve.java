// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Eski fotoğrafların sırası ve verilen kararlar. Hiçbir dosyaya dokunmaz: ayrılanları taşımak CleanActivity'nin işidir. */
final class Sieve {
    static final int MIXED = 0, OLDEST = 1, LARGEST = 2;

    static final class Item {
        final long id, bytes, when; // when: milisaniye
        final String folder;

        Item(long id, long bytes, long when, String folder) {
            this.id = id;
            this.bytes = bytes;
            this.when = when;
            this.folder = folder;
        }
    }

    private List<Item> items = new ArrayList<>();
    private int next;
    /** Silinmek üzere ayrılanlar, ayrıldıkları sırayla. */
    private final Map<Long, Item> dropped = new LinkedHashMap<>();
    /** Geri alınabilecek ilk karar; daha öncekiler çöp kutusuna taşınmıştır. */
    private int settled;

    /** Yeni bir sıra kurar. Tutulmuş (kept) ve ayrılmış olanlar yeniden sorulmaz. */
    void fill(Collection<Item> all, Collection<Long> kept, int order, Random random) {
        items = new ArrayList<>();
        for (Item item : all) if (!kept.contains(item.id) && !dropped.containsKey(item.id)) items.add(item);
        if (order == OLDEST) items.sort(Comparator.comparingLong(item -> item.when));
        else if (order == LARGEST) items.sort(Comparator.comparingLong((Item item) -> item.bytes).reversed());
        else Collections.shuffle(items, random);
        next = settled = 0;
    }

    /** Sıradaki fotoğraf; hepsine bakıldıysa null. */
    Item current() { return next < items.size() ? items.get(next) : null; }

    int left() { return items.size() - next; }

    void keep() { next++; }

    void drop() {
        Item item = items.get(next++);
        dropped.put(item.id, item);
    }

    boolean canUndo() { return next > settled; }

    /** Son kararı geri alır ve o fotoğrafı yeniden sıraya koyar. */
    Item undo() {
        Item item = items.get(--next);
        dropped.remove(item.id);
        return item;
    }

    int count() { return dropped.size(); }

    long bytes() {
        long sum = 0;
        for (Item item : dropped.values()) sum += item.bytes;
        return sum;
    }

    /** Ayrılanlardan en çok bu kadarının kimliği. */
    long[] ids(int most) {
        long[] ids = new long[Math.min(most, dropped.size())];
        int i = 0;
        for (long id : dropped.keySet()) if (i < ids.length) ids[i++] = id;
        return ids;
    }

    /** Çöp kutusuna taşınanlar listeden çıkar; buradan geri alınamazlar. */
    void moved(Collection<Long> ids) {
        dropped.keySet().removeAll(ids);
        settled = next;
    }
}
