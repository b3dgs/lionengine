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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the battle of the demo (ADR-0314): two armies of {@value Battle#LEAST} to {@value Battle#MOST} units a side on
 * a random map, facing each other, each side with its barracks and farms, the same battle from the same seed, the two
 * armies fighting at once, and the end of a battle.
 */
final class BattleTest
{
    /** Seeds of the battles checked. */
    private static final long[] SEEDS =
    {
        4L, 5L, 17L, 42L, 1042L
    };
    /** Time within which both armies lost a unit, in seconds. */
    private static final double CLASH = 30.0;

    /** The fixtures. */
    private Fixtures fixtures;
    /** The match of a test. */
    private Match match;

    /**
     * Loads the maps.
     */
    @BeforeEach
    void open()
    {
        fixtures = new Fixtures();
    }

    /**
     * Closes the match and the maps.
     */
    @AfterEach
    void close()
    {
        if (match != null)
        {
            match.close();
        }
        fixtures.close();
    }

    /**
     * Sets a battle up on the random map of a seed.
     *
     * @param battle The battle.
     * @param seed The seed.
     * @return The match.
     */
    private Match setup(Battle battle, long seed)
    {
        if (match != null)
        {
            match.close();
        }
        final Level level = fixtures.getMaps().createMarsh(seed);
        assertNotNull(level);
        match = new Match(level, Faction.GOBLINS, Faction.SKELETONS, seed, Fog.OFF);
        battle.setup(match, seed);
        return match;
    }

    /**
     * Writes the units and the buildings of a match: kind, side and position.
     *
     * @param match The match.
     * @return The state.
     */
    private static String state(Match match)
    {
        final StringBuilder state = new StringBuilder(4096);
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = board.getPosition(id);
            state.append(String.format(Locale.ROOT,
                                       "u %s %d %.6f %.6f%n",
                                       board.getUnit(id).getKind(),
                                       Integer.valueOf(board.getUnit(id).getSide()),
                                       Double.valueOf(position.getX()),
                                       Double.valueOf(position.getY())));
        }
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            state.append(building.getKind()).append(' ').append(building.getSide()).append(' ');
            state.append(building.getCellX()).append(' ').append(building.getCellY()).append('\n');
        }
        return state.toString();
    }

    /**
     * Counts the complete buildings of a side.
     *
     * @param match The match.
     * @param side The side.
     * @return The count.
     */
    private static int countBuildings(Match match, int side)
    {
        int count = 0;
        final Query buildings = match.getBoard().getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = match.getBoard().getBuilding(buildings.getId(i));
            count += building.getSide() == side && building.getStage() == Building.COMPLETE ? 1 : 0;
        }
        return count;
    }

    /**
     * The armies of value in gold and wood: from {@value Battle#LEAST} to {@value Battle#MOST} units of each faction,
     * close combat first.
     */
    @Test
    void testArmies()
    {
        for (int rank = 0; rank < Battle.VALUES; rank++)
        {
            final int value = Battle.VALUE + rank * Battle.VALUE_STEP;
            for (final Faction faction : Faction.values())
            {
                final Kind[] army = Battle.army(faction, value);
                assertTrue(army.length >= Battle.LEAST && army.length <= Battle.MOST, faction + " " + army.length);
                assertEquals(faction.getMelee(), army[0]);
                assertEquals(faction.getDistant(), army[army.length - 1]);
            }
        }
    }

    /**
     * Each side gets its army of {@value Battle#LEAST} to {@value Battle#MOST} soldiers, its town hall, barracks and
     * farms complete; each army stands nearer its own front than the other's, on free cells.
     */
    @Test
    void testSetup()
    {
        final Battle battle = new Battle();
        for (final long seed : SEEDS)
        {
            final Match set = setup(battle, seed);
            for (int side = 1; side <= Side.COUNT; side++)
            {
                final int army = battle.getArmy(side);
                assertTrue(army >= Battle.LEAST && army <= Battle.MOST, seed + ": " + army);
                assertEquals(army, Battle.countSoldiers(set.getBoard(), side));
                assertEquals(2 + Battle.FARMS, countBuildings(set, side), "seed " + seed);
            }
            final Query units = set.getBoard().getUnits();
            for (int i = 0; i < units.getCount(); i++)
            {
                final long id = units.getId(i);
                final Unit unit = set.getBoard().getUnit(id);
                final Transformable position = set.getBoard().getPosition(id);
                assertTrue(set.getGround().isPassable((int) position.getX(), (int) position.getY()));
                if (!unit.getKind().isWorker())
                {
                    final int own = unit.getSide();
                    final int other = Side.COUNT + 1 - own;
                    final double near = Math.hypot(position.getX() - battle.getFrontX(own),
                                                   position.getY() - battle.getFrontY(own));
                    final double far = Math.hypot(position.getX() - battle.getFrontX(other),
                                                  position.getY() - battle.getFrontY(other));
                    assertTrue(near < far, "seed " + seed + ", unit " + id);
                }
            }
        }
    }

    /**
     * The same seed sets the same battle up; another seed another one.
     */
    @Test
    void testSeed()
    {
        final String first = state(setup(new Battle(), 42L));
        final String again = state(setup(new Battle(), 42L));
        final String other = state(setup(new Battle(), 1042L));
        assertEquals(first, again);
        assertNotEquals(first, other);
    }

    /**
     * The two armies fight at once: both lose units within {@value #CLASH} s.
     */
    @Test
    void testClash()
    {
        final Battle battle = new Battle();
        final Match set = setup(battle, 4L);
        boolean over = false;
        for (int step = 0; step < CLASH / Fixtures.STEP && !over; step++)
        {
            set.update(Fixtures.STEP);
            over = battle.update(set, Fixtures.STEP);
        }
        assertFalse(over);
        assertTrue(Battle.countSoldiers(set.getBoard(), 1) < battle.getArmy(1));
        assertTrue(Battle.countSoldiers(set.getBoard(), 2) < battle.getArmy(2));
    }

    /**
     * The soldiers at rest are sent on every {@value Battle#PRESS} s, so that a battle ends by the fall of an army
     * before its longest time.
     */
    @Test
    void testDecided()
    {
        final Battle battle = new Battle();
        final Match set = setup(battle, 4L);
        set.getRivals().add(1, Skill.NORMAL);
        set.getRivals().add(2, Skill.NORMAL);
        boolean over = false;
        while (!over)
        {
            set.update(Fixtures.STEP);
            over = battle.update(set, Fixtures.STEP);
        }
        assertTrue(battle.getTime() < Battle.LONGEST, () -> "Battle of " + battle.getTime() + " s");
    }

    /**
     * A battle is over {@value Battle#AFTER} s after the last soldier of a side fell.
     */
    @Test
    void testWipedOut()
    {
        final Battle battle = new Battle();
        final Match set = setup(battle, 5L);
        set.update(Fixtures.STEP);
        assertFalse(battle.update(set, Fixtures.STEP));
        final Query units = set.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = set.getBoard().getUnit(units.getId(i));
            if (unit.getSide() == 2 && !unit.getKind().isWorker())
            {
                unit.hurt(unit.getHealth());
            }
        }
        set.update(Fixtures.STEP);
        assertEquals(0, Battle.countSoldiers(set.getBoard(), 2));
        assertFalse(battle.update(set, Fixtures.STEP));
        double time = 0.0;
        boolean over = false;
        while (!over)
        {
            set.update(Fixtures.STEP);
            over = battle.update(set, Fixtures.STEP);
            time += Fixtures.STEP;
        }
        assertEquals(Battle.AFTER, time, Fixtures.STEP * 2);
    }

    /**
     * A battle is over after {@value Battle#LONGEST} s.
     */
    @Test
    void testLongest()
    {
        final Battle battle = new Battle();
        final Match set = setup(battle, 17L);
        set.update(Fixtures.STEP);
        assertFalse(battle.update(set, Battle.LONGEST - 1.0));
        assertTrue(battle.update(set, 1.0));
        assertEquals(Battle.LONGEST, battle.getTime(), 1E-9);
    }
}
