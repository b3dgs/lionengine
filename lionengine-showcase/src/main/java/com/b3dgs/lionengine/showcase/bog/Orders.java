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
 * Applies the orders received, first in each step (slot {@value #SLOT}), in the order they were received (ADR-0272,
 * "World, steps and orders"): an order names its side and is checked when applied: its units alive, of the side and
 * not inside a mine, workers for the orders of the economy, its point inside the map; the orders of the economy are
 * checked further and applied by {@link Works}. A refused order changes nothing and adds a refusal event for its side,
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
    private final Works works;
    /** The sites. */
    private final Sites sites;

    /**
     * Creates the system.
     *
     * @param realm The state of the match.
     * @param moves The moves.
     * @param minds The minds.
     * @param works The orders of the economy.
     */
    Orders(Realm realm, Moves moves, Minds minds, Works works)
    {
        board = realm.getBoard();
        ground = realm.getGround();
        events = realm.getEvents();
        sites = realm.getSites();
        this.moves = moves;
        this.minds = minds;
        this.works = works;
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
            case MOVE, STOP, GATHER, RETURN, BUILD -> units = true;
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
        if (valid && order.getType() == OrderType.MOVE)
        {
            valid = ground.isInside(order.getCellX(), order.getCellY());
        }
        else if (valid && order.getType() != OrderType.STOP)
        {
            valid = works.areWorkers(order);
        }
        return valid;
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
            else if (order.getType() == OrderType.MOVE)
            {
                move(order);
                applied = true;
            }
            else if (order.getType() == OrderType.STOP)
            {
                stop(order);
                applied = true;
            }
            else
            {
                applied = works.apply(order);
            }
            if (!applied)
            {
                events.add(Events.REFUSED, order.getSide(), order.getX(), order.getY());
            }
        }
        received.clear();
    }

    /**
     * Applies a move.
     *
     * @param order The order, valid.
     */
    private void move(Order order)
    {
        moves.move(order);
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            board.getUnit(order.getUnit(unit)).getChore().stand();
            minds.request(order.getUnit(unit), Mind.MOVE);
        }
    }

    /**
     * Applies a stop.
     *
     * @param order The order, valid.
     */
    private void stop(Order order)
    {
        for (int unit = 0; unit < order.getCount(); unit++)
        {
            final Unit trait = board.getUnit(order.getUnit(unit));
            trait.stop();
            trait.getChore().stand();
            minds.request(order.getUnit(unit), Mind.IDLE);
        }
    }
}
