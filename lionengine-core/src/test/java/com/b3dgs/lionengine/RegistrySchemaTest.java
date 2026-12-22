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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of the schemas of a {@link Registry}: registered with the factory, given by id, the ids listed in registration
 * order (REQ-EDIT-002, REQ-RT-007, ADR-0331).
 */
final class RegistrySchemaTest
{
    /** Registry id of the test type. */
    private static final String SWORD = "game:sword";
    /** Registry id of a type without schema. */
    private static final String BOW = "game:bow";

    /**
     * The schema registered with a factory is given by its id; a factory registered without one has none.
     */
    @Test
    void testSchema()
    {
        final Schema schema = new Schema();
        final Parameter<Integer> damage = schema.integer("damage").description("Damage per hit.").required();
        final Registry<Integer> registry = new Registry<>();
        registry.register(SWORD, schema, damage::read);
        registry.register(BOW, configuration -> Integer.valueOf(configuration.getInt("damage")));

        assertSame(schema, registry.getSchema(SWORD));
        assertNull(registry.getSchema(BOW));
        assertEquals(List.of(SWORD, BOW), registry.getIds());
        assertTrue(registry.has(BOW));
        assertFalse(registry.has("game:none"));
        assertFalse(registry.has("Game"));
        assertFalse(registry.has(null));
        assertEquals(Integer.valueOf(3),
                     registry.create(SWORD,
                                     new Configuration(new JsonReader().read("{\"damage\": 3}", "a.json")
                                                                       .asObject())));
    }

    /**
     * An invalid or unknown id has no schema; a {@code null} schema or factory is refused.
     */
    @Test
    void testSchemaRefused()
    {
        final Registry<Object> registry = new Registry<>();
        final Schema schema = new Schema();

        assertEquals("Unknown registry id (game:none)",
                     assertThrows(DefinitionException.class, () -> registry.getSchema("game:none")).getMessage());
        assertEquals("Invalid registry id (Game)",
                     assertThrows(DefinitionException.class, () -> registry.getSchema("Game")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> registry.register(SWORD, null, configuration -> SWORD));
        assertThrows(IllegalArgumentException.class, () -> registry.register(SWORD, schema, null));
        assertThrows(DefinitionException.class, () -> registry.register("Sword", schema, configuration -> SWORD));
        assertEquals(List.of(), registry.getIds());
    }

    /**
     * An id is registered once, with or without schema.
     */
    @Test
    void testDuplicate()
    {
        final Registry<Object> registry = new Registry<>();
        final Schema schema = new Schema();
        registry.register(SWORD, configuration -> SWORD);

        assertThrows(DefinitionException.class, () -> registry.register(SWORD, schema, configuration -> SWORD));
        assertNull(registry.getSchema(SWORD));
        assertEquals(List.of(SWORD), registry.getIds());
    }

    /**
     * The ids are an unmodifiable view.
     */
    @Test
    void testIdsUnmodifiable()
    {
        final Registry<Object> registry = new Registry<>();
        final List<String> ids = registry.getIds();
        registry.register(SWORD, configuration -> SWORD);

        assertEquals(List.of(SWORD), ids);
        assertThrows(UnsupportedOperationException.class, () -> ids.add(BOW));
    }
}
