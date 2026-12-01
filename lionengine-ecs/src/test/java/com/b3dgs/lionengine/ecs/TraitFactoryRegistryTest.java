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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Tests of {@link TraitFactoryRegistry}: registration, id rules, duplicates, independent registries (REQ-RT-007,
 * REQ-DEF-003, ADR-0134).
 */
final class TraitFactoryRegistryTest
{
    /** Registry id of the test trait. */
    private static final String HEALTH = "test:health";

    /**
     * Parses a file with one trait.
     *
     * @param id The trait registry id.
     * @param parameters The parameter object.
     * @return The root value.
     */
    private static JsonValue file(String id, String parameters)
    {
        return new JsonReader().read(TraitFactoryContract.file(id, parameters), "objects/registry.json");
    }

    /**
     * A registered id is read by its factory into the storage given at registration.
     */
    @Test
    void testRegister()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        final HealthFactory factory = new HealthFactory();

        registry.register(HEALTH, health, factory);
        final long id = ObjectDefinition.read(file(HEALTH, "{\"points\": 4}"), registry).create();
        world.flush();

        assertSame(world, registry.getWorld());
        assertEquals(1, factory.getReads());
        assertEquals(4, health.get(id).points);
    }

    /**
     * The arguments are checked: a {@code null} world, storage or factory, and a storage of another world.
     */
    @Test
    void testRegisterArguments()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitStorage<Health> foreign = new World().register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        final HealthFactory factory = new HealthFactory();

        assertThrows(IllegalArgumentException.class, () -> new TraitFactoryRegistry(null));
        assertThrows(IllegalArgumentException.class, () -> registry.register(HEALTH, null, factory));
        assertThrows(IllegalArgumentException.class, () -> registry.register(HEALTH, foreign, factory));
        assertThrows(IllegalArgumentException.class, () -> registry.register(HEALTH, health, null));
    }

    /**
     * An id without the {@code namespace:name} form is refused, naming the id.
     */
    @Test
    void testInvalidIdRefused()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        final HealthFactory factory = new HealthFactory();

        for (final String id : new String[]
        {
            null, "", "health", "Test:health", "test:", ":health", "test:Health", "test:he alth", "1test:health"
        })
        {
            final DefinitionException error = assertThrows(DefinitionException.class,
                                                           () -> registry.register(id, health, factory),
                                                           id);
            assertEquals(id, error.getId());
        }
    }

    /**
     * An id registered twice in one registry is refused, naming the id; the first registration stays.
     */
    @Test
    void testDuplicateRefused()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitStorage<Health> armor = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        final HealthFactory factory = new HealthFactory();
        registry.register(HEALTH, health, factory);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> registry.register(HEALTH, armor, factory));

        assertEquals(HEALTH, error.getId());
        final long id = ObjectDefinition.read(file(HEALTH, "{}"), registry).create();
        world.flush();
        assertEquals(HealthFactory.DEFAULT_POINTS, health.get(id).points);
        assertEquals(0, armor.getCount());
    }

    /**
     * Two ids may share a storage, each with its own factory.
     */
    @Test
    void testIdsSharingStorage()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(HEALTH, health, new HealthFactory());
        registry.register("test:tough", health, parameters -> trait -> trait.points = 99);

        final long normal = ObjectDefinition.read(file(HEALTH, "{}"), registry).create();
        final long tough = ObjectDefinition.read(file("test:tough", "{}"), registry).create();
        world.flush();

        assertEquals(HealthFactory.DEFAULT_POINTS, health.get(normal).points);
        assertEquals(99, health.get(tough).points);
    }

    /**
     * Registries are independent: the same id has its own factory and storage in each, and one world may have
     * several registries.
     */
    @Test
    void testIndependentRegistries()
    {
        final World first = new World();
        final World second = new World();
        final TraitStorage<Health> firstHealth = first.register(new HealthType());
        final TraitStorage<Health> secondHealth = second.register(new HealthType());
        final TraitFactoryRegistry firstRegistry = new TraitFactoryRegistry(first);
        final TraitFactoryRegistry secondRegistry = new TraitFactoryRegistry(second);
        final TraitFactoryRegistry modRegistry = new TraitFactoryRegistry(first);
        firstRegistry.register(HEALTH, firstHealth, new HealthFactory());
        secondRegistry.register(HEALTH, secondHealth, parameters -> trait -> trait.points = 1);
        modRegistry.register(HEALTH, firstHealth, parameters -> trait -> trait.points = 2);

        final long firstId = ObjectDefinition.read(file(HEALTH, "{}"), firstRegistry).create();
        final long secondId = ObjectDefinition.read(file(HEALTH, "{}"), secondRegistry).create();
        final long modId = ObjectDefinition.read(file(HEALTH, "{}"), modRegistry).create();
        first.flush();
        second.flush();

        assertEquals(HealthFactory.DEFAULT_POINTS, firstHealth.get(firstId).points);
        assertEquals(1, secondHealth.get(secondId).points);
        assertEquals(2, firstHealth.get(modId).points);
        assertEquals(2, first.getObjectCount());
        assertEquals(1, second.getObjectCount());
    }

    /**
     * A factory returning {@code null} is a programming error.
     */
    @Test
    void testFactoryReturningNull()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(HEALTH, health, parameters -> null);
        final JsonValue root = file(HEALTH, "{}");

        assertThrows(IllegalStateException.class, () -> ObjectDefinition.read(root, registry));
    }
}
