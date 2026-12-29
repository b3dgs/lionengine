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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.GlyphLine;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * Test the texts drawn with a font of the Arabic, Hebrew or Devanagari script loaded from its file: letters that join,
 * marks on their letter, carets inside a joined pair, words of two directions, wrapping and the absence of allocation
 * (REQ-TEXT-007, REQ-TEXT-009, ADR-0607).
 */
final class TextShapingTest
{
    /** Size of the fonts. */
    private static final int SIZE = 20;
    /** Arabic letter beh, joined on its two sides. */
    private static final String BEH = String.valueOf((char) 0x0628);
    /** Arabic letter lam. */
    private static final String LAM = String.valueOf((char) 0x0644);
    /** Arabic letter alef, joined on its right only. */
    private static final String ALEF = String.valueOf((char) 0x0627);
    /** Arabic mark, above a letter. */
    private static final String FATHA = String.valueOf((char) 0x064E);
    /** Characters of the Arabic font. */
    private static final String ARABIC = " " + BEH + LAM + ALEF + FATHA;
    /** Devanagari letter ka. */
    private static final String KA = String.valueOf((char) 0x0915);
    /** Devanagari letter ssa. */
    private static final String SSA = String.valueOf((char) 0x0937);
    /** Devanagari sign that takes the vowel out of a letter. */
    private static final String VIRAMA = String.valueOf((char) 0x094D);
    /** Devanagari vowel i, drawn before its letter. */
    private static final String VOWEL_I = String.valueOf((char) 0x093F);
    /** Characters of the Devanagari font. */
    private static final String HINDI = " " + KA + SSA + VIRAMA + VOWEL_I;
    /** Hebrew letter alef. */
    private static final String HEBREW = String.valueOf((char) 0x05D0);
    /** Hebrew point under a letter. */
    private static final String POINT = String.valueOf((char) 0x05B7);
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(true);
    /** The resources. */
    private final Resources resources = new Resources(provider);
    /** The cache. */
    private final ImageCache cache = new ImageCache(resources, new RecordingBackend());
    /** The command buffer. */
    private final CommandBuffer commands = new CommandBuffer(320, 200, 64);
    /** The line. */
    private final GlyphLine line = new GlyphLine();
    /** The group. */
    private SheetGroup group;

    /**
     * Creates the group.
     */
    @BeforeEach
    void beforeTest()
    {
        group = new SheetGroup(cache);
    }

    /**
     * Releases the group: nothing stays in the cache.
     */
    @AfterEach
    void afterTest()
    {
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * Loads a font.
     *
     * @param name The name of its file.
     * @param characters Its characters.
     * @return The font.
     * @throws IOException If the file cannot be read.
     */
    private BitmapFont load(String name, String characters) throws IOException
    {
        final ResourceKey key = new ResourceKey(name);
        try (InputStream input = TextShapingTest.class.getResourceAsStream(name))
        {
            assertNotNull(input, name);
            provider.put(key, input.readAllBytes());
        }
        return new TrueTypeLoader(resources).load(group,
                                                  new ResourceKey(name + "/sheet"),
                                                  key,
                                                  new TrueTypeSettings(SIZE, characters));
    }

    /**
     * Draws a text.
     *
     * @param font The font.
     * @param text The text.
     * @return The number of glyphs drawn.
     */
    private int draw(BitmapFont font, String text)
    {
        commands.clear();
        font.draw(commands, text, 0.0, 0.0, new TextStyle());
        return commands.size();
    }

    /**
     * The letters of Arabic take the form of their place, and join: a word is narrower than its letters alone.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testArabicForms() throws IOException
    {
        final BitmapFont font = load("noto-sans-arabic.ttf", ARABIC);
        final int alone = font.getWidth(BEH, 1);

        assertTrue(alone > 0);
        assertTrue(font.getWidth(BEH + BEH + BEH, 1) < 3 * alone);
        assertEquals(font.getAdvance(BEH.charAt(0)), alone);
    }

    /**
     * A lam then an alef become one letter; the caret still stops between the two letters, in its middle.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testJoinedPair() throws IOException
    {
        final BitmapFont font = load("amiri.ttf", ARABIC);
        line.layout(font, LAM + ALEF, TextDirection.AUTO);

        assertTrue(line.isRightToLeft());
        assertEquals(line.getWidth(), line.getCaretX(0));
        assertTrue(line.getCaretX(1) > 0);
        assertTrue(line.getCaretX(1) < line.getWidth());
        assertEquals(0, line.getCaretX(2));
        assertEquals(1, line.getIndexAt(line.getCaretX(1)));
    }

    /**
     * A mark is drawn above its letter, takes no width, and is not a stop of the caret.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testMarks() throws IOException
    {
        final BitmapFont font = load("noto-sans-arabic.ttf", ARABIC);
        line.layout(font, BEH + FATHA + BEH, TextDirection.AUTO);
        assertEquals(font.getWidth(BEH + BEH, 1), line.getWidth());
        assertEquals(2, line.getIndexAt(line.getCaretX(2)));

        final BitmapFont hebrew = load("noto-sans-hebrew.ttf", " " + HEBREW + POINT);
        assertEquals(hebrew.getWidth(HEBREW, 1), hebrew.getWidth(HEBREW + POINT, 1));
        assertEquals(2, draw(hebrew, HEBREW + POINT));
        final RenderCommand command = new RenderCommand();
        int lowest = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            lowest = Math.max(lowest, (int) command.getY());
        }
        assertTrue(lowest > SIZE / 2, "point at " + lowest);
    }

    /**
     * The Devanagari vowel i is drawn before the letters it follows, and a joined group of letters is one glyph.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testHindi() throws IOException
    {
        final BitmapFont font = load("noto-sans-devanagari.ttf", HINDI);
        final String group1 = KA + VIRAMA + SSA;

        assertEquals(1, draw(font, group1));
        assertEquals(2, draw(font, group1 + VOWEL_I));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final int height = command.getSourceHeight();
        commands.readEntry(1, command);
        assertTrue(command.getX() > 0.0);
        assertTrue(height > command.getSourceHeight(), "the vowel rises over the letters");

        line.layout(font, group1 + VOWEL_I + KA, TextDirection.AUTO);
        assertFalse(line.isRightToLeft());
        assertEquals(line.getCaretX(4), line.getCaretX(5) - font.getWidth(KA, 1));
    }

    /**
     * A box wraps an Arabic text between its words: each line is shaped alone and fits.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testBox() throws IOException
    {
        final BitmapFont font = load("noto-sans-arabic.ttf", ARABIC);
        final String word = BEH + LAM + ALEF + BEH;
        final int width = font.getWidth(word, 1);
        final TextBox box = new TextBox(font, width + 1, 200, 8);

        box.measure(word + " " + word + " " + word, 0);

        assertEquals(3, box.getLineCount());
        assertEquals(width, box.getTextWidth());
        assertEquals(3 * word.length() + 2, box.getEnd());
    }

    /**
     * A script the font was not asked for is not read, and its letters are not drawn.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testNotAsked() throws IOException
    {
        final BitmapFont font = load("noto-sans-arabic.ttf", " ");

        assertFalse(font.has(BEH.charAt(0)));
        assertEquals(0, draw(font, BEH));
    }

    /**
     * Shaped texts that change at each frame allocate nothing once the buffers have grown.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testAllocation() throws IOException
    {
        final BitmapFont arabic = load("noto-sans-arabic.ttf", ARABIC);
        final BitmapFont hindi = load("noto-sans-devanagari.ttf", HINDI);
        final BitmapFont hebrew = load("noto-sans-hebrew.ttf", " " + HEBREW + POINT);
        final TextBox box = new TextBox(arabic, 60, 200, 8);
        final StringBuilder text = new StringBuilder(64);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 200; i++)
            {
                commands.clear();
                text.setLength(0);
                text.append(BEH).append(FATHA).append(i % 2 == 0 ? LAM : BEH).append(ALEF).append(' ').append(BEH);
                box.draw(commands, text, 0, 0.0, 0.0);
                text.setLength(0);
                text.append(KA).append(VIRAMA).append(i % 2 == 0 ? KA : SSA).append(VOWEL_I);
                line.layout(hindi, text, TextDirection.AUTO);
                text.setLength(0);
                text.append(HEBREW).append(i % 2 == 0 ? POINT : HEBREW);
                line.layout(hebrew, text, TextDirection.AUTO);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
