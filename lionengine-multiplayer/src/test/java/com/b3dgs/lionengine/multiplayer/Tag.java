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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * A client-only or server-only trait of the tests, standing for a sprite or an AI state: added by the factories, never
 * replicated.
 */
final class Tag
{
    /** The trait type. */
    static final TraitType<Tag> TYPE = new TraitType<>()
    {
        @Override
        public Tag create()
        {
            return new Tag();
        }

        @Override
        public void reset(Tag trait)
        {
            trait.owner = 0;
        }
    };

    /** The owner given to the factory. */
    int owner;

    /**
     * Creates a reset tag.
     */
    Tag()
    {
        super();
    }
}
