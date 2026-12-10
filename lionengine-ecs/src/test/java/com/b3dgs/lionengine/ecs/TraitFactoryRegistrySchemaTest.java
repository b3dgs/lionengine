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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.Schema;

/**
 * Tests of the schemas of a {@link TraitFactoryRegistry}: the schema of each id, the ids in registration order, a
 * factory without schema (ADR-0331, REQ-EDIT-002).
 */
final class TraitFactoryRegistrySchemaTest
{
    /** Registry id of the health. */
    private static final String HEALTH = "test:health";
    /** Registry id of the armor. */
    private static final String ARMOR = "test:armor";

    /** The world. */
    private final World world = new World();
    /** The registry. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);

    /**
     * The registry gives the schema declared by the factory of an id, closed by the registration.
     */
    @Test
    void testSchema()
    {
        registry.register(HEALTH, world.register(new HealthType()), new HealthFactory());

        final Schema schema = registry.getSchema(HEALTH);

        assertSame(HealthFactory.SCHEMA, schema);
        assertEquals(1, schema.getCount());
        assertSame(HealthFactory.POINTS_VALUE, schema.get(0));
        final ParameterBuilder<Boolean> late = schema.bool("late").description("Too late.");
        assertThrows(IllegalStateException.class, late::required);
        assertEquals(1, schema.getCount());
    }

    /**
     * A factory that declares no schema, such as a lambda, is registered and read; its schema is {@code null}.
     */
    @Test
    void testNoSchema()
    {
        final TraitFactory<Health> factory = parameters -> trait -> trait.points = 1;

        registry.register(HEALTH, world.register(new HealthType()), factory);

        assertNull(factory.getSchema());
        assertNull(registry.getSchema(HEALTH));
        assertEquals(List.of(HEALTH), registry.getIds());
    }

    /**
     * The ids are given in registration order, by an unmodifiable view that follows the registrations.
     */
    @Test
    void testIds()
    {
        final List<String> ids = registry.getIds();
        assertEquals(List.of(), ids);

        registry.register(HEALTH, world.register(new HealthType()), new HealthFactory());
        registry.register(ARMOR, world.register(new HealthType()), new HealthFactory());

        assertEquals(List.of(HEALTH, ARMOR), ids);
        assertThrows(UnsupportedOperationException.class, () -> ids.add("test:other"));
        assertSame(HealthFactory.SCHEMA, registry.getSchema(ARMOR));
    }

    /**
     * The schema of an invalid or unknown id is refused, naming the id.
     */
    @Test
    void testSchemaRefused()
    {
        assertEquals("test:unknown", assertThrows(DefinitionException.class,
                                                  () -> registry.getSchema("test:unknown")).getId());
        assertEquals("Health", assertThrows(DefinitionException.class, () -> registry.getSchema("Health")).getId());
    }
}
