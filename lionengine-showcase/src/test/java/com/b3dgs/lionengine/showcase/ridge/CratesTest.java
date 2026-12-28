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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Tests of the supply crates: when and where they fall, what they give, and what takes them away.
 */
final class CratesTest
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
     * Returns the crates of the match.
     *
     * @return The crates.
     */
    private Crates crates()
    {
        return match.getField().getCrates();
    }

    /**
     * Drops a crate and waits for it to rest on the ground.
     *
     * @param x The horizontal center, in meters.
     */
    private void drop(double x)
    {
        crates().enter(x, Crop.CLOD);
        fixtures.await(match, EventKind.CRATE_LANDED);
        fixtures.play(match, 60);
    }

    /**
     * Test that a crate falls after every third turn, on dry ground far from the carts, three at most on the field; no
     * cart shoots, so that nothing destroys one, but a crate may slide down a slope to a cart. The isles are too narrow
     * for a place 3 m from every cart: a crate falls as far as it can.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testFalls(Landscape landscape)
    {
        match = fixtures.start(3L, landscape);
        final double gap = landscape == Landscape.ISLES ? 2.5 : Tuning.CRATE_GAP;
        int fallen = 0;
        while (match.getTurn() < 16)
        {
            fixtures.play(match, Phase.AIM);
            fixtures.play(match, Phase.SETTLE);
            fixtures.step(match);
            final int before = match.getCrateCount();
            fixtures.play(match, Phase.SUPPLY);
            final int crate = Fixtures.find(match, EventKind.CRATE);
            assertEquals(match.getTurn() % 3 == 0 && before < Tuning.CRATES, crate >= 0, "Turn " + match.getTurn());
            if (crate >= 0)
            {
                fallen++;
                final double x = match.getEvents().getX(crate);
                for (int i = 0; i < Tuning.CARTS; i++)
                {
                    assertTrue(Math.abs(match.getCart(i).getX() - x) >= gap);
                }
                assertTrue(match.getCrate(before).isFalling());
                assertTrue(match.getFloor(x, Tuning.HEIGHT) >= Tuning.WATER_REST + Tuning.DRY_HEIGHT);
            }
            assertTrue(match.getCrateCount() <= Tuning.CRATES);
            fixtures.play(match, Phase.READY);
            assertFalse(match.getField().getCrates().isFalling());
        }
        assertTrue(fallen >= Tuning.CRATES, "Fallen " + fallen);
    }

    /**
     * Test the fall: slow and upright under the parachute, then at rest on the ground.
     */
    @Test
    void testParachute()
    {
        crates().enter(29.0, null);
        fixtures.play(match, 60);
        final Crate crate = match.getCrate(0);
        final double y = crate.getY(1.0);
        assertTrue(crate.isFalling());
        assertEquals(29.0, crate.getX(0.5), 1.0e-9);
        assertEquals(0.0, crate.getAngle(), 1.0e-9);
        assertTrue(crate.getY(0.0) > y);
        fixtures.play(match, 60);
        assertEquals(Tuning.CRATE_FALL, y - crate.getY(1.0), 0.1);

        final int landed = fixtures.await(match, EventKind.CRATE_LANDED);
        assertEquals(29.0, match.getEvents().getX(landed), 0.01);
        assertFalse(crate.isFalling());
        fixtures.play(match, 60);
        assertTrue(crate.isResting());
        assertEquals(Fixtures.FLAT + Tuning.CRATE_SIDE / 2.0, crate.getY(1.0), 0.02);
    }

    /**
     * Test what a cart gets of each crop.
     *
     * @param crop The crop.
     * @param count The count given.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "GRAPES, 2", "CHESTNUT, 2", "CARROT, 1", "PUMPKIN, 1", "CLOD, 1", "BEAN, 1"
    })
    void testCrops(Crop crop, int count)
    {
        final int before = match.getPouch(1).getCount(crop);
        crates().enter(20.3, crop);
        final int pickup = fixtures.await(match, EventKind.PICKUP);

        assertEquals(3, match.getEvents().getCart(pickup));
        assertEquals(crop, match.getEvents().getCrop(pickup));
        assertEquals(count, match.getEvents().getValue(pickup));
        assertEquals(before + count, match.getPouch(1).getCount(crop));
        assertEquals(0, match.getCrateCount());
        fixtures.step(match);
        assertEquals(Tuning.CARTS, match.getField().getSite().space().getWorld().getObjectCount());
    }

    /**
     * Test the repair: 35 points of health, never over the full health.
     *
     * @param hurt The damage before.
     * @param gain The health given.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "60, 35", "10, 10"
    })
    void testRepair(int hurt, int gain)
    {
        match.getCart(4).hurt(hurt);
        crates().enter(26.0, null);
        final int pickup = fixtures.await(match, EventKind.PICKUP);

        assertNull(match.getEvents().getCrop(pickup));
        assertEquals(gain, match.getEvents().getValue(pickup));
        assertEquals(Tuning.HEALTH - hurt + gain, match.getCart(4).getHealth());
    }

    /**
     * Test that a cart takes a crate it drives to.
     */
    @Test
    void testDrive()
    {
        drop(4.0);
        fixtures.getCommand().setDrive(1);
        final int pickup = fixtures.await(match, EventKind.PICKUP);

        assertEquals(0, match.getEvents().getCart(pickup));
        assertEquals(3.2, match.getCart(0).getX(), 0.05);
        assertEquals(3, match.getPouch(0).getCount(Crop.CLOD));
    }

    /**
     * Test that a blast destroys the crates it reaches and leaves the others.
     */
    @Test
    void testBlast()
    {
        drop(29.0);
        drop(35.0);
        match.getField().getBlasts().burst(29.3 + 2.2, 5.3, new Burst(1.5, 40.0, 5.0), Crop.APPLE);
        fixtures.step(match);
        assertEquals(1, match.getCrateCount());
        assertEquals(35.0, match.getCrate(0).getX(1.0), 0.01);
        match.getField().getBlasts().burst(35.3 + 2.3, 5.3, new Burst(1.5, 40.0, 5.0), Crop.APPLE);
        fixtures.step(match);

        assertEquals(1, match.getCrateCount());
        assertEquals(-1, Fixtures.find(match, EventKind.PICKUP));
    }

    /**
     * Test that a crate falls again when its ground is dug, and that the clods leave its place free.
     */
    @Test
    void testGround()
    {
        drop(29.0);
        final Crate crate = match.getCrate(0);
        final Ground ground = Fixtures.ground(match);
        ground.heap(29.0, 5.5, 1.5, match.getField().getCarts().getAll(), crates());
        assertTrue(ground.isFree(29.0, 5.01, Tuning.CRATE_SIDE, Tuning.CRATE_SIDE));
        assertTrue(ground.isSolid(29.0, 6.3));

        ground.dig(29.0, 4.0, 1.5);
        crates().wake();
        fixtures.play(match, 120);
        assertTrue(crate.getY(1.0) < 4.0, "Height " + crate.getY(1.0));
        assertFalse(crate.isFalling());
        assertTrue(crate.isResting());
    }

    /**
     * Test that a crate over the water sinks with a splash, without crop.
     */
    @Test
    void testWater()
    {
        Fixtures.level(match, 110, 124, 1.0);
        crates().enter(29.0, Crop.BEAN);
        final int splash = fixtures.await(match, EventKind.SPLASH);

        assertNull(match.getEvents().getCrop(splash));
        assertEquals(29.0, match.getEvents().getX(splash), 0.01);
        assertEquals(0, match.getCrateCount());
    }

    /**
     * Test that the ground is not settled while a crate moves.
     */
    @Test
    void testSettle()
    {
        fixtures.shoot(match, Crop.APPLE, 170.0, 1.0);
        fixtures.play(match, Phase.SETTLE);
        crates().enter(29.0, Crop.BEAN);
        fixtures.step(match);
        final int landed = fixtures.await(match, EventKind.CRATE_LANDED);
        assertTrue(landed >= 0);
        assertEquals(Phase.SETTLE, match.getPhase());
        final double time = match.getPhaseTime();
        assertTrue(time > 3.0, "Time " + time);
        fixtures.play(match, Phase.SUPPLY);
        assertTrue(match.getCrate(0).isResting());
    }
}
