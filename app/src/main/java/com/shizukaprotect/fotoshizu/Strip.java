// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Bir görselin yalnızca resmi göstermek için gereken parçalarını yazar. Neyin silineceği değil neyin kalacağı
 * yazılıdır: tanınmayan her parça ve dosyanın sonuna eklenen her şey düşer. Resmin kendisi yeniden
 * sıkıştırılmaz, kalitesi değişmez.
 */
final class Strip {
    /** Dosyada bulunup silinenler. */
    enum Found { PLACE, DEVICE, DATE, ATTACHED, OTHER }

    /** Dosya bozuk ya da tanınmayan bir biçimde; temiz olduğu söylenemez. */
    static final class Unreadable extends IOException {
        Unreadable(String why) { super(why); }
    }

    private static final int MAKE = 0x010F, MODEL = 0x0110, ORIENTATION = 0x0112, CHANGED = 0x0132, EXIF = 0x8769, GPS = 0x8825, TAKEN = 0x9003;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
    private static final Set<String> PNG_KEPT = Set.of("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "cICP", "mDCV", "cLLI",
        "sBIT", "bKGD", "pHYs", "acTL", "fcTL", "fdAT");
    private static final Set<String> WEBP_KEPT = Set.of("VP8X", "ICCP", "ANIM", "ANMF", "ALPH", "VP8 ", "VP8L");
    private static final Set<String> FRAME_KEPT = Set.of("ALPH", "VP8 ", "VP8L");

    final Set<Found> found = EnumSet.noneOf(Found.class);
    private final byte[] in;
    private int orientation = 1;

    private Strip(byte[] in) { this.in = in; }

    /** Dosya uzantısı; bu sınıfın tanımadığı biçimlerde null. */
    static String kind(byte[] in) {
        if (in.length > 3 && (in[0] & 255) == 0xFF && (in[1] & 255) == 0xD8) return "jpg";
        if (in.length > 8 && Arrays.equals(Arrays.copyOf(in, 8), PNG)) return "png";
        if (in.length > 12 && name(in, 0).equals("RIFF") && name(in, 8).equals("WEBP")) return "webp";
        if (in.length > 13 && name(in, 0).equals("GIF8")) return "gif";
        return null;
    }

    static Set<Found> clean(byte[] in, OutputStream out) throws IOException {
        Strip strip = new Strip(in);
        String kind = kind(in);
        if (kind == null) throw new Unreadable("tanınmayan biçim");
        try {
            switch (kind) {
                case "jpg": strip.jpeg(out); break;
                case "png": strip.png(out); break;
                case "webp": strip.webp(out); break;
                default: strip.gif(out);
            }
        } catch (IndexOutOfBoundsException e) {
            throw new Unreadable("dosya yarım");
        }
        return strip.found;
    }

    // JPEG

    private void jpeg(OutputStream out) throws IOException {
        orientation = jpegOrientation(); // yön, resimden önce yazılmalı
        out.write(0xFF);
        out.write(0xD8);
        if (orientation != 1) {
            byte[] tiff = onlyOrientation();
            segment(out, 0xE1, join("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1), tiff));
        }
        boolean picture = false;
        for (int at = 2; ; ) {
            while (u8(at) != 0xFF) at++; // bazı dosyalarda parça aralarında başıboş baytlar var; onlar da düşer
            while (u8(at + 1) == 0xFF) at++; // dolgu
            int marker = u8(at + 1);
            at += 2;
            if (marker == 0xD9) {
                if (!picture) throw new Unreadable("JPEG içinde resim yok");
                out.write(0xFF);
                out.write(0xD9);
                if (rest(at)) found.add(Found.ATTACHED); // hareketli fotoğrafın videosu, ikinci resim…
                return;
            }
            if (marker == 0x01 || marker >= 0xD0 && marker <= 0xD8 || marker == 0) throw new Unreadable("beklenmeyen JPEG işareti");
            int size = u16(at);
            if (size < 2 || at + size > in.length) throw new Unreadable("JPEG parçası yarım");
            if (kept(marker, at + 2, size - 2)) {
                if (marker == 0xE0) segment(out, 0xE0, jfif(at + 2)); // küçük resim taşımayan hâli
                else {
                    out.write(0xFF);
                    out.write(marker);
                    out.write(in, at, size);
                }
            }
            at += size;
            if (marker == 0xDA) {
                picture = true;
                int start = at;
                while (!(u8(at) == 0xFF && u8(at + 1) != 0 && !(u8(at + 1) >= 0xD0 && u8(at + 1) <= 0xD7))) at++;
                out.write(in, start, at - start);
            }
        }
    }

    private boolean kept(int marker, int at, int size) {
        if (marker == 0xE0) return size >= 14 && starts(at, "JFIF\0");
        if (marker == 0xE2 && starts(at, "ICC_PROFILE\0")) return true; // renkler buna göre gösterilir
        if (marker == 0xEE) return size == 12 && starts(at, "Adobe"); // renklerin nasıl saklandığını söyler
        if (marker >= 0xE0 && marker <= 0xEF) {
            if (marker == 0xE1 && starts(at, "Exif\0")) exif(at + 6, size - 6);
            else found.add(Found.OTHER);
            return false;
        }
        if (marker == 0xFE) {
            found.add(Found.OTHER);
            return false;
        }
        // DHT, SOF, DAC, DQT, DNL, DRI, DHP, EXP ve SOS
        boolean known = marker >= 0xC0 && marker <= 0xDF;
        if (!known) found.add(Found.OTHER);
        return known;
    }

    private byte[] jfif(int at) {
        byte[] head = Arrays.copyOfRange(in, at, at + 14);
        if (head[12] != 0 || head[13] != 0) found.add(Found.OTHER);
        head[12] = head[13] = 0;
        return head;
    }

    private int jpegOrientation() {
        for (int at = 2; at + 4 <= in.length && u8(at + 1) != 0xDA && u8(at + 1) != 0xD9; ) {
            if (u8(at) != 0xFF || u8(at + 1) == 0xFF) {
                at++;
                continue;
            }
            int size = u16(at + 2);
            if (u8(at + 1) == 0xE1 && size > 10 && at + 2 + size <= in.length && starts(at + 4, "Exif\0")) return orientation(at + 10, size - 8);
            at += 2 + size;
        }
        return 1;
    }

    private static void segment(OutputStream out, int marker, byte[] body) throws IOException {
        out.write(0xFF);
        out.write(marker);
        out.write((body.length + 2) >> 8);
        out.write(body.length + 2);
        out.write(body);
    }

    // PNG

    private void png(OutputStream out) throws IOException {
        out.write(PNG);
        for (int at = 8; ; ) {
            long size = u32(at);
            String name = name(in, at + 4);
            if (size > in.length - at - 12L) throw new Unreadable("PNG parçası yarım");
            int next = at + 12 + (int) size;
            if (PNG_KEPT.contains(name)) out.write(in, at, next - at);
            else if (name.equals("eXIf")) {
                exif(at + 8, (int) size);
                orientation = orientation(at + 8, (int) size);
                if (orientation != 1) chunk(out, "eXIf", onlyOrientation());
            } else if (Character.isUpperCase(name.charAt(0))) throw new Unreadable("tanınmayan PNG parçası"); // olmadan resim yanlış çizilir
            else found.add(name.equals("tIME") ? Found.DATE : Found.OTHER);
            at = next;
            if (name.equals("IEND")) {
                if (rest(at)) found.add(Found.ATTACHED);
                return;
            }
        }
    }

    private static void chunk(OutputStream out, String name, byte[] body) throws IOException {
        byte[] whole = join(name.getBytes(StandardCharsets.ISO_8859_1), body);
        CRC32 sum = new CRC32();
        sum.update(whole);
        big(out, body.length);
        out.write(whole);
        big(out, (int) sum.getValue());
    }

    private static void big(OutputStream out, int value) throws IOException {
        for (int shift = 24; shift >= 0; shift -= 8) out.write(value >> shift);
    }

    // WebP

    private void webp(OutputStream out) throws IOException {
        long end = 8 + little(4);
        if (end > in.length) throw new Unreadable("WebP yarım");
        if (rest((int) end)) found.add(Found.ATTACHED);
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        chunks(12, (int) end, WEBP_KEPT, body);
        byte[] whole = body.toByteArray();
        if (whole.length >= 18 && name(whole, 0).equals("VP8X")) {
            whole[8] &= ~0x0C; // "EXIF ve XMP var" işaretleri
            if (orientation != 1) {
                whole[8] |= 0x08;
                ByteArrayOutputStream more = new ByteArrayOutputStream();
                riff(more, "EXIF", onlyOrientation());
                whole = join(whole, more.toByteArray());
            }
        }
        if (whole.length == 0) throw new Unreadable("WebP içinde resim yok");
        riff(out, "RIFF", join("WEBP".getBytes(StandardCharsets.ISO_8859_1), whole));
    }

    private void chunks(int at, int end, Set<String> kept, ByteArrayOutputStream out) throws IOException {
        while (at + 8 <= end) {
            String name = name(in, at);
            long size = little(at + 4);
            if (size > end - at - 8L) throw new Unreadable("WebP parçası yarım");
            int body = at + 8, length = (int) size;
            if (!kept.contains(name)) {
                if (name.equals("EXIF")) {
                    int skip = starts(body, "Exif\0\0") ? 6 : 0;
                    exif(body + skip, length - skip);
                    orientation = orientation(body + skip, length - skip);
                } else found.add(Found.OTHER);
            } else if (name.equals("ANMF")) { // karenin içinde de parçalar var
                if (length < 16) throw new Unreadable("WebP karesi yarım");
                ByteArrayOutputStream frame = new ByteArrayOutputStream(length);
                frame.write(in, body, 16);
                chunks(body + 16, body + length, FRAME_KEPT, frame);
                riff(out, name, frame.toByteArray());
            } else riff(out, name, Arrays.copyOfRange(in, body, body + length));
            at = body + length + (length & 1);
        }
    }

    private static void riff(OutputStream out, String name, byte[] body) throws IOException {
        out.write(name.getBytes(StandardCharsets.ISO_8859_1));
        for (int shift = 0; shift < 32; shift += 8) out.write(body.length >> shift);
        out.write(body);
        if ((body.length & 1) == 1) out.write(0);
    }

    // GIF

    private void gif(OutputStream out) throws IOException {
        int at = 13 + palette(u8(10));
        out.write(in, 0, at);
        while (true) {
            int start = at, type = u8(at);
            if (type == 0x3B) {
                out.write(0x3B);
                if (rest(at + 1)) found.add(Found.ATTACHED);
                return;
            }
            boolean keep = true;
            if (type == 0x2C) at = blocks(at + 11 + palette(u8(at + 9)));
            else if (type == 0x21) {
                int label = u8(at + 1);
                // Kare süresi ve tekrar sayısı kalır; açıklama yazıları ve başka eklentiler düşer.
                keep = label == 0xF9 || label == 0xFF && (starts(at + 3, "NETSCAPE2.0") || starts(at + 3, "ANIMEXTS1.0"));
                at = blocks(at + 2);
            } else throw new Unreadable("tanınmayan GIF parçası");
            if (keep) out.write(in, start, at - start);
            else found.add(Found.OTHER);
        }
    }

    private static int palette(int flags) { return (flags & 0x80) == 0 ? 0 : 3 << ((flags & 7) + 1); }

    private int blocks(int at) {
        while (u8(at) != 0) at += 1 + u8(at);
        return at + 1;
    }

    // EXIF

    /** Yalnızca ne bulunduğunu söylemek için okunur; bozuksa bile zaten düşer. */
    private void exif(int at, int size) {
        int before = found.size();
        try {
            Tiff tiff = new Tiff(at, size);
            if (tiff.number(tiff.start + tiff.first, 2) == 1 && tiff.has(tiff.first, ORIENTATION)) return; // gizli bir şey değil
            if (tiff.has(tiff.first, MAKE) || tiff.has(tiff.first, MODEL)) found.add(Found.DEVICE);
            if (tiff.has(tiff.first, CHANGED)) found.add(Found.DATE);
            int more = tiff.value(tiff.first, EXIF), place = tiff.value(tiff.first, GPS);
            if (more > 0 && tiff.has(more, TAKEN)) found.add(Found.DATE);
            if (place > 0 && tiff.has(place, 2)) found.add(Found.PLACE);
        } catch (IndexOutOfBoundsException | Unreadable e) {
            found.add(Found.OTHER);
        }
        if (found.size() == before) found.add(Found.OTHER);
    }

    private int orientation(int at, int size) {
        try {
            Tiff tiff = new Tiff(at, size);
            int value = tiff.value(tiff.first, ORIENTATION);
            return value >= 1 && value <= 8 ? value : 1;
        } catch (IndexOutOfBoundsException | Unreadable e) {
            return 1;
        }
    }

    /** Fotoğraf yan dönmesin diye yalnızca yönü taşıyan en küçük EXIF. */
    private byte[] onlyOrientation() {
        return new byte[] {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 1, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, 0, 0, 0, 0};
    }

    private final class Tiff {
        final int start, end, first;
        final boolean little;

        Tiff(int start, int size) throws Unreadable {
            this.start = start;
            end = start + size;
            little = u8(start) == 'I';
            if (size < 14 || number(start + 2, 2) != 42) throw new Unreadable("EXIF değil");
            first = (int) number(start + 4, 4);
        }

        private long number(int at, int bytes) {
            if (at < start || at + bytes > end) throw new IndexOutOfBoundsException();
            long value = 0;
            for (int i = 0; i < bytes; i++) value = value << 8 | u8(little ? at + bytes - 1 - i : at + i);
            return value;
        }

        private int entry(int table, int tag) {
            int count = (int) number(start + table, 2);
            for (int i = 0; i < count; i++) {
                int at = start + table + 2 + i * 12;
                if (number(at, 2) == tag) return at;
            }
            return -1;
        }

        boolean has(int table, int tag) { return entry(table, tag) >= 0; }

        int value(int table, int tag) {
            int at = entry(table, tag);
            return at < 0 ? 0 : (int) number(at + 8, number(at + 2, 2) == 3 ? 2 : 4);
        }
    }

    // Baytlar

    /** Resim bittikten sonra sıfırdan başka bir şey var mı? */
    private boolean rest(int at) {
        for (; at < in.length; at++) if (in[at] != 0) return true;
        return false;
    }

    private int u8(int at) { return in[at] & 255; }
    private int u16(int at) { return u8(at) << 8 | u8(at + 1); }
    private long u32(int at) { return (long) u16(at) << 16 | u16(at + 2); }
    private long little(int at) { return u8(at) | u8(at + 1) << 8 | u8(at + 2) << 16 | (long) u8(at + 3) << 24; }

    private boolean starts(int at, String text) {
        if (at + text.length() > in.length) return false;
        for (int i = 0; i < text.length(); i++) if (u8(at + i) != text.charAt(i)) return false;
        return true;
    }

    private static String name(byte[] in, int at) { return new String(in, at, 4, StandardCharsets.ISO_8859_1); }

    private static byte[] join(byte[] a, byte[] b) {
        byte[] both = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, both, a.length, b.length);
        return both;
    }
}
