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

import java.util.List;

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
    /** The world of the storages. */
    private final World world;
    /** The entry factories by id. */
    private final Registry<DefinedTrait> registry = new Registry<>();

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
            throw new IllegalArgumentException("World must not be null");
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
    World getWorld()
    {
        return world;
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
}
