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
 * Engine codes of the gamepad buttons, in a standard layout (REQ-IN-001, ADR-0035, ADR-0096).
 *
 * <p>
 * Codes are engine-defined {@code int} constants in the gamepad range {@code [0x0300, 0x03FF]} of the flat code
 * space of {@link InputCodes}, named by their position on the pad: {@link #A} is the bottom face button whatever
 * its printed label. In a bindings file a button is named {@code GAMEPAD_} followed by the constant name, for
 * example {@code GAMEPAD_A}. Sticks and triggers are analog axes, defined with the analog values (ADR-0035).
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadButton
{
    /** The bottom face button (A). Definition-file name {@code GAMEPAD_A}. */
    public static final int A = 0x0300;
    /** The right face button (B). Definition-file name {@code GAMEPAD_B}. */
    public static final int B = A + 1;
    /** The left face button (X). Definition-file name {@code GAMEPAD_X}. */
    public static final int X = B + 1;
    /** The top face button (Y). Definition-file name {@code GAMEPAD_Y}. */
    public static final int Y = X + 1;
    /** The left shoulder button (not the analog trigger). Definition-file name {@code GAMEPAD_LEFT_SHOULDER}. */
    public static final int LEFT_SHOULDER = Y + 1;
    /** The right shoulder button (not the analog trigger). Definition-file name {@code GAMEPAD_RIGHT_SHOULDER}. */
    public static final int RIGHT_SHOULDER = LEFT_SHOULDER + 1;
    /** The click of the left stick. Definition-file name {@code GAMEPAD_LEFT_STICK}. */
    public static final int LEFT_STICK = RIGHT_SHOULDER + 1;
    /** The click of the right stick. Definition-file name {@code GAMEPAD_RIGHT_STICK}. */
    public static final int RIGHT_STICK = LEFT_STICK + 1;
    /** The up direction of the directional pad. Definition-file name {@code GAMEPAD_DPAD_UP}. */
    public static final int DPAD_UP = RIGHT_STICK + 1;
    /** The down direction of the directional pad. Definition-file name {@code GAMEPAD_DPAD_DOWN}. */
    public static final int DPAD_DOWN = DPAD_UP + 1;
    /** The left direction of the directional pad. Definition-file name {@code GAMEPAD_DPAD_LEFT}. */
    public static final int DPAD_LEFT = DPAD_DOWN + 1;
    /** The right direction of the directional pad. Definition-file name {@code GAMEPAD_DPAD_RIGHT}. */
    public static final int DPAD_RIGHT = DPAD_LEFT + 1;
    /** The start (menu) button. Definition-file name {@code GAMEPAD_START}. */
    public static final int START = DPAD_RIGHT + 1;
    /** The back (select, view) button. Definition-file name {@code GAMEPAD_BACK}. */
    public static final int BACK = START + 1;

    /** First code of the range, 0x0300. */
    static final int FIRST = A;
    /** Names of the constants in code order, without the definition-file prefix {@code GAMEPAD_}. */
    static final String[] NAMES =
    {
        "A", "B", "X", "Y", "LEFT_SHOULDER", "RIGHT_SHOULDER", "LEFT_STICK", "RIGHT_STICK", "DPAD_UP", "DPAD_DOWN",
        "DPAD_LEFT", "DPAD_RIGHT", "START", "BACK"
    };

    /**
     * Private constructor.
     */
    private GamepadButton()
    {
        throw new UnsupportedOperationException();
    }
}
