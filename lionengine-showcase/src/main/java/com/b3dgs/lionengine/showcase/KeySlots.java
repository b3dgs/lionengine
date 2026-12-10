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
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * The rebindable keys of a game: one key code per slot, each slot its own key, and their menu labels (ADR-0112). A slot
 * may also hold a notch of the mouse wheel, where the game captures one ({@link #isWheel(int)}, ADR-0352).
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
    /** Label of the main-row key that carries {@code +}, {@link Key#EQUALS}. */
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
     * and {@code -}, named by their character: {@code +} for {@link Key#EQUALS}, the main-row key that carries it,
     * {@code -}, {@code NUMPAD +} and {@code NUMPAD -} (ADR-0352). Key names stay in English in every language of the
     * games.
     *
     * @param code The key code, or {@link PointerButton#WHEEL_UP} or {@link PointerButton#WHEEL_DOWN}.
     * @return The label, such as {@code SPACE}.
     */
    public static String label(int code)
    {
        return switch (code)
        {
            case Key.EQUALS -> PLUS;
            case Key.MINUS -> MINUS;
            case Key.NUMPAD_ADD -> NUMPAD_PLUS;
            case Key.NUMPAD_SUBTRACT -> NUMPAD_MINUS;
            default -> strip(InputCodes.getName(code)).replace('_', ' ');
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
     * Removes the device prefix of a definition-file name.
     *
     * @param name The name, of a key or of a pointer button.
     * @return The name without its prefix.
     */
    private static String strip(String name)
    {
        final String prefix = name.startsWith(InputCodes.POINTER_PREFIX) ? InputCodes.POINTER_PREFIX
                                                                          : InputCodes.KEY_PREFIX;
        return name.substring(prefix.length());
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
        final int[] read = reader.getKeys(name, codes.length);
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
