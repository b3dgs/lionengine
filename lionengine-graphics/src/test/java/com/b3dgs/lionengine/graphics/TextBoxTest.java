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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/**
 * Test {@link TextBox}: each rule of the layout (wrapping, line ends, spaces, lines kept, paging), the alignments, the
 * spacing and the scale, kerning inside a line only, a grid font and a file font of equal advances, the refusals and
 * the absence of allocation (REQ-TEXT-003, ADR-0195).
 */
final class TextBoxTest
{
    /** Key of the page image, 32 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("fonts/page.png");
    /** Id of the page sheet. */
    private static final ResourceKey SHEET = new ResourceKey("fonts/page.fnt");
    /** Id of the grid sheet. */
    private static final ResourceKey GRID = new ResourceKey("fonts/grid");
    /** Characters of the glyphs, in glyph order. */
    private static final String CHARACTERS = " ABV?W";
    /** Metrics: x, y, width, height, offset x, offset y, advance; {@code W} is 12 pixels wide. */
    private static final int[] METRICS =
    {
        0, 0, 0, 0, 0, 0, 2,
        0, 0, 3, 5, 0, 1, 4,
        3, 0, 3, 5, 0, 1, 4,
        6, 0, 3, 5, 0, 1, 4,
        9, 0, 3, 5, 0, 1, 4,
        12, 0, 12, 5, 0, 1, 12
    };
    /** Kerning: first, second, amount. */
    private static final int[] KERNING =
    {
        'A', 'V', -1,
        'V', 'A', -1
    };
    /** Line height. */
    private static final int LINE_HEIGHT = 6;
    /** Tint of the tests. */
    private static final int TINT = 0xFF2DE2E6;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The image cache. */
    private ImageCache cache;
    /** The sheets. */
    private SheetGroup group;
    /** The font. */
    private BitmapFont font;
    /** The command buffer. */
    private CommandBuffer commands;

    /**
     * Checks the lines of the last layout.
     *
     * @param box The box.
     * @param lines The first index, the index after the last drawn character and the width of each line.
     */
    private static void assertLines(TextBox box, int[]... lines)
    {
        assertEquals(lines.length, box.getLineCount());
        for (int i = 0; i < lines.length; i++)
        {
            assertEquals(lines[i][0], box.getLineStart(i), "start of line " + i);
            assertEquals(lines[i][1], box.getLineEnd(i), "end of line " + i);
            assertEquals(lines[i][2], box.getLineWidth(i), "width of line " + i);
        }
    }

    /**
     * Returns a line.
     *
     * @param start The first index.
     * @param end The index after the last drawn character.
     * @param width The width.
     * @return The line.
     */
    private static int[] line(int start, int end, int width)
    {
        return new int[]
        {
            start, end, width
        };
    }

    /**
     * Creates the font over a page of one cell.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(SHEET, IMAGE, new SheetGrid(32, 16, 1, 1, 0, 0));
        font = new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, KERNING);
        commands = new CommandBuffer(320, 200, 8);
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
     * Before any call the box has no layout.
     */
    @Test
    void testNoLayout()
    {
        final TextBox box = new TextBox(font, 10, 10, 1);

        assertEquals(0, box.getLineCount());
        assertEquals(0, box.getTextWidth());
        assertEquals(0, box.getTextHeight());
        assertEquals(0, box.getEnd());
    }

    /**
     * A line takes words while it fits and ends before the spaces preceding the word that does not fit; those spaces
     * are skipped.
     */
    @Test
    void testWrapAtLastSpace()
    {
        final TextBox box = new TextBox(font, 20, 100, 8);

        box.measure("AB AB AB", 0);
        assertLines(box, line(0, 5, 18), line(6, 8, 8));
        assertEquals(18, box.getTextWidth());
        assertEquals(2 * LINE_HEIGHT, box.getTextHeight());
        assertEquals(8, box.getEnd());

        box.measure("AB AB   AB", 0);
        assertLines(box, line(0, 5, 18), line(8, 10, 8));

        box.setSize(18, 100);
        box.measure("AB AB", 0);
        assertLines(box, line(0, 5, 18));
    }

    /**
     * A {@code \n} ends a line, with a {@code \r} right before it; a lone {@code \r} is a character like any other.
     */
    @Test
    void testLineFeeds()
    {
        final TextBox box = new TextBox(font, 100, 100, 8);

        box.measure("AB\nAB", 0);
        assertLines(box, line(0, 2, 8), line(3, 5, 8));

        box.measure("AB\r\nAB", 0);
        assertLines(box, line(0, 2, 8), line(4, 6, 8));

        box.measure("A\rB", 0);
        assertLines(box, line(0, 3, 12));

        box.measure("AB\r", 0);
        assertLines(box, line(0, 3, 12));
    }

    /**
     * A word wider than the box on a line of its own is broken after its last character that fits; after a word it
     * first moves to the next line.
     */
    @Test
    void testLongWord()
    {
        final TextBox box = new TextBox(font, 10, 100, 8);

        box.measure("ABABA", 0);
        assertLines(box, line(0, 2, 8), line(2, 4, 8), line(4, 5, 4));

        box.measure("A ABABA", 0);
        assertLines(box, line(0, 1, 4), line(2, 4, 8), line(4, 6, 8), line(6, 7, 4));
    }

    /**
     * A glyph wider than the box is laid out alone on its line, overflowing it.
     */
    @Test
    void testWideGlyph()
    {
        final TextBox box = new TextBox(font, 10, 100, 8);

        box.measure("WA", 0);
        assertLines(box, line(0, 1, 12), line(1, 2, 4));
        assertEquals(12, box.getTextWidth());

        box.measure("AW", 0);
        assertLines(box, line(0, 1, 4), line(1, 2, 12));

        box.measure("A W A", 0);
        assertLines(box, line(0, 1, 4), line(2, 3, 12), line(4, 5, 4));
    }

    /**
     * Spaces at the start of the text or after a {@code \n} are kept and measured; trailing spaces are not measured,
     * and consumed at the end of the text.
     */
    @Test
    void testSpaces()
    {
        final TextBox box = new TextBox(font, 20, 100, 8);

        box.measure("  AB", 0);
        assertLines(box, line(0, 4, 12));

        box.measure("A\n  B", 0);
        assertLines(box, line(0, 1, 4), line(2, 5, 8));

        box.measure("AB   ", 0);
        assertLines(box, line(0, 2, 8));
        assertEquals(5, box.getEnd());

        box.measure("AB  \nA", 0);
        assertLines(box, line(0, 2, 8), line(5, 6, 4));

        box.measure("   ", 0);
        assertLines(box, line(0, 0, 0));
        assertEquals(3, box.getEnd());
    }

    /**
     * An indentation wider than the box keeps the word on the next line, the line of spaces being empty.
     */
    @Test
    void testWideIndentation()
    {
        final TextBox box = new TextBox(font, 10, 100, 8);

        box.measure("      A", 0);

        assertLines(box, line(0, 0, 0), line(6, 7, 4));
    }

    /**
     * Two {@code \n} in a row make an empty line; a {@code \n} at the end of the text adds none.
     */
    @Test
    void testEmptyLines()
    {
        final TextBox box = new TextBox(font, 100, 100, 8);

        box.measure("A\n\nB", 0);
        assertLines(box, line(0, 1, 4), line(2, 2, 0), line(3, 4, 4));
        assertEquals(3 * LINE_HEIGHT, box.getTextHeight());

        box.measure("A\n", 0);
        assertLines(box, line(0, 1, 4));
        assertEquals(2, box.getEnd());

        box.measure("A\n\n", 0);
        assertLines(box, line(0, 1, 4), line(2, 2, 0));
        assertEquals(3, box.getEnd());

        box.measure("\n", 0);
        assertLines(box, line(0, 0, 0));
        assertEquals(1, box.getEnd());
    }

    /**
     * The lines laid out are limited by the capacity and by the whole lines fitting the height, spacing included.
     */
    @Test
    void testLimits()
    {
        final TextBox capacity = new TextBox(font, 100, 100, 2);
        capacity.measure("A\nB\nA", 0);
        assertLines(capacity, line(0, 1, 4), line(2, 3, 4));
        assertEquals(4, capacity.getEnd());

        final TextBox box = new TextBox(font, 100, 13, 8);
        box.measure("A\nB\nA", 0);
        assertEquals(2, box.getLineCount());

        box.setSpacing(1);
        box.measure("A\nB\nA", 0);
        assertEquals(2, box.getLineCount());
        assertEquals(13, box.getTextHeight());

        box.setSize(100, 12);
        box.measure("A\nB\nA", 0);
        assertEquals(1, box.getLineCount());
        assertEquals(2, box.getEnd());
    }

    /**
     * A box lower than a line still lays out one line while text remains, so that paging progresses.
     */
    @Test
    void testAtLeastOneLine()
    {
        final TextBox box = new TextBox(font, 100, 3, 8);

        box.measure("A\nB", 0);
        assertLines(box, line(0, 1, 4));
        assertEquals(LINE_HEIGHT, box.getTextHeight());
        assertEquals(2, box.getEnd());
    }

    /**
     * Each page starts at the end of the previous one, until the end of the text.
     */
    @Test
    void testPaging()
    {
        final String text = "AB AB AB AB AB";
        final TextBox box = new TextBox(font, 10, 100, 2);

        box.measure(text, 0);
        assertLines(box, line(0, 2, 8), line(3, 5, 8));
        assertEquals(6, box.getEnd());

        box.measure(text, box.getEnd());
        assertLines(box, line(6, 8, 8), line(9, 11, 8));
        assertEquals(12, box.getEnd());

        box.measure(text, box.getEnd());
        assertLines(box, line(12, 14, 8));
        assertEquals(text.length(), box.getEnd());
    }

    /**
     * From the end of the text nothing is laid out.
     */
    @Test
    void testStartAtLength()
    {
        final TextBox box = new TextBox(font, 10, 100, 2);
        box.measure("AB AB", 0);

        box.draw(commands, "AB", 2, 0.0, 0.0);

        assertEquals(0, box.getLineCount());
        assertEquals(0, box.getTextWidth());
        assertEquals(0, box.getTextHeight());
        assertEquals(2, box.getEnd());
        assertEquals(0, commands.size());
    }

    /**
     * A no-break space is a character like any other, not a break opportunity; a supplementary character is one
     * character.
     */
    @Test
    void testSpecialCharacters()
    {
        final TextBox box = new TextBox(font, 10, 100, 8);

        box.measure("A" + (char) 0xA0 + "B", 0);
        assertLines(box, line(0, 2, 8), line(2, 3, 4));

        box.measure("A" + (char) 0xD83D + (char) 0xDE00 + "B", 0);
        assertLines(box, line(0, 3, 8), line(3, 4, 4));
    }

    /**
     * Each glyph is drawn at its offset from the pen of its line, the lines placed one pitch apart from the top-left
     * corner of the box, with the tint and the layer of the box.
     */
    @Test
    void testDraw()
    {
        final TextBox box = new TextBox(font, 20, 30, 8);
        box.setTint(TINT);
        box.setLayer(3);

        box.draw(commands, "AB\nA", 0, 10.0, 20.0);

        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(10.0F, command.getX());
        assertEquals(21.0F, command.getY());
        assertEquals(0, command.getSourceX());
        commands.readEntry(1, command);
        assertEquals(14.0F, command.getX());
        assertEquals(3, command.getSourceX());
        commands.readEntry(2, command);
        assertEquals(10.0F, command.getX());
        assertEquals(27.0F, command.getY());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(TINT, command.getTint());
        assertEquals(3, command.getLayer());
        assertEquals(font.getSheet().getImage().getTexture(), command.getTexture());
        assertEquals(8, box.getTextWidth());
        assertEquals(12, box.getTextHeight());
        assertEquals(4, box.getEnd());
    }

    /**
     * Each line is placed on its own by the horizontal alignment.
     *
     * @param align The alignment.
     * @param first The left edge of the first line, 8 pixels wide.
     * @param second The left edge of the second line, 4 pixels wide.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "LEFT, 10, 10", "CENTER, 16, 18", "RIGHT, 22, 26"
    })
    void testAlign(TextAlign align, float first, float second)
    {
        final TextBox box = new TextBox(font, 20, 30, 8);
        box.setAlign(align);

        box.draw(commands, "AB\nA", 0, 10.0, 20.0);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(first, command.getX());
        commands.readEntry(2, command);
        assertEquals(second, command.getX());
    }

    /**
     * The lines are placed together by the vertical alignment.
     *
     * @param align The alignment.
     * @param top The top edge of the first line.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "TOP, 20", "MIDDLE, 29", "BOTTOM, 38"
    })
    void testVerticalAlign(VerticalAlign align, float top)
    {
        final TextBox box = new TextBox(font, 20, 30, 8);
        box.setVerticalAlign(align);

        box.draw(commands, "AB\nA", 0, 10.0, 20.0);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(top + 1.0F, command.getY());
        commands.readEntry(2, command);
        assertEquals(top + LINE_HEIGHT + 1.0F, command.getY());
    }

    /**
     * A line wider than the box and lines higher than the box are centered by a division rounded down, overflowing on
     * both sides.
     */
    @Test
    void testCenterOverflow()
    {
        final TextBox box = new TextBox(font, 10, 3, 8);
        box.setAlign(TextAlign.CENTER);
        box.setVerticalAlign(VerticalAlign.MIDDLE);

        box.draw(commands, "W", 0, 0.0, 0.0);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-1.0F, command.getX());
        assertEquals(-1.0F, command.getY());
    }

    /**
     * The scale multiplies the widths, the offsets and the pitch; the spacing adds to the pitch, at scale.
     */
    @Test
    void testSpacingAndScale()
    {
        final TextBox box = new TextBox(font, 30, 100, 8);
        box.setScale(2);
        box.setSpacing(1);

        box.draw(commands, "AB AB", 0, 10.0, 20.0);

        assertLines(box, line(0, 2, 16), line(3, 5, 16));
        assertEquals(16, box.getTextWidth());
        assertEquals(26, box.getTextHeight());
        assertEquals(4, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(10.0F, command.getX());
        assertEquals(22.0F, command.getY());
        commands.readEntry(1, command);
        assertEquals(18.0F, command.getX());
        assertEquals(2.0F, command.getScaleX());
        commands.readEntry(2, command);
        assertEquals(36.0F, command.getY());

        box.setScale(1);
        assertEquals(16, box.getTextWidth());
    }

    /**
     * Kerning applies between the characters of one line, not across a line end, a wrap or a broken word.
     */
    @Test
    void testKerningInsideLine()
    {
        final TextBox box = new TextBox(font, 100, 100, 8);
        box.measure("AV", 0);
        assertLines(box, line(0, 2, 7));

        box.draw(commands, "A\nV", 0, 0.0, 0.0);
        assertLines(box, line(0, 1, 4), line(2, 3, 4));

        box.setSize(8, 100);
        commands.clear();
        box.draw(commands, "AVA", 0, 0.0, 0.0);
        assertLines(box, line(0, 2, 7), line(2, 3, 4));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(3.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(0.0F, command.getX());

        box.measure("A VA", 0);
        assertLines(box, line(0, 1, 4), line(2, 4, 7));
    }

    /**
     * A grid font and a file font of equal advances lay a text out the same way.
     */
    @Test
    void testGridAndFileFonts()
    {
        final SpriteSheet sheet = group.add(GRID, IMAGE, new SheetGrid(4, LINE_HEIGHT));
        final BitmapFont grid = new BitmapFont(sheet, " ABV?", 4);
        final int[] metrics = new int[5 * BitmapFont.GLYPH_METRICS];
        for (int i = 0; i < 5; i++)
        {
            metrics[i * BitmapFont.GLYPH_METRICS + BitmapFont.ADVANCE] = 4;
        }
        final BitmapFont file = new BitmapFont(sheet, LINE_HEIGHT, " ABV?", metrics, new int[0]);
        final String text = "  AB VA\nBBBBBBB A  B\n\nVV VA AAAAAAAAAAAA ";
        for (final int width : new int[]
        {
            5, 8, 13, 20, 33
        })
        {
            final TextBox first = new TextBox(grid, width, 100, 16);
            final TextBox second = new TextBox(file, width, 100, 16);
            first.measure(text, 0);
            second.measure(text, 0);

            assertEquals(first.getLineCount(), second.getLineCount());
            assertEquals(first.getTextWidth(), second.getTextWidth());
            assertEquals(first.getTextHeight(), second.getTextHeight());
            assertEquals(first.getEnd(), second.getEnd());
            for (int i = 0; i < first.getLineCount(); i++)
            {
                assertEquals(first.getLineStart(i), second.getLineStart(i));
                assertEquals(first.getLineEnd(i), second.getLineEnd(i));
                assertEquals(first.getLineWidth(i), second.getLineWidth(i));
            }
        }
    }

    /**
     * Invalid boxes and settings are refused, the settings left unchanged.
     */
    @Test
    void testRefusedSettings()
    {
        assertThrows(IllegalArgumentException.class, () -> new TextBox(null, 10, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new TextBox(font, 0, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new TextBox(font, 10, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new TextBox(font, 10, 10, 0));
        final TextBox box = new TextBox(font, 10, 100, 8);
        assertThrows(IllegalArgumentException.class, () -> box.setSize(0, 10));
        assertThrows(IllegalArgumentException.class, () -> box.setSize(10, 0));
        assertThrows(IllegalArgumentException.class, () -> box.setAlign(null));
        assertThrows(IllegalArgumentException.class, () -> box.setVerticalAlign(null));
        assertThrows(IllegalArgumentException.class, () -> box.setSpacing(-1));
        assertThrows(IllegalArgumentException.class, () -> box.setScale(0));

        box.draw(commands, "AB AB", 0, 0.0, 0.0);

        assertLines(box, line(0, 2, 8), line(3, 5, 8));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(6.0F, command.getY() - 1.0F);
    }

    /**
     * Invalid calls are refused: nothing is added and the last layout is kept.
     */
    @Test
    void testRefusedCalls()
    {
        final TextBox box = new TextBox(font, 10, 100, 8);
        box.measure("AB AB", 0);

        assertThrows(IllegalArgumentException.class, () -> box.measure(null, 0));
        assertThrows(IllegalArgumentException.class, () -> box.measure("A", -1));
        assertThrows(IllegalArgumentException.class, () -> box.measure("A", 2));
        assertThrows(IllegalArgumentException.class, () -> box.draw(null, "A", 0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.draw(commands, null, 0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.draw(commands, "A", 2, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> box.draw(commands, "A", 0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> box.draw(commands, "A", 0, 0.0, Double.POSITIVE_INFINITY));
        group.release();
        assertThrows(IllegalStateException.class, () -> box.draw(commands, "A", 0, 0.0, 0.0));

        assertEquals(0, commands.size());
        assertLines(box, line(0, 2, 8), line(3, 5, 8));
        assertEquals(5, box.getEnd());
        box.measure("A", 0);
        assertLines(box, line(0, 1, 4));
    }

    /**
     * The window over a line reads the text in place.
     */
    @Test
    void testRange()
    {
        final TextRange range = new TextRange();
        range.set("ABVA", 1, 3);

        assertEquals(2, range.length());
        assertEquals('V', range.charAt(1));
        assertEquals("BV", range.toString());
        assertEquals("V", range.subSequence(1, 2).toString());
        range.clear();
        assertEquals(0, range.length());
    }

    /**
     * Measuring and drawing a reused text buffer allocates nothing in the steady state (ADR-0019).
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final TextBox box = new TextBox(font, 20, 30, 4);
        box.setAlign(TextAlign.CENTER);
        box.setVerticalAlign(VerticalAlign.MIDDLE);
        final StringBuilder text = new StringBuilder(32);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                text.setLength(0);
                text.append("AV BA\r\nW ").append(i).append(" AB  AB");
                box.measure(text, 0);
                box.draw(commands, text, box.getEnd() / 2, 0.0, 0.0);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
