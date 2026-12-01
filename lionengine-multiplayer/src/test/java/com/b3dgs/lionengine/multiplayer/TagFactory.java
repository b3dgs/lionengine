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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * A factory of the tests: counts its calls and adds a {@link Tag} holding the owner, once its storage is set (the
 * storage of the world it serves, known after the schema is built).
 */
final class TagFactory implements ReplicatedTypeFactory
{
    /** The tags of the world served, {@code null} until set. */
    private TraitStorage<Tag> tags;
    /** The number of calls. */
    private int created;
    /** The object of the last call. */
    private long last = World.NO_OBJECT;

    /**
     * Creates a factory without storage.
     */
    TagFactory()
    {
        super();
    }

    /**
     * Sets the tags of the world served.
     *
     * @param tags The storage.
     */
    void setTags(TraitStorage<Tag> tags)
    {
        this.tags = tags;
    }

    /**
     * Returns the number of calls.
     *
     * @return The count.
     */
    int getCreated()
    {
        return created;
    }

    /**
     * Returns the object of the last call.
     *
     * @return The object ID.
     */
    long getLast()
    {
        return last;
    }

    @Override
    public void create(long objectId, int ownerId)
    {
        created++;
        last = objectId;
        if (tags != null)
        {
            tags.add(objectId).owner = ownerId;
        }
    }
}
