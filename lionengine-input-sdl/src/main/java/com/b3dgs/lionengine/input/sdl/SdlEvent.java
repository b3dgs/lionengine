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
package com.b3dgs.lionengine.input.sdl;

/**
 * One gamepad event read from SDL, reused for every event: what the {@link SdlBackend} reads and the
 * {@link GamepadSlots} apply, on the gamepad thread (ADR-0121).
 *
 * <p>
 * The button and axis numbers are those of SDL ({@code SDL_GamepadButton}, {@code SDL_GamepadAxis}); the axis value is
 * the raw SDL value, in {@code [-32768, 32767]} for a stick and {@code [0, 32767]} for a trigger.
 * </p>
 */
final class SdlEvent
{
    /** Kind of an event the adapter does not use. */
    static final int OTHER = 0;
    /** Kind of a gamepad added to the system. */
    static final int ADDED = 1;
    /** Kind of a gamepad removed from the system. */
    static final int REMOVED = 2;
    /** Kind of a button pressed or released. */
    static final int BUTTON = 3;
    /** Kind of an axis moved. */
    static final int AXIS = 4;

    /** Kind of the event. */
    private int kind;
    /** SDL instance id of the gamepad. */
    private int id;
    /** SDL button or axis number. */
    private int control;
    /** Raw axis value, or {@code 1} for a press and {@code 0} for a release. */
    private int value;

    /**
     * Creates an event of kind {@link #OTHER}.
     */
    SdlEvent()
    {
        super();
    }

    /**
     * Sets the event.
     *
     * @param kind The kind of the event.
     * @param id The SDL instance id of the gamepad, {@code 0} for {@link #OTHER}.
     * @param control The SDL button or axis number, {@code 0} if none.
     * @param value The raw axis value, {@code 1} for a press, {@code 0} for a release or none.
     */
    void set(int kind, int id, int control, int value)
    {
        this.kind = kind;
        this.id = id;
        this.control = control;
        this.value = value;
    }

    /**
     * Returns the kind of the event.
     *
     * @return The kind.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the SDL instance id of the gamepad.
     *
     * @return The id.
     */
    int getId()
    {
        return id;
    }

    /**
     * Returns the SDL button or axis number.
     *
     * @return The number.
     */
    int getControl()
    {
        return control;
    }

    /**
     * Returns the raw axis value, or {@code 1} for a press and {@code 0} for a release.
     *
     * @return The value.
     */
    int getValue()
    {
        return value;
    }
}
