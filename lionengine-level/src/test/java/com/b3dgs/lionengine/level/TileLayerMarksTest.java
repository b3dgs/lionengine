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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the own marks of the cells of a {@link TileLayer} (REQ-MAP-023, ADR-0424): given at the creation, copied,
 * none when every cell is without mark, read from the member {@code marks} of a level file, refused located at their
 * row, written only when a cell has a mark, and read back equal.
 */
final class TileLayerMarksTest
{
    /** The tileset of the layers. */
    private static final ResourceKey TILESET = new ResourceKey("levels/tiles.json");
    /** The name of the layers. */
    private static final String NAME = "ground";
    /** The member the errors of the marks name. */
    private static final String MEMBER = "layers.marks";
    /** The rows of the cells of the level files, 3 by 2. */
    private static final String ROWS = "\"rows\": [\"0 0 0\", \". . .\"]";

    /**
     * Builds a level of 3 by 2 tiles of one tile layer with marks.
     *
     * @param marks The elements of the marks.
     * @return The text.
     */
    private static String level(String marks)
    {
        return "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 3, \"height\": 2, \"layers\": [{\"name\": \""
               + NAME
               + "\", \"tileset\": \"tiles.json\", "
               + ROWS
               + ", \"marks\": ["
               + marks
               + "]}]}";
    }

    /**
     * Reads a level text without properties and without its tilesets.
     *
     * @param text The text.
     * @return The level.
     */
    private static Level read(String text)
    {
        return LevelReader.read(LevelReaderTest.json(text), null, null);
    }

    /**
     * Creates a layer of 3 by 2 empty cells with marks.
     *
     * @param marks The marks, {@code null} for none.
     * @return The layer.
     */
    private static TileLayer layer(int[] marks)
    {
        return new TileLayer(NAME, TILESET, 3, 2, new int[6], null, marks);
    }

    /**
     * The marks of a layer are its own marks by cell, copied at the creation; a layer whose cells have no mark holds
     * none and equals the layer created without marks.
     */
    @Test
    void testCreate()
    {
        final int[] marks =
        {
            1, 0, 0, 0, 0x8000_0000, -1
        };
        final TileLayer layer = layer(marks);
        marks[0] = 2;

        assertTrue(layer.hasMarks());
        assertEquals(1, layer.getMarks(0, 0));
        assertEquals(0, layer.getMarks(1, 0));
        assertEquals(0x8000_0000, layer.getMarks(1, 1));
        assertEquals(-1, layer.getMarks(2, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getMarks(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getMarks(0, 2));

        final TileLayer none = layer(new int[6]);
        assertFalse(none.hasMarks());
        assertEquals(0, none.getMarks(2, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> none.getMarks(-1, 0));
        assertEquals(layer(null), none);
        assertEquals(layer(null).hashCode(), none.hashCode());
        assertNotEquals(none, layer);
        assertEquals(layer, layer(new int[]
        {
            1, 0, 0, 0, 0x8000_0000, -1
        }));
        assertThrows(IllegalArgumentException.class, () -> layer(new int[5]));
    }

    /**
     * The marks of a level file are read by row from the bottom, written again to the same rows, and read back equal;
     * a layer without marks writes none.
     */
    @Test
    void testReadWrite()
    {
        final Level level = read(level("\"1 . a\", \". 80000000 .\""));
        final TileLayer layer = (TileLayer) level.layers().get(0);

        assertTrue(layer.hasMarks());
        assertEquals(1, layer.getMarks(0, 0));
        assertEquals(0, layer.getMarks(1, 0));
        assertEquals(0xa, layer.getMarks(2, 0));
        assertEquals(0x8000_0000, layer.getMarks(1, 1));

        final String written = new String(new LevelWriter().write(level), StandardCharsets.UTF_8);
        assertTrue(written.contains("\"marks\": [\n        \"1 . a\",\n        \". 80000000 .\"\n      ]"), written);
        assertEquals(level, read(written));

        final Level unmarked = read(level("\". . .\", \". . .\""));
        assertFalse(((TileLayer) unmarked.layers().get(0)).hasMarks());
        assertFalse(new String(new LevelWriter().write(unmarked), StandardCharsets.UTF_8).contains("marks"));
        final Level copy = new Level(3, 2, 1.0, List.of(layer), null, null);
        assertEquals(level.layers(), read(new String(new LevelWriter().write(copy), StandardCharsets.UTF_8)).layers());
    }

    /**
     * Returns the refused marks, the path of the error and the start of its message.
     *
     * @return The cases: elements of the marks, JSON path, message start.
     */
    static Stream<Arguments> refused()
    {
        final String row1 = "$.layers[0].marks[1]";
        return Stream.of(Arguments.of("\". . .\"", "$.layers[0].marks", LayerFile.ERROR_ROWS),
                         Arguments.of("\". . .\", \". . .\", \". . .\"", "$.layers[0].marks", LayerFile.ERROR_ROWS),
                         Arguments.of("\". . .\", \". .\"", row1, TileRows.ERROR_COUNT),
                         Arguments.of("\". . .\", \". 0 .\"", row1, MarkRows.ERROR_MARKS + "1"),
                         Arguments.of("\". . .\", \". . 1F\"", row1, MarkRows.ERROR_MARKS + "2"),
                         Arguments.of("\". . .\", \"100000000 . .\"", row1, MarkRows.ERROR_MARKS + "0"),
                         Arguments.of("\". . .\", 1", row1, ""));
    }

    /**
     * Refused marks are located at their row, naming the member of the marks.
     *
     * @param marks The elements of the marks.
     * @param path The JSON path of the faulty value.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("refused")
    void testRefused(String marks, String path, String message)
    {
        final String text = level(marks);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> read(text));

        assertEquals(LevelReaderTest.SOURCE, error.getSource(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(MEMBER, error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * The marks of a layer are absent from a layer created without them.
     */
    @Test
    void testAbsent()
    {
        final TileLayer layer = new TileLayer(NAME, TILESET, 3, 2, new int[6], null);

        assertFalse(layer.hasMarks());
        assertNull(layer.getMarksRow(0));
    }
}
