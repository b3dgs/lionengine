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
package com.b3dgs.lionengine.ecs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;

/**
 * The trait factories of one world, by registry id: what an object definition file may name (REQ-RT-007,
 * REQ-DEF-002, REQ-DEF-003, ADR-0020, ADR-0032, ADR-0117, ADR-0134).
 *
 * <p>
 * The game creates it for a world and registers, at startup and before reading any definition, each trait type a file
 * may name: its registry id ({@code namespace:name}, each part matching {@code [a-z][a-z0-9_-]*}), the
 * {@link TraitStorage} {@link World#register(TraitType)} returned, and its {@link TraitFactory}. The engine names its
 * standard traits in the namespace {@link Registry#ENGINE_NAMESPACE}; a game uses its own. Nothing is found by
 * reflection, {@code ServiceLoader} or class scanning (ADR-0020): an id that is not registered is an error.
 * </p>
 *
 * <p>
 * An explicit instance, never a singleton: several registries may serve one world (a mod registering its own ids),
 * and registries of different worlds are independent. Two ids may share a storage, for example two parameter sets of
 * one trait type, but one definition file names a trait type once. The registry is used by
 * {@link ObjectDefinition#read(com.b3dgs.lionengine.JsonValue, TraitFactoryRegistry)}; it delegates the id rules, the
 * unknown and duplicate checks and the check of the unread parameters to the {@link Registry} of {@code core}, so its
 * errors are {@link DefinitionException}s naming the id. It gives the {@link Schema} each factory declares
 * ({@link TraitFactory#getSchema()}) by id, and its ids in registration order (ADR-0331, REQ-EDIT-002).
 * </p>
 *
 * <p>
 * Not thread-safe: used on the runtime thread, with its world (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class TraitFactoryRegistry
{
    /** The message of a missing world. */
    private static final String ERROR_WORLD = "World must not be null";

    /** The world of the storages. */
    private final World world;
    /** The entry factories by id. */
    private final Registry<DefinedTrait> registry = new Registry<>();
    /** The registrations, in registration order, kept for {@link #copy(World)} and {@link #getStorage(TraitType)}. */
    private final List<Registration<?>> registrations = new ArrayList<>();

    /**
     * Creates an empty registry for a world.
     *
     * @param world The world whose trait storages the factories fill (never {@code null}).
     * @throws IllegalArgumentException If {@code world} is {@code null}.
     */
    public TraitFactoryRegistry(World world)
    {
        if (world == null)
        {
            throw new IllegalArgumentException(ERROR_WORLD);
        }
        this.world = world;
    }

    /**
     * Registers the factory of a trait registry id.
     *
     * @param <T> The trait class.
     * @param id The registry id, {@code namespace:name}.
     * @param storage The storage of the trait type, registered in the world of this registry (never {@code null}).
     * @param factory The factory reading the parameters of the trait (never {@code null}).
     * @throws IllegalArgumentException If {@code storage} is {@code null} or of another world, or {@code factory} is
     *             {@code null}.
     * @throws DefinitionException If the id is invalid or already registered in this registry.
     */
    public <T> void register(String id, TraitStorage<T> storage, TraitFactory<T> factory)
    {
        if (storage == null || !storage.belongsTo(world))
        {
            throw new IllegalArgumentException("Trait storage is null or of another world");
        }
        if (factory == null)
        {
            throw new IllegalArgumentException("Trait factory must not be null");
        }
        final Schema schema = factory.getSchema();
        if (schema == null)
        {
            registry.register(id, parameters -> createEntry(id, storage, factory, parameters));
        }
        else
        {
            registry.register(id, schema, parameters -> createEntry(id, storage, factory, parameters));
        }
        registrations.add(new Registration<>(id, storage, factory));
    }

    /**
     * Creates a registry over another world with the same ids, the same factories and the same trait types
     * (ADR-0372, REQ-EDIT-012).
     *
     * <p>
     * Each trait type this registry holds is registered in {@code target} with {@link World#register(TraitType)}, in
     * the order of the first id naming it, and each id is registered again in the returned registry, in registration
     * order, with that storage: two ids that share a storage here share one in the copy. The factories are shared,
     * not copied: both registries call the same {@link TraitFactory} instances, so a factory that keeps state keeps
     * it for both, and the {@link Schema} of an id is the one its factory declares. The {@link TraitType} instances are
     * shared too, as {@link World#register(TraitType)} allows. An object created from a definition read over the copy
     * lives in {@code target} only; this registry, its world and its objects are not changed. The copy does not follow
     * later registrations of this registry.
     * </p>
     *
     * <p>
     * The check comes first: when an error is thrown, nothing was registered in {@code target}.
     * </p>
     *
     * @param target The world of the copy, in which none of the trait types of this registry is registered yet (never
     *            {@code null}).
     * @return The new registry, over {@code target}.
     * @throws IllegalArgumentException If {@code target} is {@code null}, or a trait type of this registry is already
     *             registered in {@code target} (this registry's own world included).
     * @throws IllegalStateException If {@code target} is flushing or failed.
     */
    public TraitFactoryRegistry copy(World target)
    {
        if (target == null)
        {
            throw new IllegalArgumentException(ERROR_WORLD);
        }
        for (int i = 0; i < registrations.size(); i++)
        {
            target.checkRegistrable(registrations.get(i).storage.getType());
        }
        final TraitFactoryRegistry copy = new TraitFactoryRegistry(target);
        final Map<TraitStorage<?>, TraitStorage<?>> storages = new HashMap<>();
        for (int i = 0; i < registrations.size(); i++)
        {
            copyRegistration(registrations.get(i), copy, storages);
        }
        return copy;
    }

    /**
     * Returns the storage this registry fills for a trait type (ADR-0373, REQ-EDIT-012).
     *
     * <p>
     * The storage given to {@link #register(String, TraitStorage, TraitFactory)} for the first id of that type; for a
     * registry made by {@link #copy(World)}, the storage the copy registered in its world. A caller that let a copy
     * register the trait types reads and queries the objects of that world through it: the object preview of the
     * editor draws the shapes of the object it created over a copy with the debug drawing, which takes the storages
     * of its world.
     * </p>
     *
     * @param <T> The trait class.
     * @param type The trait type (never {@code null}).
     * @return The storage of the type in the world of this registry, {@code null} if no id of this registry has that
     *         type.
     * @throws IllegalArgumentException If {@code type} is {@code null}.
     * @since 11.0.0
     */
    @SuppressWarnings("unchecked")
    public <T> TraitStorage<T> getStorage(TraitType<T> type)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Trait type must not be null");
        }
        TraitStorage<T> found = null;
        for (int i = 0; found == null && i < registrations.size(); i++)
        {
            final TraitStorage<?> storage = registrations.get(i).storage;
            if (storage.getType() == type)
            {
                found = (TraitStorage<T>) storage;
            }
        }
        return found;
    }

    /**
     * Returns the schema of the parameters of a trait registry id.
     *
     * @param id The registry id.
     * @return The schema its factory declares ({@link TraitFactory#getSchema()}), closed; {@code null} if it declares
     *         none.
     * @throws DefinitionException If the id is invalid or not registered.
     */
    public Schema getSchema(String id)
    {
        return registry.getSchema(id);
    }

    /**
     * Tells whether a trait registry id is registered.
     *
     * @param id The registry id, may be {@code null} or invalid.
     * @return {@code true} if a factory was registered for it.
     */
    public boolean has(String id)
    {
        return registry.has(id);
    }

    /**
     * Returns the registered trait registry ids.
     *
     * @return The ids, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<String> getIds()
    {
        return registry.getIds();
    }

    /**
     * Returns the world.
     *
     * @return The world whose trait storages the factories fill.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Registers a registration of this registry in a copy, the trait type once per storage.
     *
     * @param <T> The trait class.
     * @param registration The registration to copy.
     * @param copy The registry of the copy.
     * @param storages The storages of the copy by source storage, filled by the first id of each trait type.
     */
    private static <T> void copyRegistration(Registration<T> registration,
                                             TraitFactoryRegistry copy,
                                             Map<TraitStorage<?>, TraitStorage<?>> storages)
    {
        final TraitStorage<T> storage = getCopyStorage(registration.storage, copy.world, storages);
        copy.register(registration.id, storage, registration.factory);
    }

    /**
     * Gets the storage of a trait type in the world of the copy, registering the type at its first use.
     *
     * @param <T> The trait class.
     * @param source The storage of the source world.
     * @param world The world of the copy.
     * @param storages The storages of the copy by source storage.
     * @return The storage of the same trait type in {@code world}.
     */
    @SuppressWarnings("unchecked")
    private static <T> TraitStorage<T> getCopyStorage(TraitStorage<T> source,
                                                      World world,
                                                      Map<TraitStorage<?>, TraitStorage<?>> storages)
    {
        return (TraitStorage<T>) storages.computeIfAbsent(source, key -> world.register(key.getType()));
    }

    /**
     * Reads the parameters of a trait.
     *
     * @param id The registry id named in the file.
     * @param parameters The parameter object of the trait.
     * @return The entry of the trait.
     * @throws IllegalStateException If the factory returned {@code null}.
     * @throws DefinitionException If the id is invalid or not registered, or a parameter is missing, of the wrong type,
     *             invalid or not read.
     */
    DefinedTrait read(String id, Configuration parameters)
    {
        return registry.create(id, parameters);
    }

    /**
     * Calls a factory and creates the entry of its trait.
     *
     * @param <T> The trait class.
     * @param id The registry id.
     * @param storage The storage of the trait type.
     * @param factory The factory.
     * @param parameters The parameter object of the trait.
     * @return The entry.
     * @throws IllegalStateException If the factory returned {@code null}.
     * @throws DefinitionException If a parameter is missing, of the wrong type or invalid.
     */
    private static <T> TraitEntry<T> createEntry(String id,
                                                 TraitStorage<T> storage,
                                                 TraitFactory<T> factory,
                                                 Configuration parameters)
    {
        final TraitInitializer<T> initializer = factory.read(parameters);
        if (initializer == null)
        {
            throw new IllegalStateException("Trait factory returned null for " + id);
        }
        return new TraitEntry<>(id, storage, initializer);
    }

    /**
     * One registration: what {@link #register(String, TraitStorage, TraitFactory)} was given.
     *
     * @param <T> The trait class.
     * @param id The registry id.
     * @param storage The storage of the trait type.
     * @param factory The factory.
     */
    private record Registration<T>(String id, TraitStorage<T> storage, TraitFactory<T> factory)
    {
    }
}
