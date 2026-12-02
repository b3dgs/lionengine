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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;

/**
 * Contract suite of a {@link TraitFactory} (ADR-0045, ADR-0134, REQ-RT-007, REQ-DEF-002).
 *
 * <p>
 * Published in the {@code ecs} test JAR: every trait factory, the standard ones of {@code traits} and those of games,
 * binds it with its trait type, its registry id, a parameter object setting every parameter, one with the required
 * parameters only, and invalid parameter objects. The suite reads them through a {@link TraitFactoryRegistry} and an
 * {@link ObjectDefinition} of a fresh {@link World}, as a game does, and checks the conventions of the factory:
 * </p>
 *
 * <ul>
 * <li>every parameter is read and set on the trait, the missing ones take their defaults;</li>
 * <li>a member the factory does not know is refused, {@link Configuration#COMMENT} excepted;</li>
 * <li>each invalid parameter fails with a {@link DefinitionException} naming the id and the parameter;</li>
 * <li>reading changes nothing in the world; one definition initializes any number of objects;</li>
 * <li>creating objects from a read definition allocates nothing in steady state.</li>
 * </ul>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
public abstract class TraitFactoryContract<T>
{
    /** Source of the definitions. */
    private static final String SOURCE = "objects/contract.json";
    /** Member no factory reads. */
    private static final String UNKNOWN = "unknownParameter";
    /** Objects created per allocation round. */
    private static final int OBJECTS = 1000;
    /** Allocation tolerance, in bytes, over a round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates an object definition file with one trait.
     *
     * @param id The trait registry id.
     * @param parameters The parameter object, as JSON text.
     * @return The file, as JSON text.
     */
    public static String file(String id, String parameters)
    {
        return "{\"format\": \"" + ObjectDefinition.FORMAT + "\", \"version\": " + ObjectDefinition.VERSION
               + ", \"traits\": {\"" + id + "\": " + parameters + "}}";
    }

    /**
     * Adds a member at the start of a parameter object.
     *
     * @param parameters The parameter object, as JSON text.
     * @param member The member, as JSON text ({@code "name": value}).
     * @return The parameter object with the member.
     */
    private static String withMember(String parameters, String member)
    {
        final String rest = parameters.trim().substring(1).trim();
        final String separator;
        if (rest.startsWith("}"))
        {
            separator = "";
        }
        else
        {
            separator = ", ";
        }
        return "{" + member + separator + rest;
    }

    /**
     * Creates the trait type, registered in each world of the suite.
     *
     * @return The trait type.
     */
    protected abstract TraitType<T> getType();

    /**
     * Returns the registry id of the factory.
     *
     * @return The registry id, {@code namespace:name}.
     */
    protected abstract String getId();

    /**
     * Creates the factory under test.
     *
     * @return The factory.
     */
    protected abstract TraitFactory<T> createFactory();

    /**
     * Returns a parameter object setting every parameter the factory reads, each to a value other than its default.
     *
     * @return The parameter object, as JSON text.
     */
    protected abstract String getParameters();

    /**
     * Checks a trait initialized from {@link #getParameters()}.
     *
     * @param trait The trait, attached to its object.
     */
    protected abstract void assertParameters(T trait);

    /**
     * Returns a parameter object with the required parameters only ({@code {}} when every parameter has a default).
     *
     * @return The parameter object, as JSON text.
     */
    protected abstract String getRequiredParameters();

    /**
     * Checks a trait initialized from {@link #getRequiredParameters()}: the defaults of the other parameters.
     *
     * @param trait The trait, attached to its object.
     */
    protected abstract void assertDefaults(T trait);

    /**
     * Returns invalid parameter objects, each with the parameter at fault: missing, of the wrong type or out of range.
     *
     * @return The invalid parameter objects, at least one.
     */
    protected abstract List<InvalidParameters> getInvalidParameters();

    /**
     * Every parameter is read and set on the trait.
     */
    @Test
    void testParameters()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final long id = fixture.read(getParameters()).create();
        fixture.world.flush();

        assertParameters(fixture.storage.get(id));
    }

    /**
     * The parameters not given take their defaults.
     */
    @Test
    void testDefaults()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final long id = fixture.read(getRequiredParameters()).create();
        fixture.world.flush();

        assertDefaults(fixture.storage.get(id));
    }

    /**
     * A member the factory does not read is refused, naming the id and the member.
     */
    @Test
    void testUnknownParameterRefused()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final String parameters = withMember(getParameters(), "\"" + UNKNOWN + "\": 0");

        final DefinitionException error = assertThrows(DefinitionException.class, () -> fixture.read(parameters));

        assertEquals(getId(), error.getId());
        assertEquals(UNKNOWN, error.getParameter());
    }

    /**
     * A comment is allowed in the parameter object.
     */
    @Test
    void testCommentAllowed()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final long id = fixture.read(withMember(getParameters(), "\"comment\": \"Contract.\"")).create();
        fixture.world.flush();

        assertParameters(fixture.storage.get(id));
    }

    /**
     * Each invalid parameter fails with a definition error naming the id and the parameter.
     */
    @Test
    void testInvalidParametersRefused()
    {
        final List<InvalidParameters> invalid = getInvalidParameters();
        assertFalse(invalid.isEmpty());
        for (final InvalidParameters parameters : invalid)
        {
            final Fixture<T> fixture = new Fixture<>(this);
            final String text = parameters.parameters();

            final DefinitionException error = assertThrows(DefinitionException.class,
                                                           () -> fixture.read(text),
                                                           text);

            assertEquals(getId(), error.getId(), text);
            assertEquals(parameters.parameter(), error.getParameter(), text);
        }
    }

    /**
     * Reading changes nothing in the world; one definition initializes any number of objects, each pending until the
     * flush.
     */
    @Test
    void testDefinitionReusable()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final ObjectDefinition definition = fixture.read(getParameters());
        fixture.world.flush();
        assertEquals(0, fixture.world.getObjectCount());
        assertEquals(0, fixture.storage.getCount());

        final long first = definition.create();
        final long second = definition.create();
        assertFalse(fixture.world.isAlive(first));
        fixture.world.flush();

        assertParameters(fixture.storage.get(first));
        assertParameters(fixture.storage.get(second));
        assertEquals(2, fixture.storage.getCount());
    }

    /**
     * Creating objects from a read definition allocates nothing in steady state: the initializer only sets fields.
     */
    @Test
    void testCreateAllocatesNothing()
    {
        final Fixture<T> fixture = new Fixture<>(this);
        final ObjectDefinition definition = fixture.read(getParameters());
        final long[] ids = new long[OBJECTS];
        final Runnable round = () -> round(fixture.world, definition, ids);
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, fixture.storage.getCount());
    }

    /**
     * Replaces the objects of the previous round by new ones created from the definition.
     *
     * @param world The world.
     * @param definition The definition.
     * @param ids The objects of the previous round, replaced.
     */
    private static void round(World world, ObjectDefinition definition, long[] ids)
    {
        for (int i = 0; i < ids.length; i++)
        {
            if (ids[i] != World.NO_OBJECT)
            {
                world.remove(ids[i]);
            }
            ids[i] = definition.create();
        }
        world.flush();
    }

    /**
     * An invalid parameter object and the parameter at fault.
     *
     * @param parameters The parameter object, as JSON text.
     * @param parameter The name the error must give.
     */
    public record InvalidParameters(String parameters, String parameter)
    {
        // Value type of the suite.
    }

    /**
     * A world with the trait type and the factory registered.
     *
     * @param <T> The trait class.
     */
    private static final class Fixture<T>
    {
        /** The world. */
        private final World world = new World();
        /** The suite. */
        private final TraitFactoryContract<T> contract;
        /** The storage. */
        private final TraitStorage<T> storage;
        /** The registry. */
        private final TraitFactoryRegistry registry;

        /**
         * Creates the fixture.
         *
         * @param contract The suite.
         */
        Fixture(TraitFactoryContract<T> contract)
        {
            this.contract = contract;
            storage = world.register(contract.getType());
            registry = new TraitFactoryRegistry(world);
            final TraitFactory<T> factory = contract.createFactory();
            assertNotNull(factory);
            registry.register(contract.getId(), storage, factory);
        }

        /**
         * Reads a definition with one trait.
         *
         * @param parameters The parameter object of the trait, as JSON text.
         * @return The definition.
         */
        ObjectDefinition read(String parameters)
        {
            final String text = file(contract.getId(), parameters);
            return ObjectDefinition.read(new JsonReader().read(text, SOURCE), registry);
        }
    }
}
