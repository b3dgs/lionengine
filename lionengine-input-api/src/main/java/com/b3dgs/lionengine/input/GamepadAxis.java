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
package com.b3dgs.lionengine.input;

/**
 * Engine codes of the gamepad analog axes, in a standard layout (REQ-IN-001, REQ-IN-004, ADR-0035, ADR-0098).
 *
 * <p>
 * Codes are engine-defined {@code int} constants in the gamepad axis range {@code [0x0400, 0x04FF]} of the flat code
 * space of {@link InputCodes}. A stick gives two axes in {@code [-1, 1]}: X positive to the right, Y positive downward
 * (the screen convention of the logical frame); a trigger gives one axis in {@code [0, 1]}, {@code 0} at rest. An axis
 * bound to an analog action takes a radial dead zone per binding (default {@link Bindings#DEFAULT_DEAD_ZONE}); bound to
 * a digital action it holds it from a threshold on (default {@link Bindings#DEFAULT_THRESHOLD}, ADR-0472). In a
 * bindings file an axis is named {@code GAMEPAD_AXIS_} followed by the constant name, for example {@code
 * GAMEPAD_AXIS_LEFT_X}.
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadAxis
{
    /** The horizontal axis of the left stick, positive rightward. File name {@code GAMEPAD_AXIS_LEFT_X}. */
    public static final int LEFT_X = 0x0400;
    /** The vertical axis of the left stick, positive downward. Definition-file name {@code GAMEPAD_AXIS_LEFT_Y}. */
    public static final int LEFT_Y = LEFT_X + 1;
    /** The horizontal axis of the right stick, positive rightward. File name {@code GAMEPAD_AXIS_RIGHT_X}. */
    public static final int RIGHT_X = LEFT_Y + 1;
    /** The vertical axis of the right stick, positive downward. Definition-file name {@code GAMEPAD_AXIS_RIGHT_Y}. */
    public static final int RIGHT_Y = RIGHT_X + 1;
    /** The left analog trigger, {@code 0} at rest. Definition-file name {@code GAMEPAD_AXIS_LEFT_TRIGGER}. */
    public static final int LEFT_TRIGGER = RIGHT_Y + 1;
    /** The right analog trigger, {@code 0} at rest. Definition-file name {@code GAMEPAD_AXIS_RIGHT_TRIGGER}. */
    public static final int RIGHT_TRIGGER = LEFT_TRIGGER + 1;

    /** First code of the range, 0x0400. */
    static final int FIRST = LEFT_X;
    /** Names of the constants in code order, without the definition-file prefix {@code GAMEPAD_AXIS_}. */
    static final String[] NAMES =
    {
        "LEFT_X", "LEFT_Y", "RIGHT_X", "RIGHT_Y", "LEFT_TRIGGER", "RIGHT_TRIGGER"
    };

    /**
     * Private constructor.
     */
    private GamepadAxis()
    {
        throw new UnsupportedOperationException();
    }
}
