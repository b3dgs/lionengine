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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link LdtkLevel} and {@link LdtkEntity}: the entities by identifier and by instance identifier, the
 * center and the fields of an entity (REQ-MAP-015, ADR-0264, ADR-0267).
 */
final class LdtkLevelTest
{
    /** The maps of a level of entities only. */
    private static final MapLayers NO_LAYER = new MapLayers(List.of(), List.of());

    /**
     * Creates the test.
     */
    LdtkLevelTest()
    {
        super();
    }

    /**
     * Returns an entity.
     *
     * @param identifier The identifier of its definition.
     * @param iid Its instance identifier.
     * @return The entity.
     */
    private static LdtkEntity entity(String identifier, String iid)
    {
        return new LdtkEntity(identifier, iid, 1.0, 2.0, 1.0, 1.0, Map.of(), Map.of());
    }

    /**
     * The entities of a definition are returned in their order, in a new list.
     */
    @Test
    void testObjects()
    {
        final LdtkEntity first = entity("Coin", "a");
        final LdtkEntity player = entity("Player", "b");
        final LdtkEntity second = entity("Coin", "c");
        final LdtkLevel level = new LdtkLevel(NO_LAYER, List.of(first, player, second));

        final List<LdtkEntity> coins = level.getObjects("Coin");

        assertEquals(List.of(first, second), coins);
        assertEquals(List.of(player), level.getObjects("Player"));
        assertTrue(level.getObjects("Door").isEmpty());
        coins.clear();
        assertEquals(2, level.getObjects("Coin").size());
        assertEquals("c", second.iid());
        assertEquals(2.0, second.y());
    }

    /**
     * An entity is found by its instance identifier, the first one of a repeated identifier; an unknown one is refused.
     */
    @Test
    void testObjectByIid()
    {
        final LdtkEntity coin = entity("Coin", "a");
        final LdtkEntity again = entity("Gem", "a");
        final LdtkEntity door = entity("Door", "b");
        final LdtkLevel level = new LdtkLevel(NO_LAYER, List.of(coin, again, door));

        assertTrue(level.hasObject("a"));
        assertTrue(level.hasObject("b"));
        assertFalse(level.hasObject("c"));
        assertSame(coin, level.getObject("a"));
        assertSame(door, level.getObject("b"));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> level.getObject("c"));
        assertEquals("No object: c", exception.getMessage());
    }

    /**
     * The center of an entity is the middle of its rectangle; a field is its text, or the default value without it.
     */
    @Test
    void testEntity()
    {
        final LdtkEntity entity = new LdtkEntity("Door",
                                                 "d",
                                                 1.0,
                                                 2.0,
                                                 3.0,
                                                 0.5,
                                                 Map.of("locked", "true"),
                                                 Map.of("keys", List.of("a")));

        assertEquals(2.5, entity.getCenterX());
        assertEquals(2.25, entity.getCenterY());
        assertEquals("true", entity.getProperty("locked", "false"));
        assertEquals("none", entity.getProperty("keys", "none"));
        assertEquals(List.of("a"), entity.arrays().get("keys"));
    }
}
