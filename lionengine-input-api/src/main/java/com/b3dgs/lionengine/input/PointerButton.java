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
 * Engine codes of the pointer buttons, for mouse and touch, and of the mouse wheel notches (REQ-IN-001, REQ-IN-009,
 * ADR-0035, ADR-0096, ADR-0351).
 *
 * <p>
 * Codes are engine-defined {@code int} constants in the pointer range {@code [0x0200, 0x02FF]} of the flat code
 * space of {@link InputCodes}. In a bindings file a button is named {@code POINTER_} followed by the constant name,
 * for example {@code POINTER_LEFT}. The positions of the pointers are not codes: a step reads them with
 * {@link InputState#getPointerX(int)} and {@link InputState#getPointerY(int)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class PointerButton
{
    /** The left mouse button, or a touch on a touch screen. Definition-file name {@code POINTER_LEFT}. */
    public static final int LEFT = 0x0200;
    /** The right mouse button. Definition-file name {@code POINTER_RIGHT}. */
    public static final int RIGHT = LEFT + 1;
    /** The middle mouse button (wheel click). Definition-file name {@code POINTER_MIDDLE}. */
    public static final int MIDDLE = RIGHT + 1;
    /**
     * One notch of the mouse wheel turned up, away from the player (REQ-IN-009, ADR-0351). A notch is a press and a
     * release posted together, so the step that sees it gets {@link InputState#wasPressed(Action)} and
     * {@link InputState#wasReleased(Action)} both {@code true} for an action bound to it, and
     * {@link InputState#isDown(Action)} {@code false}; the notches that arrive before one step give one press edge,
     * and an analog action bound to it stays at {@code 0}, since a value is a level.
     * {@link InputState#getPressedCode()} returns it like any press, so a menu can capture it. An ordinary code that a
     * game binds like any other: the engine gives it no meaning of its own. Definition-file name
     * {@code POINTER_WHEEL_UP}.
     */
    public static final int WHEEL_UP = MIDDLE + 1;
    /**
     * One notch of the mouse wheel turned down, toward the player, posted as {@link #WHEEL_UP} is (REQ-IN-009,
     * ADR-0351). Definition-file name {@code POINTER_WHEEL_DOWN}.
     */
    public static final int WHEEL_DOWN = WHEEL_UP + 1;

    /** First code of the range, 0x0200. */
    static final int FIRST = LEFT;
    /** Names of the constants in code order, without the definition-file prefix {@code POINTER_}. */
    static final String[] NAMES =
    {
        "LEFT", "RIGHT", "MIDDLE", "WHEEL_UP", "WHEEL_DOWN"
    };

    /**
     * Private constructor.
     */
    private PointerButton()
    {
        throw new UnsupportedOperationException();
    }
}
