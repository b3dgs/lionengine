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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitSchemaContract;
import com.b3dgs.lionengine.ecs.World;

/**
 * Binds the {@link TraitSchemaContract} to the registry of the standard trait factories of {@code traits}: each
 * declares its schema, reads every declared parameter and nothing else, and each range holds its default
 * (REQ-EDIT-002, ADR-0331, ADR-0338).
 */
final class TraitsSchemaContractTest extends TraitSchemaContract
{
    @Override
    protected TraitFactoryRegistry createRegistry()
    {
        final World world = new World();
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register("lionengine:transformable", world.register(Transformable.TYPE), Transformable.FACTORY);
        registry.register("lionengine:movable", world.register(Movable.TYPE), Movable.FACTORY);
        registry.register("lionengine:gravity", world.register(Gravity.TYPE), Gravity.FACTORY);
        registry.register("lionengine:jumpable", world.register(Jumpable.TYPE), Jumpable.FACTORY);
        registry.register("lionengine:collidable", world.register(Collidable.TYPE), Collidable.FACTORY);
        registry.register("lionengine:lifetime", world.register(Lifetime.TYPE), Lifetime.FACTORY);
        registry.register("lionengine:depth", world.register(Depth.TYPE), Depth.FACTORY);
        registry.register("lionengine:steerer", world.register(Steerer.TYPE), Steerer.FACTORY);
        registry.register("lionengine:track-rider", world.register(TrackRider.TYPE), TrackRider.FACTORY);
        registry.register("lionengine:hanger", world.register(Hanger.TYPE), Hanger.FACTORY);
        registry.register("lionengine:projectile", world.register(Projectile.TYPE), Projectile.FACTORY);
        return registry;
    }
}
