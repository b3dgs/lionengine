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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the refusals of the orders (real-time-strategy.md, "World, steps and orders", ADR-0284): each refused order
 * changes nothing, adds a refusal for its side and, when it has one, the message that tells why.
 */
final class OrdersTest
{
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
     * Gives an order, runs a step and checks it was refused without a change of the resources.
     *
     * @param order The order.
     */
    private void refused(Order order)
    {
        final Match match = rules.getMatch();
        final int gold = match.getSide(order.getSide()).getGold();
        final int wood = match.getSide(order.getSide()).getWood();
        final int before = rules.seen(Events.REFUSED).size();
        match.give(order);
        rules.step();
        final List<Rules.Seen> refusals = rules.seen(Events.REFUSED);
        assertEquals(before + 1, refusals.size(), () -> order.getType() + " not refused");
        assertEquals(order.getSide(), refusals.get(refusals.size() - 1).side());
        assertEquals(gold, match.getSide(order.getSide()).getGold());
        assertEquals(wood, match.getSide(order.getSide()).getWood());
    }

    /**
     * Returns an array of units.
     *
     * @param units The units.
     * @return The array.
     */
    private static long[] of(long... units)
    {
        return units;
    }

    /**
     * Orders of units refused: no unit, a unit of the other side, a soldier sent to work, a tree that is not one, a
     * mine caved in, a worker inside a mine, a move out of the map.
     */
    @Test
    void testUnits()
    {
        rules = new Rules(List.of(new MineSpot(12, 11, 0), new MineSpot(49, 50, Labor.LOAD * 2)));
        final Match match = rules.getMatch();
        final long worker = rules.workers(1)[0];
        final long enemy = rules.workers(2)[0];
        final long raider = match.addUnit(Kind.GOBLIN_RAIDER, 1, 9.5, 2.5);
        rules.step();
        refused(new Order(OrderType.MOVE, 1, of(), 9.5, 9.5));
        refused(new Order(OrderType.MOVE, 1, of(enemy), 9.5, 9.5));
        refused(new Order(OrderType.MOVE, 1, of(worker), -1.0, 9.5));
        refused(new Order(OrderType.STOP, 2, of(worker), 0.0, 0.0));
        refused(new Order(OrderType.GATHER, 1, of(worker), 9.5, 9.5));
        final int tree = rules.tree(4.5, 4.5);
        refused(new Order(OrderType.GATHER, 1, of(raider), tree % Level.SIZE + 0.5, tree / Level.SIZE + 0.5));
        refused(new Order(OrderType.RETURN, 1, of(raider), 0.0, 0.0));
        final long caved = rules.mine(13.5, 12.5);
        refused(Order.toward(OrderType.GATHER, 1, of(worker), caved));
        refused(Order.toward(OrderType.GATHER, 1, of(worker), worker));

        final long mine = rules.mine(50.5, 51.5);
        final long other = rules.workers(2)[1];
        match.give(Order.toward(OrderType.GATHER, 2, of(other), mine));
        assertTrue(rules.until(() -> match.getBoard().getUnit(other).getChore().isHidden(), Rules.LONG));
        refused(new Order(OrderType.MOVE, 2, of(other), 40.5, 40.5));
        assertTrue(rules.seen(Events.NOT_ENOUGH_GOLD).isEmpty());
    }

    /**
     * Orders to build refused: a unit kind, a building of the other faction, a footprint that cannot be built (told),
     * a side that cannot pay (told), a site of the other side or a complete building to help, a soldier to build.
     */
    @Test
    void testBuild()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long worker = rules.workers(1)[0];
        final int free = rules.free(Kind.MUSHROOM_FARM, FROM, FROM);
        final int x = free % Level.SIZE;
        final int y = free / Level.SIZE;
        refused(Order.build(1, of(worker), Kind.GOBLIN_RAIDER, x, y));
        refused(Order.build(1, of(worker), Kind.GRAVEYARD, x, y));
        refused(Order.build(1, of(worker), Kind.MUSHROOM_FARM, match.getLevel().getStartX(1),
                            match.getLevel().getStartY(1)));
        assertEquals(1, rules.seen(Events.CANNOT_BUILD).size());
        final Side side = match.getSide(1);
        side.pay(Kind.BONE_KEEP);
        side.pay(Kind.BONE_KEEP);
        refused(Order.build(1, of(worker), Kind.GREAT_HUT, x, y));
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_GOLD).size());
        refused(Order.build(1, of(worker), Kind.MUSHROOM_FARM, x, y));
        assertEquals(1, rules.seen(Events.NOT_ENOUGH_WOOD).size());

        final long hall = rules.building(Kind.GREAT_HUT);
        final long crypt = rules.building(Kind.CRYPT);
        refused(Order.toward(OrderType.BUILD, 1, of(worker), hall));
        refused(Order.toward(OrderType.BUILD, 1, of(worker), crypt));
        final long raider = match.addUnit(Kind.GOBLIN_RAIDER, 1, 9.5, 2.5);
        rules.step();
        refused(Order.build(1, of(raider), Kind.MUSHROOM_FARM, x, y));
        refused(Order.of(OrderType.CANCEL_BUILD, 1, hall, null, 0.0, 0.0));
        refused(Order.of(OrderType.CANCEL_BUILD, 1, crypt, null, 0.0, 0.0));
        refused(Order.of(OrderType.CANCEL_BUILD, 1, worker, null, 0.0, 0.0));
    }

    /**
     * Orders of buildings refused: training at a building of the other side, a kind the building does not train, at a
     * site, a slot not in the queue, a rally point of a farm or out of the map.
     */
    @Test
    void testBuildings()
    {
        rules = new Rules();
        final Match match = rules.getMatch();
        final long hall = rules.building(Kind.GREAT_HUT);
        final long crypt = rules.building(Kind.CRYPT);
        refused(Order.of(OrderType.TRAIN, 1, crypt, Kind.BONE_THRALL, 0.0, 0.0));
        refused(Order.of(OrderType.TRAIN, 1, hall, Kind.GOBLIN_RAIDER, 0.0, 0.0));
        refused(Order.of(OrderType.TRAIN, 1, hall, Kind.BONE_THRALL, 0.0, 0.0));
        refused(Order.of(OrderType.TRAIN, 1, hall, null, 0.0, 0.0));
        refused(Order.of(OrderType.CANCEL_TRAIN, 1, hall, null, 0.0, 0.0));
        refused(Order.of(OrderType.CANCEL_TRAIN, 1, hall, null, -1.0, 0.0));
        refused(Order.of(OrderType.RALLY, 1, hall, null, -2.0, 4.5));
        refused(Order.of(OrderType.RALLY, 1, crypt, null, 4.5, 4.5));

        final long farm = rules.raise(Kind.MUSHROOM_FARM, 1, rules.free(Kind.MUSHROOM_FARM, FROM, FROM));
        final int free = rules.free(Kind.WAR_CAMP, FROM, FROM);
        refused(Order.of(OrderType.RALLY, 1, farm, null, 4.5, 4.5));
        refused(Order.of(OrderType.TRAIN, 1, farm, Kind.GOBLIN_DIGGER, 0.0, 0.0));
        match.give(Order.build(1, rules.workers(1), Kind.WAR_CAMP, free % Level.SIZE, free / Level.SIZE));
        assertTrue(rules.until(() -> !rules.seen(Events.STARTED).isEmpty(), Rules.LONG));
        refused(Order.of(OrderType.TRAIN, 1, rules.building(Kind.WAR_CAMP), Kind.GOBLIN_RAIDER, 0.0, 0.0));
        refused(Order.of(OrderType.RALLY, 1, rules.building(Kind.WAR_CAMP), null, 4.5, 4.5));
    }
}
