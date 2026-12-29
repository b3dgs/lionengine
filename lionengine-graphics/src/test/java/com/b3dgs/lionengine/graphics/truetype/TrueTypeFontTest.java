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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;

/**
 * Test the reading of a font file: characters, measures, outlines, kerning, and the refusal of files that are cut,
 * damaged or of another kind (REQ-TEXT-005, REQ-TEXT-006).
 */
final class TrueTypeFontTest
{
    /** A value of a pair that has an advance only. */
    private static final int ADVANCE = 4;

    /**
     * Returns the area of a glyph, drawn at 100 pixels per em: one pixel per unit.
     *
     * @param font The font.
     * @param glyph The glyph.
     * @return The sum of the parts of the pixels covered.
     */
    private static double getArea(TrueTypeFont font, int glyph)
    {
        final GlyphPath path = new GlyphPath();
        font.readOutline(glyph, path);
        double area = 0.0;
        for (final int pixel : new GlyphRaster(1.0, true).draw(path, 1.0))
        {
            area += (pixel >>> 24) / 255.0;
        }
        return area;
    }

    /**
     * Creates a table {@code GPOS} of one script, one feature and one lookup of one rule.
     *
     * @param feature The feature.
     * @param kind The kind of the lookup.
     * @param rule The rule.
     * @return The table.
     */
    private static FontBytes createPositions(String feature, int kind, FontBytes rule)
    {
        return new FontBytes().ints(0x10000)
                              .shorts(10, 30, 44)
                              .shorts(1)
                              .text("DFLT")
                              .shorts(8)
                              .shorts(4, 0)
                              .shorts(0, 0xFFFF, 1, 0)
                              .shorts(1)
                              .text(feature)
                              .shorts(8)
                              .shorts(0, 1, 0)
                              .shorts(1, 4)
                              .shorts(kind, 0, 1, 8)
                              .add(rule.toBytes());
    }

    /**
     * Creates a rule by glyphs: {@code A} then {@code B} or {@code C}.
     *
     * @return The rule.
     */
    private static FontBytes createGlyphRule()
    {
        return new FontBytes().shorts(1, 12, ADVANCE + 1, 1, 1, 18)
                              .shorts(1, 1, FontWriter.GLYPH_A)
                              .shorts(2)
                              .shorts(FontWriter.GLYPH_B, 7, -10, 7)
                              .shorts(FontWriter.GLYPH_C, 7, -20, 7);
    }

    /**
     * Creates a rule by classes: a first glyph from {@code A} to {@code B}, {@code B} being of the class 1, then
     * {@code C}, of the class 1.
     *
     * @return The rule.
     */
    private static FontBytes createClassRule()
    {
        return new FontBytes().shorts(2, 24, ADVANCE, 0, 34, 42, 2, 2)
                              .shorts(0, -1, 0, -2)
                              .shorts(2, 1, FontWriter.GLYPH_A, FontWriter.GLYPH_B, 0)
                              .shorts(1, FontWriter.GLYPH_B, 1, 1)
                              .shorts(2, 1, FontWriter.GLYPH_C, FontWriter.GLYPH_C, 1);
    }

    /**
     * Returns the files refused, with the table told and a part of the message.
     *
     * @return The arguments.
     */
    private static Stream<Arguments> getRefusals()
    {
        final byte[] cut = Arrays.copyOf(new FontWriter().toBytes(), 300);
        return Stream.of(Arguments.of(new byte[0], null, "cut or invalid"),
                         Arguments.of(new byte[64], null, "Not a TrueType font"),
                         Arguments.of(new FontBytes().text("OTTO").ints(0, 0).toBytes(), null, "PostScript"),
                         Arguments.of(new FontBytes().text("ttcf").ints(0, 0).toBytes(), null, "Collection"),
                         Arguments.of(cut, "head", "cut or invalid"),
                         Arguments.of(new FontWriter().table("glyf", null).toBytes(), null, "Missing table: glyf"),
                         Arguments.of(new FontWriter().table("head", new FontBytes().shorts(new int[27])).toBytes(),
                                      "head",
                                      "without size"),
                         Arguments.of(new FontWriter().table("hhea", new FontBytes().shorts(new int[18])).toBytes(),
                                      "hhea",
                                      "without advance"),
                         Arguments.of(new FontWriter().table("cmap",
                                                             new FontBytes().shorts(0, 1, 1, 0).ints(12).shorts(4))
                                                      .toBytes(),
                                      "cmap",
                                      "No map of Unicode"),
                         Arguments.of(new FontWriter().table("GPOS", new FontBytes().ints(0x10000)).toBytes(),
                                      "GPOS",
                                      "cut or invalid"));
    }

    /**
     * Returns glyphs refused when drawn, with a part of the message.
     *
     * @return The arguments.
     */
    private static Stream<Arguments> getGlyphRefusals()
    {
        return Stream.of(Arguments.of(FontWriter.parts(new FontBytes().shorts(0x0002, FontWriter.GLYPH_C).bytes(0, 0)),
                                      "too complex"),
                         Arguments.of(FontWriter.parts(new FontBytes().shorts(0x0002, 99).bytes(0, 0)), "missing"),
                         Arguments.of(FontWriter.parts(new FontBytes().shorts(0x0000, 1).bytes(0, 0)), "by points"),
                         Arguments.of(new FontBytes().shorts(2, 0, 0, 0, 0, 3, 1).toBytes(), "out of order"),
                         Arguments.of(new FontBytes().shorts(1, 0, 0, 0, 0, 999, 0).toBytes(), "cut or invalid"));
    }

    /**
     * Characters, measures and advances; the glyphs after the last advance have the last one.
     */
    @Test
    void testMeasures()
    {
        final TrueTypeFont font = new FontWriter().open();

        assertEquals(0.16, font.getScale(16));
        assertEquals(80, font.getAscent());
        assertEquals(20, font.getDescent());
        assertEquals(10, font.getGap());
        assertEquals(1, font.getGlyph(' '));
        assertEquals(FontWriter.GLYPH_A, font.getGlyph('A'));
        assertEquals(FontWriter.GLYPH_C, font.getGlyph('C'));
        assertEquals(CharacterMap.MISSING, font.getGlyph('!'));
        assertEquals(CharacterMap.MISSING, font.getGlyph('D'));
        assertEquals(60, font.getAdvance(FontWriter.GLYPH_A));
        assertEquals(40, font.getAdvance(99));
        assertFalse(font.isFirst(FontWriter.GLYPH_A));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_C));
    }

    /**
     * The heights of {@code OS/2} are used when it says so only.
     */
    @Test
    void testHeights()
    {
        final FontBytes used = new FontBytes().shorts(new int[31]).shorts(0x80, 0, 0, 70, -30, -5);
        final FontBytes unused = new FontBytes().shorts(new int[31]).shorts(0, 0, 0, 70, -30, -5);

        final TrueTypeFont font = new FontWriter().table("OS/2", used).open();

        assertArrayEquals(new int[]
        {
            70, 30, 0
        }, new int[]
        {
            font.getAscent(), font.getDescent(), font.getGap()
        });
        assertEquals(80, new FontWriter().table("OS/2", unused).open().getAscent());
    }

    /**
     * The map of the whole of Unicode is preferred, whatever its place.
     */
    @Test
    void testMapOfGroups()
    {
        final FontBytes map = new FontBytes().shorts(0, 2, 3, 10)
                                             .ints(20)
                                             .shorts(3, 1)
                                             .ints(60)
                                             .shorts(12, 0)
                                             .ints(40, 0, 2)
                                             .ints(' ', ' ', 1)
                                             .ints('a', 'b', FontWriter.GLYPH_A)
                                             .shorts(4);
        final TrueTypeFont font = new FontWriter().table("cmap", map).open();

        assertEquals(1, font.getGlyph(' '));
        assertEquals(FontWriter.GLYPH_A, font.getGlyph('a'));
        assertEquals(FontWriter.GLYPH_B, font.getGlyph('b'));
        assertEquals(CharacterMap.MISSING, font.getGlyph('c'));
        assertEquals(CharacterMap.MISSING, font.getGlyph('A'));
    }

    /**
     * Outlines: a square, a glyph made of parts, a round shape of control points only, whose area is the square less a
     * third of each corner; the same with the long form of the places.
     */
    @Test
    void testOutlines()
    {
        final TrueTypeFont font = new FontWriter().open();

        assertEquals(0.0, getArea(font, 1));
        assertEquals(1600.0, getArea(font, FontWriter.GLYPH_A), 1.0e-9);
        assertEquals(2000.0, getArea(font, FontWriter.GLYPH_B), 1.0e-9);
        assertEquals(1600.0 - 800.0 / 3.0, getArea(font, FontWriter.GLYPH_C), 2.0);
        assertEquals(2000.0, getArea(new FontWriter().longPlaces().open(), FontWriter.GLYPH_B), 1.0e-9);
    }

    /**
     * A part by axis scales, then by a matrix that turns it and with its offset scaled: the box of the points tells
     * the place.
     */
    @Test
    void testParts()
    {
        final GlyphPath path = new GlyphPath();
        final FontBytes axes = new FontBytes().shorts(0x0042, FontWriter.GLYPH_A).bytes(1, 2).shorts(0x2000, 0x4000);
        new FontWriter().glyph(FontWriter.GLYPH_B, FontWriter.parts(axes)).open().readOutline(FontWriter.GLYPH_B, path);

        assertEquals(6.0, path.getLeast(0));
        assertEquals(26.0, path.getGreatest(0));
        assertEquals(2.0, path.getLeast(1));
        assertEquals(42.0, path.getGreatest(1));

        final FontBytes turn = new FontBytes().shorts(0x0882, FontWriter.GLYPH_A)
                                              .bytes(10, 0)
                                              .shorts(0, 0x2000, -0x2000, 0);
        new FontWriter().glyph(FontWriter.GLYPH_B, FontWriter.parts(turn)).open().readOutline(FontWriter.GLYPH_B, path);

        assertEquals(-15.0, path.getLeast(0));
        assertEquals(5.0, path.getGreatest(0));
        assertEquals(5.0, path.getLeast(1));
        assertEquals(25.0, path.getGreatest(1));
    }

    /**
     * Kerning of the table {@code kern}: the lists of pairs of a horizontal text only.
     */
    @Test
    void testKerningTable()
    {
        final FontBytes table = new FontBytes().shorts(0, 2)
                                               .shorts(0, 26, 1, 2, 0, 0, 0)
                                               .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_B, -3)
                                               .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_C, -4)
                                               .shorts(0, 20, 0, 1, 0, 0, 0)
                                               .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_C, -40);
        final TrueTypeFont font = new FontWriter().table("kern", table).open();

        assertTrue(font.isFirst(FontWriter.GLYPH_A));
        assertEquals(-3, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_B));
        assertEquals(-4, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_C));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_C, FontWriter.GLYPH_A));

        final FontBytes other = new FontBytes().shorts(1, 1, 0, 0);
        assertFalse(new FontWriter().table("kern", other).open().isFirst(FontWriter.GLYPH_A));
    }

    /**
     * Kerning of the table {@code GPOS}, by glyphs: only the advance is read; a table without this feature leaves the
     * kerning to the table {@code kern}.
     */
    @Test
    void testKerningByGlyph()
    {
        final TrueTypeFont font = new FontWriter().table("GPOS", createPositions("kern", 2, createGlyphRule())).open();

        assertTrue(font.isFirst(FontWriter.GLYPH_A));
        assertFalse(font.isFirst(FontWriter.GLYPH_B));
        assertEquals(-10, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_B));
        assertEquals(-20, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_C));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_A));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_B, FontWriter.GLYPH_C));

        final FontBytes kern = new FontBytes().shorts(0, 1)
                                              .shorts(0, 20, 1, 1, 0, 0, 0)
                                              .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_C, -4);
        final TrueTypeFont other = new FontWriter().table("GPOS", createPositions("mark", 2, createGlyphRule()))
                                                   .table("kern", kern)
                                                   .open();
        assertEquals(-4, other.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_C));
    }

    /**
     * Kerning of the table {@code GPOS} by classes, in a lookup whose rule is elsewhere in the table.
     */
    @Test
    void testKerningByClass()
    {
        final FontBytes rule = new FontBytes().shorts(1, 2).ints(8).add(createClassRule().toBytes());
        final TrueTypeFont font = new FontWriter().table("GPOS", createPositions("kern", 9, rule)).open();

        assertEquals(-1, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_C));
        assertEquals(-2, font.getKerning(FontWriter.GLYPH_B, FontWriter.GLYPH_C));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_A, FontWriter.GLYPH_B));
        assertEquals(0, font.getKerning(FontWriter.GLYPH_C, FontWriter.GLYPH_C));
    }

    /**
     * A file that is cut, damaged or of another kind is refused with its table.
     *
     * @param file The file.
     * @param table The table told, {@code null} for none.
     * @param message A part of the message.
     */
    @ParameterizedTest
    @MethodSource("getRefusals")
    void testRefusals(byte[] file, String table, String message)
    {
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> new TrueTypeFont(file, "test.ttf"));

        assertTrue(error.getMessage().contains(message), error.getMessage());
        assertEquals(table, error.getPath());
    }

    /**
     * A damaged glyph is refused when it is read.
     *
     * @param glyph The bytes of the glyph {@code C}.
     * @param message A part of the message.
     */
    @ParameterizedTest
    @MethodSource("getGlyphRefusals")
    void testGlyphRefusals(byte[] glyph, String message)
    {
        final TrueTypeFont font = new FontWriter().glyph(FontWriter.GLYPH_C, glyph).open();
        final GlyphPath path = new GlyphPath();

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> font.readOutline(FontWriter.GLYPH_C, path));

        assertTrue(error.getMessage().contains(message), error.getMessage());
        assertEquals("glyf", error.getPath());
    }

    /**
     * Whatever byte of the file is changed, the font is read or refused with a definition error, never another one.
     */
    @Test
    void testDamagedByte()
    {
        final byte[] file = new FontWriter().table("GPOS", createPositions("kern", 2, createClassRule())).toBytes();
        final GlyphPath path = new GlyphPath();
        int refused = 0;
        for (int i = 0; i < file.length; i++)
        {
            final byte[] damaged = file.clone();
            damaged[i] = (byte) (damaged[i] ^ 0xFF);
            try
            {
                final TrueTypeFont font = new TrueTypeFont(damaged, "test.ttf");
                for (int glyph = 0; glyph < FontWriter.GLYPHS; glyph++)
                {
                    font.readOutline(glyph, path);
                    font.getKerning(glyph, FontWriter.GLYPH_C);
                }
            }
            catch (final DefinitionException exception)
            {
                refused++;
            }
        }
        assertTrue(refused > 0 && refused < file.length);
    }
}
