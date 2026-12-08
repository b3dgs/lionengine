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
 * "World, steps and orders"): an order names its side and is checked when applied: its units alive and of the side,
 * its point inside the map. A refused order changes nothing and adds a refusal event for its side.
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

    /**
     * Creates the system.
     *
     * @param board The objects.
     * @param ground The passability.
     * @param moves The moves.
     * @param minds The minds.
     * @param events The events of the step.
     */
    Orders(Board board, Ground ground, Moves moves, Minds minds, Events events)
    {
        this.board = board;
        this.ground = ground;
        this.moves = moves;
        this.minds = minds;
        this.events = events;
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
     * Tells whether an order can be applied: it names units, all alive and of its side, and its point is inside the
     * map.
     *
     * @param order The order.
     * @return {@code true} if valid.
     */
    private boolean isValid(Order order)
    {
        boolean valid = order.getCount() > 0;
        for (int i = 0; i < order.getCount() && valid; i++)
        {
            final long id = order.getUnit(i);
            valid = board.isUnit(id) && board.getUnit(id).getSide() == order.getSide();
        }
        if (valid && order.getType() == OrderType.MOVE)
        {
            valid = ground.isInside((int) Math.floor(order.getX()), (int) Math.floor(order.getY()));
        }
        return valid;
    }

    @Override
    public void update(double stepSeconds)
    {
        for (int i = 0; i < received.size(); i++)
        {
            final Order order = received.get(i);
            if (!isValid(order))
            {
                events.add(Events.REFUSED, order.getSide(), order.getX(), order.getY());
            }
            else if (order.getType() == OrderType.MOVE)
            {
                moves.move(order);
                for (int unit = 0; unit < order.getCount(); unit++)
                {
                    minds.request(order.getUnit(unit), Mind.MOVE);
                }
            }
            else
            {
                for (int unit = 0; unit < order.getCount(); unit++)
                {
                    board.getUnit(order.getUnit(unit)).stop();
                    minds.request(order.getUnit(unit), Mind.IDLE);
                }
            }
        }
        received.clear();
    }
}
