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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;

/**
 * Tests of the typed reads of the values of {@link TiledObject} and {@link LdtkEntity} (REQ-MAP-010, REQ-MAP-015,
 * ADR-0462).
 */
final class ObjectValuesTest
{
    /** The values of the objects. */
    private static final Map<String, String> VALUES = Map.of("count",
                                                             "3",
                                                             "speed",
                                                             "2.5",
                                                             "locked",
                                                             "true",
                                                             "open",
                                                             "false",
                                                             "kind",
                                                             "yes");
    /** A Tiled object. */
    private static final TiledObject BAT = new TiledObject("bat", "enemy", 1.0, 2.5, 1.0, 1.0, VALUES);
    /** An LDtk entity. */
    private static final LdtkEntity DOOR = new LdtkEntity("Door", "d1", 4.0, 0.0, 1.0, 2.0, VALUES, Map.of());

    /**
     * Creates the test.
     */
    ObjectValuesTest()
    {
        super();
    }

    /**
     * Checks that a read is refused with a message.
     *
     * @param read The read.
     * @param message The message.
     */
    private static void assertRefused(Executable read, String message)
    {
        final DefinitionException exception = assertThrows(DefinitionException.class, read);
        assertEquals(message, exception.getMessage());
    }

    /**
     * A value is read by its type, an absent one is the default value.
     */
    @Test
    void testRead()
    {
        assertEquals(3, BAT.getInt("count", 0));
        assertEquals(7, BAT.getInt("none", 7));
        assertEquals(2.5, BAT.getDouble("speed", 0.0));
        assertEquals(3.0, BAT.getDouble("count", 0.0));
        assertEquals(1.5, BAT.getDouble("none", 1.5));
        assertTrue(BAT.getBoolean("locked", false));
        assertFalse(BAT.getBoolean("open", true));
        assertTrue(BAT.getBoolean("none", true));
        assertEquals(3, DOOR.getInt("count", 0));
        assertEquals(2.5, DOOR.getDouble("speed", 0.0));
        assertTrue(DOOR.getBoolean("locked", false));
        assertEquals("yes", DOOR.getProperty("kind", ""));
    }

    /**
     * A value of another type is refused, the message naming the object, the property and the value.
     */
    @Test
    void testRefused()
    {
        assertRefused(() -> BAT.getInt("speed", 0),
                      "Property not an integer: 2.5 (object \"bat\" of type \"enemy\" at 1.0, 2.5, speed)");
        assertRefused(() -> BAT.getDouble("kind", 0.0),
                      "Property not a number: yes (object \"bat\" of type \"enemy\" at 1.0, 2.5, kind)");
        assertRefused(() -> DOOR.getBoolean("kind", false),
                      "Property not true or false: yes (entity Door d1 at 4.0, 0.0, kind)");
    }

    /**
     * A number that is not finite is refused, from a Tiled object and from an LDtk entity.
     *
     * @param text The text of the file.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "NaN", "Infinity", "1e999"
    })
    void testNotFinite(String text)
    {
        final Map<String, String> values = Map.of("speed", text);
        final TiledObject bat = new TiledObject("bat", "enemy", 1.0, 2.5, 1.0, 1.0, values);
        final LdtkEntity door = new LdtkEntity("Door", "d1", 4.0, 0.0, 1.0, 2.0, values, Map.of());

        assertRefused(() -> bat.getDouble("speed", 0.0),
                      "Property not a number: " + text + " (object \"bat\" of type \"enemy\" at 1.0, 2.5, speed)");
        assertRefused(() -> door.getDouble("speed", 0.0),
                      "Property not a number: " + text + " (entity Door d1 at 4.0, 0.0, speed)");
    }
}
