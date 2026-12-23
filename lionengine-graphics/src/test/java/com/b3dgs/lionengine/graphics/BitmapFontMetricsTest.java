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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link BitmapFont} with glyph metrics: rectangles, offsets, advances, kerning, the fallbacks, supplementary
 * characters, the width, the commands, the refusals and the absence of allocation (REQ-TEXT-001, ADR-0195).
 */
final class BitmapFontMetricsTest
{
    /** Key of the page image, 32 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("fonts/page.png");
    /** Id of the page sheet. */
    private static final ResourceKey SHEET = new ResourceKey("fonts/page.fnt");
    /** Characters of the glyphs, in glyph order. */
    private static final String CHARACTERS = " AVTo?i-";
    /** Metrics: x, y, width, height, offset x, offset y, advance. */
    private static final int[] METRICS =
    {
        0, 0, 0, 0, 0, 0, 3,
        0, 0, 5, 7, 0, 1, 6,
        5, 0, 5, 7, 0, 1, 6,
        10, 0, 5, 7, 0, 1, 6,
        15, 0, 4, 5, 1, 3, 5,
        19, 0, 4, 7, 0, 1, 5,
        23, 0, 1, 7, -1, 1, 2,
        24, 0, 0, 0, 0, 0, 2
    };
    /** Kerning: first, second, amount. */
    private static final int[] KERNING =
    {
        'A', 'V', -1,
        'V', 'A', -1,
        'T', 'o', -2,
        ' ', 'A', 1
    };
    /** Line height. */
    private static final int LINE_HEIGHT = 10;
    /** Tint of the tests. */
    private static final int TINT = 0xFF2DE2E6;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns a supplementary character, a high and a low surrogate.
     *
     * @return The two characters.
     */
    private static String supplementary()
    {
        return new StringBuilder().append((char) 0xD83D).append((char) 0xDE00).toString();
    }

    /** The image cache. */
    private ImageCache cache;
    /** The sheets. */
    private SheetGroup group;
    /** The sheet of the page. */
    private SpriteSheet sheet;
    /** The font. */
    private BitmapFont font;
    /** The command buffer. */
    private CommandBuffer commands;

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
        sheet = group.add(SHEET, IMAGE, new SheetGrid(32, 16, 1, 1, 0, 0));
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
     * Each character takes its glyph and its advance, with the fallbacks of ADR-0111; a character without glyph
     * advances as the space.
     */
    @Test
    void testGlyphsAndAdvances()
    {
        assertEquals(1, font.getGlyph('A'));
        assertEquals(1, font.getGlyph('a'));
        assertEquals(5, font.getGlyph('z'));
        assertEquals(BitmapFont.NO_GLYPH, font.getGlyph(' '));
        assertEquals(6, font.getAdvance('A'));
        assertEquals(5, font.getAdvance('o'));
        assertEquals(3, font.getAdvance(' '));
        assertEquals(5, font.getAdvance('z'));
        assertEquals(LINE_HEIGHT, font.getLineHeight());
        assertSame(sheet, font.getSheet());

        final BitmapFont noQuestion = new BitmapFont(sheet, LINE_HEIGHT, " AV", new int[]
        {
            0, 0, 0, 0, 0, 0, 3, 0, 0, 5, 7, 0, 1, 6, 5, 0, 5, 7, 0, 1, 6
        }, new int[0]);
        assertEquals(BitmapFont.NO_GLYPH, noQuestion.getGlyph('z'));
        assertEquals(3, noQuestion.getAdvance('z'));
    }

    /**
     * The width is the sum of the advances and of the kerning amounts, the space taking part, times the scale.
     */
    @Test
    void testWidth()
    {
        assertEquals(0, font.getWidth("", 1));
        assertEquals(11, font.getWidth("AV", 1));
        assertEquals(16, font.getWidth("AVA", 1));
        assertEquals(9, font.getWidth("To", 1));
        assertEquals(16, font.getWidth("A A", 1));
        assertEquals(11, font.getWidth("av", 1));
        assertEquals(22, font.getWidth(new StringBuilder("AV"), 2));
        assertEquals(-1, font.getKerning(1, 2));
        assertEquals(0, font.getKerning(2, 3));
        assertEquals(0, font.getKerning(BitmapFont.NO_GLYPH, 1));
    }

    /**
     * Each glyph is drawn from its rectangle at its offset from the pen, kerning included, scaled, tinted, on the layer
     * of the style; the space is not drawn.
     */
    @Test
    void testDraw()
    {
        font.draw(commands, "AV o", 10.0, 20.0, new TextStyle().scale(2).tint(TINT).layer(3));

        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0, command.getSourceX());
        assertEquals(5, command.getSourceWidth());
        assertEquals(7, command.getSourceHeight());
        assertEquals(10.0F, command.getX());
        assertEquals(22.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(TINT, command.getTint());
        assertEquals(3, command.getLayer());
        commands.readEntry(1, command);
        assertEquals(5, command.getSourceX());
        assertEquals(20.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(15, command.getSourceX());
        assertEquals(4, command.getSourceWidth());
        assertEquals(5, command.getSourceHeight());
        assertEquals(40.0F, command.getX());
        assertEquals(26.0F, command.getY());
        assertEquals(sheet.getImage().getTexture(), command.getTexture());
    }

    /**
     * A negative offset moves the glyph left of the pen; a glyph of zero size adds no command but advances.
     */
    @Test
    void testOffsetAndEmptyGlyph()
    {
        font.draw(commands, "Ai-A", 0.0, 0.0, new TextStyle().tint(TINT));

        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(5.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(10.0F, command.getX());
    }

    /**
     * The position is the left edge, the center or the right edge of the text, kerning included.
     */
    @Test
    void testAlign()
    {
        font.draw(commands, "AV", 100.0, 0.0, new TextStyle().align(TextAlign.CENTER).tint(TINT));
        font.draw(commands, "AV", 100.0, 0.0, new TextStyle().align(TextAlign.RIGHT).tint(TINT));

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(95.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(89.0F, command.getX());
    }

    /**
     * Kerning follows the glyphs drawn after the fallbacks, and is not applied around a character without glyph.
     */
    @Test
    void testKerningAndFallbacks()
    {
        font.draw(commands, "aV", 0.0, 0.0, new TextStyle().tint(TINT));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(5.0F, command.getX());

        final BitmapFont noQuestion = new BitmapFont(sheet, LINE_HEIGHT, " AV", new int[]
        {
            0, 0, 0, 0, 0, 0, 3, 0, 0, 5, 7, 0, 1, 6, 5, 0, 5, 7, 0, 1, 6
        }, new int[]
        {
            'A', 'V', -1
        });
        commands.clear();
        noQuestion.draw(commands, "AzV", 0.0, 0.0, new TextStyle().tint(TINT));

        assertEquals(15, noQuestion.getWidth("AzV", 1));
        assertEquals(2, commands.size());
        commands.readEntry(1, command);
        assertEquals(9.0F, command.getX());
    }

    /**
     * A supplementary character is one missing character: drawn once as {@code ?}, advancing once; a lone surrogate is
     * a missing character.
     */
    @Test
    void testSupplementaryCharacter()
    {
        final String text = "A" + supplementary() + "V";
        font.draw(commands, text, 0.0, 0.0, new TextStyle().tint(TINT));

        assertEquals(17, font.getWidth(text, 1));
        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(19, command.getSourceX());
        assertEquals(6.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(11.0F, command.getX());

        final String lone = supplementary().substring(0, 1) + "A";
        assertEquals(11, font.getWidth(lone, 1));
        assertEquals(5, font.getGlyph(lone.charAt(0)));
        assertEquals(5, font.getGlyph(supplementary().charAt(1)));
    }

    /**
     * The arrays given are copied.
     */
    @Test
    void testCopies()
    {
        final int[] metrics = METRICS.clone();
        final int[] kerning = KERNING.clone();
        final BitmapFont copy = new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, metrics, kerning);
        metrics[BitmapFont.GLYPH_METRICS + BitmapFont.ADVANCE] = 1;
        kerning[2] = 4;

        assertEquals(11, copy.getWidth("AV", 1));
    }

    /**
     * Invalid fonts are refused.
     */
    @Test
    void testRefusals()
    {
        final int[] empty = new int[0];
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(null, LINE_HEIGHT, CHARACTERS, METRICS, empty));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, null, METRICS, empty));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, "", empty, empty));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, null, empty));
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, null));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, 0, CHARACTERS, METRICS, empty));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, " A", METRICS, empty));
        final int[] partial =
        {
            'A', 'V'
        };
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, partial));
        final int[] one =
        {
            0, 0, 5, 7, 0, 1, 6
        };
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, "A", one, empty));
        final int[] twice = METRICS.clone();
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, " AVTo?iA", twice, empty));
    }

    /**
     * Negative metrics, rectangles outside the image and invalid kerning pairs are refused.
     */
    @Test
    void testMetricRefusals()
    {
        final int[] empty = new int[0];
        for (final int metric : new int[]
        {
            BitmapFont.X, BitmapFont.Y, BitmapFont.WIDTH, BitmapFont.HEIGHT, BitmapFont.ADVANCE
        })
        {
            final int[] negative = METRICS.clone();
            negative[BitmapFont.GLYPH_METRICS + metric] = -1;
            assertThrows(IllegalArgumentException.class,
                         () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, negative, empty));
        }
        final int[] wide = METRICS.clone();
        wide[BitmapFont.GLYPH_METRICS + BitmapFont.X] = 30;
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, wide, empty));
        final int[] tall = METRICS.clone();
        tall[BitmapFont.GLYPH_METRICS + BitmapFont.Y] = 10;
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, tall, empty));
        final int[] unlisted =
        {
            'A', 'Z', -1
        };
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, unlisted));
        final int[] outside =
        {
            -2, 'A', -1
        };
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, outside));
        final int[] twice =
        {
            'A', 'V', -1, 'A', 'V', 2
        };
        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(sheet, LINE_HEIGHT, CHARACTERS, METRICS, twice));
    }

    /**
     * Drawing and measuring a reused text buffer with kerning allocates nothing in the steady state (ADR-0019).
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final TextStyle style = new TextStyle().align(TextAlign.CENTER).scale(2).tint(TINT);
        final StringBuilder text = new StringBuilder(16);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                text.setLength(0);
                text.append("AVTo ").append(i);
                font.draw(commands, text, 0.0, 0.0, style);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
