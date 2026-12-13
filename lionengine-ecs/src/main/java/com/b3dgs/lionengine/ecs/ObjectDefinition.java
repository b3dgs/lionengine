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

import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * An object definition file, read once, creating any number of objects (REQ-RT-007, REQ-DEF-001, REQ-DEF-002,
 * ADR-0032, ADR-0117, ADR-0134).
 *
 * <p>
 * <b>File.</b> Standard JSON read by the strict {@link JsonReader} of {@code core}; the caller opens the file through
 * {@code resources} and gives the parsed root value, whose source is the resource key of the file:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.object",
 *   "version": 1,
 *   "comment": "Optional, anywhere an object may have it.",
 *   "traits": {
 *     "lionengine:movable": {"maxSpeed": 6.0},
 *     "game:health": {"points": 3}
 *   }
 * }
 * </pre>
 *
 * <ul>
 * <li>{@value Configuration#FORMAT}: {@value #FORMAT}; {@value Configuration#VERSION}: an {@code int} from 1 to
 * {@value #VERSION}, a newer version is refused.</li>
 * <li>{@value #TRAITS}: required; an object whose keys are trait registry ids of the {@link TraitFactoryRegistry} and
 * whose values are the parameter objects read by their {@link TraitFactory}. It may be empty: the object then has no
 * trait. A trait type is named once per file, even through two ids sharing a storage. Each of its members is a trait:
 * a member named {@value Configuration#COMMENT} is refused as an invalid registry id.</li>
 * <li>{@value Configuration#COMMENT}: optional, at the root and in each parameter object; any other member that is not
 * read is an error.</li>
 * </ul>
 *
 * <p>
 * Every error is a {@link DefinitionException} with the source, line, column and JSON path, and the registry id and
 * parameter when a trait is at fault: an unknown format, a version out of range, a missing or invalid member, an
 * invalid, unknown or repeated trait type, an invalid or unread parameter.
 * </p>
 *
 * <p>
 * <b>Schema</b> (ADR-0331, ADR-0338). The members of the root are read through the {@link Parameter}s of a
 * {@link Schema}: {@value #TRAITS} is a map keyed by registry ids whose values are registered objects
 * ({@link Schema#registeredObject(String)}), each read by the factory of its id through the schema it declares
 * ({@link TraitFactoryRegistry#getSchema(String)}), or by name for a factory that declares none. The schema of the
 * root is published by {@link #getSchema()}.
 * </p>
 *
 * <p>
 * <b>Values of a placed object</b> (REQ-EDIT-008, ADR-0333, ADR-0379). {@link #read(JsonValue, TraitFactoryRegistry,
 * JsonObject)} reads the file with values given over its own, such as the {@code values} of an object of a level:
 * </p>
 *
 * <pre>
 * {"game:health": {"points": 5}}
 * </pre>
 *
 * <p>
 * Each member of the values is the registry id of a trait the file names, its value the parameters of that trait that
 * differ from the file, merged over them member by member ({@link JsonObject#merge(JsonObject, JsonObject)}): a
 * member replaces the parameter of the same name, an object merged with the object of the file at any depth, any
 * other value (an array included) replacing it whole; a member the file does not give is added, and every other
 * parameter stays as the file gives it, or at its default when the file does not give it either. The factory of the
 * trait reads the merged parameters once, through its schema, as for the file alone. A trait the file does not name
 * is refused. An error about a value of the values (its type, its range, a member no factory reads) is located at that
 * value, in its own document: the source, line, column and path of the level, not of the file. The file and the
 * values are not changed, and nothing is created until {@link #create()}.
 * </p>
 *
 * <p>
 * <b>Creation.</b> {@link #create()} creates a pending object and adds its traits, in file order, through the
 * {@link TraitStorage}s of the registry: the object and its traits appear together at the next {@link World#flush()}
 * (or at the flush ending the current {@link World#update(double)}), like any other create and add. The returned ID is
 * valid at once for recording more commands, such as an extra trait or a removal. Each trait instance is initialized
 * from the values read when the file was read, so creating allocates nothing while the world capacities fit
 * (REQ-RT-006).
 * </p>
 *
 * <p>
 * <b>Replacement.</b> {@link #replaceTrait(long, String)} applies the trait of one registry id of the definition
 * again to a living object, for an editor that changed the file between two steps (REQ-EDIT-004, ADR-0335 decision 2):
 * at the next flush the object gets a new trait instance of that type initialized from the values of the definition, as
 * at creation, in place of the one it has; its other traits are untouched, the same instances. The flush reports it as
 * for any replacement: the trait removed, then added ({@link TraitListener}).
 * </p>
 *
 * <p>
 * Immutable once read; bound to the world of its registry. Used on the runtime thread, with its world (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectDefinition
{
    /** Kind of an object definition file. */
    public static final String FORMAT = "lionengine.object";
    /** Newest version of the object definition file this class reads. */
    public static final int VERSION = 1;
    /** Member of the traits: trait registry id to parameter object. */
    public static final String TRAITS = "traits";

    /** Error: one trait type named twice in a file. */
    static final String ERROR_REPEATED_TYPE = "Trait type already given by ";
    /** Error start: a trait of the values not named by the file, followed by the source of the file. */
    static final String ERROR_NOT_IN_FILE = "Trait not named by the object definition ";

    /** Description of the traits. */
    private static final String TRAITS_DESCRIPTION = "Trait registry id to the parameter object of its factory.";
    /** The members of the root of the file. */
    private static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    private static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, FORMAT)
                                                        .description("Kind of the file.")
                                                        .required();
    /** The version of the file. */
    private static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                                 .description("Version of the file format.")
                                                                 .min(1)
                                                                 .max(VERSION)
                                                                 .required();
    /** The traits: registry id to the parameter object of its factory, whose schema the registry gives. */
    private static final Parameter<Map<String, Configuration>> TRAIT_OBJECTS = SCHEMA.registeredObject(TRAITS)
                                                                                     .map(Parameter.Type.REGISTRY_ID)
                                                                                     .description(TRAITS_DESCRIPTION)
                                                                                     .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Returns the schema of the root of an object definition file, the one {@link #read} reads through: the
     * {@code format} and {@code version} members and the {@value #TRAITS} map, whose values are registered objects
     * described by the schema of each trait factory of the registry.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return SCHEMA;
    }

    /**
     * Reads an object definition file.
     *
     * <p>
     * Calls the factory of each trait, in file order, then checks that every member was read. Changes nothing in the
     * world.
     * </p>
     *
     * @param root The root value of the file, read by {@link JsonReader} (never {@code null}).
     * @param registry The trait factories of the world the objects are created in (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If a factory returns {@code null}.
     * @throws DefinitionException If the file is not a valid object definition for this registry.
     */
    public static ObjectDefinition read(JsonValue root, TraitFactoryRegistry registry)
    {
        if (root == null || registry == null)
        {
            throw new IllegalArgumentException("Object definition root and registry must not be null");
        }
        final JsonObject object = root.asObject();
        final Configuration file = new Configuration(object);
        KIND.read(file);
        FILE_VERSION.readInt(file);
        final Map<String, Configuration> traits = TRAIT_OBJECTS.read(file);
        final DefinedTrait[] entries = new DefinedTrait[traits.size()];
        int count = 0;
        for (final Map.Entry<String, Configuration> trait : traits.entrySet())
        {
            final DefinedTrait entry = registry.read(trait.getKey(), trait.getValue());
            checkRepeated(trait.getValue(), entries, count, entry);
            entries[count] = entry;
            count++;
        }
        file.checkAllRead();
        return new ObjectDefinition(registry.getWorld(), entries);
    }

    /**
     * Reads an object definition file with the values of a placed object over its own (REQ-EDIT-008, ADR-0333,
     * ADR-0379).
     *
     * <p>
     * As {@link #read(JsonValue, TraitFactoryRegistry)}, each trait named in {@code values} read by its factory from
     * the parameters of the file with the values merged over them, member by member
     * ({@link JsonObject#merge(JsonObject, JsonObject)}); the other traits read from the file alone. Empty values give
     * the same definition as the file alone. Changes nothing in the world, the file or the values.
     * </p>
     *
     * @param root The root value of the file, read by {@link JsonReader} (never {@code null}).
     * @param registry The trait factories of the world the objects are created in (never {@code null}).
     * @param values The values: trait registry ids of the file to the parameters that differ from it, usually a member
     *            of another document such as a level, whose locations the errors about a value name (never
     *            {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If a factory returns {@code null}.
     * @throws DefinitionException If the file is not a valid object definition for this registry, a member of the
     *             values names no trait of the file (located at its value, naming its id), or the parameters of a trait
     *             with its values are invalid (located at the faulty value, in the file or in the values).
     * @since 11.0.0
     */
    public static ObjectDefinition read(JsonValue root, TraitFactoryRegistry registry, JsonObject values)
    {
        if (root == null || registry == null || values == null)
        {
            throw new IllegalArgumentException("Object definition root, registry and values must not be null");
        }
        return read(overlay(root.asObject(), values), registry);
    }

    /**
     * Returns the root of a file with values merged over its traits.
     *
     * @param file The root of the file.
     * @param values The values, by trait registry id.
     * @return The root with the merged traits; {@code file} itself when the values are empty, or when its traits are
     *         missing or not all objects, which the read refuses.
     * @throws DefinitionException If a member of the values names no trait of the file.
     */
    private static JsonObject overlay(JsonObject file, JsonObject values)
    {
        final JsonValue member = file.get(TRAITS);
        JsonObject result = file;
        if (values.size() > 0 && member != null && member.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonObject traits = member.asObject();
            if (checkNamed(file, traits, values))
            {
                result = file.with(TRAITS, JsonObject.merge(traits, values));
            }
        }
        return result;
    }

    /**
     * Checks that each member of the values names a trait of the file.
     *
     * @param file The root of the file, for the error.
     * @param traits The traits of the file.
     * @param values The values.
     * @return {@code true} if each trait of the file the values name is an object, {@code false} if one is not, which
     *         the read refuses.
     * @throws DefinitionException If a member of the values names no trait of the file.
     */
    private static boolean checkNamed(JsonObject file, JsonObject traits, JsonObject values)
    {
        boolean objects = true;
        final int count = values.size();
        for (int i = 0; i < count; i++)
        {
            final String id = values.getKey(i);
            final JsonValue trait = traits.get(id);
            if (trait == null)
            {
                throw new DefinitionException(ERROR_NOT_IN_FILE + file.getSource(), values.getValue(i), id, null);
            }
            if (trait.getKind() != JsonValue.Kind.OBJECT)
            {
                objects = false;
            }
        }
        return objects;
    }

    /**
     * Checks that the trait type of an entry is not given by an earlier entry.
     *
     * @param parameters The parameter object of the new entry, for the error.
     * @param entries The entries read so far.
     * @param count The number of entries read so far.
     * @param entry The new entry.
     * @throws DefinitionException If an earlier entry has the same trait type.
     */
    private static void checkRepeated(Configuration parameters, DefinedTrait[] entries, int count, DefinedTrait entry)
    {
        for (int i = 0; i < count; i++)
        {
            if (entries[i].hasSameType(entry))
            {
                throw parameters.createError(entry.getId(), ERROR_REPEATED_TYPE + entries[i].getId());
            }
        }
    }

    /** The world. */
    private final World world;
    /** The traits, in file order. */
    private final DefinedTrait[] entries;

    /**
     * Creates a definition.
     *
     * @param world The world.
     * @param entries The traits, in file order.
     */
    private ObjectDefinition(World world, DefinedTrait[] entries)
    {
        this.world = world;
        this.entries = entries;
    }

    /**
     * Creates an object from the definition, pending until the next flush.
     *
     * <p>
     * Records the creation then one addition per trait, in file order, each instance initialized by its
     * {@link TraitInitializer}. {@link World#isAlive(long)} returns {@code false} until the flush, which creates the
     * object and attaches its traits, firing the created event then the trait added events. No allocation while the
     * capacities fit.
     * </p>
     *
     * @return The ID of the new object, positive, pending.
     * @throws IllegalStateException As {@link World#create()} and {@link TraitStorage#add(long)}: too many objects or
     *             commands, called during a flush by a listener, or the world failed; the commands recorded before the
     *             failure stay recorded.
     */
    public long create()
    {
        final long id = world.create();
        for (final DefinedTrait entry : entries)
        {
            entry.addTo(id);
        }
        return id;
    }

    /**
     * Applies the trait of a registry id of this definition again to a living object, at the next flush.
     *
     * <p>
     * Records one {@link TraitStorage#add(long)} of the trait type of the id, its instance initialized by the
     * {@link TraitInitializer} of this definition, in its reset state first, as {@link #create()} does. At the flush,
     * the new instance replaces the trait of that type the object has, which is reset and pooled, and the
     * {@link TraitListener} receives the removal then the addition; an object that has no trait of that type, built
     * without it, gets it added. Nothing else of the object changes: its other traits are the same instances, its ID
     * the same, and the new trait starts from the state of a new object, whatever the old one held. Called on a
     * definition read again from a changed file, this is the application of a changed trait; a trait whose parameters
     * did not change is simply not replaced by the caller. No allocation while the pool and the capacities fit.
     * </p>
     *
     * @param objectId The ID of an alive object of the world, usually created from an earlier version of this
     *            definition.
     * @param registryId The registry id of a trait of this definition, as named in its file.
     * @throws IllegalArgumentException If {@code registryId} is {@code null} or not a trait of this definition, or the
     *             ID is stale or never named an object of the world.
     * @throws IllegalStateException If the object is pending, waiting for its first flush; as
     *             {@link TraitStorage#add(long)}: too many commands recorded, called during a flush by a listener, or
     *             the world failed.
     * @since 11.0.0
     */
    public void replaceTrait(long objectId, String registryId)
    {
        final DefinedTrait entry = find(registryId);
        world.checkAlive(objectId);
        entry.addTo(objectId);
    }

    /**
     * Returns the number of traits.
     *
     * @return The number of traits each created object receives.
     */
    public int getTraitCount()
    {
        return entries.length;
    }

    /**
     * Finds the trait of a registry id.
     *
     * @param registryId The registry id.
     * @return The trait of that id.
     * @throws IllegalArgumentException If the id is {@code null} or not a trait of this definition.
     */
    private DefinedTrait find(String registryId)
    {
        for (final DefinedTrait entry : entries)
        {
            if (entry.getId().equals(registryId))
            {
                return entry;
            }
        }
        throw new IllegalArgumentException("Trait registry id not in the definition: " + registryId);
    }
}
