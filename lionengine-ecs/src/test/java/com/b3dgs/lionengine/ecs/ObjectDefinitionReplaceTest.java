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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;

/**
 * Tests of {@link ObjectDefinition#replaceTrait(long, String)}: a trait of a changed definition applied again to a
 * living object, at the next flush (REQ-EDIT-004, ADR-0335).
 */
final class ObjectDefinitionReplaceTest
{
    /** Registry id of the health. */
    private static final String HEALTH = "test:health";
    /** Registry id of the armor. */
    private static final String ARMOR = "test:armor";
    /** Registry id of a trait the definitions do not hold. */
    private static final String SHIELD = "test:shield";

    /**
     * Builds the text of a file with a health and an armor.
     *
     * @param healthPoints The points of the health.
     * @param armorPoints The points of the armor.
     * @return The file.
     */
    private static String file(int healthPoints, int armorPoints)
    {
        return "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {\"test:health\": {\"points\": "
               + healthPoints
               + "}, \"test:armor\": {\"points\": "
               + armorPoints
               + "}}}";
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
    ObjectDefinitionReplaceTest()
    {
        registry.register(HEALTH, health, new HealthFactory());
        registry.register(ARMOR, armor, new HealthFactory());
    }

    /**
     * Reads a definition.
     *
     * @param healthPoints The points of the health.
     * @param armorPoints The points of the armor.
     * @return The definition.
     */
    private ObjectDefinition read(int healthPoints, int armorPoints)
    {
        return ObjectDefinition.read(new JsonReader().read(file(healthPoints, armorPoints), "objects/hero.json"),
                                     registry);
    }

    /**
     * A new value of one trait gives the living object a new instance at the next flush, initialized from the
     * definition, and leaves its other traits and its identity as they are.
     */
    @Test
    void testReplacedAtNextFlush()
    {
        final long id = read(5, 2).create();
        world.flush();
        final Health oldHealth = health.get(id);
        final Health oldArmor = armor.get(id);
        oldHealth.points = 1;

        read(8, 2).replaceTrait(id, HEALTH);

        assertSame(oldHealth, health.get(id));
        assertEquals(1, oldHealth.points);

        world.flush();

        assertNotSame(oldHealth, health.get(id));
        assertEquals(8, health.get(id).points);
        assertSame(oldArmor, armor.get(id));
        assertEquals(2, armor.get(id).points);
        assertTrue(world.isAlive(id));
        assertEquals(1, world.getObjectCount());
        assertEquals(1, health.getCount());
        assertEquals(0, oldHealth.points);
    }

    /**
     * The replaced trait starts from the state of a new object: what the game changed in the old one is not kept.
     */
    @Test
    void testStartsFromDefinition()
    {
        final ObjectDefinition definition = read(5, 2);
        final long id = definition.create();
        world.flush();
        health.get(id).points = 99;

        definition.replaceTrait(id, HEALTH);
        world.flush();

        assertEquals(5, health.get(id).points);
    }

    /**
     * The events are those of a replacement: the trait removed then added, once, for the replaced type only.
     */
    @Test
    void testEvents()
    {
        final long id = read(5, 2).create();
        world.flush();
        final RecordingListener listener = new RecordingListener();
        listener.listen(world);

        read(8, 2).replaceTrait(id, ARMOR);
        world.flush();

        assertEquals(List.of("removed " + id + " " + armor.getTypeId(), "added " + id + " " + armor.getTypeId()),
                     listener.take());
    }

    /**
     * An object built without the trait gets it added, as an addition.
     */
    @Test
    void testAbsentTraitAdded()
    {
        final ObjectDefinition definition = read(5, 2);
        final long id = world.create();
        world.flush();
        final RecordingListener listener = new RecordingListener();
        listener.listen(world);
        assertFalse(health.has(id));

        definition.replaceTrait(id, HEALTH);
        world.flush();

        assertEquals(5, health.get(id).points);
        assertEquals(List.of("added " + id + " " + health.getTypeId()), listener.take());
    }

    /**
     * Applied twice before the flush, the last one wins.
     */
    @Test
    void testLastWins()
    {
        final long id = read(5, 2).create();
        world.flush();

        read(6, 2).replaceTrait(id, HEALTH);
        read(7, 2).replaceTrait(id, HEALTH);
        world.flush();

        assertEquals(7, health.get(id).points);
        assertEquals(1, health.getCount());
    }

    /**
     * An object removed by an earlier command of the same flush is not given the trait.
     */
    @Test
    void testRemovedObject()
    {
        final long id = read(5, 2).create();
        world.flush();

        world.remove(id);
        read(8, 2).replaceTrait(id, HEALTH);
        world.flush();

        assertFalse(world.isAlive(id));
        assertEquals(0, health.getCount());
    }

    /**
     * An object that is not alive is refused and nothing is recorded: pending, removed or never an object.
     */
    @Test
    void testObjectNotAliveRefused()
    {
        final ObjectDefinition definition = read(5, 2);
        final long pending = definition.create();
        final long removed = definition.create();
        world.flush();
        world.remove(removed);
        world.flush();

        assertThrows(IllegalArgumentException.class, () -> definition.replaceTrait(removed, HEALTH));
        assertThrows(IllegalArgumentException.class, () -> definition.replaceTrait(World.NO_OBJECT, HEALTH));

        final long created = definition.create();
        assertThrows(IllegalStateException.class, () -> definition.replaceTrait(created, HEALTH));
        world.flush();

        assertTrue(world.isAlive(pending));
        assertEquals(2, health.getCount());
        assertEquals(5, health.get(pending).points);
        assertEquals(5, health.get(created).points);
    }

    /**
     * A registry id the definition does not hold is refused, whether registered in the registry or not, or
     * {@code null}; nothing is recorded.
     */
    @Test
    void testUnknownIdRefused()
    {
        final TraitStorage<Health> shield = world.register(new HealthType());
        registry.register(SHIELD, shield, new HealthFactory());
        final ObjectDefinition definition = read(5, 2);
        final long id = definition.create();
        world.flush();

        assertThrows(IllegalArgumentException.class, () -> definition.replaceTrait(id, SHIELD));
        assertThrows(IllegalArgumentException.class, () -> definition.replaceTrait(id, "test:other"));
        assertThrows(IllegalArgumentException.class, () -> definition.replaceTrait(id, null));
        world.flush();

        assertEquals(0, shield.getCount());
        assertEquals(5, health.get(id).points);
    }

    /**
     * A listener may not apply it during a flush, as for any structural change.
     */
    @Test
    void testFromListenerRefused()
    {
        final ObjectDefinition definition = read(5, 2);
        final long id = definition.create();
        world.flush();
        final boolean[] refused = new boolean[1];
        world.addTraitListener(new TraitListener()
        {
            @Override
            public void onTraitRemoved(long objectId, int traitTypeId)
            {
                refused[0] = assertThrows(IllegalStateException.class,
                                          () -> definition.replaceTrait(objectId, HEALTH)) != null;
            }
        });

        definition.replaceTrait(id, HEALTH);
        world.flush();

        assertTrue(refused[0]);
    }
}
