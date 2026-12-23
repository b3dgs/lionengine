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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;

/**
 * Tests of the end of a match (real-time-strategy.md, "End of a match"; ADR-0286): a side without building, site or
 * worker is defeated and its remaining units die, the other side wins; both in the same step, a draw; a surrender; a
 * site keeps a side standing; the statistics.
 */
final class EndTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;

    /** The match on the open field. */
    private Arena arena;

    /**
     * Closes the match.
     */
    @AfterEach
    void close()
    {
        if (arena != null)
        {
            arena.close();
        }
    }

    /**
     * Counts the units alive of a side.
     *
     * @param match The match.
     * @param side The side.
     * @return The count.
     */
    private static int count(Match match, int side)
    {
        int count = 0;
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = match.getBoard().getUnit(units.getId(i));
            count += unit.getSide() == side && !unit.isDead() ? 1 : 0;
        }
        return count;
    }

    /**
     * A side without building, site or worker is defeated at the end of the step: its remaining soldiers die, the
     * other side wins, and nothing changes the result any more.
     */
    @Test
    void testDefeat()
    {
        arena = new Arena(Fog.OFF);
        final Match match = arena.getMatch();
        arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE, MIDDLE);
        arena.step();
        assertEquals(Realm.PLAYING, match.getResult());
        Arena.ruin(match, 2);
        arena.step();
        assertEquals(1, match.getResult());
        assertTrue(match.getSide(2).isDefeated());
        assertFalse(match.getSide(1).isDefeated());
        arena.step();
        assertEquals(0, count(match, 2));
        assertEquals(Match.WORKERS + 1, match.getSide(2).getCount(Side.LOST));
        Arena.ruin(match, 1);
        arena.step();
        assertEquals(1, match.getResult());
    }

    /**
     * Both sides defeated in the same step: a draw.
     */
    @Test
    void testDraw()
    {
        arena = new Arena(Fog.OFF);
        final Match match = arena.getMatch();
        Arena.ruin(match, 1);
        Arena.ruin(match, 2);
        arena.step();
        assertEquals(Realm.DRAW, match.getResult());
        assertTrue(match.getSide(1).isDefeated());
        assertTrue(match.getSide(2).isDefeated());
    }

    /**
     * A surrender defeats its side at once; once the match is over, a surrender is refused.
     */
    @Test
    void testSurrender()
    {
        arena = new Arena(Fog.FULL);
        final Match match = arena.getMatch();
        match.give(Order.surrender(1));
        arena.step();
        assertEquals(2, match.getResult());
        arena.step();
        assertEquals(0, count(match, 1));
        assertEquals(Match.WORKERS, count(match, 2));
        match.give(Order.surrender(2));
        arena.step();
        assertEquals(2, match.getResult());
        assertEquals(1, arena.seen(Events.REFUSED).size());
    }

    /**
     * A side with a site and no worker still stands.
     */
    @Test
    void testSite()
    {
        arena = new Arena(Fog.OFF);
        final Match match = arena.getMatch();
        Arena.ruin(match, 2);
        final long site = match.getRealm().getSites().plan(Kind.GRAVEYARD, 2, (int) MIDDLE, (int) MIDDLE);
        match.getBoard().flush();
        match.getRealm().getSites().start(site);
        arena.step();
        assertEquals(Realm.PLAYING, match.getResult());
    }

    /**
     * The statistics of a side: units trained and lost, enemies slain, buildings built and lost, gold and wood
     * gathered.
     */
    @Test
    void testStatistics()
    {
        arena = new Arena(Fog.OFF);
        final Match match = arena.getMatch();
        final Board board = match.getBoard();
        final long hall = board.getBuildings().getId(0);
        assertEquals(1, board.getBuilding(hall).getSide());
        match.give(Order.of(OrderType.TRAIN, 1, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0));
        assertTrue(arena.until(() -> match.getSide(1).getCount(Side.TRAINED) == 1, Rules.LONG));
        final long worker = arena.unit(Kind.GOBLIN_DIGGER, 1, MIDDLE, MIDDLE);
        match.give(Order.build(1, new long[]
        {
            worker
        }, Kind.MUSHROOM_FARM, (int) MIDDLE + 2, (int) MIDDLE));
        assertTrue(arena.until(() -> match.getSide(1).getCount(Side.BUILT) == 1, Rules.LONG));
        match.getSide(1).addGold(10);
        match.getSide(1).addWood(7);
        assertEquals(10, match.getSide(1).getCount(Side.GOLD_GATHERED));
        assertEquals(7, match.getSide(1).getCount(Side.WOOD_GATHERED));
        Arena.ruin(match, 2);
        arena.step();
        assertEquals(Match.WORKERS, match.getSide(1).getCount(Side.SLAIN));
        assertEquals(Match.WORKERS, match.getSide(2).getCount(Side.LOST));
        assertEquals(1, match.getSide(2).getCount(Side.RAZED));
        assertEquals(0, match.getSide(1).getCount(Side.LOST));
    }
}
