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
package com.b3dgs.lionengine.input.android;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.PointerConversion;

/**
 * Fixtures of the JVM tests of the Android input: the presentation of a 320 by 240 frame on a 720 by 480 surface with
 * the {@code FIT} policy (scale {@code 2}, black bars of 40 device pixels on the left and right), and the bindings of
 * the tests (ADR-0098, ADR-0122).
 */
final class AndroidFixtures
{
    /** Left edge of the presented frame, in device pixels. */
    static final double LEFT = 40.0;
    /** Scale from logical-frame pixels to device pixels. */
    static final double SCALE = 2.0;
    /** Logical frame width. */
    static final double WIDTH = 320.0;
    /** Logical frame height. */
    static final double HEIGHT = 240.0;
    /** Digital action bound to space. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action bound to the left pointer button (the first touch). */
    static final Action TOUCH = new Action(1, "touch", ActionKind.DIGITAL);
    /** Digital action bound to gamepad A. */
    static final Action FIRE = new Action(2, "fire", ActionKind.DIGITAL);
    /** Digital action bound to the left D-pad button. */
    static final Action LEFT_PAD = new Action(3, "left", ActionKind.DIGITAL);
    /** Digital action bound to the right D-pad button. */
    static final Action RIGHT_PAD = new Action(4, "right", ActionKind.DIGITAL);
    /** Digital action bound to the up D-pad button. */
    static final Action UP_PAD = new Action(5, "up", ActionKind.DIGITAL);
    /** Digital action bound to the down D-pad button. */
    static final Action DOWN_PAD = new Action(6, "down", ActionKind.DIGITAL);
    /** Analog action bound to the left stick X, without dead zone. */
    static final Action STEER = new Action(7, "steer", ActionKind.ANALOG);
    /** Analog action bound to the right trigger, without dead zone. */
    static final Action THROTTLE = new Action(8, "throttle", ActionKind.ANALOG);

    /**
     * Returns the bindings of the tests, without the back key.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        return builder().build();
    }

    /**
     * Returns the bindings of the tests with the back key bound to an action.
     *
     * @return The bindings.
     */
    static Bindings bindingsWithBack()
    {
        return builder().bind(new Action(9, "back", ActionKind.DIGITAL), Key.BACK).build();
    }

    /**
     * Creates a state with the bindings of the tests.
     *
     * @return The state.
     */
    static InputState state()
    {
        return new InputState(bindings());
    }

    /**
     * Returns the conversion of the presentation of the tests.
     *
     * @return The conversion.
     */
    static PointerConversion conversion()
    {
        return new PointerConversion()
        {
            @Override
            public boolean contains(double deviceX, double deviceY)
            {
                final double x = toLogicalX(deviceX);
                final double y = toLogicalY(deviceY);
                return x >= 0.0 && x < WIDTH && y >= 0.0 && y < HEIGHT;
            }

            @Override
            public double toLogicalX(double deviceX)
            {
                return (deviceX - LEFT) / SCALE;
            }

            @Override
            public double toLogicalY(double deviceY)
            {
                return deviceY / SCALE;
            }
        };
    }

    /**
     * Returns a builder with the bindings of the tests.
     *
     * @return The builder.
     */
    private static BindingsBuilder builder()
    {
        return new BindingsBuilder().bind(JUMP, Key.SPACE)
                                    .bind(TOUCH, PointerButton.LEFT)
                                    .bind(FIRE, GamepadButton.A)
                                    .bind(LEFT_PAD, GamepadButton.DPAD_LEFT)
                                    .bind(RIGHT_PAD, GamepadButton.DPAD_RIGHT)
                                    .bind(UP_PAD, GamepadButton.DPAD_UP)
                                    .bind(DOWN_PAD, GamepadButton.DPAD_DOWN)
                                    .bindAxis(STEER, GamepadAxis.LEFT_X, 1, 0.0)
                                    .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0);
    }

    /**
     * Private constructor.
     */
    private AndroidFixtures()
    {
        throw new UnsupportedOperationException();
    }
}
