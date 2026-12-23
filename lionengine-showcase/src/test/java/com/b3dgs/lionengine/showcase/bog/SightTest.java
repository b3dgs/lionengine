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

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the sight and the fog (real-time-strategy.md, "Fog"; ADR-0286): the visible discs of the units, the
 * buildings and the sites, a worker inside a mine seeing nothing, the cells explored for good, the orders refused on
 * what the side neither sees nor has explored, and the fields of the trees split by side.
 */
final class SightTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Steps between two updates of the sight. */
    private static final int LOOK = Sight.PERIOD;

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
     * Tells whether a cell is within a radius of a point, by its center.
     *
     * @param x The column.
     * @param y The row.
     * @param px The horizontal coordinate of the point.
     * @param py The vertical coordinate of the point.
     * @param radius The radius.
     * @return {@code true} if within.
     */
    private static boolean within(int x, int y, double px, double py, double radius)
    {
        return Math.hypot(x + 0.5 - px, y + 0.5 - py) <= radius;
    }

    /**
     * A unit sees the cells whose center is within its sight of its feet; a complete town hall those within its sight
     * of its footprint; a site those within {@value Sight#SITE_SIGHT} cells; every cell seen is explored.
     */
    @Test
    void testDiscs()
    {
        arena = new Arena(Fog.FULL);
        final Match match = arena.getMatch();
        final Sight sight = match.getSight();
        final double x = MIDDLE - 0.3;
        final double y = MIDDLE + 0.2;
        arena.unit(Kind.GOBLIN_SLINGER, 1, x, y);
        arena.run(LOOK);
        final int reach = Kind.GOBLIN_SLINGER.getSight();
        int seen = 0;
        for (int cy = (int) y - reach - 2; cy <= (int) y + reach + 2; cy++)
        {
            for (int cx = (int) x - reach - 2; cx <= (int) x + reach + 2; cx++)
            {
                final boolean inside = within(cx, cy, x, y, reach);
                assertEquals(inside, sight.isVisible(1, cx, cy), cx + ", " + cy);
                assertEquals(inside, sight.isExplored(1, cx, cy), cx + ", " + cy);
                assertEquals(inside, sight.sees(1, cx, cy), cx + ", " + cy);
                seen += inside ? 1 : 0;
            }
        }
        assertTrue(seen > 100, Integer.toString(seen));
        assertFalse(sight.isVisible(2, (int) x, (int) y));

        final int hall = Kind.GREAT_HUT.getSize();
        final int left = match.getLevel().getStartX(1);
        final int right = left + hall;
        final int range = Kind.GREAT_HUT.getSight();
        assertTrue(sight.isVisible(1, right + range - 1, left + 1));
        assertFalse(sight.isVisible(1, right + range, left + 1));

        final long site = match.getRealm().getSites().plan(Kind.MUSHROOM_FARM, 1, 50, 30);
        match.getBoard().flush();
        match.getRealm().getSites().start(site);
        arena.run(LOOK);
        assertTrue(sight.isVisible(1, 50 + 2 + Sight.SITE_SIGHT - 1, 30));
        assertFalse(sight.isVisible(1, 50 + 2 + Sight.SITE_SIGHT, 30));
    }

    /**
     * A cell seen once stays explored when no unit sees it any more; a worker inside a mine sees nothing.
     */
    @Test
    void testExplored()
    {
        arena = new Arena(Fog.FULL);
        final Sight sight = arena.getMatch().getSight();
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        arena.run(LOOK);
        assertTrue(sight.isVisible(1, (int) MIDDLE, (int) MIDDLE));
        arena.getMatch().getBoard().getPosition(raider).setPosition(MIDDLE + 20.0, MIDDLE);
        arena.run(LOOK);
        assertFalse(sight.isVisible(1, (int) MIDDLE, (int) MIDDLE));
        assertTrue(sight.isExplored(1, (int) MIDDLE, (int) MIDDLE));
        assertFalse(sight.sees(1, (int) MIDDLE, (int) MIDDLE));

        final long digger = arena.unit(Kind.GOBLIN_DIGGER, 1, MIDDLE, MIDDLE - 15.0);
        arena.run(LOOK);
        assertTrue(sight.isVisible(1, (int) MIDDLE, (int) (MIDDLE - 15.0)));
        arena.getMatch().getBoard().getUnit(digger).getChore().startWork(Chore.INSIDE, Chore.NONE);
        arena.run(LOOK);
        assertFalse(sight.isVisible(1, (int) MIDDLE, (int) (MIDDLE - 15.0)));
    }

    /**
     * An attack on a unit not seen is refused; a building to build on cells not explored is refused with its message;
     * a move to a cell not explored is taken; once seen, the attack is taken.
     */
    @Test
    void testOrders()
    {
        arena = new Arena(Fog.FULL);
        final Match match = arena.getMatch();
        final long raider = arena.unit(Kind.GOBLIN_RAIDER, 1, MIDDLE, MIDDLE);
        final long guard = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE + 15.0, MIDDLE);
        arena.run(LOOK);
        arena.attack(1, new long[]
        {
            raider
        }, guard);
        arena.step();
        assertEquals(1, arena.seen(Events.REFUSED).size());
        assertEquals(Mind.IDLE, match.getMind(raider));

        final long worker = arena.unit(Kind.GOBLIN_DIGGER, 1, MIDDLE, MIDDLE - 2.0);
        match.give(Order.build(1, new long[]
        {
            worker
        }, Kind.MUSHROOM_FARM, (int) MIDDLE, (int) MIDDLE - 20));
        arena.step();
        assertEquals(2, arena.seen(Events.REFUSED).size());
        assertEquals(1, arena.seen(Events.CANNOT_BUILD).size());
        assertFalse(match.canBuild(Kind.MUSHROOM_FARM, 1, (int) MIDDLE, (int) MIDDLE - 20));
        assertTrue(match.canBuild(Kind.MUSHROOM_FARM, 1, (int) MIDDLE + 1, (int) MIDDLE + 1));

        arena.order(OrderType.MOVE, 1, new long[]
        {
            raider
        }, MIDDLE + 12.0, MIDDLE);
        arena.step();
        assertEquals(Mind.MOVE, match.getMind(raider));
        final Transformable aimed = match.getBoard().getPosition(guard);
        assertTrue(arena.until(() -> match.getSight().sees(1, aimed.getX(), aimed.getY()), Rules.LONG));
        arena.attack(1, new long[]
        {
            raider
        }, guard);
        arena.run(2);
        assertEquals(Mind.ATTACK, match.getMind(raider));
        assertEquals(2, arena.seen(Events.REFUSED).size());
    }

    /**
     * The field of the trees of a side has the trees it explored as sources: on Mire Crossing each side knows only the
     * trees near its start; without the fog both know every tree.
     */
    @Test
    void testTrees()
    {
        try (Fixtures fixtures = new Fixtures())
        {
            final Maps maps = fixtures.getMaps();
            final Match fogged = new Match(maps.play(maps.getCrossing()), Faction.GOBLINS, Faction.SKELETONS, 1L,
                                           Fog.FULL);
            final int standing = Fixtures.countTrees(fogged);
            final CostField first = fogged.getRealm().getFields().getTrees(1);
            final int known = first.getSourceCount();
            assertTrue(known > 0 && known < standing, Integer.toString(known));
            assertTrue(fogged.getRealm().getFields().getTrees(2).getSourceCount() > 0);
            final Level start = fogged.getLevel();
            assertFalse(first.isReached(start.getStartX(2), start.getStartY(2) - 1)
                        && first.getCost(start.getStartX(2), start.getStartY(2) - 1) < 2);
            fogged.close();
            final Match open = new Match(maps.play(maps.getCrossing()), Faction.GOBLINS, Faction.SKELETONS, 1L);
            assertEquals(standing, open.getRealm().getFields().getTrees(1).getSourceCount());
            open.close();
        }
    }
}
