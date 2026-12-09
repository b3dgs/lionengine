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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * The actions of the demo and their keys: the walk goes on by itself, and five actions change it (ADR-0304).
 *
 * <p>
 * {@link #LEFT} and {@link #RIGHT} move the walker across the walk (the arrows of the same name, or {@code A} and
 * {@code D}), {@link #FASTER} and {@link #SLOWER} change its speed (the up and down arrows, or {@code W} and
 * {@code S}), and {@link #QUIT} ends the demo (the escape key).
 * </p>
 */
final class Keys
{
    /** Moves the walker to the left. */
    static final Action LEFT = new Action(0, "left", ActionKind.DIGITAL);
    /** Moves the walker to the right. */
    static final Action RIGHT = new Action(1, "right", ActionKind.DIGITAL);
    /** Makes the walk faster. */
    static final Action FASTER = new Action(2, "faster", ActionKind.DIGITAL);
    /** Makes the walk slower. */
    static final Action SLOWER = new Action(3, "slower", ActionKind.DIGITAL);
    /** Ends the demo. */
    static final Action QUIT = new Action(4, "quit", ActionKind.DIGITAL);

    /**
     * Creates the bindings of the keyboard.
     *
     * @return The bindings of the five actions.
     */
    static Bindings createBindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT)
                                    .bind(LEFT, Key.A)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(RIGHT, Key.D)
                                    .bind(FASTER, Key.UP)
                                    .bind(FASTER, Key.W)
                                    .bind(SLOWER, Key.DOWN)
                                    .bind(SLOWER, Key.S)
                                    .bind(QUIT, Key.ESCAPE)
                                    .build();
    }

    /**
     * Reads two opposite actions as a direction.
     *
     * @param input The input state.
     * @param less The action of the negative direction.
     * @param more The action of the positive direction.
     * @return {@code -1}, {@code 0} or {@code 1}; {@code 0} when both are held.
     */
    static double axis(InputState input, Action less, Action more)
    {
        double direction = 0.0;
        if (input.isDown(less))
        {
            direction -= 1.0;
        }
        if (input.isDown(more))
        {
            direction += 1.0;
        }
        return direction;
    }

    /**
     * Private constructor.
     */
    private Keys()
    {
        throw new UnsupportedOperationException();
    }
}
