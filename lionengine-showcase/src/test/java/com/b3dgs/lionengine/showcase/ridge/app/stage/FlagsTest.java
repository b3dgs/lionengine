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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the flags of the carts (REQ-SPRITE-021, ADR-0599).
 */
final class FlagsTest
{
    /** A step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Vertex of the end of the color of a flag. */
    private static final int END = 2 * (Flags.PIECES + 1) + 2 * Flags.PIECES;

    /** The white image. */
    private final Image white = new ImageCache(PackagedResources.create(RidgeData.class),
                                               new RecordingBackend().getTextureStore()).load(Pictures.WHITE);
    /** The flags. */
    private final Flags flags = new Flags(white);
    /** The view. */
    private final Lens lens = new Lens();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(StageCamera.WIDTH, StageCamera.HEIGHT, 8);

    /**
     * Creates the test.
     */
    FlagsTest()
    {
        super();
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void close()
    {
        white.release();
    }

    /**
     * Blows for two seconds, then draws a flag.
     *
     * @param wind The wind of the match.
     * @param crew The crew.
     * @param left {@code true} for a cart that faces left.
     * @return The flag drawn.
     */
    private RenderCommand blow(int wind, int crew, boolean left)
    {
        for (int i = 0; i < 120; i++)
        {
            flags.update(wind, STEP);
        }
        commands.clear();
        flags.render(commands, lens, 0, crew, 10.0, 5.0, 0.0, left);
        final RenderCommand flag = new RenderCommand();
        commands.readEntry(0, flag);
        return flag;
    }

    /**
     * Returns the colors of a flag inside its outline.
     *
     * @param flag The flag.
     * @return The colors.
     */
    private static Set<Integer> colors(RenderCommand flag)
    {
        final Set<Integer> colors = new HashSet<>();
        for (int vertex = END - 2 * Flags.PIECES; vertex <= END; vertex++)
        {
            colors.add(flag.getMesh().getColor(vertex));
        }
        return colors;
    }

    /**
     * A flag streams where the wind blows, and hangs in a still air.
     */
    @Test
    void testWind()
    {
        assertTrue(blow(Tuning.WIND_MOST, 0, false).getMesh().getX(END) > 14.0F);
        assertEquals(1.0, flags.getWind());
        assertTrue(blow(-Tuning.WIND_MOST, 0, false).getMesh().getX(END) < -14.0F);
        final RenderCommand still = blow(0, 0, false);
        assertTrue(Math.abs(still.getMesh().getX(END)) < 7.0F);
        assertTrue(still.getMesh().getY(END) > 12.0F);
    }

    /**
     * The flags of a frame keep each its crew and its shape: none takes those of the last one drawn.
     */
    @Test
    void testCarts()
    {
        flags.update(3, STEP);
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            flags.render(commands, lens, i, i % Tuning.CREWS, i, 5.0, 0.0, false);
        }
        final RenderCommand first = new RenderCommand();
        final RenderCommand second = new RenderCommand();
        final RenderCommand third = new RenderCommand();
        commands.readEntry(0, first);
        commands.readEntry(1, second);
        commands.readEntry(2, third);

        assertTrue(Collections.disjoint(colors(first), colors(second)));
        assertNotEquals(first.getMesh().getY(END), third.getMesh().getY(END));
    }

    /**
     * A flag stands at the back of its cart, whatever the side it faces, in the color of its crew, and waves.
     */
    @Test
    void testCart()
    {
        final RenderCommand right = blow(3, 0, false);
        assertTrue(right.getX() < lens.toMapX(10.0));
        final int outline = right.getMesh().getColor(0);
        final Set<Integer> colors = colors(right);
        final RenderCommand left = blow(3, 1, true);

        assertTrue(left.getX() > lens.toMapX(10.0));
        assertEquals(outline, left.getMesh().getColor(0));
        assertTrue(Collections.disjoint(colors, colors(left)));
        assertEquals(StageLayers.CARTS, right.getLayer());

        final float before = left.getMesh().getY(END);
        assertNotEquals(before, blow(3, 1, true).getMesh().getY(END));
    }
}
