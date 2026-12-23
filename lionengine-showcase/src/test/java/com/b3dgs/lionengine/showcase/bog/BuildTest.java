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

import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the construction (real-time-strategy.md, "Economy", ADR-0284): the placement rules, the units sent off a
 * footprint, an enemy in the way, two builders, cancel and refunds, a site destroyed.
 */
final class BuildTest
{
    /** The row and the column the footprints are looked for from. */
    private static final int FROM = 10;
    /** Steps of the work of one worker on a farm: 16 s (ADR-0314). */
    private static final int FARM_STEPS = 960;
    /** Steps between two hammer strokes: 0.8 s. */
    private static final int HAMMER_STEPS = 48;
    /** Steps a building planned waits for its footprint: 10 s. */
    private static final int WAIT_STEPS = 600;

    /** The match. */
    private Rules rules;

    /**
     * Closes the match.
     */
    @AfterEach
    void close()
    {
        if (rules != null)
        {
            rules.close();
        }
    }

    /**
     * Returns the side of the player.
     *
     * @return The side 1.
     */
    private Side side()
    {
        return rules.getMatch().getSide(1);
    }

    /**
     * A footprint can be built on free ground only: not over a town hall, a tree, water, out of the map, within one
     * cell of a mine, nor over a building planned.
     */
    @Test
    void testPlacement()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Level level = match.getLevel();
        final Kind farm = Kind.MUSHROOM_FARM;
        final int free = rules.free(farm, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        assertTrue(match.canBuild(farm, 1, x, y));
        assertFalse(match.canBuild(farm, 1, level.getStartX(1), level.getStartY(1)));
        assertFalse(match.canBuild(farm, 1, -1, y));
        assertFalse(match.canBuild(farm, 1, Level.SIZE - 1, y));
        final int tree = rules.tree(x, y);
        assertFalse(match.canBuild(farm, 1, tree % Level.SIZE, tree / Level.SIZE));
        int water = -1;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE && water < 0; cell++)
        {
            if (!level.getMap(Level.WATER_LAYER).isEmpty(cell % Level.SIZE, cell / Level.SIZE))
            {
                water = cell;
            }
        }
        assertFalse(match.canBuild(farm, 1, water % Level.SIZE, water / Level.SIZE));

        int near = 0;
        for (final MineSpot mine : level.getMines())
        {
            final int left = mine.x() + Mine.SIZE;
            final boolean open = match.getGround().isPassable(left, mine.y())
                                 && match.getGround().isPassable(left + 1, mine.y())
                                 && match.getGround().isPassable(left, mine.y() + 1)
                                 && match.getGround().isPassable(left + 1, mine.y() + 1);
            if (open)
            {
                assertFalse(match.canBuild(farm, 1, left, mine.y()));
                near++;
            }
        }
        assertTrue(near > 0);

        match.give(Order.build(1, new long[]
        {
            rules.workers(1)[0]
        }, farm, x, y));
        rules.step();
        assertFalse(match.canBuild(farm, 1, x, y));
        assertFalse(match.canBuild(farm, 1, x + 1, y + 1));
        match.give(Order.build(1, new long[]
        {
            rules.workers(1)[1]
        }, farm, x + 1, y));
        rules.step();
        assertEquals(1, rules.seen(Events.CANNOT_BUILD).size());
        assertEquals(1, rules.seen(Events.REFUSED).size());
    }

    /**
     * An own unit standing on a footprint is sent off it, then the site starts, takes its footprint and has a tenth of
     * the health of the building.
     */
    @Test
    void testSentOff()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Kind camp = Kind.WAR_CAMP;
        final int free = rules.free(camp, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        final long raider = match.addUnit(Kind.GOBLIN_RAIDER, 1, x + 1.5, y + 1.5);
        rules.step();
        match.give(Order.build(1, new long[]
        {
            rules.workers(1)[0]
        }, camp, x, y));
        assertTrue(rules.until(() -> !rules.seen(Events.STARTED).isEmpty(), Rules.LONG));
        final Transformable position = match.getBoard().getPosition(raider);
        final boolean on = Sites.overlaps((int) Math.floor(position.getX()),
                                          (int) Math.floor(position.getY()),
                                          1,
                                          x,
                                          y,
                                          camp.getSize());
        assertFalse(on);
        assertFalse(match.getGround().isPassable(x + 1, y + 1));
        final Building site = match.getBoard().getBuilding(rules.building(camp));
        assertEquals(Building.SITE, site.getStage());
        assertEquals(Math.round(camp.getHealth() * Building.SITE_HEALTH), site.getHealth());
        assertEquals(Side.START_GOLD - camp.getGold(), side().getGold());
        assertEquals(1, rules.seen(Events.PLACED).size());
    }

    /**
     * An enemy unit on a footprint makes the building wait; after 10 s the order is cancelled, its whole price given
     * back, and the side is told.
     */
    @Test
    void testInTheWay()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Kind farm = Kind.MUSHROOM_FARM;
        final int free = rules.free(farm, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        match.addUnit(Kind.BONE_THRALL, 2, x + 1.0, y + 1.0);
        rules.step();
        final long worker = rules.workers(1)[0];
        match.give(Order.build(1, new long[]
        {
            worker
        }, farm, x, y));
        assertTrue(rules.until(() -> match.getBoard().getUnit(worker).getChore().getPhase() == Chore.WORK,
                               Rules.LONG));
        final int beside = rules.getStep();
        assertTrue(rules.until(() -> !rules.seen(Events.IN_THE_WAY).isEmpty(), Rules.LONG));
        assertEquals(WAIT_STEPS, rules.getStep() - beside, 2);
        assertEquals(Side.START_GOLD, side().getGold());
        assertEquals(Side.START_WOOD, side().getWood());
        rules.step();
        assertEquals(-1L, rules.building(farm));
        assertEquals(Mind.IDLE, match.getMind(worker));
        assertTrue(rules.seen(Events.STARTED).isEmpty());
    }

    /**
     * Returns the steps from the start of a farm to its completion, built by some workers.
     *
     * @param builders The number of workers.
     * @return The steps.
     */
    private int build(int builders)
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Kind farm = Kind.MUSHROOM_FARM;
        final int free = rules.free(farm, FROM, FROM);
        final long[] workers = new long[builders];
        System.arraycopy(rules.workers(1), 0, workers, 0, builders);
        match.give(Order.build(1, workers, farm, free % Level.SIZE, free / Level.SIZE));
        assertTrue(rules.until(() -> !rules.seen(Events.STARTED).isEmpty(), Rules.LONG));
        final int started = rules.getStep();
        assertTrue(rules.until(() -> !rules.seen(Events.BUILT).isEmpty(), Rules.LONG));
        final Building building = match.getBoard().getBuilding(rules.building(farm));
        assertTrue(building.isComplete());
        assertEquals(farm.getHealth(), building.getHealth());
        assertEquals(1, rules.seen(Events.CONSTRUCTION_COMPLETE).size());
        rules.step();
        for (final long worker : workers)
        {
            assertEquals(Mind.IDLE, match.getMind(worker));
        }
        assertEquals(Kind.GREAT_HUT.getFood() + farm.getFood(), match.getSide(1).getFoodProvided());
        final int steps = rules.getStep() - started;
        rules.close();
        rules = null;
        return steps;
    }

    /**
     * Two workers build a farm twice as fast as one.
     */
    @Test
    void testTwoBuilders()
    {
        final int one = build(1);
        final int two = build(2);
        assertTrue(Math.abs(one - FARM_STEPS) <= HAMMER_STEPS + 2, () -> "One builder: " + one + " steps");
        final int gap = Math.abs(two * 2 - one);
        assertTrue(gap <= HAMMER_STEPS * 4, () -> "One builder " + one + " steps, two " + two);
    }

    /**
     * Cancelling a building planned or a site gives back three quarters of its price, and frees its footprint.
     */
    @Test
    void testCancel()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Kind farm = Kind.MUSHROOM_FARM;
        final int free = rules.free(farm, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        match.give(Order.build(1, new long[]
        {
            rules.workers(1)[0]
        }, farm, x, y));
        rules.step();
        final long planned = rules.building(farm);
        match.give(Order.of(OrderType.CANCEL_BUILD, 1, planned, null, 0.0, 0.0));
        rules.step();
        final int gold = Side.START_GOLD - farm.getGold() + farm.getGold() * Sites.REFUND / 100;
        final int wood = Side.START_WOOD - farm.getWood() + farm.getWood() * Sites.REFUND / 100;
        assertEquals(gold, side().getGold());
        assertEquals(wood, side().getWood());

        match.give(Order.build(1, new long[]
        {
            rules.workers(1)[0]
        }, farm, x, y));
        assertTrue(rules.until(() -> !rules.seen(Events.STARTED).isEmpty(), Rules.LONG));
        assertFalse(match.getGround().isPassable(x, y));
        match.give(Order.of(OrderType.CANCEL_BUILD, 1, rules.building(farm), null, 0.0, 0.0));
        rules.step();
        assertEquals(gold - farm.getGold() + farm.getGold() * Sites.REFUND / 100, side().getGold());
        assertTrue(match.getGround().isPassable(x, y));
        rules.step();
        assertEquals(-1L, rules.building(farm));
    }

    /**
     * A site destroyed gives nothing back; its footprint is freed and its workers wait.
     */
    @Test
    void testDestroyed()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Kind farm = Kind.MUSHROOM_FARM;
        final int free = rules.free(farm, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        final long worker = rules.workers(1)[0];
        match.give(Order.build(1, new long[]
        {
            worker
        }, farm, x, y));
        assertTrue(rules.until(() -> !rules.seen(Events.STARTED).isEmpty(), Rules.LONG));
        match.getRealm().getSites().destroy(rules.building(farm));
        rules.run(2);
        assertEquals(Side.START_GOLD - farm.getGold(), side().getGold());
        assertEquals(Side.START_WOOD - farm.getWood(), side().getWood());
        assertTrue(match.getGround().isPassable(x, y));
        assertEquals(-1L, rules.building(farm));
        assertEquals(Mind.IDLE, match.getMind(worker));
    }
}
