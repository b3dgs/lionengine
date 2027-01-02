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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the shaping of the Arabic, Hebrew and Devanagari scripts: the glyphs and the positions are those HarfBuzz gives
 * for the same font and text, kept in the file {@code shaping.txt} (REQ-TEXT-007, ADR-0607).
 */
final class ScriptShaperTest
{
    /** The file of the texts and of their glyphs. */
    private static final String FILE = "shaping.txt";

    /**
     * Reads a file next to this class.
     *
     * @param name The name of the file.
     * @return The content.
     * @throws IOException If the file cannot be read.
     */
    private static byte[] read(String name) throws IOException
    {
        try (InputStream input = ScriptShaperTest.class.getResourceAsStream(name))
        {
            assertNotNull(input, name);
            return input.readAllBytes();
        }
    }

    /**
     * Reads the texts of a font.
     *
     * @param font The name of the font, then that of its script.
     * @return The characters of each text, then {@code =} and its glyphs.
     * @throws IOException If the file cannot be read.
     */
    private static List<String> readTexts(String font) throws IOException
    {
        final String title = "F " + font;
        final Stream<String> lines = new String(read(FILE), StandardCharsets.UTF_8).lines();
        final List<String> texts = lines.dropWhile(line -> !line.equals(title))
                                        .skip(1)
                                        .takeWhile(line -> line.startsWith("T "))
                                        .map(line -> line.substring(2))
                                        .toList();
        assertTrue(texts.size() > 100, "too few texts: " + texts.size());
        return texts;
    }

    /**
     * Creates the shaper of a font.
     *
     * @param name The name of the font.
     * @param script The name of the script.
     * @return The shaper.
     * @throws IOException If the file cannot be read.
     */
    private static ScriptShaper createShaper(String name, String script) throws IOException
    {
        final ShapeFont font = new ShapeFont(new TrueTypeFont(read(name + ".ttf"), name));
        return switch (script)
        {
            case "arab" -> new ArabicShaper(font);
            case "hebr" -> new HebrewShaper(font);
            default -> new HindiShaper(font);
        };
    }

    /**
     * Returns the position of a glyph, from that of the glyph it is attached to.
     *
     * @param buffer The glyphs.
     * @param index The index of the glyph.
     * @param pens The start of each glyph.
     * @return The position from the left, in units of the font.
     */
    private static int getX(ShapeBuffer buffer, int index, int[] pens)
    {
        int x = 0;
        int current = index;
        int parent = 0;
        do
        {
            current += parent;
            x += buffer.get(current, ShapeBuffer.X);
            final boolean mark = Math.abs(buffer.get(current, ShapeBuffer.LINK)) == ShapeBuffer.MARK_LINK;
            parent = mark ? buffer.get(current, ShapeBuffer.PARENT) : 0;
        }
        while (parent != 0);
        return pens[current] + x;
    }

    /**
     * Writes the glyphs as the file does.
     *
     * @param buffer The glyphs.
     * @param rightToLeft {@code true} if the first glyph is at the right.
     * @return The glyphs, from left to right, and the width.
     */
    private static String write(ShapeBuffer buffer, boolean rightToLeft)
    {
        final int count = buffer.getLength();
        final int[] pens = new int[count];
        int pen = 0;
        for (int i = 0; i < count; i++)
        {
            final int index = rightToLeft ? count - 1 - i : i;
            pens[index] = pen;
            pen += buffer.get(index, ShapeBuffer.ADVANCE);
        }
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < count; i++)
        {
            final int index = rightToLeft ? count - 1 - i : i;
            if (!GlyphPlacer.isInvisible(buffer, index))
            {
                text.append(buffer.get(index, ShapeBuffer.GLYPH))
                    .append('@')
                    .append(getX(buffer, index, pens))
                    .append(',')
                    .append(buffer.get(index, ShapeBuffer.Y))
                    .append(' ');
            }
        }
        return text.append(pen).toString();
    }

    /**
     * Returns the glyphs of a line of the file that are drawn.
     *
     * @param glyphs The glyphs, as the file holds them.
     * @return Their numbers.
     */
    private static List<Integer> getGlyphs(String glyphs)
    {
        return Arrays.stream(glyphs.split(" "))
                     .filter(glyph -> glyph.indexOf('@') > 0)
                     .map(glyph -> Integer.valueOf(glyph.substring(0, glyph.indexOf('@'))))
                     .toList();
    }

    /**
     * The glyphs drawn when a font is loaded with all the characters of its texts hold those of every text.
     *
     * @param font The name of the font, then that of its script.
     * @throws IOException If a file cannot be read.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "noto-sans-arabic arab", "amiri arab", "noto-nastaliq-urdu arab", "noto-sans-hebrew hebr",
        "noto-sans-devanagari deva", "shape-rules arab", "shape-rules deva"
    })
    void testGlyphs(String font) throws IOException
    {
        final String name = font.substring(0, font.indexOf(' '));
        final TrueTypeFont file = new TrueTypeFont(read(name + ".ttf"), name);
        final List<String> texts = readTexts(font);
        final StringBuilder characters = new StringBuilder();
        for (final String text : texts)
        {
            for (final String code : text.substring(0, text.indexOf(" = ")).split(" "))
            {
                characters.append((char) Integer.parseInt(code, 16));
            }
        }

        final BitSet glyphs = new FontScripts(file, characters.toString()).getGlyphs(file);

        for (final String text : texts)
        {
            for (final Integer glyph : getGlyphs(text.substring(text.indexOf(" = ") + 3)))
            {
                assertTrue(glyphs.get(glyph.intValue()), () -> text + " without " + glyph);
            }
        }
    }

    /**
     * Every text of a font gives the glyphs and the positions of the reference.
     *
     * @param font The name of the font, then that of its script.
     * @throws IOException If a file cannot be read.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "noto-sans-arabic arab", "amiri arab", "noto-nastaliq-urdu arab", "noto-sans-hebrew hebr",
        "noto-sans-devanagari deva", "shape-rules arab", "shape-rules deva"
    })
    void testReference(String font) throws IOException
    {
        final String[] names = font.split(" ");
        final ScriptShaper shaper = createShaper(names[0], names[1]);
        final boolean rightToLeft = !"deva".equals(names[1]);
        final ShapeBuffer buffer = new ShapeBuffer();
        for (final String text : readTexts(font))
        {
            final String[] parts = text.split(" = ");
            buffer.clear(rightToLeft);
            for (final String code : parts[0].split(" "))
            {
                buffer.add(Integer.parseInt(code, 16), buffer.getLength());
            }
            shaper.shape(buffer);

            assertEquals(parts[1], write(buffer, rightToLeft), parts[0]);
        }
    }
}
