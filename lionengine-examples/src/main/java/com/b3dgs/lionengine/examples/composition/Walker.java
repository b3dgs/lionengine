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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;

/**
 * A walker of {@link SplitScreenExample}: one local {@link Player} with its half of the keyboard, and its position in
 * the world, kept at the start of each step for the interpolation of the frames (REQ-MP-001, ADR-0099).
 */
final class Walker
{
    /** Walk: {@code -1} full speed left to {@code 1} full speed right. */
    static final Action MOVE = new Action(0, "move", ActionKind.ANALOG);
    /** Bindings of the left half of the keyboard. */
    static final Bindings LEFT_HALF = new BindingsBuilder().bind(MOVE, Key.A, -1).bind(MOVE, Key.D, 1).build();
    /** Bindings of the right half of the keyboard. */
    static final Bindings RIGHT_HALF = new BindingsBuilder().bind(MOVE, Key.LEFT, -1).bind(MOVE, Key.RIGHT, 1).build();
    /** Walking speed, in meters per second. */
    static final double SPEED = 4.0;

    /** Keys of the walker, a device of its own. */
    private final DeviceEvents keys;
    /** Player of the walker. */
    private final Player player;
    /** Vertical position, in meters. */
    private final double y;
    /** Horizontal position at the start of the step, in meters. */
    private double previousX;
    /** Horizontal position, in meters. */
    private double x;

    /**
     * Creates a walker and its player.
     *
     * @param inbox The inbox of the loop.
     * @param bindings The bindings of the player.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    Walker(Inbox inbox, Bindings bindings, double x, double y)
    {
        keys = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
        player = new Player(bindings);
        player.assign(keys);
        this.x = x;
        this.y = y;
        previousX = x;
    }

    /**
     * Returns the keys of the walker, to which the keyboard adapter posts.
     *
     * @return The keys.
     */
    DeviceEvents getKeys()
    {
        return keys;
    }

    /**
     * Runs one update step: advances the state of the player, keeps the position of the step start, then walks.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        player.getState().advance();
        previousX = x;
        x += SPEED * player.getState().getValue(MOVE) * stepSeconds;
    }

    /**
     * Returns the horizontal position shown by a frame.
     *
     * @param alpha The presentation factor of the frame.
     * @return The position interpolated between the step start and the current one, in meters.
     */
    double getX(double alpha)
    {
        return previousX + (x - previousX) * alpha;
    }

    /**
     * Returns the horizontal position.
     *
     * @return The position, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position.
     *
     * @return The position, in meters.
     */
    double getY()
    {
        return y;
    }
}
