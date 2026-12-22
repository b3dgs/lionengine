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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;

/**
 * Adds the standard systems of {@link DefinedHero} at their slots: the capture, the gravity, the movement, the
 * collision with the {@link Ground} and the lifetime (REQ-STD-008, ADR-0034).
 */
final class DefinedHeroSystems
{
    /**
     * Not instantiable.
     */
    private DefinedHeroSystems()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Adds the systems.
     *
     * @param world The world, with the types of the standard traits registered.
     */
    static void add(World world)
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        final CollisionSystem collision = new CollisionSystem(world);
        collision.setTiles(new Ground());
        world.addSystem(collision);
        world.addSystem(new LifetimeSystem(world));
    }
}
