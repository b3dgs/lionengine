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
 * Engine codes of the pointer buttons, for mouse and touch (REQ-IN-001, ADR-0035, ADR-0096).
 *
 * <p>
 * Codes are engine-defined {@code int} constants in the pointer range {@code [0x0200, 0x02FF]} of the flat code
 * space of {@link InputCodes}. In a bindings file a button is named {@code POINTER_} followed by the constant name,
 * for example {@code POINTER_LEFT}. Positions come with the analog values (ADR-0035).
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

    /** First code of the range, 0x0200. */
    static final int FIRST = LEFT;
    /** Names of the constants in code order, without the definition-file prefix {@code POINTER_}. */
    static final String[] NAMES =
    {
        "LEFT", "RIGHT", "MIDDLE"
    };

    /**
     * Private constructor.
     */
    private PointerButton()
    {
        throw new UnsupportedOperationException();
    }
}
