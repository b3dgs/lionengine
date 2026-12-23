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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the economy (real-time-strategy.md, "Economy", ADR-0284): a worker's trips to a tree and to a mine with
 * their timings, a tree felled and its borders, the stump and the open cell, a mine exhausted, the field home after a
 * town hall is built.
 */
final class EconomyTest
{
    /** Steps between two strokes on a tree: 0.48 s (ADR-0314). */
    private static final double STROKE_STEPS = 28.8;
    /** Steps a worker stays in a mine: 1.6 s (ADR-0314). */
    private static final int MINE_STEPS = 96;
    /** The neighbours of a cell, north first, clockwise: the bits of a mask. */
    private static final int[] NEIGHBOURS =
    {
        0, 1, 1, 1, 1, 0, 1, -1, 0, -1, -1, -1, -1, 0, -1, 1
    };

    /** The row and the column the second town hall is looked for from. */
    private static final int FAR = 16;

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
     * Returns a mind.
     *
     * @param id The unit.
     * @return Its mind.
     */
    private Mind mind(long id)
    {
        return rules.getMatch().getMind(id);
    }

    /**
     * Returns the work of a unit.
     *
     * @param id The unit.
     * @return Its chore.
     */
    private Chore chore(long id)
    {
        return rules.getMatch().getBoard().getUnit(id).getChore();
    }

    /**
     * A worker strikes the nearest tree every 0.48 s, carries 10 wood home, its side gains them, and it goes back to the
     * same tree.
     */
    @Test
    void testWood()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long worker = rules.workers(1)[0];
        final Transformable position = match.getBoard().getPosition(worker);
        final int tree = rules.tree(position.getX(), position.getY());
        final int x = tree % Level.SIZE;
        final int y = tree / Level.SIZE;
        final int wood = match.getSide(1).getWood();
        rules.order(OrderType.GATHER, new long[]
        {
            worker
        }, x + 0.5, y + 0.5);
        assertTrue(rules.until(() -> chore(worker).getAction() == Chore.STRIKE, Rules.LONG));
        final int working = rules.getStep();
        assertEquals(Mind.GATHER, mind(worker));
        assertTrue(rules.until(() -> mind(worker) == Mind.CARRY, Rules.LONG));
        final List<Rules.Seen> strokes = rules.seen(Events.STROKE);
        assertEquals(Labor.LOAD, strokes.size());
        assertEquals(STROKE_STEPS, strokes.get(0).step() - working, 1);
        assertEquals((Labor.LOAD - 1) * STROKE_STEPS, strokes.get(Labor.LOAD - 1).step() - strokes.get(0).step(), 1);
        assertEquals(Labor.LOAD, chore(worker).getAmount());
        assertEquals(Load.WOOD, chore(worker).getLoad());
        assertEquals(Woods.WOOD - Labor.LOAD, match.getRealm().getWoods().getWood(x, y));

        assertTrue(rules.until(() -> !rules.seen(Events.WOOD_DROPPED).isEmpty(), Rules.LONG));
        assertEquals(wood + Labor.LOAD, match.getSide(1).getWood());
        assertEquals(0, chore(worker).getAmount());
        assertTrue(rules.until(() -> rules.seen(Events.STROKE).size() > Labor.LOAD, Rules.LONG));
        assertEquals(tree, chore(worker).getCell());
    }

    /**
     * Four workers fell a tree: its cell opens, a stump is left in the ground, its neighbours take their new shapes,
     * every wood of the tree reaches the side and the workers go on to another tree.
     */
    @Test
    void testFelled()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long[] workers = rules.workers(1);
        final Transformable position = match.getBoard().getPosition(workers[0]);
        final int tree = rules.tree(position.getX(), position.getY());
        final int x = tree % Level.SIZE;
        final int y = tree / Level.SIZE;
        final int wood = match.getSide(1).getWood();
        final Woods woods = match.getRealm().getWoods();
        assertFalse(match.getGround().isPassable(x, y));
        rules.order(OrderType.GATHER, workers, x + 0.5, y + 0.5);
        assertTrue(rules.until(() -> !woods.isTree(x, y), Rules.LONG));

        assertEquals(1, rules.seen(Events.FELLED).size());
        final TileMap forest = match.getLevel().getMap(Level.FOREST_LAYER);
        assertTrue(forest.isEmpty(x, y));
        final int stump = match.getLevel().getMap(Level.GROUND_LAYER).get(x, y);
        assertTrue(stump >= Woods.STUMP && stump < Woods.STUMP + Woods.STUMPS, () -> "Stump: " + stump);
        assertTrue(match.getGround().isPassable(x, y));
        final AutoTileRules shapes = forest.getTileset().getAutoTileRules();
        for (int i = 0; i < NEIGHBOURS.length; i += 2)
        {
            final int nx = x + NEIGHBOURS[i];
            final int ny = y + NEIGHBOURS[i + 1];
            if (!forest.isEmpty(nx, ny))
            {
                final int tile = shapes.match(mask(forest, nx, ny));
                assertEquals(tile, forest.get(nx, ny), "Neighbour " + nx + ", " + ny);
            }
        }

        assertTrue(rules.until(() -> match.getSide(1).getWood() == wood + Woods.WOOD, Rules.LONG));
        assertTrue(rules.until(() -> chore(workers[0]).getCell() != tree
                                     && chore(workers[0]).getAction() == Chore.STRIKE,
                               Rules.LONG));
        assertTrue(woods.isTree(chore(workers[0]).getCell() % Level.SIZE, chore(workers[0]).getCell() / Level.SIZE));
    }

    /**
     * Returns the mask of a cell of a layer: a bit for each neighbour filled or outside the map.
     *
     * @param map The layer.
     * @param x The column.
     * @param y The row.
     * @return The mask.
     */
    private static int mask(TileMap map, int x, int y)
    {
        int mask = 0;
        for (int i = 0; i < NEIGHBOURS.length; i += 2)
        {
            final int nx = x + NEIGHBOURS[i];
            final int ny = y + NEIGHBOURS[i + 1];
            final boolean outside = nx < 0 || ny < 0 || nx >= map.getWidth() || ny >= map.getHeight();
            if (outside || !map.isEmpty(nx, ny))
            {
                mask |= 1 << (i / 2);
            }
        }
        return mask;
    }

    /**
     * A worker goes into the mine of its start, hidden, comes out 1.6 s later with 10 gold beside the mine, carries it
     * home and goes back.
     */
    @Test
    void testGold()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long worker = rules.workers(1)[0];
        final long mine = rules.mine(match.getLevel().getStartX(1), match.getLevel().getStartY(1));
        final Mine trait = match.getBoard().getMine(mine);
        final int gold = match.getSide(1).getGold();
        final int left = trait.getGold();
        rules.getMatch().give(Order.toward(OrderType.GATHER, 1, new long[]
        {
            worker
        }, mine));
        assertTrue(rules.until(() -> !rules.seen(Events.ENTERED).isEmpty(), Rules.LONG));
        final int entered = rules.getStep();
        assertTrue(chore(worker).isHidden());
        assertEquals(1, trait.getInside());

        assertTrue(rules.until(() -> !rules.seen(Events.GLINT).isEmpty(), Rules.LONG));
        assertEquals(MINE_STEPS, rules.getStep() - entered, 1);
        assertFalse(chore(worker).isHidden());
        assertEquals(0, trait.getInside());
        assertEquals(Labor.LOAD, chore(worker).getAmount());
        assertEquals(Load.GOLD, chore(worker).getLoad());
        assertEquals(left - Labor.LOAD, trait.getGold());
        final Transformable position = match.getBoard().getPosition(worker);
        assertTrue(Labor.isBeside(position, trait.getCellX(), trait.getCellY(), Mine.SIZE));
        assertTrue(match.getGround().isPassable((int) Math.floor(position.getX()), (int) Math.floor(position.getY())));

        assertTrue(rules.until(() -> !rules.seen(Events.GOLD_DROPPED).isEmpty(), Rules.LONG));
        assertEquals(gold + Labor.LOAD, match.getSide(1).getGold());
        assertTrue(rules.until(() -> rules.seen(Events.ENTERED).size() == 2, Rules.LONG));
    }

    /**
     * Two workers go into a mine of 10 gold: the first out takes it all and caves the mine in, the other comes out with
     * nothing and waits, and the side is told once.
     */
    @Test
    void testExhausted()
    {
        rules = new Rules(List.of(new MineSpot(12, 11, Labor.LOAD)));
        final Match match = rules.getMatch();
        final long[] workers = rules.workers(1);
        final long mine = rules.mine(13.5, 12.5);
        final Mine trait = match.getBoard().getMine(mine);
        match.give(Order.toward(OrderType.GATHER, 1, new long[]
        {
            workers[0], workers[1]
        }, mine));
        assertTrue(rules.until(() -> trait.getInside() == 2, Rules.LONG));
        assertTrue(rules.until(trait::isCaved, Rules.LONG));
        rules.step();
        assertEquals(1, rules.seen(Events.CAVED).size());
        assertEquals(1, rules.seen(Events.EXHAUSTED).size());
        assertEquals(1, rules.seen(Events.EXHAUSTED).get(0).side());
        assertEquals(0, trait.getInside());
        final int first = chore(workers[0]).getAmount();
        final int second = chore(workers[1]).getAmount();
        assertEquals(Labor.LOAD, first + second);
        assertEquals(0, Math.min(first, second));
        final long empty = workers[first == 0 ? 0 : 1];
        assertFalse(chore(empty).isHidden());
        assertEquals(Mind.IDLE, mind(empty));
        assertTrue(match.getBoard().isMine(mine));
        assertFalse(match.getGround().isPassable(trait.getCellX() + 1, trait.getCellY() + 1));
    }

    /**
     * Once a second town hall is complete, the field home of its side leads the workers near it to it.
     */
    @Test
    void testHome()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final int size = Kind.GREAT_HUT.getSize();
        int found = -1;
        for (int cell = FAR * Level.SIZE + FAR; cell < Level.SIZE * Level.SIZE && found < 0; cell++)
        {
            final int x = cell % Level.SIZE;
            final int y = cell / Level.SIZE;
            if (match.canBuild(Kind.GREAT_HUT, 1, x, y) && match.getGround().isPassable(x + size + 1, y + 1))
            {
                found = cell;
            }
        }
        final int hallX = found % Level.SIZE;
        final int hallY = found / Level.SIZE;
        final Fields fields = match.getRealm().getFields();
        final int cellX = hallX + size + 1;
        final int cellY = hallY + 1;
        final double before = fields.getHome(1).getCost(cellX, cellY);
        match.give(Order.build(1, rules.workers(1), Kind.GREAT_HUT, hallX, hallY));
        assertTrue(rules.until(() -> !rules.seen(Events.BUILT).isEmpty(), Rules.LONG));
        final CostField field = fields.getHome(1);
        final double after = field.getCost(cellX, cellY);
        assertTrue(after < before, () -> before + " to " + after);
        assertEquals(1.0, after, 1.0E-9);
        final int goal = fields.goal(field, cellX + 0.5, cellY + 0.5);
        assertTrue(Sites.overlaps(goal % Level.SIZE, goal / Level.SIZE, 1, hallX - 1, hallY - 1, size + 2));
    }
}
