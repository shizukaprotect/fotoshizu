// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class SieveTest {
    private static Sieve.Item item(long id, long bytes, long when) { return new Sieve.Item(id, bytes, when, ""); }

    @Test public void ordersByAgeAndSize() {
        List<Sieve.Item> items = List.of(item(1, 5, 30), item(2, 9, 20), item(3, 7, 10));
        assertEquals(List.of(3L, 2L, 1L), order(items, Sieve.OLDEST));
        assertEquals(List.of(2L, 3L, 1L), order(items, Sieve.LARGEST));
        assertEquals(Set.of(1L, 2L, 3L), new HashSet<>(order(items, Sieve.MIXED)));
    }

    private static List<Long> order(List<Sieve.Item> items, int order) {
        Sieve sieve = new Sieve();
        sieve.fill(items, Set.of(), order, new Random(1));
        List<Long> ids = new ArrayList<>();
        for (; sieve.current() != null; sieve.keep()) ids.add(sieve.current().id);
        return ids;
    }

    /** Rastgele kararlar, geri almalar ve taşımalar: hiçbir fotoğraf iki kez sorulmaz, ayrılanlar hiç karışmaz. */
    @Test public void anyMixOfDecisionsStaysConsistent() {
        for (int seed = 0; seed < 2000; seed++) {
            Random random = new Random(seed);
            List<Sieve.Item> all = new ArrayList<>();
            for (int i = random.nextInt(25); i > 0; i--) all.add(item(i, random.nextInt(99), random.nextInt(99)));
            Set<Long> kept = new HashSet<>(), dropped = new HashSet<>(), moved = new HashSet<>();
            Sieve sieve = new Sieve();
            sieve.fill(all, kept, random.nextInt(3), random);
            for (int step = 0; step < 60; step++) {
                Sieve.Item now = sieve.current();
                int what = random.nextInt(11);
                if (now != null) assertFalse(kept.contains(now.id) || dropped.contains(now.id) || moved.contains(now.id));
                if (what < 4 && now != null) {
                    sieve.keep();
                    kept.add(now.id);
                } else if (what < 8 && now != null) {
                    sieve.drop();
                    dropped.add(now.id);
                } else if (what < 10 && sieve.canUndo()) {
                    long id = sieve.undo().id;
                    assertTrue(kept.remove(id) ^ dropped.remove(id));
                    assertEquals(id, sieve.current().id);
                } else if (what == 10) {
                    Set<Long> some = new HashSet<>();
                    for (long id : sieve.ids(3)) some.add(id);
                    assertTrue(some.size() <= 3 && dropped.containsAll(some));
                    sieve.moved(some);
                    dropped.removeAll(some);
                    moved.addAll(some);
                    assertFalse(sieve.canUndo());
                }
                long bytes = 0;
                for (Sieve.Item one : all) if (dropped.contains(one.id)) bytes += one.bytes;
                assertEquals(dropped.size(), sieve.count());
                assertEquals(bytes, sieve.bytes());
            }
        }
    }
}
