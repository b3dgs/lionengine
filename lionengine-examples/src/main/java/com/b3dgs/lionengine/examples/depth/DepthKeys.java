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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * The keys of the depth examples: six actions, two for each of the three values a scene lets the player change
 * (REQ-DOC-001, ADR-0250, ADR-0254).
 *
 * <p>
 * {@link #LEFT} and {@link #RIGHT} are the arrows of the same name (or {@code A} and {@code D}), {@link #FORWARD} and
 * {@link #BACK} the up and down arrows (or {@code W} and {@code S}), {@link #RISE} and {@link #SINK} the page-up and
 * page-down keys (or {@code E} and {@code Q}). What they change is told by each scene: the position of the camera in
 * {@link DepthSceneWalk} and {@link DepthFlightExample}, the measures of the corridor in {@link DepthCorridorExample}.
 * A scene reads them through {@link #axis(InputState, Action, Action)}, from the input state the launcher advances
 * once per step.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthKeys
{
    /** Toward the left: the left arrow or {@code A}. */
    public static final Action LEFT = new Action(0, "left", ActionKind.DIGITAL);
    /** Toward the right: the right arrow or {@code D}. */
    public static final Action RIGHT = new Action(1, "right", ActionKind.DIGITAL);
    /** Forward, or more: the up arrow or {@code W}. */
    public static final Action FORWARD = new Action(2, "forward", ActionKind.DIGITAL);
    /** Back, or less: the down arrow or {@code S}. */
    public static final Action BACK = new Action(3, "back", ActionKind.DIGITAL);
    /** Up, or more: the page-up key or {@code E}. */
    public static final Action RISE = new Action(4, "rise", ActionKind.DIGITAL);
    /** Down, or less: the page-down key or {@code Q}. */
    public static final Action SINK = new Action(5, "sink", ActionKind.DIGITAL);

    /**
     * Creates the bindings of the six actions.
     *
     * @return The bindings.
     */
    public static Bindings createBindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT)
                                    .bind(LEFT, Key.A)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(RIGHT, Key.D)
                                    .bind(FORWARD, Key.UP)
                                    .bind(FORWARD, Key.W)
                                    .bind(BACK, Key.DOWN)
                                    .bind(BACK, Key.S)
                                    .bind(RISE, Key.PAGE_UP)
                                    .bind(RISE, Key.E)
                                    .bind(SINK, Key.PAGE_DOWN)
                                    .bind(SINK, Key.Q)
                                    .build();
    }

    /**
     * Reads two opposite actions as one direction.
     *
     * @param input The input state, advanced by the caller for this step (never {@code null}).
     * @param less The action of the negative direction.
     * @param more The action of the positive direction.
     * @return {@code -1} while only the first is held, {@code 1} while only the second is, otherwise {@code 0}.
     */
    public static double axis(InputState input, Action less, Action more)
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
    private DepthKeys()
    {
        throw new UnsupportedOperationException();
    }
}
