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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the match: the phases of a turn, who plays, the clock, the charge, the wind, the tide and the end.
 */
final class MatchTest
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
     * Loses a cart.
     *
     * @param index The index of the cart.
     */
    private void lose(int index)
    {
        match.getField().getCarts().lose(match.getCart(index), true);
    }

    /**
     * Shoots out of the map and plays until the next cart aims.
     */
    private void pass()
    {
        fixtures.shoot(match, Crop.APPLE, match.getCart(match.getPlayer()).getX() < 20.0 ? 170.0 : 10.0, 1.0);
        fixtures.play(match, Phase.READY);
        fixtures.play(match, Phase.AIM);
    }

    /**
     * Test the start: the event of the first turn is read after the first step, a cart of the crew that plays.
     */
    @Test
    void testStart()
    {
        match = fixtures.start(4L, Landscape.BLUFFS);

        assertEquals(Phase.READY, match.getPhase());
        assertEquals(Landscape.BLUFFS, match.getLandscape());
        assertEquals(1, match.getTurn());
        assertEquals(Match.NOBODY, match.getWinner());
        fixtures.step(match);
        assertEquals(1.0, match.getEvents().getValue(Fixtures.find(match, EventKind.TURN)));
        assertEquals(match.getCrew(), match.getEvents().getCart(Fixtures.find(match, EventKind.TURN)));
        fixtures.step(match);
        assertEquals(0, match.getEvents().getCount());
        assertEquals(Tuning.READY_TIME, match.getPhaseTime() + 70.0 * Fixtures.STEP, 1.0e-9);
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            assertEquals(i % 2, match.getCart(i).getCrew());
            assertEquals(Tuning.HEALTH, match.getCart(i).getHealth());
            assertTrue(match.getCart(i).isAlive());
        }
    }

    /**
     * Test that the seed tells the crew that plays first: both do over the seeds, always the same for one seed, the
     * carts keeping their places from the left to the right.
     */
    @Test
    void testFirst()
    {
        final int[] first = new int[Tuning.CREWS];
        for (long seed = 1L; seed <= 20L; seed++)
        {
            match = fixtures.start(seed, Landscape.ISLES);
            final int crew = match.getCrew();
            first[crew]++;
            assertEquals(crew, match.getPlayer());
            assertTrue(match.getCart(0).getX() < match.getCart(1).getX());
            assertEquals(crew, fixtures.start(seed, Landscape.ISLES).getCrew());
        }

        assertTrue(first[0] >= 5, "First " + first[0]);
        assertTrue(first[1] >= 5, "First " + first[1]);
    }

    /**
     * Test that the crews alternate from the second one when it plays first, through the same phases.
     */
    @Test
    void testSecondFirst()
    {
        long seed = 1L;
        do
        {
            match = fixtures.start(seed, Landscape.BLUFFS);
            seed++;
        }
        while (match.getCrew() == 0);
        final List<Integer> crews = new ArrayList<>();
        for (int i = 0; i < 4; i++)
        {
            fixtures.play(match, Phase.AIM);
            crews.add(match.getCrew());
            fixtures.shoot(match, Crop.APPLE, match.getCart(match.getPlayer()).getX() < 20.0 ? 170.0 : 10.0, 1.0);
            fixtures.play(match, Phase.SETTLE);
            fixtures.play(match, Phase.SUPPLY);
            fixtures.play(match, Phase.READY);
        }

        assertEquals(List.of(1, 0, 1, 0), crews);
        assertEquals(5, match.getTurn());
    }

    /**
     * Test that the crew that plays second gets health back before its first turn only, never over the full health, the
     * other crew nothing.
     */
    @Test
    void testRepair()
    {
        match.getCart(1).hurt(60);
        match.getCart(3).hurt(10);
        match.getCart(0).hurt(30);
        fixtures.shoot(match, Crop.APPLE, 170.0, 1.0);
        fixtures.play(match, Phase.READY);

        assertEquals(2, Fixtures.count(match, EventKind.PICKUP));
        assertEquals(1, match.getEvents().getCart(Fixtures.find(match, EventKind.PICKUP)));
        assertEquals(Tuning.SECOND_REPAIR, match.getEvents().getValue(Fixtures.find(match, EventKind.PICKUP)));
        assertEquals(65, match.getCart(1).getHealth());
        assertEquals(Tuning.HEALTH, match.getCart(3).getHealth());
        assertEquals(70, match.getCart(0).getHealth());
        fixtures.play(match, Phase.AIM);
        pass();
        pass();
        assertEquals(1, match.getCrew());
        assertEquals(65, match.getCart(1).getHealth());
    }

    /**
     * Test the order of the phases of a turn.
     */
    @Test
    void testPhases()
    {
        final List<Phase> phases = new ArrayList<>();
        phases.add(match.getPhase());
        fixtures.shoot(match, Crop.APPLE, 60.0, 0.5);
        for (int i = 0; i < 600 && match.getTurn() == 1; i++)
        {
            if (phases.getLast() != match.getPhase())
            {
                phases.add(match.getPhase());
            }
            fixtures.step(match);
        }

        assertEquals(List.of(Phase.AIM, Phase.FLIGHT, Phase.SETTLE, Phase.SUPPLY), phases);
        assertEquals(Phase.READY, match.getPhase());
        assertEquals(2, match.getTurn());
        assertEquals(Tuning.TURN_TIME, match.getClock());
        assertEquals(Tuning.FUEL, match.getCart(match.getPlayer()).getFuel());
    }

    /**
     * Test that the crews alternate and that each goes round its carts still on the field.
     */
    @Test
    void testOrder()
    {
        final List<Integer> players = new ArrayList<>();
        for (int i = 0; i < 6; i++)
        {
            players.add(match.getPlayer());
            assertEquals(i % 2, match.getCrew());
            pass();
        }
        assertEquals(List.of(0, 1, 2, 3, 4, 5), players);

        lose(2);
        lose(3);
        lose(5);
        players.clear();
        for (int i = 0; i < 6; i++)
        {
            players.add(match.getPlayer());
            pass();
        }
        assertEquals(List.of(0, 1, 4, 1, 0, 1), players);
    }

    /**
     * Test that the clock at 0 loses the turn, even with a shot being charged, the last five seconds told one by one.
     */
    @Test
    void testClock()
    {
        final List<Double> ticks = new ArrayList<>();
        fixtures.play(match, 24 * 60);
        fixtures.getCommand().setCharge(true);
        int shots = 0;
        match.getEvents().clear();
        for (int i = 0; i < 70; i++)
        {
            fixtures.step(match);
            shots += Fixtures.count(match, EventKind.FIRE);
        }
        assertEquals(0, shots);
        assertEquals(Phase.SETTLE, match.getPhase());
        assertEquals(0.0, match.getClock());
        assertFalse(match.isCharging());

        fixtures.getCommand().clear();
        fixtures.play(match, Phase.READY);
        fixtures.play(match, Phase.AIM);
        assertEquals(2, match.getTurn());
        while (match.getPhase() == Phase.AIM)
        {
            fixtures.step(match);
            final int tick = Fixtures.find(match, EventKind.TICK);
            if (tick >= 0)
            {
                ticks.add(match.getEvents().getValue(tick));
            }
        }
        assertEquals(List.of(5.0, 4.0, 3.0, 2.0, 1.0), ticks);
    }

    /**
     * Test the charge: it rises to the full power in 1.8 s, the cart not driving, and the release shoots.
     */
    @Test
    void testCharge()
    {
        final double place = match.getCart(0).getX();
        fixtures.getCommand().setCharge(true);
        fixtures.getCommand().setDrive(1);
        fixtures.step(match);
        assertTrue(match.isCharging());
        assertEquals(Tuning.POWER_LEAST, match.getPower());
        fixtures.play(match, 54);
        assertEquals(0.55, match.getPower(), 1.0e-6);
        assertEquals(place, match.getCart(0).getX(), 1.0e-6);
        fixtures.getCommand().clear();
        fixtures.step(match);

        final int fire = Fixtures.find(match, EventKind.FIRE);
        assertEquals(0.55, match.getEvents().getValue(fire), 1.0e-6);
        assertEquals(Phase.FLIGHT, match.getPhase());
        assertEquals(0.0, match.getPower());
    }

    /**
     * Test that a charge held shoots at the full power, and that one held since before the turn does not count.
     */
    @Test
    void testChargeHeld()
    {
        fixtures.getCommand().setCharge(true);
        final int fire = fixtures.await(match, EventKind.FIRE);
        assertEquals(1.0, match.getEvents().getValue(fire), 1.0e-9);
        assertEquals(Tuning.TURN_TIME - 1.8, match.getClock(), 0.05);

        fixtures.play(match, Phase.READY);
        fixtures.play(match, Phase.AIM);
        fixtures.play(match, 30);
        assertFalse(match.isCharging());
        fixtures.getCommand().setCharge(false);
        fixtures.step(match);
        fixtures.getCommand().setCharge(true);
        fixtures.step(match);
        assertTrue(match.isCharging());
    }

    /**
     * Test that the wind of every turn stays in its range and changes.
     */
    @Test
    void testWind()
    {
        final Wind wind = match.getField().getSite().wind();
        int least = 0;
        int most = 0;
        for (int i = 0; i < 2000; i++)
        {
            wind.draw(match.getField().getRandom());
            least = Math.min(least, match.getWind());
            most = Math.max(most, match.getWind());
        }

        assertEquals(-Tuning.WIND_MOST, least);
        assertEquals(Tuning.WIND_MOST, most);
    }

    /**
     * Test the tide: the water rises by half a meter after the turn 17 and each one after it, not before.
     */
    @Test
    void testTide()
    {
        while (match.getTurn() < Tuning.TIDE_TURN)
        {
            assertEquals(Tuning.WATER_REST, match.getWater());
            pass();
        }
        fixtures.shoot(match, Crop.APPLE, 10.0, 1.0);
        final int tide = fixtures.await(match, EventKind.TIDE);

        assertEquals(Phase.SUPPLY, match.getPhase());
        assertEquals(2.5, match.getEvents().getValue(tide));
        fixtures.play(match, 20);
        assertEquals(2.2, match.getWater(), 0.02);
        fixtures.play(match, Phase.READY);
        assertEquals(2.5, match.getWater());
        fixtures.play(match, Phase.AIM);
        pass();
        assertEquals(3.0, match.getWater());
    }

    /**
     * Test that a cart at 0 bursts once settled, hurts and throws the one next to it, and that this one bursts then.
     */
    @Test
    void testChain()
    {
        final Cart first = match.getCart(3);
        final Cart second = match.getCart(5);
        first.put(20.0, Fixtures.FLAT);
        second.put(21.2, Fixtures.FLAT);
        first.hurt(Tuning.HEALTH);
        second.hurt(Tuning.HEALTH - 5);
        fixtures.shoot(match, Crop.APPLE, 170.0, 1.0);
        final int lost = fixtures.await(match, EventKind.LOST);

        assertEquals(3, match.getEvents().getCart(lost));
        assertFalse(first.isAlive());
        assertFalse(first.isSunk());
        assertEquals(Tuning.WRECK_RADIUS, match.getEvents().getValue(Fixtures.find(match, EventKind.BLAST)));
        assertEquals(0, second.getHealth());
        assertTrue(second.isAlive());
        assertEquals(Phase.SETTLE, match.getPhase());
        fixtures.step(match);
        assertEquals(5, match.getEvents().getCart(fixtures.await(match, EventKind.LOST)));
        assertEquals(1, match.getLeft(1));
        assertEquals(1, match.getTurn());
        fixtures.play(match, Phase.READY);
        assertEquals(1, match.getPlayer());
    }

    /**
     * Test that the last crew with a cart wins, and that nothing moves on after the end.
     */
    @Test
    void testWinner()
    {
        lose(0);
        lose(2);
        lose(4);
        final int over = fixtures.await(match, EventKind.OVER);

        assertEquals(1.0, match.getEvents().getValue(over));
        assertEquals(Phase.OVER, match.getPhase());
        assertEquals(1, match.getWinner());
        fixtures.play(match, 600);
        assertEquals(Phase.OVER, match.getPhase());
        assertEquals(0, match.getEvents().getCount());
    }

    /**
     * Test the draw: the last carts of both crews burst together.
     */
    @Test
    void testDraw()
    {
        lose(2);
        lose(3);
        lose(4);
        lose(5);
        match.getCart(0).hurt(Tuning.HEALTH);
        match.getCart(1).hurt(Tuning.HEALTH);
        final int over = fixtures.await(match, EventKind.OVER);

        assertEquals(Match.NOBODY, match.getEvents().getValue(over));
        assertEquals(Match.NOBODY, match.getWinner());
        assertEquals(Phase.OVER, match.getPhase());
        assertEquals(0, match.getLeft(0) + match.getLeft(1));
    }
}
