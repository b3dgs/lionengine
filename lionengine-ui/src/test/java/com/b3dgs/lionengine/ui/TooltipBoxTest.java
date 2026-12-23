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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link TooltipBox}: its size from the lines, the padding and the scale, its fill or its image under the
 * colored lines, on the layers given, its refusals, the image released, no allocation per frame (REQ-UI-007,
 * REQ-INV-014, ADR-0477).
 */
final class TooltipBoxTest
{
    /** Color of the first line. */
    private static final int GOLD = 0xFFFFC000;
    /** Color of the second line. */
    private static final int GRAY = 0xFF808080;
    /** Padding of the theme. */
    private static final int PADDING = 3;
    /** Scale of the theme. */
    private static final int SCALE = 2;
    /** Width of the longest line, {@code LEVEL}, at the scale. */
    private static final int LINE_WIDTH = 5 * UiFixture.ADVANCE * SCALE;
    /** Height of a line at the scale. */
    private static final int LINE_HEIGHT = UiFixture.GLYPH * SCALE;
    /** Color of the box. */
    private static final int COLOR = 0xFF102030;
    /** Frames of a round of the allocation test. */
    private static final int FRAMES = 200;
    /** Bytes tolerated for the measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The lines drawn. */
    private final TooltipLines lines = new TooltipLines()
    {
        /** The texts. */
        private final List<String> texts = List.of("LEVEL", "OLD");

        @Override
        public int size()
        {
            return texts.size();
        }

        @Override
        public CharSequence getText(int index)
        {
            return texts.get(index);
        }

        @Override
        public int getColor(int index)
        {
            return index == 0 ? GOLD : GRAY;
        }
    };
    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The shapes. */
    private Shapes shapes;
    /** The theme. */
    private UiTheme theme;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the theme and the shapes.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        shapes = new Shapes(fixture.getBackend());
        theme = new UiTheme(fixture.getFont()).withScale(SCALE).withPadding(PADDING).withTooltipColor(COLOR);
        commands = new CommandBuffer(320, 180, 64);
    }

    /**
     * Closes the shapes and the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        shapes.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Draws a box and returns the frame.
     *
     * @param box The box.
     * @return The commands of the frame, in the order they are drawn.
     */
    private List<RecordedCommand> draw(TooltipBox box)
    {
        commands.clear();
        box.draw(commands, lines, 10, 20, 4, 5);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * The box holds the widest line and every line with the padding around them, filled with the tooltip color, each
     * line in its color.
     */
    @Test
    void testFill()
    {
        try (TooltipBox box = new TooltipBox(theme, fixture.getCache(), shapes))
        {
            assertEquals(LINE_WIDTH + 2 * PADDING, box.getWidth(lines));
            assertEquals(2 * LINE_HEIGHT + 2 * PADDING, box.getHeight(lines));

            final List<RecordedCommand> frame = draw(box);

            assertEquals(1 + 5 + 3, frame.size());
            final RecordedCommand fill = frame.get(0);
            assertEquals(COLOR, fill.getTint());
            assertEquals(4, fill.getLayer());
            assertEquals(10.0F, fill.getX());
            assertEquals(20.0F, fill.getY());
            assertEquals((float) box.getWidth(lines), fill.getScaleX());
            assertEquals((float) box.getHeight(lines), fill.getScaleY());
            final RecordedCommand first = frame.get(1);
            assertEquals(GOLD, first.getTint());
            assertEquals(5, first.getLayer());
            assertEquals(10.0F + PADDING, first.getX());
            assertEquals(20.0F + PADDING, first.getY());
            final RecordedCommand second = frame.get(6);
            assertEquals(GRAY, second.getTint());
            assertEquals(10.0F + PADDING, second.getX());
            assertEquals(20.0F + PADDING + LINE_HEIGHT, second.getY());
        }
    }

    /**
     * The image of the theme is drawn in place of the fill, and released at the close; a theme without color nor image
     * draws the lines alone.
     */
    @Test
    void testImage()
    {
        final ResourceKey key = new ResourceKey("ui/tooltip.png");
        fixture.addImage(key, 6, 6);
        final ImageCache cache = fixture.getCache();
        final int before = cache.size();
        final UiTheme imaged = theme.withTooltipImage(new NineSlice(key, 1, 1, 1, 1));
        final TooltipBox box = new TooltipBox(imaged, cache, shapes);
        assertEquals(before + 1, cache.size());
        assertEquals(9 + 8, draw(box).size());
        box.close();
        box.close();
        assertEquals(before, cache.size());

        try (TooltipBox plain = new TooltipBox(theme.withTooltipColor(UiTheme.NO_FILL), cache, shapes))
        {
            assertEquals(8, draw(plain).size());
        }
    }

    /**
     * Missing arguments, an image without center and a closed box are refused.
     */
    @Test
    void testRefused()
    {
        final ImageCache cache = fixture.getCache();
        final ResourceKey key = new ResourceKey("ui/small.png");
        fixture.addImage(key, 2, 2);
        final UiTheme small = theme.withTooltipImage(new NineSlice(key, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new TooltipBox(null, cache, shapes));
        assertThrows(IllegalArgumentException.class, () -> new TooltipBox(theme, null, shapes));
        assertThrows(IllegalArgumentException.class, () -> new TooltipBox(theme, cache, null));
        assertThrows(IllegalArgumentException.class, () -> new TooltipBox(small, cache, shapes));

        final TooltipBox box = new TooltipBox(theme, cache, shapes);
        assertThrows(IllegalArgumentException.class, () -> box.getWidth(null));
        assertThrows(IllegalArgumentException.class, () -> box.getHeight(null));
        assertThrows(IllegalArgumentException.class, () -> box.draw(null, lines, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> box.draw(commands, null, 0, 0, 0, 0));
        box.close();
        assertThrows(IllegalStateException.class, () -> box.draw(commands, lines, 0, 0, 0, 0));
        assertEquals(0, commands.size());
    }

    /**
     * Measuring and drawing a box allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        try (TooltipBox box = new TooltipBox(theme, fixture.getCache(), shapes))
        {
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < FRAMES; i++)
                {
                    commands.clear();
                    box.draw(commands, lines, box.getWidth(lines), box.getHeight(lines), 0, 1);
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        }
    }
}
