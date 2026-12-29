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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * Test {@link GlyphLine} and the fonts and boxes that use it, with a font drawn in an image: the order of a text of two
 * directions, the carets, the parts selected, the characters under a position, the pictures of {@link TextPictures} and
 * the absence of allocation (REQ-TEXT-007, REQ-TEXT-008, REQ-TEXT-009, ADR-0607, ADR-0608).
 */
final class GlyphLineTest
{
    /** Key of the page image, 32 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("fonts/page.png");
    /** Id of the page sheet. */
    private static final ResourceKey SHEET = new ResourceKey("fonts/page.fnt");
    /** Id of the sheet of pictures. */
    private static final ResourceKey PICTURES = new ResourceKey("fonts/pictures");
    /** First Hebrew letter, 5 pixels wide. */
    private static final char ALEF = 0x05D0;
    /** Second Hebrew letter, 6 pixels wide. */
    private static final char BET = 0x05D1;
    /** The two Hebrew letters. */
    private static final String WORD = String.valueOf(ALEF) + BET;
    /** Picture of a heart. */
    private static final String HEART = String.valueOf((char) 0x2764);
    /** Character that asks for a picture. */
    private static final String SELECTOR = String.valueOf((char) 0xFE0F);
    /** Picture of a hand. */
    private static final String HAND = Character.toString(0x1F44D);
    /** A skin tone. */
    private static final String TONE = Character.toString(0x1F3FD);
    /** Icon of a button, of the private use area. */
    private static final String ICON = String.valueOf((char) 0xE000);
    /** Metrics: x, y, width, height, offset x, offset y, advance, of the space, A, B, alef, bet and the brackets. */
    private static final int[] METRICS =
    {
        0, 0, 0, 0, 0, 0, 2,
        0, 0, 3, 5, 0, 1, 4,
        3, 0, 3, 5, 0, 1, 4,
        6, 0, 4, 5, 0, 1, 5,
        10, 0, 5, 5, 0, 1, 6,
        15, 0, 2, 5, 0, 1, 3,
        17, 0, 2, 5, 0, 1, 3
    };
    /** Half opaque red. */
    private static final int TINT = 0x80FF0000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The sheets. */
    private SheetGroup group;
    /** The font. */
    private BitmapFont font;
    /** The command buffer. */
    private final CommandBuffer commands = new CommandBuffer(320, 200, 8);
    /** The line. */
    private final GlyphLine line = new GlyphLine();

    /**
     * Creates the font over a page of one cell and the pictures over four cells of 8 by 4 pixels.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        final SpriteSheet sheet = group.add(SHEET, IMAGE, new SheetGrid(32, 16, 1, 1, 0, 0));
        final SpriteSheet pictures = group.add(PICTURES, IMAGE, new SheetGrid(8, 4, 4, 4, 0, 0));
        font = new BitmapFont(sheet, 6, " AB" + WORD + "()", METRICS, new int[0]).withPictures(new TextPictures(pictures,
                                                                                                                List.of(HEART,
                                                                                                                        HAND,
                                                                                                                        ICON,
                                                                                                                        HAND + HEART)));
    }

    /**
     * Releases the sheets.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Returns the commands drawn: the source and the position of each one.
     *
     * @return The horizontal source and position, by command.
     */
    private int[] read()
    {
        final RenderCommand command = new RenderCommand();
        final int[] values = new int[commands.size() * 2];
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            values[i * 2] = command.getSourceX();
            values[i * 2 + 1] = (int) command.getX();
        }
        return values;
    }

    /**
     * The carets of a text of two directions: a letter read from right to left has its start at its right.
     */
    @Test
    void testCaret()
    {
        line.layout(font, "A " + WORD + " B", TextDirection.AUTO);

        assertEquals(6, line.getLength());
        assertEquals(23, line.getWidth());
        assertFalse(line.isRightToLeft());
        assertEquals("[0, 4, 17, 12, 17, 19, 23]",
                     Arrays.toString(new int[]
                     {
                         line.getCaretX(0), line.getCaretX(1), line.getCaretX(2), line.getCaretX(3), line.getCaretX(4),
                         line.getCaretX(5), line.getCaretX(6)
                     }));
    }

    /**
     * The character under a position, and the ends of the text off the line, in both directions.
     *
     * @param turned {@code true} for a text of right to left.
     * @param x The position.
     * @param expected The index.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, -5, 0", "false, 1, 0", "false, 2, 1", "false, 13, 3", "false, 16, 2", "false, 22, 6", "false, 99, 6",
        "true, -5, 2", "true, 1, 2", "true, 5, 1", "true, 10, 0", "true, 99, 0"
    })
    void testIndexAt(boolean turned, double x, int expected)
    {
        line.layout(font, turned ? WORD : "A " + WORD + " B", TextDirection.AUTO);

        assertEquals(turned, line.isRightToLeft());
        assertEquals(expected, line.getIndexAt(x));
    }

    /**
     * A range of two directions covers two parts, one of one direction a single part.
     */
    @Test
    void testSelect()
    {
        line.layout(font, "A " + WORD + " B", TextDirection.AUTO);

        assertEquals(2, line.select(0, 3));
        assertEquals(0, line.getLeft(0));
        assertEquals(6, line.getRight(0));
        assertEquals(12, line.getLeft(1));
        assertEquals(17, line.getRight(1));
        assertEquals(1, line.select(2, 4));
        assertEquals(6, line.getLeft(0));
        assertEquals(17, line.getRight(0));
        assertEquals(0, line.select(3, 3));
    }

    /**
     * The font draws a text in its order, brackets mirrored, by the direction of the style.
     */
    @Test
    void testDirection()
    {
        final String text = "(A) " + WORD;
        assertEquals(23, font.getWidth(text, 1));

        font.draw(commands, text, 0.0, 0.0, new TextStyle());

        assertEquals("[15, 0, 0, 3, 17, 7, 10, 12, 6, 18]", Arrays.toString(read()));
        commands.clear();

        font.draw(commands, text, 0.0, 0.0, new TextStyle().direction(TextDirection.RIGHT_TO_LEFT));

        assertEquals("[10, 0, 6, 6, 15, 13, 0, 16, 17, 20]", Arrays.toString(read()));
    }

    /**
     * Only the glyphs whole between two positions are drawn.
     */
    @Test
    void testWindow()
    {
        line.layout(font, WORD + WORD, TextDirection.AUTO);

        line.draw(commands, 100.0, 0.0, new TextStyle().scale(2), 6, 20);

        assertEquals("[6, 112, 10, 122]", Arrays.toString(read()));
    }

    /**
     * A picture replaces its characters, the longest first, with a tone or a selector after it, keeps its colors, and is
     * one stop of the caret.
     */
    @Test
    void testPictures()
    {
        final String text = "A" + HEART + SELECTOR + HAND + TONE + HAND + HEART + ICON;
        line.layout(font, text, TextDirection.AUTO);

        assertEquals(4 + 4 * 8, line.getWidth());
        assertEquals(12, line.getCaretX(3));
        assertEquals(3, line.getIndexAt(11.0));
        assertEquals(36, font.getWidth(text, 1));

        font.draw(commands, text, 0.0, 0.0, new TextStyle().tint(TINT));

        assertEquals("[0, 0, 0, 4, 8, 12, 24, 20, 16, 28]", Arrays.toString(read()));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(TINT, command.getTint());
        commands.readEntry(1, command);
        assertEquals(0x80FFFFFF, command.getTint());
        assertEquals(1.0, command.getY());
    }

    /**
     * The pictures refused: too many, twice the same characters, none, or a plain letter.
     */
    @Test
    void testInvalidPictures()
    {
        final SpriteSheet sheet = group.add(new ResourceKey("other"), IMAGE, new SheetGrid(32, 16, 1, 1, 0, 0));
        final SpriteSheet two = group.add(new ResourceKey("two"), IMAGE, new SheetGrid(16, 16, 2, 1, 0, 0));
        final List<String> twice = List.of(HEART, HEART + SELECTOR);
        final List<String> none = List.of();
        final List<String> many = List.of(HEART, ICON);
        final List<String> selector = List.of(SELECTOR);
        final List<String> letter = List.of("A");

        assertSame(sheet, new TextPictures(sheet, List.of(ICON)).getSheet());
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(null, many));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(sheet, null));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(sheet, none));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(sheet, many));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(two, twice));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(sheet, selector));
        assertThrows(IllegalArgumentException.class, () -> new TextPictures(sheet, letter));
        assertThrows(IllegalArgumentException.class, () -> font.withPictures(null));
    }

    /**
     * A box wraps a text of right to left by its words, a word too long cut at the width.
     */
    @Test
    void testBox()
    {
        final TextBox box = new TextBox(font, 14, 60, 8);
        final String text = WORD + " " + WORD + "\n" + WORD + ALEF + " A";
        box.setAlign(TextAlign.RIGHT);

        box.measure(text, 0);

        assertEquals(4, box.getLineCount());
        assertEquals(3, box.getLineStart(1));
        assertEquals(11, box.getLineWidth(1));
        assertEquals(6, box.getLineStart(2));
        assertEquals(8, box.getLineEnd(2));

        box.setSize(24, 6);
        box.draw(commands, text, 0, 0.0, 0.0);

        assertEquals(1, box.getLineCount());
        assertEquals("[10, 0, 6, 6, 10, 13, 6, 19]", Arrays.toString(read()));
    }

    /**
     * The arguments refused.
     */
    @Test
    void testInvalid()
    {
        final TextStyle style = new TextStyle();
        line.layout(font, WORD, TextDirection.AUTO);

        assertThrows(IllegalArgumentException.class, () -> line.layout(null, "", TextDirection.AUTO));
        assertThrows(IllegalArgumentException.class, () -> line.layout(font, null, TextDirection.AUTO));
        assertThrows(IllegalArgumentException.class, () -> line.layout(font, "", null));
        assertThrows(IllegalArgumentException.class, () -> line.getCaretX(-1));
        assertThrows(IllegalArgumentException.class, () -> line.getCaretX(3));
        assertThrows(IllegalArgumentException.class, () -> line.select(0, 3));
        assertThrows(IllegalArgumentException.class, () -> line.draw(null, 0.0, 0.0, style));
        assertThrows(IllegalArgumentException.class, () -> line.draw(commands, Double.NaN, 0.0, style));
        assertThrows(IllegalArgumentException.class, () -> line.draw(commands, 0.0, 0.0, null));
        assertThrows(IllegalArgumentException.class, () -> style.direction(null));
    }

    /**
     * Texts that change at each frame, in both directions and with pictures, allocate nothing once the buffers have grown.
     */
    @Test
    void testAllocation()
    {
        final TextBox box = new TextBox(font, 40, 60, 8);
        final StringBuilder text = new StringBuilder(64);
        final TextStyle style = new TextStyle();
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                text.setLength(0);
                text.append(WORD).append(' ').append(i).append(" A ").append(HEART).append(WORD);
                box.draw(commands, text, 0, 0.0, 0.0);
                font.draw(commands, text, 0.0, 0.0, style);
                line.layout(font, text, TextDirection.AUTO);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
