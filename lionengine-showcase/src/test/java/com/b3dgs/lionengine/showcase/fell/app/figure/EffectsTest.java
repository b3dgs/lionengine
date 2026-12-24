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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the small pictures that fly, the marks they leave, and the light they take.
 */
final class EffectsTest
{
    /** A night. */
    private static final int NIGHT = 0xFF6070B0;

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Numbers. */
    private final RandomSource random = new RandomSource(1L);
    /** Marks. */
    private final Stains stains = new Stains(art, random);
    /** Small pictures. */
    private final Flecks flecks = new Flecks(art, random, stains);
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(Troupe.WIDTH, Troupe.HEIGHT, 1024);
    /** Entry read. */
    private final RenderCommand entry = new RenderCommand();
    /** View. */
    private final View view = new View();

    /**
     * Creates the test.
     */
    EffectsTest()
    {
        super();
        view.set(320.0, 298.0, 49.0, NIGHT);
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * Advances the pictures.
     *
     * @param seconds The time.
     */
    private void play(double seconds)
    {
        for (int i = 0; i < seconds / Fights.STEP; i++)
        {
            flecks.update(Fights.STEP);
        }
    }

    /**
     * The drops fall and leave spots on the ground around the soldiers.
     */
    @Test
    void testBlood()
    {
        flecks.bleed(40, 1.0, 1.2, 0.05, 2.0, 1.0);
        assertEquals(34, flecks.getCount(FleckKind.DROP));
        assertEquals(6, flecks.getCount(FleckKind.CLOT));
        assertEquals(0, stains.getMarks());

        play(2.0);

        assertEquals(0, flecks.getCount(FleckKind.DROP));
        assertTrue(stains.getMarks() > 15 && stains.getMarks() < 40);
        stains.render(commands, view, 3);
        assertEquals(stains.getMarks(), commands.size());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, entry);
            assertEquals(298.0, entry.getY(), 10.0);
            assertEquals(3, entry.getLayer());
            assertEquals(NIGHT, entry.getTint());
        }
    }

    /**
     * Too many marks replace the oldest ones.
     */
    @Test
    void testMarks()
    {
        for (int i = 0; i < 300; i++)
        {
            stains.spot(i / 100.0, 0.0, false);
        }

        assertEquals(240, stains.getMarks());
        stains.render(commands, view, 0);
        commands.readEntry(0, entry);
        assertEquals(view.getColumn(0.6), entry.getX(), 1.0e-3);

        stains.clear();
        assertEquals(0, stains.getMarks());
    }

    /**
     * A pool grows, then stays.
     */
    @Test
    void testPool()
    {
        stains.pool(0.0, 1.0);
        double last = 0.0;
        for (int i = 0; i < 6; i++)
        {
            commands.clear();
            stains.render(commands, view, 0);
            commands.readEntry(0, entry);
            final double width = entry.getSourceY() * 2.0 + entry.getSourceX() / 96.0 + entry.getScaleX();
            assertTrue(width > last || i == 5);
            last = width;
            stains.update(1.0);
        }
        assertEquals(1, stains.getPools());
        assertEquals(view.getFactor(), entry.getScaleX(), 1.0e-6);
    }

    /**
     * The splinters of a broken shield bounce, lie a while, then fade away; its rim and its boss are among them.
     */
    @Test
    void testSplinters()
    {
        flecks.splinter(12, Side.RIGHT, 0.0, 1.0, -1.0, true);
        play(2.0);
        assertEquals(12, flecks.getCount(FleckKind.SPLINTER));
        flecks.render(commands, view, 1.0, 5);
        int last = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, entry);
            last = Math.max(last, entry.getSourceX() / 20);
            assertEquals(1.0F, entry.getAlpha());
            assertTrue(entry.getY() > 280.0F && entry.getY() < 310.0F);
        }
        assertEquals(5, last);

        play(2.5);
        commands.clear();
        flecks.render(commands, view, 1.0, 5);
        commands.readEntry(0, entry);
        assertTrue(entry.getAlpha() < 1.0F);
        play(1.0);
        assertEquals(0, flecks.getCount(FleckKind.SPLINTER));
    }

    /**
     * A flash gives its own light, on the layer over the others; the dust takes the light of the hour.
     */
    @Test
    void testLight()
    {
        flecks.dust(2, 0.0, 0.7, 0.5, 1.0);
        flecks.flash(0.0, 1.0, 1.0);
        flecks.render(commands, view, 0.5, 5);

        assertEquals(3, commands.size());
        commands.readEntry(0, entry);
        assertEquals(NIGHT, entry.getTint());
        assertEquals(5, entry.getLayer());
        commands.readEntry(2, entry);
        assertEquals(CommandBuffer.NO_TINT, entry.getTint());
        assertEquals(6, entry.getLayer());

        flecks.clear();
        assertEquals(0, flecks.getCount(FleckKind.PUFF));
        assertEquals(0, flecks.getCount(FleckKind.BURST));
    }
}
