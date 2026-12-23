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
 * Test {@link BitmapFont}: the glyph of each character, the case and fallback rules, the width, the commands of a text
 * for each alignment, the refusals and the absence of allocation (REQ-SPRITE-011, ADR-0111).
 */
final class BitmapFontTest
{
    /** Key of the font image: 4 columns by 2 rows of 8 by 8 cells. */
    private static final ResourceKey IMAGE = new ResourceKey("fonts/small.png");
    /** Id of the font sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/small");
    /** Characters of the cells. */
    private static final String CHARACTERS = " ABC?01";
    /** Advance of a character. */
    private static final int ADVANCE = 6;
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
     * Creates the font over an image of 8 cells.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        font = new BitmapFont(group.add(SHEET, IMAGE, new SheetGrid(8, 8)), CHARACTERS, ADVANCE);
        commands = new CommandBuffer(320, 200, 4);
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
     * Listed characters take their cell, a lower-case one its upper-case form, a missing one {@code ?}; a space is
     * never drawn.
     */
    @Test
    void testGlyphs()
    {
        assertEquals(1, font.getGlyph('A'));
        assertEquals(3, font.getGlyph('C'));
        assertEquals(6, font.getGlyph('1'));
        assertEquals(2, font.getGlyph('b'));
        assertEquals(4, font.getGlyph('Z'));
        assertEquals(4, font.getGlyph('é'));
        assertEquals(BitmapFont.NO_GLYPH, font.getGlyph(' '));
        assertEquals(ADVANCE, font.getAdvance('A'));
        assertEquals(ADVANCE, font.getAdvance(' '));
        assertEquals(ADVANCE, font.getAdvance('Z'));
        assertEquals(8, font.getLineHeight());
        assertSame(group.get(SHEET), font.getSheet());
    }

    /**
     * Without {@code ?} in the font, a missing character is not drawn.
     */
    @Test
    void testNoFallback()
    {
        final BitmapFont digits = new BitmapFont(font.getSheet(), "0123", ADVANCE);

        assertEquals(BitmapFont.NO_GLYPH, digits.getGlyph('A'));
        digits.draw(commands, "1A2", 0.0, 0.0, new TextStyle().tint(TINT));

        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(12.0F, command.getX());
    }

    /**
     * The width is the number of characters times the advance, times the scale.
     */
    @Test
    void testWidth()
    {
        assertEquals(0, font.getWidth("", 1));
        assertEquals(18, font.getWidth("A B", 1));
        assertEquals(36, font.getWidth(new StringBuilder("A B"), 2));
    }

    /**
     * Each drawn character adds one command from its cell, at its advance, scaled, tinted, on the layer of the style;
     * spaces only advance.
     */
    @Test
    void testDraw()
    {
        font.draw(commands, "AB C", 10.0, 20.0, new TextStyle().scale(2).tint(TINT).layer(7));

        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(8, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(8, command.getSourceWidth());
        assertEquals(8, command.getSourceHeight());
        assertEquals(10.0F, command.getX());
        assertEquals(20.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(TINT, command.getTint());
        assertEquals(7, command.getLayer());
        commands.readEntry(1, command);
        assertEquals(22.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(24, command.getSourceX());
        assertEquals(46.0F, command.getX());
        assertEquals(font.getSheet().getImage().getTexture(), command.getTexture());
    }

    /**
     * The position is the left edge, the center or the right edge of the text.
     */
    @Test
    void testAlign()
    {
        font.draw(commands, "ABC", 100.0, 0.0, new TextStyle().align(TextAlign.CENTER).tint(TINT));
        font.draw(commands, "ABC", 100.0, 0.0, new TextStyle().align(TextAlign.RIGHT).tint(TINT));
        font.draw(commands, "ABC", 100.0, 0.0, new TextStyle().tint(TINT));

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(91.0F, command.getX());
        commands.readEntry(3, command);
        assertEquals(82.0F, command.getX());
        commands.readEntry(6, command);
        assertEquals(100.0F, command.getX());
    }

    /**
     * Invalid fonts and draws are refused, and nothing is added.
     */
    @Test
    void testRefusals()
    {
        final SpriteSheet sheet = font.getSheet();
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(null, CHARACTERS, ADVANCE));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, null, ADVANCE));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, "", ADVANCE));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, "ABCDEFGHI", ADVANCE));
        final TextStyle style = new TextStyle().tint(TINT);
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, "ABA", ADVANCE));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFont(sheet, CHARACTERS, 0));
        assertThrows(IllegalArgumentException.class, () -> font.getWidth(null, 1));
        assertThrows(IllegalArgumentException.class, () -> font.getWidth("A", 0));
        assertThrows(IllegalArgumentException.class,
                     () -> font.draw(null, "A", 0.0, 0.0, style));
        assertThrows(IllegalArgumentException.class,
                     () -> font.draw(commands, "A", 0.0, 0.0, null));
        assertThrows(IllegalArgumentException.class,
                     () -> font.draw(commands, "A", Double.NaN, 0.0, style));
        assertThrows(IllegalArgumentException.class,
                     () -> font.draw(commands, "A", 0.0, Double.POSITIVE_INFINITY, style));
        assertEquals(0, commands.size());
    }

    /**
     * A released sheet cannot be drawn.
     */
    @Test
    void testReleased()
    {
        final SheetGroup other = new SheetGroup(cache);
        final BitmapFont released = new BitmapFont(other.add(SHEET, IMAGE, new SheetGrid(8, 8)), CHARACTERS, ADVANCE);
        other.release();

        final TextStyle style = new TextStyle().tint(TINT);
        assertThrows(IllegalStateException.class, () -> released.draw(commands, "A", 0.0, 0.0, style));
    }

    /**
     * Drawing a reused text buffer allocates nothing in the steady state (ADR-0019).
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
                text.append("AB").append(i);
                font.draw(commands, text, 0.0, 0.0, style);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
