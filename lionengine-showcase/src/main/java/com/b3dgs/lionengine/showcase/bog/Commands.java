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

/**
 * The orders of the player (ADR-0272, "Orders by the player"): with own units selected, the right button over the
 * world gives them a move to its point; {@code S} stops them; {@code M} enters the targeting of a move, which the next
 * left click in the world gives, a right click or {@code ESC} leaving it. The orders go to the match, applied at its
 * next step; the commands of the panel join with batch 3 through the same keys.
 */
final class Commands
{
    /** The side of the player. */
    private final int side;
    /** {@code true} in the targeting of a move. */
    private boolean targeting;

    /**
     * Creates the commands of a player.
     *
     * @param side The side of the player.
     */
    Commands(int side)
    {
        this.side = side;
    }

    /**
     * Reads the commands of a step and gives their orders.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @return {@code true} if an order was given.
     */
    boolean update(Match match, Selection selection, Controls controls, Lens lens)
    {
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        final boolean world = controls.isPointerInside() && Lens.isInside(x, y);
        final boolean given;
        if (targeting)
        {
            given = target(match, selection, controls, lens, world);
        }
        else if (selection.isCommanding())
        {
            given = command(match, selection, controls, lens, world);
        }
        else
        {
            given = false;
        }
        return given;
    }

    /**
     * Reads a step of a targeting: a left click in the world gives the move, a right click leaves it.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @param world {@code true} if the pointer is over the world.
     * @return {@code true} if an order was given.
     */
    private boolean target(Match match, Selection selection, Controls controls, Lens lens, boolean world)
    {
        boolean given = false;
        if (controls.wasPressed(Controls.COMMAND) || !selection.isCommanding())
        {
            targeting = false;
        }
        else if (world && controls.wasPressed(Controls.CLICK))
        {
            targeting = false;
            move(match, selection, lens, controls.getPointerX(), controls.getPointerY());
            given = true;
        }
        return given;
    }

    /**
     * Reads the commands of a step with own units selected: the right button, the stop and the move key.
     *
     * @param match The match.
     * @param selection The selection.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @param world {@code true} if the pointer is over the world.
     * @return {@code true} if an order was given.
     */
    private boolean command(Match match, Selection selection, Controls controls, Lens lens, boolean world)
    {
        boolean given = false;
        if (world && controls.wasPressed(Controls.COMMAND))
        {
            move(match, selection, lens, controls.getPointerX(), controls.getPointerY());
            given = true;
        }
        else if (controls.wasPressed(Controls.STOP))
        {
            match.give(new Order(OrderType.STOP, side, selection.getOwnUnits(), 0.0, 0.0));
            given = true;
        }
        targeting = controls.wasPressed(Controls.MOVE);
        return given;
    }

    /**
     * Gives the units selected a move to a point of the frame.
     *
     * @param match The match.
     * @param selection The selection.
     * @param lens The world as the frame shows it.
     * @param x The horizontal coordinate, in pixels of the frame.
     * @param y The vertical coordinate, in pixels of the frame.
     */
    private void move(Match match, Selection selection, Lens lens, double x, double y)
    {
        match.give(new Order(OrderType.MOVE, side, selection.getOwnUnits(), lens.toWorldX(x), lens.toWorldY(y)));
    }

    /**
     * Leaves the targeting.
     *
     * @return {@code true} if a targeting was left.
     */
    boolean cancel()
    {
        final boolean was = targeting;
        targeting = false;
        return was;
    }

    /**
     * Tells whether a targeting takes the next left click.
     *
     * @return {@code true} in a targeting.
     */
    boolean isTargeting()
    {
        return targeting;
    }
}
