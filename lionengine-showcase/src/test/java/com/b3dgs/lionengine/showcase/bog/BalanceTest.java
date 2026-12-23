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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The balance of the two factions (real-time-strategy.md, "Sides, units and buildings"; ADR-0286): armies of equal
 * value in gold and wood, close combat against close combat, distant against distant, and a mix of 60 % close combat
 * against the same mix, in {@value #SKIRMISHES} seeded skirmishes each in an open field ({@link Skirmish}): each
 * faction wins between {@value #LEAST} % and {@value #MOST} % of each set.
 */
final class BalanceTest
{
    /** Skirmishes of a set. */
    private static final int SKIRMISHES = 100;
    /** Least share of the wins of a faction, in percent. */
    private static final int LEAST = 40;
    /** Most share of the wins of a faction, in percent. */
    private static final int MOST = 60;
    /** Value of a close combat army: 15 raiders or 12 guards. */
    private static final int MELEE = 1200;
    /** Value of a distant army: 22 slingers or 17 archers. */
    private static final int DISTANT = 1870;
    /** Value of the close combat part of a mix, 60 % of {@value #MIX}. */
    private static final int MIX_MELEE = 1200;
    /** Value of a mix. */
    private static final int MIX = 2000;

    /** The field. */
    private Skirmish skirmish;

    /**
     * Prepares the field.
     */
    @BeforeEach
    void open()
    {
        skirmish = new Skirmish();
    }

    /**
     * Closes the field.
     */
    @AfterEach
    void close()
    {
        skirmish.close();
    }

    /**
     * Plays a set and checks the share of the wins of each faction.
     *
     * @param goblins The army of the goblins.
     * @param skeletons The army of the skeletons.
     */
    private void assertBalanced(Kind[] goblins, Kind[] skeletons)
    {
        final int[] wins = new int[Side.COUNT + 1];
        for (int seed = 0; seed < SKIRMISHES; seed++)
        {
            final int winner = skirmish.play(goblins, skeletons, seed);
            wins[Math.max(0, winner)]++;
        }
        final String shares = "goblins " + wins[1] + ", skeletons " + wins[2] + ", neither " + wins[0];
        assertTrue(wins[1] >= LEAST && wins[1] <= MOST, shares);
        assertTrue(wins[2] >= LEAST && wins[2] <= MOST, shares);
    }

    /**
     * Raiders against guards: 15 against 12, 1,200 gold and wood each.
     */
    @Test
    void testMelee()
    {
        final Kind[] goblins = Skirmish.army(Kind.GOBLIN_RAIDER, MELEE, Kind.GOBLIN_SLINGER, 0);
        final Kind[] skeletons = Skirmish.army(Kind.SKELETON_GUARD, MELEE, Kind.SKELETON_ARCHER, 0);
        assertBalanced(goblins, skeletons);
    }

    /**
     * Slingers against archers: 22 against 17, 1,870 gold and wood each.
     */
    @Test
    void testDistant()
    {
        final Kind[] goblins = Skirmish.army(Kind.GOBLIN_RAIDER, 0, Kind.GOBLIN_SLINGER, DISTANT);
        final Kind[] skeletons = Skirmish.army(Kind.SKELETON_GUARD, 0, Kind.SKELETON_ARCHER, DISTANT);
        assertBalanced(goblins, skeletons);
    }

    /**
     * A mix of 60 % close combat: 15 raiders and 9 slingers against 12 guards and 7 archers.
     */
    @Test
    void testMix()
    {
        final Kind[] goblins = Skirmish.army(Kind.GOBLIN_RAIDER, MIX_MELEE, Kind.GOBLIN_SLINGER, MIX - MIX_MELEE);
        final Kind[] skeletons = Skirmish.army(Kind.SKELETON_GUARD, MIX_MELEE, Kind.SKELETON_ARCHER, MIX - MIX_MELEE);
        assertBalanced(goblins, skeletons);
    }
}
