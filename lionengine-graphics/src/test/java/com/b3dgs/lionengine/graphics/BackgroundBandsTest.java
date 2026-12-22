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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test the {@code bands} of a parallax layer of a background file (REQ-RASTER-006, REQ-SPRITE-012, ADR-0439): the
 * image cut into horizontal bands from its top, each at its own part of the horizontal scroll, the rows under the last
 * band at the factor of the layer, the bands clipped to the image, and the refusals of the list.
 */
final class BackgroundBandsTest
{
    /** Key of the background file. */
    private static final ResourceKey KEY = new ResourceKey("theme/banded.json");
    /** Height of the frame. */
    private static final int HEIGHT = ThemeFixture.HEIGHT;

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();
    /** The background, closed after the test. */
    private Background background;

    /**
     * Creates the test.
     */
    BackgroundBandsTest()
    {
        super();
    }

    /**
     * Closes the background.
     */
    @AfterEach
    void release()
    {
        if (background != null)
        {
            background.close();
        }
    }

    /**
     * Writes a background of the hills image, at half the scroll, at the line 8, with bands.
     *
     * @param bands The list of the bands.
     * @return The definition.
     */
    private BackgroundDefinition define(String bands)
    {
        files.put(KEY, """
            {"format": "lionengine.background", "version": 1,
             "parallax": [{"name": "hills", "image": "theme/hills.png", "factor": {"x": 0.5, "y": 0.0},
                           "bands": %s, "y": 8}]}
            """.formatted(bands));
        return new BackgroundLoader(files.resources).load(KEY);
    }

    /**
     * Draws a frame at a scroll.
     *
     * @param scrollX The horizontal scroll.
     * @return The entries, in presentation order.
     */
    private List<RecordedCommand> present(double scrollX)
    {
        files.commands.clear();
        background.render(files.commands, scrollX, 0.0, ThemeFixture.WIDTH, HEIGHT);
        return files.present();
    }

    /**
     * Checks an entry.
     *
     * @param entry The entry.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param sourceY The first row of the image.
     * @param rows The rows of the image.
     */
    private static void assertEntry(RecordedCommand entry, float x, float y, int sourceY, int rows)
    {
        assertEquals(x, entry.getX());
        assertEquals(y, entry.getY());
        assertEquals(sourceY, entry.getSourceY());
        assertEquals(rows, entry.getSourceHeight());
        assertEquals(32, entry.getSourceWidth());
    }

    /**
     * Each band follows its own factor, the rows under the last band follow the factor of the layer, and every band
     * is a part of the same texture.
     */
    @Test
    void testBands()
    {
        background = new Background(define("[{\"lines\": 4, \"factor\": 0.0}, {\"lines\": 6, \"factor\": 1.0}]"),
                                    files.cache);

        final List<RecordedCommand> frame = present(10.0);

        assertEquals(8, frame.size());
        assertEntry(frame.get(0), 0.0F, 8.0F, 0, 4);
        assertEntry(frame.get(1), 32.0F, 8.0F, 0, 4);
        assertEntry(frame.get(2), -10.0F, 12.0F, 4, 6);
        assertEntry(frame.get(4), 54.0F, 12.0F, 4, 6);
        assertEntry(frame.get(5), -5.0F, 18.0F, 10, 6);
        assertEntry(frame.get(7), 59.0F, 18.0F, 10, 6);
        for (final RecordedCommand entry : frame)
        {
            assertEquals(frame.get(0).getTexture(), entry.getTexture());
        }
    }

    /**
     * Bands taller than the image are cut to it; no band is the layer drawn as a whole, as before.
     */
    @Test
    void testClipped()
    {
        background = new Background(define("[{\"lines\": 20, \"factor\": 0.0}, {\"lines\": 2, \"factor\": 1.0}]"),
                                    files.cache);

        final List<RecordedCommand> frame = present(10.0);

        assertEquals(2, frame.size());
        assertEntry(frame.get(0), 0.0F, 8.0F, 0, 16);

        background.setDefinition(define("[]"));
        final List<RecordedCommand> whole = present(10.0);

        assertEquals(3, whole.size());
        assertEntry(whole.get(0), -5.0F, 8.0F, 0, 16);
    }

    /**
     * A band of no line, of a factor out of range or without a member is refused, at its value.
     */
    @Test
    void testRefused()
    {
        final DefinitionException lines = assertThrows(DefinitionException.class,
                                                       () -> define("[{\"lines\": 0, \"factor\": 0.0}]"));
        assertEquals("parallax.bands.lines", lines.getParameter());
        final DefinitionException factor = assertThrows(DefinitionException.class,
                                                        () -> define("[{\"lines\": 1, \"factor\": 2.5}]"));
        assertEquals("parallax.bands.factor", factor.getParameter());
        assertThrows(DefinitionException.class, () -> define("[{\"lines\": 1}]"));
    }
}
