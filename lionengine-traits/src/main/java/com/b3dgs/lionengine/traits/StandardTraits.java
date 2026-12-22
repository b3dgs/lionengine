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

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;

/**
 * The standard traits as a whole: registers them all for the object definition files (REQ-RT-007, REQ-DEF-002,
 * ADR-0137, ADR-0463).
 *
 * <p>
 * Each standard trait has three constants: its {@code TYPE}, registered in a world; its {@code ID}, the registry id a
 * definition file names it by; and its {@code FACTORY}, which reads its parameters. A game whose files may name any of
 * them calls {@link #register(TraitFactoryRegistry)} once; a game that uses a few registers these alone, one by one
 * ({@link TraitFactoryRegistry#register(String, TraitStorage, TraitFactory)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class StandardTraits
{
    /**
     * Registers every standard trait in a registry: {@link Transformable}, {@link Movable}, {@link Gravity}, {@link
     * Jumpable}, {@link Collidable}, {@link Lifetime}, {@link Steerer}, {@link Depth}, {@link TrackRider}, {@link
     * Hanger} and {@link Projectile}, each with its {@code ID} and its {@code FACTORY}.
     *
     * <p>
     * A type already registered in the world of the registry keeps its storage; the others are registered in it now,
     * with the trait capacity of the world. Call it at initialization, before the systems are created: they read the
     * storages from the world.
     * </p>
     *
     * @param registry The registry, none of these ids registered in it yet.
     * @throws IllegalArgumentException If the registry is {@code null}.
     * @throws com.b3dgs.lionengine.DefinitionException If one of the ids is already registered in the registry; the
     *             ones before it are then registered.
     * @throws IllegalStateException If called during a flush of the world, or if the world failed.
     */
    public static void register(TraitFactoryRegistry registry)
    {
        if (registry == null)
        {
            throw new IllegalArgumentException("Trait factory registry is null");
        }
        register(registry, Transformable.ID, Transformable.TYPE, Transformable.FACTORY);
        register(registry, Movable.ID, Movable.TYPE, Movable.FACTORY);
        register(registry, Gravity.ID, Gravity.TYPE, Gravity.FACTORY);
        register(registry, Jumpable.ID, Jumpable.TYPE, Jumpable.FACTORY);
        register(registry, Collidable.ID, Collidable.TYPE, Collidable.FACTORY);
        register(registry, Lifetime.ID, Lifetime.TYPE, Lifetime.FACTORY);
        register(registry, Steerer.ID, Steerer.TYPE, Steerer.FACTORY);
        register(registry, Depth.ID, Depth.TYPE, Depth.FACTORY);
        register(registry, TrackRider.ID, TrackRider.TYPE, TrackRider.FACTORY);
        register(registry, Hanger.ID, Hanger.TYPE, Hanger.FACTORY);
        register(registry, Projectile.ID, Projectile.TYPE, Projectile.FACTORY);
    }

    /**
     * Registers a trait, its type first if the world has not registered it.
     *
     * @param <T> The trait class.
     * @param registry The registry.
     * @param id The registry id.
     * @param type The trait type.
     * @param factory The factory.
     */
    private static <T> void register(TraitFactoryRegistry registry,
                                     String id,
                                     TraitType<T> type,
                                     TraitFactory<T> factory)
    {
        final World world = registry.getWorld();
        final TraitStorage<T> storage = world.isRegistered(type) ? world.getStorage(type) : world.register(type);
        registry.register(id, storage, factory);
    }

    /**
     * No instance.
     */
    private StandardTraits()
    {
        super();
    }
}
