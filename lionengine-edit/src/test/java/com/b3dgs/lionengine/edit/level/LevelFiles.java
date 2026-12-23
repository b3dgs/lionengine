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
package com.b3dgs.lionengine.edit.level;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A level document for the tests of {@link LevelEdits} (ADR-0382): a tile layer {@code ground} of 4 by 3 cells, an
 * object layer {@code things} with a crate of a registry id, a post and a lamp of object files and three shapes, an
 * object layer {@code markers} without shapes, and a level property; opened as an edit document whose check is the
 * level reader with the schema of the properties and a check of the values that refuses a crate whose size is not
 * positive. Shared with the tests of {@code edit-live} through the test JAR.
 */
public final class LevelFiles
{
    /** Key of the level. */
    public static final ResourceKey KEY = new ResourceKey("levels/meadow.json");
    /** The schema of the level properties. */
    public static final Schema PROPERTIES = new Schema();
    /** The time of the level. */
    public static final Parameter<Integer> TIME = PROPERTIES.integer("time")
                                                     .description("Time.")
                                                     .min(1)
                                                     .defaultValue(Integer.valueOf(60));
    /** The registry id of the crate. */
    public static final String CRATE = "test:crate";
    /** The value of the size of a crate. */
    public static final String SIZE = "size";
    /** The level. */
    public static final String FILE = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 4,
          "height": 3,
          "layers": [
            {
              "name": "ground",
              "tileset": "level/tiles.json",
              "rows": ["0 1 1 2", ". 3h . .", ". . . 7dv"]
            },
            {
              "name": "things",
              "objects": [
                {"id": "test:crate", "x": 1.0, "y": 1.0, "values": {"size": 2}},
                {"file": "objects/post.json", "name": "post", "x": 3.5, "y": 1.0},
                {"file": "objects/lamp.json", "x": 2.0, "y": 2.0,
                 "values": {"game:light": {"radius": 3.0, "color": "warm"}}}
              ],
              "shapes": [
                {"name": "start", "point": [0.5, 1.0]},
                {"name": "exit", "rectangle": [3.0, 1.0, 1.0, 2.0]},
                {"name": "patrol", "polyline": [[1.0, 1.0], [2.0, 1.0]]}
              ]
            },
            {"name": "markers", "objects": []}
          ],
          "properties": {"time": 300}
        }
        """;
    /** The level with marks, entries, a checkpoint and an exit. */
    public static final String MARKED_FILE = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 4,
          "height": 3,
          "layers": [
            {
              "name": "ground",
              "tileset": "level/tiles.json",
              "rows": ["0 1 1 2", ". 3h . .", ". . . 7dv"],
              "marks": [". 1 . .", ". . . .", ". . . ."]
            },
            {
              "name": "things",
              "objects": [{"file": "objects/post.json", "name": "post", "x": 3.5, "y": 1.0}],
              "shapes": [{"name": "start", "point": [0.5, 1.0]}],
              "entries": [{"name": "start", "point": [0.5, 1.0]}, {"name": "door", "point": [3.0, 1.0]}],
              "checkpoints": [{"name": "middle", "area": [1.0, 1.0, 1.0, 2.0], "restart": [1.5, 1.0], "order": 1}],
              "exits": [{"name": "out", "area": [3.0, 1.0, 1.0, 2.0], "level": "levels/next.json", "entry": "start"}]
            },
            {"name": "markers", "objects": []}
          ]
        }
        """;
    /** The edit format of the level: the level reader with the properties and the check of the values. */
    public static final EditFormat FORMAT = new EditFormat(LevelReader.FORMAT,
                                                    LevelReader.getSchema(),
                                                    (root, resources, key) -> LevelReader.read(root,
                                                                                               PROPERTIES,
                                                                                               (object, source) ->
                                                                                               check(object)));

    /**
     * Checks the values of an object: the size of a crate, when written, is a positive integer.
     *
     * @param object The object.
     * @throws DefinitionException If the size of a crate is not positive.
     */
    public static void check(LevelObject object)
    {
        final JsonValue size = object.values().get(SIZE);
        if (CRATE.equals(object.id()) && size != null && size.asInt() < 1)
        {
            throw new DefinitionException("Size not positive", size, CRATE, SIZE);
        }
    }

    /**
     * Opens the level as an edit document.
     *
     * @return The document.
     */
    public static EditDocument open()
    {
        return open(FILE);
    }

    /**
     * Opens a level as an edit document.
     *
     * @param text The level file.
     * @return The document.
     */
    public static EditDocument open(String text)
    {
        return EditDocument.open(text.getBytes(StandardCharsets.UTF_8), KEY, FORMAT, new Resources());
    }

    /**
     * Reads a JSON value.
     *
     * @param text The text of the value.
     * @return The value.
     */
    public static JsonValue json(String text)
    {
        return new JsonReader().read(text, "test");
    }

    /**
     * Reads the level of a document, with its properties.
     *
     * @param document The document.
     * @return The level.
     */
    public static Level level(EditDocument document)
    {
        return LevelReader.read(document.getRoot(), PROPERTIES, null);
    }

    /**
     * Returns the value of a document at a pointer.
     *
     * @param document The document.
     * @param pointer The pointer.
     * @return The value, {@code null} if absent.
     */
    public static JsonValue at(EditDocument document, String pointer)
    {
        return JsonPointer.parse(pointer).find(document.getRoot());
    }

    /**
     * Asserts the kind and the path of an operation.
     *
     * @param group The group.
     * @param index The index of the operation.
     * @param kind The expected kind.
     * @param path The expected path.
     */
    public static void assertOperation(OperationGroup group, int index, Operation.Kind kind, String path)
    {
        assertEquals(kind, group.get(index).getKind(), path);
        assertEquals(path, group.get(index).getPath().getText());
    }

    /**
     * Applies a group, undoes it to the bytes before, and redoes it to the bytes after; the group recorded as built.
     *
     * @param document The document.
     * @param group The group.
     */
    public static void roundTrip(EditDocument document, OperationGroup group)
    {
        final byte[] before = document.toBytes();
        final OperationGroup recorded = document.apply(group);
        assertEquals(group.size(), recorded.size(), "Tests recorded as built");
        final byte[] after = document.toBytes();
        document.undo();
        assertArrayEquals(before, document.toBytes());
        document.redo();
        assertArrayEquals(after, document.toBytes());
    }

    /**
     * Private constructor.
     */
    private LevelFiles()
    {
        throw new UnsupportedOperationException();
    }
}
