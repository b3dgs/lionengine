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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.bog.Arena;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.OrderType;
import com.b3dgs.lionengine.showcase.bog.Realm;
import com.b3dgs.lionengine.showcase.bog.Rules;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.showcase.bog.Unit;

/**
 * Tests of the end of a match (ADR-0272, "End of a match"; ADR-0286): a side without building, site or worker is
 * defeated and its remaining units die, the other side wins; both in the same step, a draw; a surrender; a site keeps
 * a side standing; the statistics; the banner of a victory and of a defeat, and the way back to the menu after 3 s.
 */
final class EndTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Steps the banner waits before a key goes back to the menu. */
    private static final int WAIT = (int) (Banner.WAIT * Harness.SECOND);

    /** The match on the open field. */
    private Arena arena;
    /** The game. */
    private Harness harness;

    /**
     * Closes the match and the game.
     */
    @AfterEach
    void close()
    {
        if (arena != null)
        {
            arena.close();
        }
        if (harness != null)
        {
            harness.close();
        }
    }

    /**
     * Brings down every building of a side and kills its workers, outside a step.
     *
     * @param match The match.
     * @param side The side.
     */
    private static void ruin(Match match, int side)
    {
        final Board board = match.getBoard();
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            if (board.getBuilding(buildings.getId(i)).getSide() == side)
            {
                match.getRealm().getGraves().fall(buildings.getId(i));
            }
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = board.getUnit(units.getId(i));
            if (unit.getSide() == side && unit.getKind().isWorker())
            {
                match.getRealm().getGraves().kill(units.getId(i), Side.COUNT + 1 - side);
            }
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
        ruin(match, 2);
        arena.step();
        assertEquals(1, match.getResult());
        assertTrue(match.getSide(2).isDefeated());
        assertFalse(match.getSide(1).isDefeated());
        arena.step();
        assertEquals(0, count(match, 2));
        assertEquals(Match.WORKERS + 1, match.getSide(2).getCount(Side.LOST));
        ruin(match, 1);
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
        ruin(match, 1);
        ruin(match, 2);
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
        ruin(match, 2);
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
        ruin(match, 2);
        arena.step();
        assertEquals(Match.WORKERS, match.getSide(1).getCount(Side.SLAIN));
        assertEquals(Match.WORKERS, match.getSide(2).getCount(Side.LOST));
        assertEquals(1, match.getSide(2).getCount(Side.RAZED));
        assertEquals(0, match.getSide(1).getCount(Side.LOST));
    }

    /**
     * A victory in the game: the banner of the victory with the statistics of both sides, kept as they were at the
     * end, a key before 3 s doing nothing and one after it going back to the menu.
     */
    @Test
    void testVictory()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        ruin(match, Match.COMPUTER);
        harness.frames(2);
        final Banner banner = scene.getBanner();
        assertTrue(banner.isShown());
        assertEquals("VICTORY", banner.getTitle());
        assertEquals(Integer.toString(Match.WORKERS), banner.getValue(1, Side.LOST));
        assertEquals(Integer.toString(Match.WORKERS), banner.getValue(0, Side.SLAIN));
        harness.tap(Key.SPACE);
        assertEquals(scene, harness.play());
        harness.frames(WAIT);
        assertEquals(Integer.toString(Match.WORKERS), banner.getValue(1, Side.LOST));
        harness.tap(Key.SPACE);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
    }

    /**
     * A surrender from the pause page: {@code RESUME}, {@code SURRENDER}, {@code QUIT}; the banner of the defeat.
     */
    @Test
    void testPauseSurrender()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        harness.tap(Key.P);
        harness.tap(Key.DOWN);
        assertEquals("SURRENDER", scene.getPause().getChosen());
        harness.tap(Key.ENTER);
        harness.frames(2);
        assertEquals(Match.COMPUTER, scene.getMatch().getResult());
        assertEquals("DEFEAT", scene.getBanner().getTitle());
        assertEquals(Pointer.ARROW, scene.getCursor());
    }
}
