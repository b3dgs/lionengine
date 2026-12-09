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
package com.b3dgs.lionengine.examples.floor;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * The keys of the perspective floor example: eight actions, the scroll and two for each of the three values that tune
 * the view (REQ-DOC-001, ADR-0289).
 *
 * <p>
 * {@link #LEFT} and {@link #RIGHT} are the arrows of the same name: they scroll the scene, which goes to the right by
 * itself, slowly, while neither is held. {@code Q} and {@code W} change the scale of the far edge of the planes,
 * {@code A} and {@code S} the scale of the near edge, {@code Z} and {@code X} the speed of the near edge. A scene reads
 * them through {@link #axis(InputState, Action, Action)}, from the input state the launcher advances once per step.
 * </p>
 *
 * <p>
 * A trap worth knowing before tuning by eye: a plane computes its phase from the absolute scroll at each frame
 * ({@code frac((scroll * nearFactor + drift) / (W * scaleBottom)) * W}, ADR-0256 decision 16), it never accumulates
 * it. Changing the scale of the near edge or the speed of the near edge while the scroll is not {@code 0} therefore
 * moves the whole plane at once, by a part of its width that grows with the scroll: after a minute of scroll, one
 * step with such a key held would move the near row by tens of texels. The scale of the far edge does not change the
 * phase: the rows are only scaled around the vanishing point. The scene of the example keeps the plane where it is
 * when those two values change, by shifting the scroll it gives its planes (see
 * {@link PerspectiveFloorExample#update(com.b3dgs.lionengine.input.InputState, double)}): a view is then tuned by
 * eye at any moment.
 * </p>
 *
 * @since 11.0.0
 */
public final class FloorKeys
{
    /** Scroll to the left: the left arrow. */
    public static final Action LEFT = new Action(0, "left", ActionKind.DIGITAL);
    /** Scroll to the right: the right arrow. */
    public static final Action RIGHT = new Action(1, "right", ActionKind.DIGITAL);
    /** Smaller scale of the far edge: {@code Q}. */
    public static final Action TOP_LESS = new Action(2, "topLess", ActionKind.DIGITAL);
    /** Larger scale of the far edge: {@code W}. */
    public static final Action TOP_MORE = new Action(3, "topMore", ActionKind.DIGITAL);
    /** Smaller scale of the near edge: {@code A}. */
    public static final Action BOTTOM_LESS = new Action(4, "bottomLess", ActionKind.DIGITAL);
    /** Larger scale of the near edge: {@code S}. */
    public static final Action BOTTOM_MORE = new Action(5, "bottomMore", ActionKind.DIGITAL);
    /** Slower near edge: {@code Z}. */
    public static final Action NEAR_LESS = new Action(6, "nearLess", ActionKind.DIGITAL);
    /** Faster near edge: {@code X}. */
    public static final Action NEAR_MORE = new Action(7, "nearMore", ActionKind.DIGITAL);

    /**
     * Creates the bindings of the eight actions.
     *
     * @return The bindings.
     */
    public static Bindings createBindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(TOP_LESS, Key.Q)
                                    .bind(TOP_MORE, Key.W)
                                    .bind(BOTTOM_LESS, Key.A)
                                    .bind(BOTTOM_MORE, Key.S)
                                    .bind(NEAR_LESS, Key.Z)
                                    .bind(NEAR_MORE, Key.X)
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
    private FloorKeys()
    {
        throw new UnsupportedOperationException();
    }
}
