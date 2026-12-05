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

/**
 * The rebindable keys of a game: one key code per slot, each slot its own key, and their menu labels (ADR-0112).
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
    /**
     * Returns the menu label of a key: its definition-file name without the {@code KEY_} prefix.
     *
     * @param code The key code.
     * @return The label, such as {@code SPACE}.
     */
    public static String label(int code)
    {
        return InputCodes.getName(code).substring(InputCodes.KEY_PREFIX.length()).replace('_', ' ');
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
     * Writes the keys as an array of key names, by slot, such as {@code ["KEY_UP", "KEY_SPACE"]}.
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
