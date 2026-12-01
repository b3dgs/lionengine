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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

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
     * @param world The world.
     * @param transformables The transformables.
     * @param movables The movables.
     * @param gravities The gravities.
     * @param collidables The collidables.
     * @param jumpables The jumpables.
     * @param lifetimes The lifetimes.
     */
    static void add(World world,
                    TraitStorage<Transformable> transformables,
                    TraitStorage<Movable> movables,
                    TraitStorage<Gravity> gravities,
                    TraitStorage<Collidable> collidables,
                    TraitStorage<Jumpable> jumpables,
                    TraitStorage<Lifetime> lifetimes)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, new Ground()),
                        CollisionSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
    }
}
