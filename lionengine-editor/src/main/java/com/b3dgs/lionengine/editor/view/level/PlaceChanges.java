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
package com.b3dgs.lionengine.editor.view.level;

import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The places of a level changed by a field of the inspector of a place (REQ-EDIT-015, ADR-0436): each a new record
 * with one value changed, the others kept.
 *
 * @since 11.0.0
 */
public final class PlaceChanges
{
    /**
     * Returns an entry of another name.
     *
     * @param entry The entry.
     * @param name The name.
     * @return The entry renamed.
     * @throws IllegalArgumentException If the name is not valid.
     */
    public static LevelEntry rename(LevelEntry entry, String name)
    {
        return new LevelEntry(name, entry.x(), entry.y());
    }

    /**
     * Returns a checkpoint of another name or order.
     *
     * @param checkpoint The checkpoint.
     * @param name The name.
     * @param order The order.
     * @return The checkpoint changed.
     * @throws IllegalArgumentException If the name or the order is not valid.
     */
    public static LevelCheckpoint change(LevelCheckpoint checkpoint, String name, int order)
    {
        return new LevelCheckpoint(name, checkpoint.area(), checkpoint.restartX(), checkpoint.restartY(), order);
    }

    /**
     * Returns an exit of another name, target, entry or transition.
     *
     * @param exit The exit.
     * @param name The name.
     * @param level The key of the target level.
     * @param entry The entry of the target.
     * @param transition The transition.
     * @return The exit changed.
     * @throws IllegalArgumentException If a value is not valid.
     */
    public static LevelExit change(LevelExit exit, String name, String level, String entry, Transition transition)
    {
        return new LevelExit(name, exit.area(), new ResourceKey(level), entry, transition);
    }

    /**
     * Private constructor.
     */
    private PlaceChanges()
    {
        throw new UnsupportedOperationException();
    }
}
