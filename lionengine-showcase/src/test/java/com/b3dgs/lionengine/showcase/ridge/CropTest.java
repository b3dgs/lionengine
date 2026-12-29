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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of what each kind of crop does.
 */
final class CropTest
{
    /** The data. */
    private Fixtures fixtures;
    /** The match, on a flat ground, its first cart aiming at 2 m from the left. */
    private Match match;

    /**
     * Starts the match.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
        match = fixtures.startFlat();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Test the grapes: a small blast, then six berries up and apart, each with its own blast and its crater.
     */
    @Test
    void testCluster()
    {
        fixtures.shoot(match, Crop.GRAPES, 45.0, 0.6);
        final int split = fixtures.await(match, EventKind.SPLIT);
        final double x = match.getEvents().getX(split);

        assertEquals(6.0, match.getEvents().getValue(split));
        assertEquals(0.75, match.getEvents().getValue(Fixtures.find(match, EventKind.BLAST)));
        assertEquals(6, match.getFlyingCount());
        int cells = Fixtures.countCells(match);
        fixtures.play(match, 10);
        assertTrue(match.getFlying(0).isBerry());
        assertTrue(match.getFlying(0).getX(1.0) < x);
        assertTrue(match.getFlying(5).getX(1.0) > x);
        assertTrue(match.getFlying(0).getVelocityY() > 0.0);
        int blasts = 0;
        while (match.getPhase() == Phase.FLIGHT)
        {
            fixtures.step(match);
            blasts += Fixtures.count(match, EventKind.BLAST);
            if (Fixtures.find(match, EventKind.BLAST) >= 0)
            {
                assertEquals(0.9, match.getEvents().getValue(Fixtures.find(match, EventKind.BLAST)));
            }
        }
        assertEquals(6, blasts);
        cells -= Fixtures.countCells(match);
        assertTrue(cells > 40, "Dug " + cells);
    }

    /**
     * Test the chestnut: it bounces, turns, and bursts 3 s after the shot.
     */
    @Test
    void testBouncer()
    {
        fixtures.shoot(match, Crop.CHESTNUT, 45.0, 0.6);
        int bounces = 0;
        int steps = 0;
        boolean turned = false;
        while (Fixtures.find(match, EventKind.BLAST) < 0 && steps < 400)
        {
            turned |= match.getFlyingCount() > 0 && match.getFlying(0).getAngle() > 1.0;
            fixtures.step(match);
            bounces += Fixtures.count(match, EventKind.BOUNCE);
            steps++;
        }

        assertEquals(180.0F, (float) steps, 1.0F);
        assertTrue(bounces >= 2, "Bounces " + bounces);
        assertTrue(turned);
        assertEquals(1.75, match.getEvents().getValue(Fixtures.find(match, EventKind.BLAST)));
        assertEquals(0, match.getFlyingCount());
    }

    /**
     * Test the carrot: it bores a tunnel of its length in the soil, then bursts.
     */
    @Test
    void testDrill()
    {
        fixtures.shoot(match, Crop.CARROT, 45.0, 0.5);
        final int start = fixtures.await(match, EventKind.BORE);
        final double x = match.getEvents().getX(start);
        final double y = match.getEvents().getY(start);
        assertEquals(3.5, match.getEvents().getValue(start));
        fixtures.step(match);
        assertTrue(match.getFlying(0).isBoring());
        assertTrue(match.getFlying(0).getVelocityY() < 0.0);
        final int end = fixtures.await(match, EventKind.BLAST);
        final double dx = match.getEvents().getX(end) - x;
        final double dy = match.getEvents().getY(end) - y;

        assertEquals(3.5, Math.sqrt(dx * dx + dy * dy), 0.2);
        assertFalse(Fixtures.ground(match).isSolid(x + dx / 2.0, y + dy / 2.0));
        assertEquals(1.25, match.getEvents().getValue(end));
    }

    /**
     * Test that a carrot bursts once out of a thin wall.
     */
    @Test
    void testDrillOut()
    {
        Fixtures.level(match, 40, 44, 9.0);
        fixtures.shoot(match, Crop.CARROT, 10.0, 1.0);
        final double from = match.getEvents().getX(fixtures.await(match, EventKind.BORE));
        final double to = match.getEvents().getX(fixtures.await(match, EventKind.BLAST));

        assertEquals(9.9, from, 0.1);
        assertEquals(10.65, to, 0.25);
    }

    /**
     * Test that a carrot bursts on the rock at once, leaving it whole.
     */
    @Test
    void testDrillRock()
    {
        for (int row = 20; row < 36; row++)
        {
            match.getMap().set(40, row, Ground.ROCK);
        }
        fixtures.shoot(match, Crop.CARROT, 10.0, 1.0);
        final double from = match.getEvents().getX(fixtures.await(match, EventKind.BORE));
        final double to = match.getEvents().getX(fixtures.await(match, EventKind.BLAST));

        assertEquals(9.9, from, 0.1);
        assertEquals(from, to, 0.2);
        for (int row = 20; row < 36; row++)
        {
            assertFalse(match.getMap().isEmpty(40, row));
        }
    }

    /**
     * Test the clod: it adds soil, never over a cart.
     */
    @Test
    void testEarth()
    {
        final int cells = Fixtures.countCells(match);
        fixtures.shoot(match, Crop.CLOD, 90.0, 0.4);
        final int heap = fixtures.await(match, EventKind.HEAP);
        final Cart cart = match.getCart(0);

        assertEquals(1.75, match.getEvents().getValue(heap));
        assertTrue(Fixtures.countCells(match) > cells + 50);
        assertEquals(Tuning.HEALTH, cart.getHealth());
        assertTrue(Fixtures.ground(match).isFree(cart.getX(),
                                                 cart.getFeet(),
                                                 Tuning.CART_WIDTH,
                                                 Tuning.CART_HEIGHT));
        assertEquals(-1, Fixtures.find(match, EventKind.BLAST));
        assertTrue(Fixtures.ground(match).isSolid(2.0, 6.5));
    }

    /**
     * Test the bean: the cart flies along its barrel and lands from high without damage, the turn waiting for it.
     */
    @Test
    void testLeap()
    {
        Fixtures.level(match, 0, 14, 12.0);
        final Cart cart = match.getCart(0);
        cart.put(2.0, 12.0);
        fixtures.play(match, 5);
        fixtures.shoot(match, Crop.BEAN, 45.0, 0.8);

        assertTrue(cart.isLeaping());
        assertEquals(1, Fixtures.count(match, EventKind.LEAP));
        assertEquals(0, match.getFlyingCount());
        double fastest = 0.0;
        while (cart.isLeaping())
        {
            assertEquals(Phase.FLIGHT, match.getPhase());
            fastest = Math.max(fastest, -cart.getVelocityY());
            fixtures.step(match);
        }
        assertTrue(fastest > 12.0, "Fastest " + fastest);
        assertTrue(cart.isGrounded());
        assertTrue(cart.getX() > 11.0, "Place " + cart.getX());
        assertEquals(Tuning.HEALTH, cart.getHealth());
        assertEquals(-1, Fixtures.find(match, EventKind.LAND));
    }

    /**
     * Test that the crops shot are used up, an empty one no longer chosen, and the apple never.
     */
    @Test
    void testStock()
    {
        final Pouch pouch = match.getPouch(0);
        fixtures.shoot(match, Crop.PUMPKIN, 170.0, 1.0);

        assertEquals(0, pouch.getCount(Crop.PUMPKIN));
        assertEquals(1, match.getPouch(1).getCount(Crop.PUMPKIN));
        fixtures.play(match, Phase.READY);
        fixtures.play(match, Phase.AIM);
        fixtures.shoot(match, Crop.APPLE, 90.0, 0.5);
        fixtures.play(match, Phase.READY);
        assertEquals(0, match.getCrew());
        assertEquals(Crop.APPLE, match.getCrop());
        fixtures.play(match, Phase.AIM);
        fixtures.shoot(match, Crop.PUMPKIN, 45.0, 0.5);
        assertEquals(Crop.APPLE, match.getCrop());
        assertEquals(Crop.APPLE, match.getEvents().getCrop(Fixtures.find(match, EventKind.FIRE)));
        assertTrue(pouch.has(Crop.APPLE));
    }
}
