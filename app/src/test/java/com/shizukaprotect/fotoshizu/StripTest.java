// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.shizukaprotect.fotoshizu.Strip.Found;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.Set;
import java.util.zip.CRC32;
import org.junit.Test;

/** Elle kurulmuş küçük dosyalar: hangi parça kalır, hangisi düşer. */
public class StripTest {
    static final String SECRET = "GIZLI-IZ";
    private static final byte[] TABLES = hex("ffdb0004000a ffc0000b080001000101011100 ffc400040001".replace(" ", ""));
    private static final byte[] SCAN = hex("ffda0008010100003f00 12ff0034ffd35678".replace(" ", ""));
    private static final byte[] END = hex("ffd9");

    static byte[] hex(String text) {
        byte[] out = new byte[text.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    static byte[] text(String text) { return text.getBytes(StandardCharsets.ISO_8859_1); }

    static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.writeBytes(part);
        return out.toByteArray();
    }

    static byte[] segment(int marker, byte[]... body) {
        byte[] whole = join(body);
        return join(new byte[] {(byte) 0xFF, (byte) marker, (byte) ((whole.length + 2) >> 8), (byte) (whole.length + 2)}, whole);
    }

    /** Yön, marka, konum ve çekim anı taşıyan EXIF. */
    static byte[] exif(int orientation, boolean little) {
        int[][] first = {{0x010F, 2, 4, 0x41424300}, {0x0112, 3, 1, orientation}, {0x8769, 4, 1, 100}, {0x8825, 4, 1, 120}};
        java.nio.ByteBuffer out = java.nio.ByteBuffer.allocate(160).order(little ? java.nio.ByteOrder.LITTLE_ENDIAN : java.nio.ByteOrder.BIG_ENDIAN);
        out.put(text(little ? "II" : "MM")).putShort((short) 42).putInt(8);
        table(out, 8, first);
        table(out, 100, new int[][] {{0x9003, 2, 20, 140}});
        table(out, 120, new int[][] {{2, 5, 3, 140}});
        out.position(140);
        out.put(text(SECRET));
        return out.array();
    }

    private static void table(java.nio.ByteBuffer out, int at, int[][] rows) {
        out.position(at);
        out.putShort((short) rows.length);
        for (int[] row : rows) {
            out.putShort((short) row[0]).putShort((short) row[1]).putInt(row[2]);
            if (row[1] == 3) out.putShort((short) row[3]).putShort((short) 0);
            else out.putInt(row[3]);
        }
    }

    static byte[] photo(int orientation) {
        return join(hex("ffd8"), segment(0xE1, text("Exif\0\0"), exif(orientation, true)), TABLES, SCAN, END);
    }

    private static byte[] clean(byte[] in, Found... expected) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertEquals(Set.of(expected), Set.copyOf(Strip.clean(in, out)));
        assertFalse("iz kaldı", new String(out.toByteArray(), StandardCharsets.ISO_8859_1).contains(SECRET));
        ByteArrayOutputStream again = new ByteArrayOutputStream();
        assertTrue("temiz dosyada yine bir şey bulundu", Strip.clean(out.toByteArray(), again).isEmpty());
        assertArrayEquals(out.toByteArray(), again.toByteArray());
        return out.toByteArray();
    }

    @Test public void jpegKeepsOnlyThePicture() throws IOException {
        byte[] icc = segment(0xE2, text("ICC_PROFILE\0\1\1renk"));
        byte[] adobe = segment(0xEE, text("Adobe"), new byte[7]);
        byte[] in = join(hex("ffd8"), segment(0xE0, text("JFIF\0"), hex("0101000001000101 01".replace(" ", "")), new byte[3]),
            segment(0xE1, text("Exif\0\0"), exif(1, false)), segment(0xE1, text("http://ns.adobe.com/xap/1.0/\0" + SECRET)),
            icc, segment(0xE2, text("MPF\0" + SECRET)), segment(0xED, text(SECRET)), adobe, segment(0xFE, text(SECRET)),
            TABLES, SCAN, segment(0xC4, new byte[] {1}), SCAN, END, new byte[9], text("ftyp" + SECRET));
        byte[] expected = join(hex("ffd8"), segment(0xE0, text("JFIF\0"), hex("0101000001000100 00".replace(" ", ""))),
            icc, adobe, TABLES, SCAN, segment(0xC4, new byte[] {1}), SCAN, END);
        assertArrayEquals(expected, clean(in, Found.PLACE, Found.DEVICE, Found.DATE, Found.ATTACHED, Found.OTHER));
    }

    @Test public void jpegStaysUpright() throws IOException {
        for (boolean little : new boolean[] {false, true}) {
            byte[] out = clean(join(hex("ffd8"), segment(0xE1, text("Exif\0\0"), exif(6, little)), TABLES, SCAN, END), Found.PLACE, Found.DEVICE, Found.DATE);
            assertEquals(6, out[31]);
            assertArrayEquals(join(TABLES, SCAN, END), java.util.Arrays.copyOfRange(out, 38, out.length));
        }
    }

    @Test public void emptyPaddingIsNotCalledAnAttachment() throws IOException {
        clean(join(hex("ffd8"), TABLES, SCAN, END, new byte[5000]));
    }

    private static byte[] chunk(String name, byte[] body) {
        byte[] whole = join(text(name), body);
        CRC32 sum = new CRC32();
        sum.update(whole);
        return join(java.nio.ByteBuffer.allocate(4).putInt(body.length).array(), whole, java.nio.ByteBuffer.allocate(4).putInt((int) sum.getValue()).array());
    }

    @Test public void pngKeepsOnlyThePicture() throws IOException {
        byte[] start = hex("89504e470d0a1a0a"), head = chunk("IHDR", new byte[13]), data = chunk("IDAT", new byte[7]), end = chunk("IEND", new byte[0]);
        byte[] in = join(start, head, chunk("tEXt", text("Comment\0" + SECRET)), chunk("eXIf", exif(1, false)), chunk("tIME", new byte[7]), data, chunk("prVt", text(SECRET)), end, text(SECRET));
        assertArrayEquals(join(start, head, data, end), clean(in, Found.PLACE, Found.DEVICE, Found.DATE, Found.ATTACHED, Found.OTHER));
        byte[] turned = clean(join(start, head, chunk("eXIf", exif(8, true)), data, end), Found.PLACE, Found.DEVICE, Found.DATE);
        assertEquals(start.length + head.length + 38 + data.length + end.length, turned.length);
        unreadable(join(start, head, chunk("ABCD", new byte[2]), data, end));
    }

    private static byte[] riff(String name, byte[]... body) {
        byte[] whole = join(body);
        return join(text(name), java.nio.ByteBuffer.allocate(4).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(whole.length).array(), whole, new byte[whole.length & 1]);
    }

    @Test public void webpKeepsOnlyThePicture() throws IOException {
        byte[] picture = riff("VP8 ", new byte[5]);
        byte[] frame = riff("ANMF", new byte[16], picture, riff("junk", text(SECRET)));
        byte[] in = join(riff("RIFF", text("WEBP"), riff("VP8X", hex("2c000000000000000000")), riff("ICCP", text("renk")), frame, riff("EXIF", exif(1, true)), riff("XMP ", text(SECRET))), text(SECRET));
        byte[] expected = riff("RIFF", text("WEBP"), riff("VP8X", hex("20000000000000000000")), riff("ICCP", text("renk")), riff("ANMF", new byte[16], picture));
        assertArrayEquals(expected, clean(in, Found.PLACE, Found.DEVICE, Found.DATE, Found.ATTACHED, Found.OTHER));
        byte[] turned = clean(riff("RIFF", text("WEBP"), riff("VP8X", hex("0c000000000000000000")), picture, riff("EXIF", text("Exif\0\0"), exif(3, false))), Found.PLACE, Found.DEVICE, Found.DATE);
        assertEquals("yalnızca EXIF işareti kalmalı", 0x08, turned[20]);
    }

    @Test public void gifKeepsFramesAndDropsNotes() throws IOException {
        byte[] head = join(text("GIF89a"), hex("0100010080000 0".replace(" ", "")), new byte[6]);
        byte[] loop = join(hex("21ff0b"), text("NETSCAPE2.0"), hex("0301000000")), timing = hex("21f9040000000000"), frame = hex("2c000000000100010000 02024401 00".replace(" ", ""));
        byte[] in = join(head, loop, hex("21fe08"), text(SECRET), hex("00"), timing, frame, hex("21ff0b"), text("XMP DataXMP"), hex("08"), text(SECRET), hex("00"), hex("3b"), text(SECRET));
        assertArrayEquals(join(head, loop, timing, frame, hex("3b")), clean(in, Found.ATTACHED, Found.OTHER));
    }

    @Test public void unknownAndBrokenFilesAreRefused() throws IOException {
        unreadable(new byte[0]);
        unreadable(text("ftypheic ve devamı, tanınmayan bir dosya"));
        unreadable(join(hex("ffd8"), TABLES, END)); // resim yok
        byte[] whole = photo(1);
        for (int size = 0; size < whole.length; size++) unreadable(java.util.Arrays.copyOf(whole, size));
    }

    /** Bozuk dosya yalnızca reddedilebilir: çökme ve bitmeyen döngü olmamalı. */
    @Test(timeout = 60_000) public void damagedFilesNeverCrash() {
        Random random = new Random(7);
        byte[] start = hex("89504e470d0a1a0a");
        byte[][] files = {photo(6), join(start, chunk("IHDR", new byte[13]), chunk("eXIf", exif(3, true)), chunk("IDAT", new byte[7]), chunk("IEND", new byte[0])),
            riff("RIFF", text("WEBP"), riff("VP8X", new byte[10]), riff("ANMF", new byte[16], riff("VP8 ", new byte[5])), riff("EXIF", exif(3, false)))};
        for (int i = 0; i < 200_000; i++) {
            byte[] file = files[i % files.length].clone();
            for (int n = random.nextInt(4); n >= 0; n--) file[2 + random.nextInt(file.length - 2)] = (byte) (random.nextBoolean() ? 255 : random.nextInt());
            try {
                Strip.clean(file, new ByteArrayOutputStream());
            } catch (IOException e) {
                continue;
            }
        }
    }

    private static void unreadable(byte[] in) throws IOException {
        try {
            Strip.clean(in, new ByteArrayOutputStream());
        } catch (Strip.Unreadable e) {
            return;
        }
        throw new AssertionError("reddedilmedi: " + in.length + " bayt");
    }
}
