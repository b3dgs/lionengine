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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ecs.GameSystem;

/**
 * Applies the orders received, first in each step (slot {@value #SLOT}), in the order they were received
 * (real-time-strategy.md, "World, steps and orders"): an order names its side and is checked when applied: its units
 * alive, of the side and not inside a mine, workers for the orders of the economy, its point inside the map; the orders
 * of the economy are checked further and applied by {@link EconomyOrders}. An attack names a unit of another side the
 * side sees, or a building of another side it knows (ADR-0286); a surrender defeats the side at the end of the step. An
 * order applied to units ends their fight first. A refused order changes nothing and adds a refusal event for its side,
 * with the message that tells why when there is one.
 */
final class Orders implements GameSystem
{
    /** Slot of the system: the orders are applied first. */
    static final int SLOT = 500;

    /** The orders received since the last step. */
    private final List<Order> received = new ArrayList<>();
    /** The objects. */
    private final Board board;
    /** The passability, for the bounds of the map. */
    private final Ground ground;
    /** The moves. */
    private final Moves moves;
    /** The minds. */
    private final Minds minds;
    /** The events of the step. */
    private final Events events;
    /** The orders of the economy. */
    private final EconomyOrders economy;
    /** The sites. */
    private final Sites sites;
    /** The state of the match. */
    private final Realm realm;

    /**
     * Creates the system.
     *
     * @param realm The state of the match.
     * @param moves The moves.
     * @param minds The minds.
     * @param economy The orders of the economy.
     */
    Orders(Realm realm, Moves moves, Minds minds, EconomyOrders economy)
    {
        this.realm = realm;
        board = realm.getBoard();
        ground = realm.getGround();
        events = realm.getEvents();
        sites = realm.getSites();
        this.moves = moves;
        this.minds = minds;
        this.economy = economy;
    }

    /**
     * Receives an order, applied at the next step.
     *
     * @param order The order.
     */
    void add(Order order)
    {
        received.add(order);
    }

    /**
     * Tells whether an order names units.
     *
     * @param type The type of the order.
     * @return {@code true} for the orders of units, {@code false} for those of a building.
     */
    private static boolean isOfUnits(OrderType type)
    {
        final boolean units;
        switch (type)
        {
            case MOVE, STOP, GATHER, RETURN, BUILD, ATTACK, ATTACK_MOVE -> units = true;
            default -> units = false;
        }
        return units;
    }

    /**
     * Tells whether the units of an order can take it: it names units, all alive, of its side and not inside a mine,
     * workers for the orders of the economy, and the point of a move is inside the map.
     *
     * @param order The order of units.
     * @return {@code true} if valid.
     */
    private boolean isValid(Order order)
    {
        boolean valid = order.getCount() > 0;
        for (int i = 0; i < order.getCount() && valid; i++)
        {
            final long id = order.getUnit(i);
            valid = board.isUnit(id)
                    && board.getUnit(id).getSide() == order.getSide()
                    && !board.getUnit(id).getChore().isHidden();
        }
        return valid && isValidFor(order);
    }

    /**
     * Tells whether the units of an order, alive and of its side, can take it by its type: the point of a move inside
     * the map, the target of an attack an enemy the side may attack, workers for the orders of the economy.
     *
     * @param order The order of units.
     * @return {@code true} if valid.
     */
    private boolean isValidFor(Order order)
    {
        return switch (order.getType())
        {
            case MOVE, ATTACK_MOVE -> ground.isInside(order.getCellX(), order.getCellY());
            case ATTACK -> isEnemy(order.getSide(), order.getTarget());
            case STOP -> true;
            default -> economy.areWorkers(order);
        };
    }

    /**
     * Tells whether a side may attack an object: a unit of another side alive, outside a mine, that the side sees, or
     * a building of another side standing that the side knows.
     *
     * @param side The side.
     * @param id The object.
     * @return {@code true} if it may attack it.
     */
    private boolean isEnemy(int side, long id)
    {
        boolean enemy = id != Board.NONE && board.isTarget(id) && board.getSideOf(id) != side;
        if (enemy && board.isUnit(id))
        {
            enemy = realm.getSight().sees(side, board.getPosition(id).getX(), board.getPosition(id).getY());
        }
        else if (enemy)
        {
            enemy = realm.getSight().knows(side, board.getBuilding(id));
        }
        return enemy;
    }

    @Override
    public void update(double stepSeconds)
    {
        sites.settle();
        for (int i = 0; i < received.size(); i++)
        {
            final Order order = received.get(i);
            final boolean units = isOfUnits(order.getType());
            final boolean applied;
            if (units && !isValid(order))
            {
                applied = false;
            }
            else
            {
                applied = apply(order);
            }
            if (!applied)
            {
                events.add(Events.REFUSED, order.getSide(), order.getX(), order.getY());
            }
        }
        received.clear();
    }

    /**
     * Applies an order, valid for its units.
     *
     * @param order The order.
     * @return {@code true} if applied.
     */
    private boolean apply(Order order)
    {
        final boolean applied;
        switch (order.getType())
        {
            case MOVE -> applied = move(order);
            case STOP -> applied = stop(order);
            case ATTACK -> applied = attack(order);
            case ATTACK_MOVE -> applied = advance(order);
            case SURRENDER -> applied = surrender(order);
            default -> applied = economy.apply(order) && end(order);
        }
        return applied;
    }

    /**
     * Ends the fight of the units of an order.
     *
     * @param order The order, applied.
     * @return {@code true}.
     */
    private boolean end(Order order)
    {
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            board.getUnit(order.getUnit(unit)).getFight().reset();
        }
        return true;
    }

    /**
     * Applies an attack: each unit takes the target, chased without limit.
     *
     * @param order The order, valid.
     * @return {@code true}.
     */
    private boolean attack(Order order)
    {
        end(order);
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            final Unit trait = board.getUnit(order.getUnit(unit));
            trait.getFight().order(order.getTarget());
            trait.getChore().stand();
            minds.request(order.getUnit(unit), Mind.ATTACK);
        }
        return true;
    }

    /**
     * Applies an attack-move: each unit takes its destination around the point, as a move, and fights on the way.
     *
     * @param order The order, valid.
     * @return {@code true}.
     */
    private boolean advance(Order order)
    {
        end(order);
        moves.move(order);
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            final Unit trait = board.getUnit(order.getUnit(unit));
            trait.getFight().advance(trait.getDestinationX(), trait.getDestinationY());
            trait.getFight().march();
            trait.getChore().stand();
            minds.request(order.getUnit(unit), Mind.ATTACK);
        }
        return true;
    }

    /**
     * Applies a surrender: the side is defeated at the end of the step.
     *
     * @param order The order.
     * @return {@code true} unless the match is over.
     */
    private boolean surrender(Order order)
    {
        final boolean playing = realm.getResult() == Realm.PLAYING;
        if (playing)
        {
            realm.getSide(order.getSide()).surrender();
        }
        return playing;
    }

    /**
     * Applies a move.
     *
     * @param order The order, valid.
     * @return {@code true}.
     */
    private boolean move(Order order)
    {
        end(order);
        moves.move(order);
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            board.getUnit(order.getUnit(unit)).getChore().stand();
            minds.request(order.getUnit(unit), Mind.MOVE);
        }
        return true;
    }

    /**
     * Applies a stop.
     *
     * @param order The order, valid.
     * @return {@code true}.
     */
    private boolean stop(Order order)
    {
        end(order);
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            final Unit trait = board.getUnit(order.getUnit(unit));
            trait.stop();
            trait.getChore().stand();
            minds.request(order.getUnit(unit), Mind.IDLE);
        }
        return true;
    }
}
