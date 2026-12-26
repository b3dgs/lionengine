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

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * The rebindable keys of a game: one key code per slot, each slot its own key, and their menu labels (ADR-0112). A slot
 * may also hold a notch of the mouse wheel, where the game captures one ({@link #isWheel(int)}, ADR-0352). The slots of
 * the buttons of a gamepad are other ones, which hold buttons only ({@link #isButton(int)}, ADR-0522).
 *
 * <p>
 * Setting a key already used by another slot moves to that slot the previous key of the slot set, so that two slots
 * never share a key. The labels are computed when a key changes, so a menu draws them without allocation. Shared by the
 * games of the showcase; the games keep them in their settings file, as an array of key names, one per slot
 * ({@link #write(JsonWriter, String)}, {@link #read(SettingsReader, String)}, ADR-0193).
 * </p>
 *
 * @since 11.0.0
 */
public final class KeySlots
{
    /** Label of the main-row key that carries {@code +}, {@link Key#EQUAL}. */
    private static final String PLUS = "+";
    /** Label of the minus key. */
    private static final String MINUS = "-";
    /** Label of the add key of the numeric keypad. */
    private static final String NUMPAD_PLUS = "NUMPAD +";
    /** Label of the subtract key of the numeric keypad. */
    private static final String NUMPAD_MINUS = "NUMPAD -";

    /**
     * Returns the menu label of a key or of a notch of the mouse wheel: its definition-file name without the
     * {@code KEY_} or {@code POINTER_} prefix, such as {@code SPACE} or {@code WHEEL UP}, except the keys of {@code +}
     * and {@code -}, named by their character: {@code +} for {@link Key#EQUAL}, the main-row key that carries it,
     * {@code -}, {@code NUMPAD +} and {@code NUMPAD -} (ADR-0352). Key names stay in English in every language of the
     * games. The shoulders, the triggers and the sticks of a gamepad have their usual two letters, such as {@code LB}.
     *
     * @param code The key code, the button of a gamepad, or {@link PointerButton#WHEEL_UP} or
     *            {@link PointerButton#WHEEL_DOWN}.
     * @return The label, such as {@code SPACE}.
     */
    public static String label(int code)
    {
        return switch (code)
        {
            case Key.EQUAL -> PLUS;
            case Key.MINUS -> MINUS;
            case Key.NUMPAD_ADD -> NUMPAD_PLUS;
            case Key.NUMPAD_SUBTRACT -> NUMPAD_MINUS;
            default -> labelButton(code);
        };
    }

    /**
     * Returns the menu label of a code that is not a key named by its character.
     *
     * @param code The code.
     * @return The two letters of a shoulder, a trigger or a stick, else the name of the code.
     */
    private static String labelButton(int code)
    {
        return switch (code)
        {
            case GamepadButton.LEFT_SHOULDER -> "LB";
            case GamepadButton.RIGHT_SHOULDER -> "RB";
            case GamepadButton.LEFT_STICK -> "LS";
            case GamepadButton.RIGHT_STICK -> "RS";
            case GamepadAxis.LEFT_TRIGGER -> "LT";
            case GamepadAxis.RIGHT_TRIGGER -> "RT";
            default -> InputCodes.getShortName(code).replace('_', ' ');
        };
    }

    /**
     * Tells whether a code is a notch of the mouse wheel, which a slot may hold besides the keys (ADR-0352).
     *
     * @param code The code.
     * @return {@code true} for {@link PointerButton#WHEEL_UP} and {@link PointerButton#WHEEL_DOWN}.
     */
    public static boolean isWheel(int code)
    {
        return code == PointerButton.WHEEL_UP || code == PointerButton.WHEEL_DOWN;
    }

    /**
     * Tells whether a code is a button of a gamepad a player may choose: {@code A}, {@code B}, {@code X}, {@code Y}, a
     * shoulder, a stick pressed or a trigger. The directions, the start and the back buttons keep what they do.
     *
     * @param code The code, any.
     * @return {@code true} if a slot of buttons may hold it.
     */
    public static boolean isButton(int code)
    {
        return code >= GamepadButton.A && code <= GamepadButton.RIGHT_STICK
               || code == GamepadAxis.LEFT_TRIGGER
               || code == GamepadAxis.RIGHT_TRIGGER;
    }

    /** Keys, by slot. */
    private final int[] codes;
    /** Menu labels of the keys, by slot. */
    private final String[] labels;

    /**
     * Creates the slots with their default keys.
     *
     * @param codes The key code of each slot, all different.
     */
    public KeySlots(int... codes)
    {
        this.codes = codes.clone();
        labels = new String[codes.length];
        for (int slot = 0; slot < codes.length; slot++)
        {
            labels[slot] = label(codes[slot]);
        }
    }

    /**
     * Sets the key of a slot; a slot that had this key takes the previous key of the slot.
     *
     * @param slot The slot.
     * @param code The key code.
     */
    public void set(int slot, int code)
    {
        for (int other = 0; other < codes.length; other++)
        {
            if (other != slot && codes[other] == code)
            {
                codes[other] = codes[slot];
                labels[other] = labels[slot];
            }
        }
        codes[slot] = code;
        labels[slot] = label(code);
    }

    /**
     * Writes the keys as an array of key names, by slot, such as {@code ["KEY_UP", "KEY_SPACE"]}, a notch of the wheel
     * by its name, such as {@code POINTER_WHEEL_UP}.
     *
     * @param writer The writer, inside the object of a settings file.
     * @param name The member name of the array.
     */
    public void write(JsonWriter writer, String name)
    {
        writer.name(name).beginArray();
        for (final int code : codes)
        {
            writer.value(InputCodes.getName(code));
        }
        writer.endArray();
    }

    /**
     * Takes the keys of a settings file. The keys stay as they are when the member is missing or does not name one key
     * per slot, all different (a warning is logged for the second case).
     *
     * @param reader The reader of the settings file.
     * @param name The member name of the array.
     */
    public void read(SettingsReader reader, String name)
    {
        take(reader.getKeys(name, codes.length));
    }

    /**
     * Takes the buttons of a gamepad of a settings file, as {@link #read(SettingsReader, String)} takes keys.
     *
     * @param reader The reader of the settings file.
     * @param name The member name of the array.
     */
    public void readButtons(SettingsReader reader, String name)
    {
        take(reader.getButtons(name, codes.length));
    }

    /**
     * Takes codes read.
     *
     * @param read The code of each slot, {@code null} to keep those held.
     */
    private void take(int[] read)
    {
        if (read != null)
        {
            for (int slot = 0; slot < codes.length; slot++)
            {
                codes[slot] = read[slot];
                labels[slot] = label(read[slot]);
            }
        }
    }

    /**
     * Returns the key of a slot.
     *
     * @param slot The slot.
     * @return The key code.
     */
    public int get(int slot)
    {
        return codes[slot];
    }

    /**
     * Returns the menu label of the key of a slot.
     *
     * @param slot The slot.
     * @return The label.
     */
    public String getLabel(int slot)
    {
        return labels[slot];
    }

    /**
     * Returns the number of slots.
     *
     * @return The number.
     */
    public int size()
    {
        return codes.length;
    }
}
