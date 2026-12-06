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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * The gamepad seats of a game: gamepad slot {@code n} plays for player {@code n}, with hot-plug (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-DOC-001, ADR-0099, ADR-0121, ADR-0138).
 *
 * <p>
 * The adapter of the desktop gamepads gives a fixed number of slots, each an {@link InputDevice} with a constant index
 * that connects and disconnects as gamepads are plugged in and out (a gamepad takes the lowest free slot and keeps it
 * while it stays connected). A game with {@value #SEATS} seats attaches the first slot to the state of its first
 * player, the one of its {@link MenuInput}, and the second slot to a state of its own, so that each gamepad drives its
 * own player whatever the order in which they are plugged in. A slot is attached for good: a gamepad plugged in later
 * simply starts to play for that seat, and one plugged out releases what it held. Further slots are left unattached,
 * their events dropped. Without gamepads (the AWT platform, a machine without the SDL natives), nothing is attached and
 * the label stays empty.
 * </p>
 *
 * <p>
 * The label {@code PAD 1: ON   PAD 2: OFF}, in the language of the player ({@link GameStrings}), tells which seats have
 * a gamepad; it is built again only when a gamepad is plugged in or out or the language changes, so that a menu draws
 * it without allocation. Runtime thread, or the application thread before the
 * loop starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadSeats
{
    /** Number of seats: the two players of the showcase games. */
    public static final int SEATS = 2;

    /** Key of the text of a seat: its number is {@code {0}}, its state {@code {1}}. */
    public static final String KEY_SEAT = "gamepad.seat";

    /** Separator of two seats in the label. */
    private static final String GAP = "   ";
    /** The numbers of the seats, as shown. */
    private static final String[] NUMBERS =
    {
        "1", "2"
    };

    /** Action state of each seat. */
    private final InputState[] states = new InputState[SEATS];
    /** Gamepad slot of each seat, {@code null} until attached. */
    private final InputDevice[] slots = new InputDevice[SEATS];
    /** Seats with a gamepad at the last refresh, as a bit mask. */
    private int connected;
    /** The label, empty without gamepads. */
    private String label = "";
    /** Whether the label is to build again, a gamepad plugged in or out since it was built. */
    private boolean stale = true;
    /** The revision of the texts of the label. */
    private int revision;

    /**
     * Creates the seats: the first one reads the state of the keyboard and mouse player, the second its own.
     *
     * @param first The action state of the first player, advanced by the game.
     * @param second The bindings of the second seat; its state is advanced by {@link #advance()}.
     * @throws IllegalArgumentException If {@code first} or {@code second} is {@code null}.
     */
    public GamepadSeats(InputState first, Bindings second)
    {
        states[0] = first;
        states[1] = new InputState(second);
    }

    /**
     * Attaches the gamepad slots to the seats, in order; the slots beyond the seats are left unattached.
     *
     * @param devices The slots of the gamepads, the first for seat {@code 0}.
     * @throws IllegalArgumentException If a slot of a seat is {@code null}.
     */
    public void attach(List<InputDevice> devices)
    {
        for (int seat = 0; seat < Math.min(SEATS, devices.size()); seat++)
        {
            final InputDevice device = devices.get(seat);
            if (device == null)
            {
                throw new IllegalArgumentException("Gamepad slot must not be null");
            }
            slots[seat] = device;
            device.attach(states[seat]);
        }
        refresh(true);
    }

    /**
     * Sets the bindings of the second seat, after a change of the view or of the keys.
     *
     * @param second The bindings.
     * @throws IllegalArgumentException If {@code second} is {@code null}.
     */
    public void setBindings(Bindings second)
    {
        states[1].setBindings(second);
    }

    /**
     * Advances the state of the second seat and tells the hot-plug in the label; once per update step, with the state
     * of the first player.
     */
    public void advance()
    {
        states[1].advance();
        refresh(false);
    }

    /**
     * Returns the action state of a seat.
     *
     * @param seat The seat, from {@code 0}.
     * @return The state, advanced by the game.
     */
    public InputState getState(int seat)
    {
        return states[seat];
    }

    /**
     * Tells whether a gamepad is plugged in a seat.
     *
     * @param seat The seat, from {@code 0}.
     * @return {@code true} if the slot of the seat is attached and its gamepad connected.
     */
    public boolean isConnected(int seat)
    {
        return slots[seat] != null && slots[seat].isConnected();
    }

    /**
     * Returns the label of the seats, in the language of the player; built again only when a gamepad was plugged in or
     * out, or the language changed, since the last call.
     *
     * @param strings The texts of the game, with {@value #KEY_SEAT}, {@value DisplayOptions#KEY_ON} and
     *            {@value DisplayOptions#KEY_OFF}.
     * @return The label such as {@code PAD 1: ON   PAD 2: OFF} in English, empty when no slot is attached.
     */
    public String getLabel(GameStrings strings)
    {
        if (stale || revision != strings.getRevision())
        {
            stale = false;
            revision = strings.getRevision();
            label = slots[0] == null ? "" : build(strings);
        }
        return label;
    }

    /**
     * Marks the label to build again when a gamepad was plugged in or out since the last refresh.
     *
     * @param force {@code true} to mark it even if no seat changed.
     */
    private void refresh(boolean force)
    {
        int mask = 0;
        for (int seat = 0; seat < SEATS; seat++)
        {
            if (isConnected(seat))
            {
                mask |= 1 << seat;
            }
        }
        if (force || mask != connected)
        {
            connected = mask;
            stale = true;
        }
    }

    /**
     * Builds the label of the seats.
     *
     * @param strings The texts of the game.
     * @return The label.
     */
    private String build(GameStrings strings)
    {
        final StringBuilder text = new StringBuilder();
        for (int seat = 0; seat < SEATS; seat++)
        {
            if (seat > 0)
            {
                text.append(GAP);
            }
            strings.append(text,
                           KEY_SEAT,
                           NUMBERS[seat],
                           strings.get(isConnected(seat) ? DisplayOptions.KEY_ON : DisplayOptions.KEY_OFF));
        }
        return text.toString();
    }
}
