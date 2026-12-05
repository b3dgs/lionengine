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

/**
 * The members of a game that its settings file keeps: written after the {@code format} and the {@code version} of the
 * file, read back with the defaults of the game for what is missing or no longer offered (REQ-SAVE-006, REQ-SAVE-007,
 * ADR-0193).
 *
 * <p>
 * The settings classes of the games implement it, as {@link KeySlots} and {@link DisplayOptions} write and read their
 * own members. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface SettingsContent
{
    /**
     * Writes the members, inside the object of the file, which the caller opens and closes: a name then its value, an
     * enum by its name.
     *
     * @param writer The writer of the file.
     */
    void write(JsonWriter writer);

    /**
     * Reads the members. A member that is missing, of another kind or no longer offered keeps the current value, which
     * is the default of the game, with a warning for the last two ({@link SettingsReader}).
     *
     * @param reader The reader of the file.
     */
    void read(SettingsReader reader);
}
