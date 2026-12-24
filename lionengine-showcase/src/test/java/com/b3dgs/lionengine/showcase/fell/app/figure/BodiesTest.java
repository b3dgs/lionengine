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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the bodies that stay over the rounds of a match, and the winners that leave.
 */
final class BodiesTest
{
    /** Bodies made. */
    private static final int ALL = 12;

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Bodies. */
    private final Bodies bodies = new Bodies(art);

    /**
     * Creates the test.
     */
    BodiesTest()
    {
        super();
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
     * Takes a body.
     *
     * @param side The army.
     * @return The body.
     */
    private Figure take(Side side)
    {
        final Figure figure = bodies.take();
        figure.enter(side, Loadout.DEFAULT);
        figure.place(side.getFacing(), 0.0);
        return figure;
    }

    /**
     * The oldest body fades when too many lie, then is free again.
     */
    @Test
    void testFade()
    {
        final Figure first = take(Side.LEFT);
        bodies.lie(first);
        for (int i = 0; i < Bodies.KEPT; i++)
        {
            bodies.lie(take(Side.RIGHT));
        }
        assertEquals(Bodies.KEPT + 1, bodies.getLying());

        bodies.update(0.5);
        assertEquals(0.5, first.getOpacity());
        assertEquals(Bodies.KEPT + 1, bodies.getLying());
        bodies.update(0.6);

        assertEquals(Bodies.KEPT, bodies.getLying());
        assertEquals(ALL - Bodies.KEPT, bodies.getFree());
        assertSame(first, bodies.take());
    }

    /**
     * Without a free body, the oldest one that lies is taken.
     */
    @Test
    void testNone()
    {
        final Figure first = take(Side.LEFT);
        bodies.lie(first);
        for (int i = 1; i < ALL; i++)
        {
            take(Side.RIGHT);
        }
        assertEquals(0, bodies.getFree());

        assertSame(first, bodies.take());
        assertEquals(0, bodies.getLying());
    }

    /**
     * A soldier that leaves turns its back to the fight, faces the way it runs, its weapon on the shoulder, fades past
     * its camp and is gone.
     *
     * @param side The army.
     */
    @ParameterizedTest
    @EnumSource(Side.class)
    void testLeave(Side side)
    {
        final Figure figure = take(side);
        bodies.leave(figure, Loadout.DEFAULT);
        assertEquals(1, bodies.getLeaving());
        assertEquals(side == Side.LEFT, figure.getSkeleton().isMirrored());
        final double start = figure.getX();
        bodies.update(Fights.STEP);
        assertTrue((figure.getX() - start) * side.getFacing() < 0.0);
        assertEquals("walk-forward-one", figure.getSkeleton().getBase().getAnimation());
        final Skeleton skeleton = figure.getSkeleton();
        final double shouldered = skeleton.getBoneRotation(Bones.WEAPON_HAND) * side.getFacing();
        assertTrue(shouldered < 0.0 && shouldered > -90.0, "angle " + shouldered);
        final CommandBuffer commands = new CommandBuffer(Troupe.WIDTH, Troupe.HEIGHT, 64);
        bodies.render(commands, new View(), 1.0, 0, 1);
        assertTrue(commands.size() > 15);

        double opacity = 1.0;
        while (bodies.getLeaving() > 0)
        {
            assertSame(figure, bodies.getLeaving(0));
            assertTrue(figure.getOpacity() <= opacity);
            assertTrue(Math.abs(figure.getX()) < 6.6 == figure.getOpacity() >= 1.0);
            opacity = figure.getOpacity();
            bodies.update(Fights.STEP);
        }
        assertTrue(Math.abs(figure.getX()) < 8.0);

        assertEquals(0, bodies.getLeaving());
        assertEquals(ALL, bodies.getFree());
    }

    /**
     * A new match frees every body.
     */
    @Test
    void testClear()
    {
        bodies.lie(take(Side.LEFT));
        bodies.lie(take(Side.RIGHT));
        bodies.leave(take(Side.LEFT), Loadout.DEFAULT);

        bodies.clear();

        assertEquals(0, bodies.getLying());
        assertEquals(0, bodies.getLeaving());
        assertEquals(ALL, bodies.getFree());
    }
}
