// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class TwinsTest {
    private static final long HOUR = 3_600_000;

    private static Sieve.Item item(long id, long bytes, long when) { return new Sieve.Item(id, bytes, when, ""); }

    /** Büyük lekelerden oluşan bir manzara; aynı tohum aynı resmi verir. */
    private static int[] picture(int seed, int width, int height, double brighter, int shift) {
        double[][] spots = new double[12][5];
        Random random = new Random(seed);
        for (double[] spot : spots) for (int i = 0; i < 5; i++) spot[i] = random.nextDouble();
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double light = 70;
                for (double[] spot : spots) {
                    double dx = (double) (x + shift) / width - spot[0], dy = (double) y / height - spot[1];
                    light += (spot[3] - 0.4) * 160 * Math.exp(-(dx * dx + dy * dy) / (0.01 + 0.05 * spot[2]));
                }
                int value = (int) Math.max(0, Math.min(255, light * brighter));
                pixels[y * width + x] = 0xFF000000 | value << 16 | value << 8 | value;
            }
        }
        return pixels;
    }

    private static Look look(int seed, int width, int height, double brighter, int shift) {
        return Look.of(picture(seed, width, height, brighter, shift), width, height);
    }

    @Test public void copiesLookAlikeAndOthersDoNot() {
        for (int seed = 0; seed < 60; seed++) {
            Look original = look(seed, 96, 72, 1, 0);
            assertTrue("küçültülmüş " + seed, original.like(look(seed, 48, 36, 1, 0), 0, HOUR));
            assertTrue("parlak " + seed, original.like(look(seed, 96, 72, 1.08, 0), 0, HOUR));
            assertTrue("arka arkaya " + seed, original.like(look(seed, 96, 72, 1, 1), 0, 1000));
            assertFalse("dönmüş " + seed, original.like(look(seed, 72, 96, 1, 0), 0, 0));
            for (int other = seed + 1; other < 60; other++) {
                assertFalse(seed + " ile " + other, original.like(look(other, 96, 72, 1, 0), 0, HOUR));
            }
        }
    }

    @Test public void plainPicturesMatchNothing() {
        int[] white = new int[100 * 100];
        java.util.Arrays.fill(white, 0xFFFFFFFF);
        Look plain = Look.of(white, 100, 100);
        assertFalse(plain.like(plain, 0, 0));
    }

    @Test public void colourMatters() {
        int[] grey = picture(3, 96, 72, 1, 0), red = grey.clone();
        for (int i = 0; i < red.length; i++) red[i] = red[i] & 0xFFFF0000;
        assertFalse(Look.of(grey, 96, 72).like(Look.of(red, 96, 72), 0, 0));
    }

    private static Look bits(long across) { return new Look(across, 0, 0x808080, 1000, false); }

    /** Her biri bir öncekine benzeyen uzun bir dizi, birbirine benzemeyenleri aynı gruba sokmamalı. */
    @Test public void everyMemberResemblesEveryOther() {
        List<Sieve.Item> items = new ArrayList<>();
        Map<Long, Look> looks = new HashMap<>();
        for (int i = 0; i < 6; i++) {
            items.add(item(i, 10, i * HOUR));
            looks.put((long) i, bits((1L << (i * 10)) - 1));
        }
        for (List<Sieve.Item> group : Twins.group(items, looks)) {
            for (Sieve.Item a : group) for (Sieve.Item b : group) assertTrue(looks.get(a.id).like(looks.get(b.id), a.when, b.when));
        }
        assertEquals(3, Twins.group(items, looks).size());
    }

    @Test public void theMostSpaceComesFirst() {
        Map<Long, Look> looks = new HashMap<>();
        long[] patterns = {0L, 0L, ~0L, ~0L, 0xFFFFFFFFL};
        for (int i = 0; i < 5; i++) looks.put((long) i, bits(patterns[i]));
        List<List<Sieve.Item>> groups = Twins.group(List.of(item(0, 5, 0), item(1, 6, 1), item(2, 50, 2), item(3, 70, 3), item(4, 999, 4)), looks);
        assertEquals(2, groups.size());
        assertEquals(3, Twins.largest(groups.get(0)).id);
    }

    @Test public void atLeastOneStays() {
        Twins twins = new Twins();
        twins.fill(List.of(List.of(item(1, 1, 0), item(2, 1, 0))), Set.of());
        assertThrows(IllegalArgumentException.class, () -> twins.choose(new HashSet<>(), new HashSet<>()));
        assertThrows(IllegalArgumentException.class, () -> twins.choose(Set.of(7L), new HashSet<>()));
        assertEquals(0, twins.count());
    }

    @Test public void decidedGroupsAreAskedAgainOnlyWhenSomethingNewJoins() {
        Twins twins = new Twins();
        Set<Long> seen = new HashSet<>();
        List<Sieve.Item> pair = List.of(item(1, 1, 0), item(2, 1, 0));
        twins.fill(List.of(pair), seen);
        twins.choose(Set.of(1L, 2L), seen);
        twins.fill(List.of(pair), seen);
        assertNull(twins.current());
        twins.fill(List.of(List.of(item(1, 1, 0), item(2, 1, 0), item(3, 1, 0))), seen);
        assertEquals(3, twins.current().size());
    }

    @Test public void anyMixOfDecisionsStaysConsistent() {
        for (int seed = 0; seed < 2000; seed++) {
            Random random = new Random(seed);
            List<List<Sieve.Item>> groups = new ArrayList<>();
            long id = 0;
            for (int g = random.nextInt(8); g > 0; g--) {
                List<Sieve.Item> group = new ArrayList<>();
                for (int n = 2 + random.nextInt(4); n > 0; n--) group.add(item(id++, random.nextInt(99), 0));
                groups.add(group);
            }
            Twins twins = new Twins();
            Set<Long> seen = new HashSet<>(), moved = new HashSet<>();
            twins.fill(groups, seen);
            List<Set<Long>> before = new ArrayList<>(), beforeDropped = new ArrayList<>();
            for (int step = 0; step < 40; step++) {
                int what = random.nextInt(10);
                if (what < 6 && twins.current() != null) {
                    before.add(new HashSet<>(seen));
                    beforeDropped.add(ids(twins));
                    Set<Long> keep = new HashSet<>();
                    keep.add(twins.current().get(0).id);
                    for (Sieve.Item one : twins.current()) if (random.nextBoolean()) keep.add(one.id);
                    twins.choose(keep, seen);
                } else if (what < 9 && twins.canUndo()) {
                    twins.undo(seen);
                    assertEquals(before.remove(before.size() - 1), seen);
                    assertEquals(beforeDropped.remove(beforeDropped.size() - 1), ids(twins));
                } else if (what == 9) {
                    Set<Long> some = ids(twins);
                    twins.moved(some);
                    moved.addAll(some);
                    before.clear();
                    beforeDropped.clear();
                    assertFalse(twins.canUndo());
                }
                for (long one : ids(twins)) assertFalse("hem kaldı hem ayrıldı", seen.contains(one) || moved.contains(one));
                for (List<Sieve.Item> group : groups) {
                    boolean stays = false;
                    for (Sieve.Item one : group) stays |= !ids(twins).contains(one.id) && !moved.contains(one.id);
                    assertTrue("gruptan hiçbiri kalmadı", stays);
                }
            }
        }
    }

    private static Set<Long> ids(Twins twins) {
        Set<Long> ids = new HashSet<>();
        for (long id : twins.ids(Integer.MAX_VALUE)) ids.add(id);
        return ids;
    }
}
