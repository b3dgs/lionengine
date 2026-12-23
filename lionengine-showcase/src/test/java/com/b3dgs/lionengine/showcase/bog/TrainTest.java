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

import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the training (real-time-strategy.md, "Economy", ADR-0284): the queue of 5, the costs paid at the order and
 * given back, the food that blocks a training, the cell a unit comes out on and its rally point.
 */
final class TrainTest
{
    /** Steps of the training of a goblin digger: 6.4 s (ADR-0314). */
    private static final int DIGGER_STEPS = 384;
    /** The row and the column the footprints are looked for from. */
    private static final int FROM = 10;

    /** The match. */
    private Rules rules;

    /**
     * Closes the match.
     */
    @AfterEach
    void close()
    {
        rules.close();
    }

    /**
     * Gives an order of side 1 to a building.
     *
     * @param type The type.
     * @param building The building.
     * @param kind The kind to train, {@code null} if none.
     * @param x The horizontal coordinate, or the slot.
     * @param y The vertical coordinate.
     */
    private void order(OrderType type, long building, Kind kind, double x, double y)
    {
        rules.getMatch().give(Order.of(type, 1, building, kind, x, y));
    }

    /**
     * A queue takes 5 units, each paid at the order; a unit cancelled gives its whole price back.
     */
    @Test
    void testQueue()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long hall = rules.building(Kind.GREAT_HUT);
        for (int i = 0; i <= Building.QUEUE; i++)
        {
            order(OrderType.TRAIN, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0);
        }
        rules.step();
        final Building building = match.getBoard().getBuilding(hall);
        assertEquals(Building.QUEUE, building.getQueueSize());
        assertEquals(1, rules.seen(Events.REFUSED).size());
        final int paid = Side.START_GOLD - Building.QUEUE * Kind.GOBLIN_DIGGER.getGold();
        assertEquals(paid, match.getSide(1).getGold());

        order(OrderType.CANCEL_TRAIN, hall, null, 2.0, 0.0);
        rules.step();
        assertEquals(Building.QUEUE - 1, building.getQueueSize());
        assertEquals(paid + Kind.GOBLIN_DIGGER.getGold(), match.getSide(1).getGold());
        order(OrderType.CANCEL_TRAIN, hall, null, 0.0, 0.0);
        rules.step();
        assertEquals(Building.QUEUE - 2, building.getQueueSize());
        assertFalse(building.isTraining() && building.getTrainingProgress() > 0.5);
    }

    /**
     * A unit that the side cannot pay is refused and the side is told what it lacks, gold first.
     */
    @Test
    void testCosts()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Side side = match.getSide(1);
        final long camp = rules.raise(Kind.WAR_CAMP, 1, rules.free(Kind.WAR_CAMP, FROM, FROM));
        side.pay(Kind.WAR_CAMP);
        side.pay(Kind.WAR_CAMP);
        assertEquals(Side.START_GOLD - 2 * Kind.WAR_CAMP.getGold(), side.getGold());
        assertEquals(Side.START_WOOD - 2 * Kind.WAR_CAMP.getWood(), side.getWood());
        side.pay(Kind.MUSHROOM_FARM);
        order(OrderType.TRAIN, camp, Kind.GOBLIN_SLINGER, 0.0, 0.0);
        rules.step();
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_WOOD).size());
        assertTrue(rules.seen(Events.NOT_ENOUGH_GOLD).isEmpty());

        order(OrderType.TRAIN, camp, Kind.GOBLIN_RAIDER, 0.0, 0.0);
        order(OrderType.TRAIN, camp, Kind.GOBLIN_RAIDER, 0.0, 0.0);
        rules.step();
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_GOLD).size());
        assertEquals(2, rules.seen(Events.REFUSED).size());
        assertEquals(1, match.getBoard().getBuilding(camp).getQueueSize());
        assertEquals(0, side.getWood());
    }

    /**
     * The first worker trains in 6.4 s and takes the last food; the second waits, its lack told once, until a farm is
     * complete.
     */
    @Test
    void testFood()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final Side side = match.getSide(1);
        assertEquals(Match.WORKERS, side.getFoodUsed());
        assertEquals(Kind.GREAT_HUT.getFood(), side.getFoodProvided());
        final long hall = rules.building(Kind.GREAT_HUT);
        order(OrderType.TRAIN, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0);
        order(OrderType.TRAIN, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0);
        rules.step();
        final int ordered = rules.getStep();
        assertTrue(rules.until(() -> !rules.seen(Events.TRAINED).isEmpty(), Rules.LONG));
        assertEquals(DIGGER_STEPS, rules.getStep() - ordered, 2);
        rules.run(DIGGER_STEPS * 2);
        assertEquals(1, rules.seen(Events.TRAINED).size());
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_FOOD).size());
        assertEquals(Match.WORKERS + 1, rules.workers(1).length);
        assertEquals(side.getFoodProvided(), side.getFoodUsed());
        assertFalse(match.getBoard().getBuilding(hall).isTraining());

        rules.raise(Kind.MUSHROOM_FARM, 1, rules.free(Kind.MUSHROOM_FARM, FROM, FROM));
        assertTrue(rules.until(() -> rules.seen(Events.TRAINED).size() == 2, Rules.LONG));
        assertEquals(Match.WORKERS + 2, rules.workers(1).length);
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_FOOD).size());
    }

    /**
     * A unit comes out below the middle of its building by default; with a rally point, on the free cell beside the
     * building nearest it, then walks to it.
     */
    @Test
    void testRally()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long hall = rules.building(Kind.GREAT_HUT);
        final Building building = match.getBoard().getBuilding(hall);
        order(OrderType.TRAIN, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0);
        assertTrue(rules.until(() -> !rules.seen(Events.TRAINED).isEmpty(), Rules.LONG));
        final Rules.Seen first = rules.seen(Events.TRAINED).get(0);
        assertEquals(building.getCellX() + 1.5, first.x(), 1.0E-9);
        assertEquals(building.getCellY() - 0.5, first.y(), 1.0E-9);

        rules.raise(Kind.MUSHROOM_FARM, 1, rules.free(Kind.MUSHROOM_FARM, FROM, FROM));
        final double rallyX = building.getCellX() - 2.5;
        final double rallyY = building.getCellY() + 1.5;
        order(OrderType.RALLY, hall, null, rallyX, rallyY);
        order(OrderType.TRAIN, hall, Kind.GOBLIN_DIGGER, 0.0, 0.0);
        assertTrue(rules.until(() -> rules.seen(Events.TRAINED).size() == 2, Rules.LONG));
        final List<Rules.Seen> trained = rules.seen(Events.TRAINED);
        assertEquals(building.getCellX() - 0.5, trained.get(1).x(), 1.0E-9);
        assertEquals(building.getCellY() + 1.5, trained.get(1).y(), 1.0E-9);
        rules.step();
        final long[] workers = rules.workers(1);
        final long unit = workers[workers.length - 1];
        assertEquals(Mind.MOVE, match.getMind(unit));
        assertTrue(rules.until(() -> match.getMind(unit) == Mind.IDLE, Rules.LONG));
        final Transformable position = match.getBoard().getPosition(unit);
        assertEquals(rallyX, position.getX(), Paths.ARRIVED);
        assertEquals(rallyY, position.getY(), Paths.ARRIVED);
    }
}
