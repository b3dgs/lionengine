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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Tests of {@link TraitFactoryRegistry#copy(World)}: the same ids, schemas, factories and trait types over another
 * world, the source untouched (REQ-EDIT-012, ADR-0372); and of {@link TraitFactoryRegistry#getStorage(TraitType)}, the
 * storages of the copy (ADR-0373).
 */
final class TraitFactoryRegistryCopyTest
{
    /** Registry id of the health. */
    private static final String HEALTH = "test:health";
    /** Registry id of the armor, sharing the storage of the health. */
    private static final String ARMOR = "test:armor";
    /** Registry id of the shield, with its own trait type. */
    private static final String SHIELD = "test:shield";

    /** The source world. */
    private final World source = new World();
    /** The type of the health and armor. */
    private final HealthType healthType = new HealthType();
    /** The type of the shield. */
    private final HealthType shieldType = new HealthType();
    /** The source storage of the health. */
    private final TraitStorage<Health> health = source.register(healthType);
    /** The source storage of the shield. */
    private final TraitStorage<Health> shield = source.register(shieldType);
    /** The factory of the health. */
    private final HealthFactory healthFactory = new HealthFactory();
    /** The source registry. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(source);

    /**
     * Registers the ids of the source: two sharing a storage, one with a schema-less factory.
     */
    private void fill()
    {
        registry.register(HEALTH, health, healthFactory);
        registry.register(ARMOR, health, parameters -> trait -> trait.points = 99);
        registry.register(SHIELD, shield, healthFactory);
    }

    /**
     * Parses a file with one trait.
     *
     * @param id The trait registry id.
     * @param parameters The parameter object.
     * @return The root value.
     */
    private static JsonValue file(String id, String parameters)
    {
        return new JsonReader().read(TraitFactoryContract.file(id, parameters), "objects/copy.json");
    }

    /**
     * The copy has the same ids in the same order and the same schemas, over the other world.
     */
    @Test
    void testIdsAndSchemas()
    {
        fill();
        final World target = new World();

        final TraitFactoryRegistry copy = registry.copy(target);

        assertNotSame(registry, copy);
        assertSame(target, copy.getWorld());
        assertEquals(List.of(HEALTH, ARMOR, SHIELD), copy.getIds());
        assertTrue(copy.has(SHIELD));
        assertFalse(copy.has("game:none"));
        assertSame(HealthFactory.SCHEMA, copy.getSchema(HEALTH));
        assertNull(copy.getSchema(ARMOR));
        assertSame(registry.getSchema(SHIELD), copy.getSchema(SHIELD));
    }

    /**
     * The trait types are registered in the other world, once each, in the order of their first id.
     */
    @Test
    void testTypesRegistered()
    {
        fill();
        final World target = new World();

        registry.copy(target);

        assertEquals(2, target.getTraitTypeCount());
        assertThrows(IllegalArgumentException.class, () -> target.register(healthType));
        assertThrows(IllegalArgumentException.class, () -> target.register(shieldType));
    }

    /**
     * An object created from a definition read over the copy lives in the other world only; the source is unchanged.
     */
    @Test
    void testObjectLivesInTargetOnly()
    {
        fill();
        final World target = new World();
        final TraitFactoryRegistry copy = registry.copy(target);

        ObjectDefinition.read(file(HEALTH, "{\"points\": 4}"), copy).create();
        target.flush();
        source.flush();

        assertEquals(1, target.getObjectCount());
        assertEquals(0, source.getObjectCount());
        assertEquals(0, health.getCount());
        assertEquals(0, shield.getCount());
        assertEquals(2, target.getTraitTypeCount());
    }

    /**
     * The factories are shared: one instance reads for both registries.
     */
    @Test
    void testFactoriesShared()
    {
        fill();
        final World target = new World();
        final TraitFactoryRegistry copy = registry.copy(target);

        ObjectDefinition.read(file(HEALTH, "{}"), registry).create();
        ObjectDefinition.read(file(HEALTH, "{}"), copy).create();

        assertEquals(2, healthFactory.getReads());
    }

    /**
     * Two ids sharing a storage share one in the copy, each with its own factory.
     */
    @Test
    void testSharedStorageStaysShared()
    {
        fill();
        final World target = new World();
        final TraitFactoryRegistry copy = registry.copy(target);

        final long normal = ObjectDefinition.read(file(HEALTH, "{}"), copy).create();
        final long tough = ObjectDefinition.read(file(ARMOR, "{}"), copy).create();
        target.flush();

        assertEquals(2, target.getTraitTypeCount());
        assertEquals(2, target.getObjectCount());
        assertNotEquals(normal, tough);
    }

    /**
     * The source registry, its world and its objects are unchanged by the copy, and later registrations of the source
     * are not followed.
     */
    @Test
    void testSourceUnchanged()
    {
        fill();
        final long before = ObjectDefinition.read(file(HEALTH, "{\"points\": 7}"), registry).create();
        source.flush();
        final World target = new World();

        final TraitFactoryRegistry copy = registry.copy(target);
        registry.register("test:extra", source.register(new HealthType()), healthFactory);

        assertEquals(3, source.getTraitTypeCount());
        assertEquals(1, source.getObjectCount());
        assertEquals(7, health.get(before).points);
        assertEquals(4, registry.getIds().size());
        assertEquals(List.of(HEALTH, ARMOR, SHIELD), copy.getIds());
        assertFalse(copy.getIds().contains("test:extra"));
    }

    /**
     * An unknown id of the copy is refused by name, as in the source.
     */
    @Test
    void testUnknownIdRefused()
    {
        fill();
        final TraitFactoryRegistry copy = registry.copy(new World());
        final JsonValue root = file("test:unknown", "{}");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinition.read(root, copy));

        assertEquals("test:unknown", error.getId());
    }

    /**
     * A copy of an empty registry is empty and registers nothing.
     */
    @Test
    void testEmptyRegistry()
    {
        final World target = new World();

        final TraitFactoryRegistry copy = registry.copy(target);

        assertEquals(List.of(), copy.getIds());
        assertEquals(0, target.getTraitTypeCount());
    }

    /**
     * A {@code null} world, and a world already holding a trait type of the registry, are refused, the source's own
     * world included; nothing is registered in the refusing world.
     */
    @Test
    void testRefused()
    {
        fill();
        final World partial = new World();
        partial.register(shieldType);

        assertThrows(IllegalArgumentException.class, () -> registry.copy(null));
        assertThrows(IllegalArgumentException.class, () -> registry.copy(source));
        assertThrows(IllegalArgumentException.class, () -> registry.copy(partial));
        assertEquals(1, partial.getTraitTypeCount());
    }

    /**
     * The storage of a trait type: the one registered in the source, the one the copy registered in its world, shared
     * by two ids sharing a storage and holding the traits of the objects created over the copy; none for a type no id
     * has, a {@code null} type refused (ADR-0373).
     */
    @Test
    void testGetStorage()
    {
        fill();
        final World target = new World();
        final TraitFactoryRegistry copy = registry.copy(target);

        final TraitStorage<Health> copied = copy.getStorage(healthType);
        final long id = ObjectDefinition.read(file(ARMOR, "{}"), copy).create();
        target.flush();

        assertSame(health, registry.getStorage(healthType));
        assertSame(shield, registry.getStorage(shieldType));
        assertNotSame(health, copied);
        assertSame(healthType, copied.getType());
        assertEquals(0, copied.getTypeId());
        assertEquals(1, copy.getStorage(shieldType).getTypeId());
        assertEquals(99, copied.get(id).points);
        assertEquals(0, health.getCount());
        assertNull(copy.getStorage(new HealthType()));
        assertNull(new TraitFactoryRegistry(target).getStorage(healthType));
        assertThrows(IllegalArgumentException.class, () -> copy.getStorage(null));
    }

    /**
     * A copy of a copy works as a copy of the source.
     */
    @Test
    void testCopyOfCopy()
    {
        fill();
        final TraitFactoryRegistry first = registry.copy(new World());
        final World last = new World();

        final TraitFactoryRegistry second = first.copy(last);

        assertEquals(registry.getIds(), second.getIds());
        assertSame(last, second.getWorld());
        assertEquals(2, last.getTraitTypeCount());
    }
}
