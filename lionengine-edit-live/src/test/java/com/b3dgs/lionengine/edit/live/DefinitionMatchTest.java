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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test {@link DefinitionMatch}: the definition of an object by file and registry id, the one of its name or of its text
 * values first.
 */
final class DefinitionMatchTest
{
    /** Registry id of a monster. */
    private static final String MONSTER = "game:monster";
    /** A crate file. */
    private static final ResourceKey CRATE = new ResourceKey("objects/crate.json");

    /**
     * Creates a monster of a kind.
     *
     * @param name The name, {@code null} for none.
     * @param kind The kind value, a text, or a number when {@code null}.
     * @return The monster.
     */
    private static LevelObject monster(String name, String kind)
    {
        final String json = kind == null ? "{\"kind\": 1}" : "{\"kind\": \"" + kind + "\"}";
        final JsonObject values = new JsonReader().read(json, "test").asObject();
        return new LevelObject(null, MONSTER, name, 0.0, 0.0, values);
    }

    /**
     * The definition of the same kind is found, the first of the id otherwise.
     */
    @Test
    void testIndexOf()
    {
        final List<LevelObject> definitions = List.of(new LevelObject(CRATE, null, null, 0.0, 0.0, null),
                                                      monster("hedgehog", "hedgehog"),
                                                      monster("bat", "bat"));
        assertEquals(2, DefinitionMatch.indexOf(definitions, monster(null, "bat")));
        assertEquals(2, DefinitionMatch.indexOf(definitions, monster("bat", "other")));
        assertEquals(1, DefinitionMatch.indexOf(definitions, monster(null, "bee")));
        assertEquals(1, DefinitionMatch.indexOf(definitions, monster(null, null)));
        assertEquals(0, DefinitionMatch.indexOf(definitions, new LevelObject(CRATE, null, null, 1.0, 1.0, null)));
        assertEquals(-1, DefinitionMatch.indexOf(definitions, new LevelObject(null, "game:other", null, 0.0, 0.0, null)));
        assertEquals(1,
                     DefinitionMatch.indexOf(List.of(monster(null, null), monster(null, "bat")),
                                             monster(null, "bat")));
    }
}
