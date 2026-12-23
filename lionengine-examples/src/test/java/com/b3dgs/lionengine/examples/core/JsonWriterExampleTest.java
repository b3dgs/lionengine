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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Runs {@link JsonWriterExample} (REQ-DOC-001, REQ-SAVE-001).
 */
final class JsonWriterExampleTest
{
    /** Source name of the documents read back. */
    private static final String SOURCE = "settings.json";

    /**
     * Reads a document given as text.
     *
     * @param json The document.
     * @return The settings.
     */
    private static JsonWriterExample.Settings load(String json)
    {
        return JsonWriterExample.load(json.getBytes(StandardCharsets.UTF_8), SOURCE);
    }

    /**
     * Saves the default settings as text.
     *
     * @return The document.
     */
    private static String saveDefaults()
    {
        return new String(JsonWriterExample.save(new JsonWriter(), JsonWriterExample.DEFAULTS), StandardCharsets.UTF_8);
    }

    /**
     * The default settings give the exact document of the save file convention.
     */
    @Test
    void testSave()
    {
        final String expected = """
            {
              "format": "example.settings",
              "version": 1,
              "player": "Player",
              "difficulty": "NORMAL",
              "musicVolume": 0.8,
              "fullScreen": false,
              "unlockedLevels": [
                "forest"
              ]
            }
            """;

        assertEquals(expected, saveDefaults());
    }

    /**
     * Settings written then read back are equal, with one writer reused for two documents.
     */
    @Test
    void testRoundTrip()
    {
        final JsonWriter writer = new JsonWriter();
        final JsonWriterExample.Settings changed = new JsonWriterExample.Settings("Ann \"A\" / B",
                                                                                 JsonWriterExample.Difficulty.EASY,
                                                                                 0.1,
                                                                                 true,
                                                                                 List.of());

        assertEquals(JsonWriterExample.DEFAULTS,
                     JsonWriterExample.load(JsonWriterExample.save(writer, JsonWriterExample.DEFAULTS), SOURCE));
        assertEquals(changed, JsonWriterExample.load(JsonWriterExample.save(writer, changed), SOURCE));
    }

    /**
     * One member of a document is changed, a member the game does not read, such as a comment, being kept.
     */
    @Test
    void testChangedMember()
    {
        final String json = saveDefaults().replace("  \"player\"", "  \"comment\": \"By hand\",\n  \"player\"");
        final JsonObject document = new JsonReader().read(json, SOURCE).asObject();

        final byte[] changed = JsonWriterExample.withMusicVolume(document, 1.0);

        assertEquals(json.replace("0.8", "1.0"), new String(changed, StandardCharsets.UTF_8));
        assertEquals(1.0, JsonWriterExample.load(changed, SOURCE).musicVolume());
    }

    /**
     * A document put on one line reads back to the same settings.
     */
    @Test
    void testMessage()
    {
        final JsonObject document = new JsonReader().read(saveDefaults(), SOURCE).asObject();

        final byte[] message = JsonWriterExample.toMessage(document);

        assertEquals("{\"format\":\"example.settings\",\"version\":1,\"player\":\"Player\",\"difficulty\":\"NORMAL\","
                     + "\"musicVolume\":0.8,\"fullScreen\":false,\"unlockedLevels\":[\"forest\"]}",
                     new String(message, StandardCharsets.UTF_8));
        assertEquals(JsonWriterExample.DEFAULTS, JsonWriterExample.load(message, SOURCE));
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> JsonWriterExample.main(new String[0]));
    }

    /**
     * A newer version is refused with the file position.
     */
    @Test
    void testNewerVersion()
    {
        final String json = saveDefaults().replace("\"version\": 1", "\"version\": 2");
        final DefinitionException error = assertThrows(DefinitionException.class, () -> load(json));

        assertEquals("$.version", error.getPath());
    }

    /**
     * A difficulty the game no longer offers is refused with the file position.
     */
    @Test
    void testUnknownDifficulty()
    {
        final String json = saveDefaults().replace("NORMAL", "EXTREME");
        final DefinitionException error = assertThrows(DefinitionException.class, () -> load(json));

        assertEquals("$.difficulty", error.getPath());
        assertEquals(5, error.getLine());
    }

    /**
     * A member renamed by hand is refused: the expected one is missing.
     */
    @Test
    void testRenamedMember()
    {
        final String json = saveDefaults().replace("\"fullScreen\"", "\"fullscreen\"");

        assertThrows(DefinitionException.class, () -> load(json));
    }
}
