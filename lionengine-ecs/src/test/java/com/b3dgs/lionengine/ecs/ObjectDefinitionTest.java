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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ParameterBuilder;

/**
 * Tests of {@link ObjectDefinition}: valid files, the pending-object semantics and every refusal (REQ-RT-007,
 * REQ-DEF-001, REQ-DEF-002, REQ-ECS-011, ADR-0032, ADR-0134).
 */
final class ObjectDefinitionTest
{
    /** Source of the files. */
    private static final String SOURCE = "objects/hero.json";
    /** Registry id of the health. */
    private static final String HEALTH = "test:health";
    /** Registry id of the armor. */
    private static final String ARMOR = "test:armor";
    /** Header of a valid file. */
    private static final String HEADER = "{\"format\": \"lionengine.object\", \"version\": 1, ";
    /** A valid file with two traits, armor first. */
    private static final String HERO = HEADER
                                       + "\"comment\": \"A hero.\", \"traits\": {\"test:armor\": {\"points\": 2}, "
                                       + "\"test:health\": {\"points\": 5, \"comment\": \"Five.\"}}}";

    /**
     * Parses a file.
     *
     * @param text The file.
     * @return The root value.
     */
    private static JsonValue parse(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /** The world. */
    private final World world = new World();
    /** The health storage. */
    private final TraitStorage<Health> health = world.register(new HealthType());
    /** The armor storage. */
    private final TraitStorage<Health> armor = world.register(new HealthType());
    /** The registry. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);

    /**
     * Creates the test.
     */
    ObjectDefinitionTest()
    {
        registry.register(HEALTH, health, new HealthFactory());
        registry.register(ARMOR, armor, new HealthFactory());
    }

    /**
     * Reads a file and expects a definition error.
     *
     * @param text The file.
     * @return The error.
     */
    private DefinitionException assertRefused(String text)
    {
        final JsonValue root = parse(text);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinition.read(root, registry));
        assertEquals(SOURCE, error.getSource());
        assertEquals(0, world.getObjectCount());
        return error;
    }

    /**
     * Reads a file with one trait and expects a definition error.
     *
     * @param id The trait registry id.
     * @param parameters The parameter object.
     * @return The error.
     */
    private DefinitionException assertTraitRefused(String id, String parameters)
    {
        return assertRefused(TraitFactoryContract.file(id, parameters));
    }

    /**
     * The created object is pending until the flush, which creates it with its traits initialized.
     */
    @Test
    void testCreatePendingUntilFlush()
    {
        final ObjectDefinition definition = ObjectDefinition.read(parse(HERO), registry);

        final long id = definition.create();

        assertEquals(2, definition.getTraitCount());
        assertTrue(id > World.NO_OBJECT);
        assertFalse(world.isAlive(id));
        assertThrows(IllegalStateException.class, () -> health.has(id));
        assertEquals(0, health.getCount());

        world.flush();

        assertTrue(world.isAlive(id));
        assertEquals(5, health.get(id).points);
        assertEquals(2, armor.get(id).points);
    }

    /**
     * The flush creates the object then adds its traits in file order.
     */
    @Test
    void testEventsInFileOrder()
    {
        final RecordingListener listener = new RecordingListener();
        world.addObjectListener(listener);
        world.addTraitListener(listener);
        final long id = ObjectDefinition.read(parse(HERO), registry).create();

        world.flush();

        assertEquals(List.of("created " + id,
                             "added " + id + " " + armor.getTypeId(),
                             "added " + id + " " + health.getTypeId()),
                     listener.take());
    }

    /**
     * Commands recorded with the pending ID apply at the same flush: an extra trait, or a removal.
     */
    @Test
    void testCommandsOnPendingObject()
    {
        final ObjectDefinition definition = ObjectDefinition.read(parse(TraitFactoryContract.file(HEALTH, "{}")),
                                                                  registry);
        final long kept = definition.create();
        armor.add(kept).points = 9;
        final long removed = definition.create();
        world.remove(removed);

        world.flush();

        assertEquals(HealthFactory.DEFAULT_POINTS, health.get(kept).points);
        assertEquals(9, armor.get(kept).points);
        assertFalse(world.isAlive(removed));
        assertEquals(1, world.getObjectCount());
        assertEquals(1, health.getCount());
    }

    /**
     * A system creating objects from a definition sees them from the next step.
     */
    @Test
    void testCreateFromSystem()
    {
        final ObjectDefinition definition = ObjectDefinition.read(parse(HERO), registry);
        final long[] created = new long[1];
        world.addSystem(step -> created[0] = definition.create(), 0);

        world.update(1.0);

        assertTrue(world.isAlive(created[0]));
        assertEquals(5, health.get(created[0]).points);
    }

    /**
     * A listener may not create an object from a definition during the flush.
     */
    @Test
    void testCreateFromListenerRefused()
    {
        final ObjectDefinition definition = ObjectDefinition.read(parse(HERO), registry);
        final boolean[] refused = new boolean[1];
        world.addObjectListener(new ObjectListener()
        {
            @Override
            public void onCreated(long objectId)
            {
                refused[0] = assertThrows(IllegalStateException.class, definition::create) != null;
            }
        });
        definition.create();

        world.flush();

        assertTrue(refused[0]);
        assertEquals(1, world.getObjectCount());
    }

    /**
     * An empty trait object creates an object without trait.
     */
    @Test
    void testNoTrait()
    {
        final ObjectDefinition definition = ObjectDefinition.read(parse(HEADER + "\"traits\": {}}"), registry);

        final long id = definition.create();
        world.flush();

        assertEquals(0, definition.getTraitCount());
        assertTrue(world.isAlive(id));
        assertFalse(health.has(id));
    }

    /**
     * Reading checks its arguments and changes nothing in the world.
     */
    @Test
    void testReadArguments()
    {
        final JsonValue root = parse(HERO);

        assertThrows(IllegalArgumentException.class, () -> ObjectDefinition.read(null, registry));
        assertThrows(IllegalArgumentException.class, () -> ObjectDefinition.read(root, null));
        ObjectDefinition.read(root, registry);
        world.flush();
        assertEquals(0, world.getObjectCount());
    }

    /**
     * An id without factory is refused, naming the id and located at its parameter object.
     */
    @Test
    void testUnknownIdRefused()
    {
        final DefinitionException error = assertTraitRefused("test:unknown", "{}");

        assertEquals("test:unknown", error.getId());
        assertEquals("$.traits['test:unknown']", error.getPath());
        assertEquals(1, error.getLine());
    }

    /**
     * A key that is not a valid registry id is refused, naming it.
     */
    @Test
    void testInvalidIdRefused()
    {
        assertEquals("Health", assertTraitRefused("Health", "{}").getId());
    }

    /**
     * Every member of the traits is a trait: a comment there is refused as an invalid registry id, located at its value
     * (ADR-0338).
     */
    @Test
    void testCommentTraitRefused()
    {
        final DefinitionException error = assertRefused(HEADER + "\"traits\": {\"comment\": {}}}");

        assertEquals("comment", error.getId());
        assertEquals("$.traits.comment", error.getPath());
    }

    /**
     * An invalid parameter is refused, naming the id and the parameter.
     */
    @Test
    void testInvalidParameterRefused()
    {
        final DefinitionException error = assertTraitRefused(HEALTH, "{\"points\": -1}");

        assertEquals(HEALTH, error.getId());
        assertEquals(HealthFactory.POINTS, error.getParameter());
        assertEquals("$.traits['test:health'].points", error.getPath());
    }

    /**
     * A parameter the factory did not read is refused, naming the id and the parameter.
     */
    @Test
    void testUnreadParameterRefused()
    {
        final DefinitionException error = assertTraitRefused(HEALTH, "{\"points\": 1, \"pionts\": 2}");

        assertEquals(HEALTH, error.getId());
        assertEquals("pionts", error.getParameter());
    }

    /**
     * A parameter value that is not an object is refused, naming the id.
     */
    @Test
    void testParametersNotObjectRefused()
    {
        assertEquals(HEALTH, assertTraitRefused(HEALTH, "3").getParameter());
    }

    /**
     * A root member that is not read is refused, naming it.
     */
    @Test
    void testUnreadMemberRefused()
    {
        final DefinitionException error = assertRefused(HEADER + "\"traits\": {}, \"color\": \"#FF0000\"}");

        assertNull(error.getId());
        assertEquals("color", error.getParameter());
    }

    /**
     * A version newer than {@link ObjectDefinition#VERSION}, or below 1, is refused.
     */
    @Test
    void testVersionRefused()
    {
        for (final String version : new String[]
        {
            "2", "0", "-1", "1.5", "\"1\""
        })
        {
            final DefinitionException error = assertRefused("{\"format\": \"lionengine.object\", \"version\": "
                                                            + version
                                                            + ", \"traits\": {}}");
            assertEquals("version", error.getParameter(), version);
        }
    }

    /**
     * Another or a missing format is refused.
     */
    @Test
    void testFormatRefused()
    {
        assertEquals("format",
                     assertRefused("{\"format\": \"lionengine.sheet\", \"version\": 1, \"traits\": {}}").getParameter());
        assertEquals("format", assertRefused("{\"version\": 1, \"traits\": {}}").getParameter());
    }

    /**
     * Missing traits, or traits that are not an object, are refused.
     */
    @Test
    void testTraitsRefused()
    {
        assertEquals(ObjectDefinition.TRAITS, assertRefused(HEADER + "\"comment\": \"none\"}").getParameter());
        assertEquals(ObjectDefinition.TRAITS, assertRefused(HEADER + "\"traits\": []}").getParameter());
    }

    /**
     * A root value that is not an object is refused.
     */
    @Test
    void testRootNotObjectRefused()
    {
        assertRefused("[]");
    }

    /**
     * A trait type named twice, through two ids sharing its storage, is refused, naming both ids.
     */
    @Test
    void testRepeatedTypeRefused()
    {
        registry.register("test:tough", health, new HealthFactory());

        final DefinitionException error = assertRefused(HEADER
                                                        + "\"traits\": {\"test:health\": {}, \"test:tough\": {}}}");

        assertEquals("test:tough", error.getParameter());
        assertTrue(error.getMessage().contains(ObjectDefinition.ERROR_REPEATED_TYPE + HEALTH), error.getMessage());
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = ObjectDefinition.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
