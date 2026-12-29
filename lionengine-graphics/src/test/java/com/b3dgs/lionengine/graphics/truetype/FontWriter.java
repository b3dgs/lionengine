/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.graphics.truetype;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Writes the small TrueType font of the tests, whose tables may be replaced or removed: 100 units per em, a height of
 * 80 over the base line, a depth of 20 and a gap of 10.
 *
 * <p>
 * Its glyphs: {@code 0} the missing one, empty; {@code 1} the space, advance 30; {@code 2} {@code A}, a square of 40
 * at (10, 0), advance 60; {@code 3} {@code B}, the square of {@code A} and the same at half its size, moved by (50,
 * 10), advance 80; {@code 4} {@code C}, a round shape of four control points in a square of 40 at (0, 0), advance 40.
 * </p>
 */
final class FontWriter
{
    /** Glyph of {@code A}. */
    static final int GLYPH_A = 2;
    /** Glyph of {@code B}. */
    static final int GLYPH_B = 3;
    /** Glyph of {@code C}. */
    static final int GLYPH_C = 4;
    /** Number of glyphs. */
    static final int GLYPHS = 5;

    /** The square of {@code A}: words, all on the curve, one flag repeated. */
    private static final byte[] SQUARE = new FontBytes().shorts(1, 10, 0, 50, 40)
                                                        .shorts(3, 0)
                                                        .bytes(0x09, 3)
                                                        .shorts(10, 0, 40, 0)
                                                        .shorts(0, 40, 0, -40)
                                                        .toBytes();
    /** The round shape of {@code C}: bytes, all off the curve, the first move not written. */
    private static final byte[] ROUND = new FontBytes().shorts(1, 0, 0, 40, 40)
                                                       .shorts(3, 0)
                                                       .bytes(0x30, 0x32, 0x34, 0x22)
                                                       .bytes(40, 40)
                                                       .bytes(40)
                                                       .toBytes();
    /** {@code B}: two parts, the second one scaled by a half. */
    private static final byte[] PARTS = new FontBytes().shorts(-1, 10, 0, 75, 40)
                                                       .shorts(0x0022, GLYPH_A)
                                                       .bytes(0, 0)
                                                       .shorts(0x000B, GLYPH_A, 50, 10, 0x2000)
                                                       .toBytes();

    /** The tables, by tag. */
    private final Map<String, byte[]> tables = new TreeMap<>();

    /**
     * Creates the font of the tests.
     */
    FontWriter()
    {
        head(0);
        table("hhea", new FontBytes().ints(0x10000).shorts(80, -20, 10).shorts(new int[12]).shorts(GLYPHS));
        table("maxp", new FontBytes().ints(0x10000).shorts(GLYPHS));
        table("hmtx", new FontBytes().shorts(50, 0, 30, 0, 60, 10, 80, 10, 40, 0));
        table("cmap",
              new FontBytes().shorts(0, 1, 3, 1)
                             .ints(12)
                             .shorts(4, 48, 0, 6, 0, 0, 0)
                             .shorts(32, 'C', 0xFFFF, 0)
                             .shorts(32, 'A', 0xFFFF)
                             .shorts(1 - 32, 0, 1)
                             .shorts(0, 4, 0)
                             .shorts(GLYPH_A, GLYPH_B, GLYPH_C));
        glyphs(new byte[0], new byte[0], SQUARE, PARTS, ROUND);
    }

    /**
     * Returns the parts of a glyph made of others.
     *
     * @param parts The bytes after the box of the glyph.
     * @return The bytes of the glyph.
     */
    static byte[] parts(FontBytes parts)
    {
        return new FontBytes().shorts(-1, 0, 0, 0, 0).add(parts.toBytes()).toBytes();
    }

    /**
     * Writes the table {@code head}.
     *
     * @param longPlaces {@code 1} for places of 32 bits, {@code 0} for places of 16 bits.
     * @return This font.
     */
    FontWriter head(int longPlaces)
    {
        return table("head", new FontBytes().shorts(new int[9]).shorts(100).shorts(new int[15]).shorts(longPlaces, 0));
    }

    /**
     * Writes the glyphs, with places of 16 bits.
     *
     * @param glyphs The bytes of each glyph, empty for a glyph without outline.
     * @return This font.
     */
    FontWriter glyphs(byte[]... glyphs)
    {
        final FontBytes places = new FontBytes().shorts(0);
        final FontBytes data = new FontBytes();
        for (final byte[] glyph : glyphs)
        {
            data.add(glyph);
            if (data.size() % 2 != 0)
            {
                data.bytes(0);
            }
            places.shorts(data.size() / 2);
        }
        table("glyf", data);
        return table("loca", places);
    }

    /**
     * Replaces one glyph of the font.
     *
     * @param glyph The glyph.
     * @param bytes Its bytes.
     * @return This font.
     */
    FontWriter glyph(int glyph, byte[] bytes)
    {
        final List<byte[]> glyphs = new ArrayList<>(List.of(new byte[0], new byte[0], SQUARE, PARTS, ROUND));
        glyphs.set(glyph, bytes);
        return glyphs(glyphs.toArray(new byte[0][]));
    }

    /**
     * Writes the places of the glyphs of 32 bits instead of 16.
     *
     * @return This font.
     */
    FontWriter longPlaces()
    {
        final FontData places = new FontData(tables.get("loca"), "loca");
        final FontBytes longs = new FontBytes();
        for (int i = 0; i <= GLYPHS; i++)
        {
            longs.ints(places.getUnsigned(i * 2) * 2);
        }
        return table("loca", longs).head(1);
    }

    /**
     * Writes a table.
     *
     * @param tag The tag.
     * @param bytes The table, {@code null} to remove it.
     * @return This font.
     */
    FontWriter table(String tag, FontBytes bytes)
    {
        if (bytes == null)
        {
            tables.remove(tag);
        }
        else
        {
            tables.put(tag, bytes.toBytes());
        }
        return this;
    }

    /**
     * Returns the file.
     *
     * @return The bytes of the font.
     */
    byte[] toBytes()
    {
        final FontBytes file = new FontBytes().ints(0x10000).shorts(tables.size(), 0, 0, 0);
        int offset = 12 + tables.size() * 16;
        for (final Map.Entry<String, byte[]> table : tables.entrySet())
        {
            file.text(table.getKey()).ints(0, offset, table.getValue().length);
            offset += table.getValue().length;
        }
        for (final byte[] table : tables.values())
        {
            file.add(table);
        }
        return file.toBytes();
    }

    /**
     * Opens the font.
     *
     * @return The font.
     */
    TrueTypeFont open()
    {
        return new TrueTypeFont(toBytes(), "test.ttf");
    }
}
