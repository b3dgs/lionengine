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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link FormatHeader} and {@link Schema#header(String, int)}: the two members declared and the messages of a
 * wrong file (ADR-0458, REQ-DEF-002).
 */
final class FormatHeaderTest
{
    /** The format of the tests. */
    private static final String FORMAT = "game.armory";

    /**
     * Creates a configuration.
     *
     * @param json The object, with apostrophes for quotes.
     * @return The configuration.
     */
    private static Configuration configuration(String json)
    {
        return new Configuration(new JsonReader().read(json.replace('\'', '"'), "armory.json").asObject());
    }

    /**
     * Creates the test.
     */
    FormatHeaderTest()
    {
        super();
    }

    /**
     * The header declares the two members, required, as a schema that declares them by hand.
     */
    @Test
    void testDeclared()
    {
        final Schema schema = new Schema();
        schema.header(FORMAT, 2);
        final Parameter<?> format = schema.get(0);
        final Parameter<?> version = schema.get(1);

        assertEquals(2, schema.getCount());
        assertAll(() -> assertEquals("format", format.getName()),
                  () -> assertEquals(Parameter.Type.CHOICE, format.getType()),
                  () -> assertEquals(List.of(FORMAT), format.getChoices()),
                  () -> assertEquals("Kind of the file.", format.getDescription()),
                  () -> assertTrue(format.isRequired()));
        assertAll(() -> assertEquals("version", version.getName()),
                  () -> assertEquals(Parameter.Type.INTEGER, version.getType()),
                  () -> assertEquals(1, version.getMin()),
                  () -> assertEquals(2, version.getMax()),
                  () -> assertEquals("Version of the file format.", version.getDescription()),
                  () -> assertTrue(version.isRequired()),
                  () -> assertNull(version.getDefault()));
    }

    /**
     * The header of a file gives its version and counts as read.
     */
    @Test
    void testRead()
    {
        final FormatHeader header = new Schema().header(FORMAT, 2);
        final Configuration file = configuration("{'format': 'game.armory', 'version': 1}");

        assertEquals(1, header.read(file));
        file.checkAllRead();
        assertEquals(2, header.read(configuration("{'version': 2, 'format': 'game.armory'}")));
    }

    /**
     * A wrong header is refused with the messages of {@link Configuration#checkFormat(String, int)}.
     *
     * @param json The file, with apostrophes for quotes.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @CsvSource(quoteCharacter = '#', delimiter = '|', value =
    {
        "{'format': 'game.shop', 'version': 1}|Unknown format game.shop, expected game.armory",
        "{'format': 'game.armory', 'version': 3}|Unsupported version 3, supported from 1 to 2",
        "{'format': 'game.armory', 'version': 0}|Unsupported version 0, supported from 1 to 2",
        "{'version': 1}|Missing value", "{'format': 'game.armory'}|Missing value"
    })
    void testRefused(String json, String message)
    {
        final FormatHeader header = new Schema().header(FORMAT, 2);
        final Configuration file = configuration(json);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> header.read(file));

        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * An invalid declaration is refused.
     */
    @Test
    void testInvalid()
    {
        final Schema schema = new Schema();
        assertThrows(IllegalArgumentException.class, () -> schema.header(null, 1));
        assertThrows(IllegalArgumentException.class, () -> schema.header(FORMAT, 0));
        assertEquals(0, schema.getCount());

        schema.header(FORMAT, 1);
        assertThrows(IllegalArgumentException.class, () -> schema.header(FORMAT, 1));

        final Schema closed = new Schema();
        closed.close();
        assertThrows(IllegalStateException.class, () -> closed.header(FORMAT, 1));
    }
}
