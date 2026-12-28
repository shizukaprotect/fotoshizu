// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Birbirine benzeyen fotoğraf grupları ve verilen kararlar. Hiçbir dosyaya dokunmaz. */
final class Twins implements Basket {
    /** Bir karar: hangi grup, hangileri ilk kez "gördüm" sayıldı. */
    private static final class Choice {
        final List<Sieve.Item> group;
        final Set<Long> added;

        Choice(List<Sieve.Item> group, Set<Long> added) {
            this.group = group;
            this.added = added;
        }
    }

    private List<List<Sieve.Item>> groups = new ArrayList<>();
    private int next;
    private final Map<Long, Sieve.Item> dropped = new LinkedHashMap<>();
    private final Deque<Choice> choices = new ArrayDeque<>();

    /**
     * Benzerleri gruplar, en çok yer açacak grup önce. Bir gruptaki her fotoğraf diğerlerinin hepsine benzer:
     * A B'ye, B C'ye benziyor diye A ile C yan yana gelmez.
     */
    static List<List<Sieve.Item>> group(Collection<Sieve.Item> items, Map<Long, Look> looks) {
        List<Sieve.Item> sorted = new ArrayList<>();
        for (Sieve.Item item : items) if (looks.get(item.id) != null) sorted.add(item);
        sorted.sort(Comparator.comparingLong((Sieve.Item item) -> item.when).thenComparingLong(item -> item.id));
        List<List<Sieve.Item>> all = new ArrayList<>();
        List<Look> first = new ArrayList<>(); // grupların ilk fotoğrafı; çoğu grup ona bakılınca elenir
        List<Long> times = new ArrayList<>();
        for (Sieve.Item item : sorted) {
            Look look = looks.get(item.id);
            List<Sieve.Item> home = null;
            for (int i = all.size() - 1; i >= 0 && home == null; i--) {
                if (look.like(first.get(i), item.when, times.get(i)) && fits(item, all.get(i), looks)) home = all.get(i);
            }
            if (home == null) {
                all.add(home = new ArrayList<>(2));
                first.add(look);
                times.add(item.when);
            }
            home.add(item);
        }
        all.removeIf(group -> group.size() < 2);
        all.sort(Comparator.comparingLong(Twins::spare).reversed());
        return all;
    }

    private static boolean fits(Sieve.Item item, List<Sieve.Item> group, Map<Long, Look> looks) {
        Look look = looks.get(item.id);
        for (Sieve.Item other : group) if (!look.like(looks.get(other.id), item.when, other.when)) return false;
        return true;
    }

    /** En büyük dosya kalsa açılacak yer. */
    private static long spare(List<Sieve.Item> group) {
        long sum = 0;
        for (Sieve.Item item : group) sum += item.bytes;
        return sum - largest(group).bytes;
    }

    /** En büyük dosya: aynı fotoğrafın kopyalarında genellikle en az sıkıştırılmış olan. */
    static Sieve.Item largest(List<Sieve.Item> group) {
        Sieve.Item best = group.get(0);
        for (Sieve.Item item : group) if (item.bytes > best.bytes) best = item;
        return best;
    }

    /** Bütün fotoğraflarına daha önce bakılmış (seen) ya da ayrılmış gruplar yeniden sorulmaz. */
    void fill(List<List<Sieve.Item>> found, Collection<Long> seen) {
        groups = new ArrayList<>();
        next = 0;
        choices.clear();
        for (List<Sieve.Item> group : found) {
            List<Sieve.Item> rest = new ArrayList<>();
            boolean fresh = false;
            for (Sieve.Item item : group) {
                if (dropped.containsKey(item.id)) continue;
                rest.add(item);
                fresh |= !seen.contains(item.id);
            }
            if (fresh && rest.size() > 1) groups.add(rest);
        }
    }

    /** Sıradaki grup; hepsine bakıldıysa null. */
    List<Sieve.Item> current() { return next < groups.size() ? groups.get(next) : null; }

    int left() { return groups.size() - next; }

    /** Sıradaki gruptan yalnızca keep kalır, diğerleri ayrılır. Kalanlar seen'e eklenir. */
    void choose(Set<Long> keep, Set<Long> seen) {
        List<Sieve.Item> group = groups.get(next);
        Set<Long> added = new HashSet<>();
        boolean any = false;
        for (Sieve.Item item : group) any |= keep.contains(item.id);
        if (!any) throw new IllegalArgumentException("gruptan en az biri kalmalı");
        for (Sieve.Item item : group) {
            if (!keep.contains(item.id)) dropped.put(item.id, item);
            else if (seen.add(item.id)) added.add(item.id);
        }
        next++;
        choices.push(new Choice(group, added));
    }

    @Override public boolean canUndo() { return !choices.isEmpty(); }

    /** Son kararı geri alır ve o grubu yeniden sıraya koyar. */
    void undo(Set<Long> seen) {
        Choice last = choices.pop();
        next--;
        for (Sieve.Item item : last.group) dropped.remove(item.id);
        seen.removeAll(last.added);
    }

    @Override public int count() { return dropped.size(); }

    @Override public long bytes() {
        long sum = 0;
        for (Sieve.Item item : dropped.values()) sum += item.bytes;
        return sum;
    }

    @Override public long[] ids(int most) {
        long[] ids = new long[Math.min(most, dropped.size())];
        int i = 0;
        for (long id : dropped.keySet()) if (i < ids.length) ids[i++] = id;
        return ids;
    }

    @Override public void moved(Collection<Long> ids) {
        dropped.keySet().removeAll(ids);
        choices.clear();
    }
}
