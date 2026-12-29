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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of whole matches: the computer against itself and against a person, up to the end.
 */
final class WholeMatchTest
{
    /** Turns under which every match ends. */
    private static final int TURNS = 80;
    /** Steps under which every match ends: half an hour. */
    private static final int STEPS = 108_000;

    /** The data. */
    private Fixtures fixtures;

    /**
     * Loads the data.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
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
     * Plays a match of the computer to its end.
     *
     * @param seed The seed.
     * @param landscape The landscape.
     * @param first The skill of the first crew.
     * @param second The skill of the second crew.
     * @return The match, over.
     */
    private Match play(long seed, Landscape landscape, Skill first, Skill second)
    {
        final Match match = fixtures.start(seed, landscape, Seat.COMPUTER, Seat.COMPUTER, first, second);
        for (int i = 0; i < STEPS && match.getPhase() != Phase.OVER; i++)
        {
            fixtures.step(match);
        }
        assertEquals(Phase.OVER, match.getPhase(), landscape + " " + seed);
        assertTrue(match.getTurn() < TURNS, landscape + " " + seed + " " + match.getTurn());
        return match;
    }

    /**
     * Test that the matches of eight seeds end, and that the same seed gives the same match.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testEnds(Landscape landscape)
    {
        for (long seed = 1L; seed <= 8L; seed++)
        {
            final Match match = play(seed, landscape, Skill.NORMAL, Skill.NORMAL);
            final Match again = play(seed, landscape, Skill.NORMAL, Skill.NORMAL);

            assertEquals(match.getWinner(), again.getWinner());
            assertEquals(match.getTurn(), again.getTurn());
            assertEquals(0, match.getWinner() == Match.NOBODY ? 0 : match.getLeft(1 - match.getWinner()));
        }
    }

    /**
     * Test that the matches of twelve seeds on each landscape show every crop, the leaps included, and that each
     * landscape shows the five that need no rare ground.
     */
    @Test
    void testCrops()
    {
        final int[][] shots = new int[Landscape.COUNT][Crop.COUNT];
        final int[] total = new int[Crop.COUNT];
        for (final Landscape landscape : Landscape.values())
        {
            for (long seed = 1L; seed <= 12L; seed++)
            {
                final int[] counts = shots[landscape.ordinal()];
                final Match match = fixtures.start(seed, landscape, Seat.COMPUTER, Seat.COMPUTER, Skill.NORMAL, Skill.NORMAL);
                for (int i = 0; i < STEPS && match.getPhase() != Phase.OVER; i++)
                {
                    fixtures.step(match);
                    count(match, counts);
                }
                assertTrue(match.getTurn() < TURNS, landscape + " " + seed + " " + match.getTurn());
            }
        }
        for (int i = 0; i < Crop.COUNT; i++)
        {
            for (int j = 0; j < Landscape.COUNT; j++)
            {
                total[i] += shots[j][i];
                assertTrue(shots[j][i] > 0 || Crop.get(i) == Crop.CLOD || Crop.get(i) == Crop.BEAN,
                           Landscape.values()[j] + " " + Crop.get(i));
            }
            assertTrue(total[i] > 0, Crop.get(i) + " " + total[i]);
        }
    }

    /**
     * Counts the shots of the last step of a match by crop.
     *
     * @param match The match.
     * @param counts The counts, added to.
     */
    private static void count(Match match, int[] counts)
    {
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            if (events.getKind(i) == EventKind.FIRE || events.getKind(i) == EventKind.LEAP)
            {
                counts[events.getCrop(i).ordinal()]++;
            }
        }
    }

    /**
     * Test that a hard computer beats an easy one at least 20 times over 30, each of them starting half of the time.
     */
    @Test
    void testSkills()
    {
        int wins = 0;
        for (int i = 0; i < 30; i++)
        {
            final Landscape landscape = Landscape.values()[i % Landscape.COUNT];
            final int hard = i / Landscape.COUNT % 2;
            final Match match = play(i + 1L,
                                     landscape,
                                     hard == 0 ? Skill.HARD : Skill.EASY,
                                     hard == 0 ? Skill.EASY : Skill.HARD);
            wins += match.getWinner() == hard ? 1 : 0;
        }
        assertTrue(wins >= 20, "Wins " + wins);
    }

    /**
     * Test that a person who shoots the best arc of the predictions at each turn beats an easy computer for 5 seeds out
     * of 6.
     */
    @Test
    void testPerson()
    {
        int wins = 0;
        for (long seed = 1L; seed <= 6L; seed++)
        {
            final Marksman person = new Marksman(seed, 0.0, 0.0);
            final Match match = new Match(fixtures.getData());
            match.start(seed,
                        Landscape.values()[(int) seed % Landscape.COUNT],
                        Seat.PLAYER,
                        Seat.COMPUTER,
                        Skill.EASY);
            for (int i = 0; i < STEPS && match.getPhase() != Phase.OVER; i++)
            {
                person.play(match, fixtures.getCommand());
                fixtures.step(match);
            }
            wins += match.getWinner() == 0 ? 1 : 0;
        }
        assertTrue(wins >= 5, "Wins " + wins);
    }

    /**
     * Test that the steps of a match of the computer against itself allocate nothing once warm, its searches and its
     * shots included; only the crops of a supply crate taken do.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testAllocation(Landscape landscape)
    {
        final Match match = fixtures.start(5L, landscape, Seat.COMPUTER, Seat.COMPUTER, Skill.NORMAL, Skill.NORMAL);
        final int[] shots = new int[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < 600; i++)
            {
                for (int cart = 0; cart < Tuning.CARTS; cart++)
                {
                    match.getCart(cart).repair(Tuning.HEALTH);
                }
                fixtures.step(match);
                shots[0] += Fixtures.count(match, EventKind.FIRE);
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
        assertTrue(shots[0] >= 4, "Shots " + shots[0]);
        assertNotEquals(Phase.OVER, match.getPhase());
    }
}
