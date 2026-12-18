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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * An exit of a level: an area that leads to an entry of another level, or of the same one, with a kind of transition
 * (REQ-EDIT-014, ADR-0428).
 *
 * <p>
 * The level gives the link as data: the game, or the streaming of the levels, performs it. Read by
 * {@link LevelReader#load(com.b3dgs.lionengine.resources.Resources, ResourceKey, com.b3dgs.lionengine.Schema,
 * ValuesCheck)}, the target level is read and has the entry. Units: meters from the origin of the level, Y up.
 * Immutable: any thread may read it.
 * </p>
 *
 * @param name The name of the exit.
 * @param area The area entered.
 * @param level The resource key of the target level file, possibly the level itself.
 * @param entry The name of the entry of the target level.
 * @param transition The kind of transition.
 * @since 11.0.0
 */
public record LevelExit(String name, LevelArea area, ResourceKey level, String entry, Transition transition)
{
    /**
     * Creates an exit.
     *
     * @param name The name of the exit (never {@code null} or empty).
     * @param area The area entered (never {@code null}).
     * @param level The resource key of the target level file (never {@code null}).
     * @param entry The name of the entry of the target level, of {@code 1} to {@value LevelEntry#MAX_NAME_LENGTH}
     *            characters.
     * @param transition The kind of transition (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the name is empty, or the entry name empty or
     *             too long.
     */
    public LevelExit
    {
        LevelChecks.checkName(name, "Name");
        LevelChecks.checkNotNull(area, "Area");
        LevelChecks.checkNotNull(level, "Level");
        LevelEntry.checkEntryName(entry, "Entry");
        LevelChecks.checkNotNull(transition, "Transition");
    }
}
