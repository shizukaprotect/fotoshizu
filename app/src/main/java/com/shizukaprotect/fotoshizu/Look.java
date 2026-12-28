// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

/**
 * Bir fotoğrafın kaba görünüşü: 128 bit, ortalama renk ve en-boy oranı. İki fotoğrafın bitleri ne kadar az
 * farklıysa o kadar benzerler. Dosya boyutu, sıkıştırma ve küçük parlaklık farkları bitleri pek değiştirmez.
 */
final class Look {
    /** Benzer sayılmak için en çok bu kadar bit farklı olabilir; arka arkaya çekilenlerde biraz daha fazla. */
    private static final int CLOSE = 14, CLOSE_IN_BURST = 24;
    /** Arka arkaya çekim: aralarında en çok bu kadar süre var, milisaniye. */
    private static final long BURST = 60_000;
    private static final int COLOUR = 24;
    private static final int GRID = 9;

    /** Bitler: yan yana ve alt alta bölgelerden hangisinin daha açık olduğu. */
    final long across, down;
    /** Ortalama renk, 0xRRGGBB. */
    final int colour;
    /** Genişlik / yükseklik, binde. */
    final int shape;
    /** Tek renge yakın: bitleri gürültüden ibarettir, kimseye benzetilmez. */
    final boolean plain;

    Look(long across, long down, int colour, int shape, boolean plain) {
        this.across = across;
        this.down = down;
        this.colour = colour;
        this.shape = shape;
        this.plain = plain;
    }

    /** pixels: soldan sağa, yukarıdan aşağıya 0xAARRGGBB. En az 9x9 piksel olmalı. */
    static Look of(int[] pixels, int width, int height) {
        double[][] light = new double[GRID][GRID];
        long red = 0, green = 0, blue = 0;
        for (int row = 0; row < GRID; row++) {
            int top = row * height / GRID, bottom = (row + 1) * height / GRID;
            for (int column = 0; column < GRID; column++) {
                int left = column * width / GRID, right = (column + 1) * width / GRID;
                long r = 0, g = 0, b = 0;
                for (int y = top; y < bottom; y++) {
                    for (int x = left; x < right; x++) {
                        int pixel = pixels[y * width + x];
                        r += pixel >> 16 & 255;
                        g += pixel >> 8 & 255;
                        b += pixel & 255;
                    }
                }
                long count = (long) (bottom - top) * (right - left);
                light[row][column] = (0.299 * r + 0.587 * g + 0.114 * b) / count;
                red += r;
                green += g;
                blue += b;
            }
        }
        long across = 0, down = 0;
        double low = 255, high = 0;
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                low = Math.min(low, light[i][j]);
                high = Math.max(high, light[i][j]);
                if (i == GRID - 1 || j == GRID - 1) continue;
                int bit = i * (GRID - 1) + j;
                if (light[i][j] < light[i][j + 1]) across |= 1L << bit;
                if (light[i][j] < light[i + 1][j]) down |= 1L << bit;
            }
        }
        long all = (long) width * height;
        int colour = (int) (red / all) << 16 | (int) (green / all) << 8 | (int) (blue / all);
        return new Look(across, down, colour, (int) (1000L * width / height), high - low < 16);
    }

    /** when: çekim anları, milisaniye. */
    boolean like(Look other, long when, long otherWhen) {
        if (plain || other.plain || Math.abs(shape - other.shape) * 50 > shape) return false;
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((colour >> shift & 255) - (other.colour >> shift & 255)) > COLOUR) return false;
        }
        int limit = Math.abs(when - otherWhen) <= BURST ? CLOSE_IN_BURST : CLOSE;
        return Long.bitCount(across ^ other.across) + Long.bitCount(down ^ other.down) <= limit;
    }
}
