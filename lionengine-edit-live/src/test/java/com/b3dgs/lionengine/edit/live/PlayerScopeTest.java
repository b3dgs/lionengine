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

import static com.b3dgs.lionengine.edit.level.LevelFiles.json;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test {@link PlayerScope}: the files, the levels and the player levels a player may change, and every shape of a
 * change refused when the game does not allow it.
 */
final class PlayerScopeTest
{
    /** The format of the tuning file. */
    private static final String FORMAT = "test.tuning";
    /** The key of the tuning file. */
    private static final ResourceKey TUNING = new ResourceKey("tuning.json");
    /** The tuning file. */
    private static final String FILE = """
        {
          "format": "test.tuning",
          "version": 1,
          "speed": 1.0,
          "size": {"start": 1.0, "end": 2.0},
          "items": [{"weight": 1.0, "name": "a"}],
          "secret": 3
        }
        """;
    /** The schema of a size. */
    private static final Schema SIZE = new Schema();
    /** The schema of an item. */
    private static final Schema ITEM = new Schema();
    /** The schema of the tuning file. */
    private static final Schema SCHEMA = new Schema();
    /** The schema of the values of a crate. */
    private static final Schema CRATE = new Schema();
    /** The edit format of the tuning file. */
    private static final EditFormat EDIT_FORMAT;
    /** A crate of the level, listed. */
    private static final LevelObject CRATE_OBJECT = new LevelObject(null, LevelFiles.CRATE, null, 1.0, 1.0, null);
    /** A post of the level, listed. */
    private static final LevelObject POST = new LevelObject(new ResourceKey("objects/post.json"),
                                                            null,
                                                            null,
                                                            0.0,
                                                            0.0,
                                                            null);
    /** A lamp, not listed. */
    private static final LevelObject LAMP = new LevelObject(new ResourceKey("objects/lamp.json"),
                                                            null,
                                                            null,
                                                            2.0,
                                                            2.0,
                                                            null);
    /** The layer of the objects of the level. */
    private static final int THINGS = 1;

    static
    {
        SIZE.real("start").description("Start.").playerEditable("tuning.start").defaultValue(Double.valueOf(1.0));
        SIZE.real("end").description("End.").defaultValue(Double.valueOf(1.0));
        ITEM.real("weight").description("Weight.").playerEditable("tuning.weight").defaultValue(Double.valueOf(1.0));
        ITEM.text("name").description("Name.").required();
        SCHEMA.choice("format", FORMAT).description("Kind.").required();
        SCHEMA.integer("version").description("Version.").min(1).required();
        SCHEMA.real("speed").description("Speed.").playerEditable("tuning.speed").defaultValue(Double.valueOf(1.0));
        SCHEMA.object("size", SIZE).description("Size.").optional();
        SCHEMA.object("items", ITEM).list().description("Items.").defaultValue(List.of());
        SCHEMA.integer("secret").description("Secret.").defaultValue(Integer.valueOf(0));
        SCHEMA.close();
        CRATE.integer(LevelFiles.SIZE).description("Size.").min(1).playerEditable("crate.size").optional();
        CRATE.text("color").description("Color.").optional();
        CRATE.close();
        EDIT_FORMAT = new EditFormat(FORMAT, SCHEMA, (root, resources, key) ->
        {
            // Accepts every file the schema accepts.
        });
    }

    /**
     * Opens the tuning file.
     *
     * @return The document.
     */
    private static EditDocument tuning()
    {
        return EditDocument.open(FILE.getBytes(StandardCharsets.UTF_8), TUNING, EDIT_FORMAT, new Resources());
    }

    /**
     * Returns a group of operations.
     *
     * @param operations The operations.
     * @return The group.
     */
    private static OperationGroup group(Operation... operations)
    {
        return new OperationGroup(List.of(operations));
    }

    /**
     * Creates a scope allowing the tuning file and the level with operations.
     *
     * @param operations The operations on the level.
     * @return The scope, closed.
     */
    private static PlayerScope scope(Set<LevelOperation> operations)
    {
        final Registry<Object> kinds = new Registry<>();
        kinds.register(LevelFiles.CRATE, CRATE, configuration -> configuration);
        final PlayerScope scope = new PlayerScope();
        scope.allowFile(TUNING);
        scope.allowLevel(LevelFiles.KEY, List.of(CRATE_OBJECT, POST), operations, kinds);
        scope.close();
        return scope;
    }

    /**
     * Creates a scope allowing every operation.
     *
     * @return The scope, closed.
     */
    private static PlayerScope all()
    {
        return scope(EnumSet.allOf(LevelOperation.class));
    }

    /**
     * Asserts that a group is refused with the first operation out of scope named.
     *
     * @param scope The scope.
     * @param document The document.
     * @param group The group.
     * @param named The operation and path the message names.
     */
    private static void assertRefused(PlayerScope scope, EditDocument document, OperationGroup group, String named)
    {
        final IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                              () -> scope.check(document, group));
        assertEquals("Not allowed for a player: " + named, refusal.getMessage());
    }

    /**
     * Asserts that a group is in scope, and that the document applies it.
     *
     * @param scope The scope.
     * @param document The document.
     * @param group The group.
     */
    private static void assertAllowed(PlayerScope scope, EditDocument document, OperationGroup group)
    {
        assertDoesNotThrow(() -> scope.check(document, group));
        document.apply(group);
    }

    /**
     * A {@code player-editable} parameter of a file, at the root, in a nested object and in the element of a list.
     */
    @Test
    void testFileParameters()
    {
        final PlayerScope scope = all();
        final EditDocument document = tuning();

        assertAllowed(scope, document, group(Operation.replace("/speed", 2.0)));
        assertAllowed(scope, document, group(Operation.replace("/size/start", 3.0)));
        assertAllowed(scope, document, group(Operation.replace("/items/0/weight", 4.0)));
        assertAllowed(scope, document, group(Operation.test("/secret", 3L), Operation.remove("/speed")));

        assertRefused(scope, document, group(Operation.replace("/secret", 4L)), "replace /secret");
        assertRefused(scope, document, group(Operation.replace("/size/end", 4.0)), "replace /size/end");
        assertRefused(scope, document, group(Operation.replace("/items/0/name", "b")), "replace /items/0/name");
        assertRefused(scope, document, group(Operation.replace("/version", 2L)), "replace /version");
        assertRefused(scope, document, group(Operation.add("/other", 1L)), "add /other");
    }

    /**
     * A value added above {@code player-editable} parameters is allowed only when all its members are.
     */
    @Test
    void testFileValueAbove()
    {
        final PlayerScope scope = all();
        final EditDocument document = tuning();

        assertAllowed(scope, document, group(Operation.add("/items/-", json("{\"weight\": 2.0}"))));
        assertRefused(scope, document, group(Operation.replace("/size", json("{\"start\": 2.0}"))), "replace /size");
        assertRefused(scope, document, group(Operation.add("/size", json("{\"start\": 2.0}"))), "add /size");
        assertRefused(scope,
                      document,
                      group(Operation.replace("/size", json("{\"start\": 2.0, \"end\": 3.0}"))),
                      "replace /size");
        assertRefused(scope, document, group(Operation.replace("/items/0", json("{\"weight\": 2.0}"))), "replace /items/0");
        assertRefused(scope, document, group(Operation.replace("/size", json("2.0"))), "replace /size");
        assertRefused(scope, document, group(Operation.remove("/missing")), "remove /missing");
    }

    /**
     * A {@code move} or a {@code copy} is never allowed; a {@code test} always is.
     */
    @Test
    void testMoveCopyTest()
    {
        final PlayerScope scope = all();
        final EditDocument document = tuning();

        assertAllowed(scope, document, group(Operation.test("/secret", 3L)));
        assertRefused(scope, document, group(Operation.copy("/speed", "/size/start")), "copy /size/start");
        assertRefused(scope, document, group(Operation.move("/size/start", "/speed")), "move /speed");
        assertRefused(scope, document, group(Operation.replace("", json("{}"))), "replace ");
    }

    /**
     * A document out of the scope is refused whole.
     */
    @Test
    void testOutOfScope()
    {
        final PlayerScope scope = new PlayerScope();
        scope.close();
        final EditDocument document = tuning();

        final OperationGroup speed = group(Operation.replace("/speed", 2.0));
        final IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                              () -> scope.check(document, speed));
        assertEquals("Not allowed for a player: tuning.json", refusal.getMessage());
        assertFalse(scope.isAllowed(TUNING));
    }

    /**
     * An object of a listed definition is placed, moved, removed and its values changed; a lamp is not listed.
     */
    @Test
    void testLevelObjects()
    {
        final PlayerScope scope = all();
        final EditDocument document = LevelFiles.open();

        assertAllowed(scope, document, new LevelEdits(document.getRoot()).moveObject(THINGS, 0, 2.0, 1.0));
        assertAllowed(scope, document, new LevelEdits(document.getRoot()).setValue(THINGS, 0, "/size", json("3")));
        assertAllowed(scope, document, new LevelEdits(document.getRoot()).resetValue(THINGS, 0, "/size"));
        assertAllowed(scope, document, new LevelEdits(document.getRoot()).addObject(THINGS, CRATE_OBJECT));
        assertAllowed(scope, document, new LevelEdits(document.getRoot()).removeObject(THINGS, 1));

        final LevelEdits edits = new LevelEdits(document.getRoot());
        assertRefused(scope, document, edits.moveObject(THINGS, 1, 0.0, 0.0), "replace /layers/1/objects/1/x");
        assertRefused(scope, document, edits.removeObject(THINGS, 1), "remove /layers/1/objects/1");
        assertRefused(scope, document, edits.addObject(THINGS, LAMP), "add /layers/1/objects/-");
        assertRefused(scope,
                      document,
                      edits.setValue(THINGS, 0, "/color", json("\"red\"")),
                      "add /layers/1/objects/0/values/color");
    }

    /**
     * The cells, the shapes, the layers and the size of a level are never in scope.
     */
    @Test
    void testLevelStructure()
    {
        final PlayerScope scope = all();
        final EditDocument document = LevelFiles.open();
        final LevelEdits edits = new LevelEdits(document.getRoot());

        assertRefused(scope,
                      document,
                      edits.setCells(0, List.of(new LevelEdits.Cell(0, 0, 1, 0))),
                      "replace /layers/0/rows/0");
        assertRefused(scope, document, edits.resize(5, 3), "replace /width");
        assertRefused(scope, document, edits.removeShape(THINGS, 0), "remove /layers/1/shapes/0");
        assertRefused(scope, document, edits.renameLayer(2, "other"), "replace /layers/2/name");
        assertRefused(scope,
                      document,
                      edits.addShape(THINGS, new LevelShape("p", LevelShape.Kind.POINT, List.of(Double.valueOf(1.0), Double.valueOf(1.0)))),
                      "add /layers/1/shapes/-");
    }

    /**
     * Each operation is allowed only when declared.
     */
    @Test
    void testLevelOperationsDeclared()
    {
        final PlayerScope scope = scope(EnumSet.noneOf(LevelOperation.class));
        final EditDocument document = LevelFiles.open();
        final LevelEdits edits = new LevelEdits(document.getRoot());

        assertRefused(scope, document, edits.moveObject(THINGS, 0, 2.0, 1.0), "replace /layers/1/objects/0/x");
        assertRefused(scope, document, edits.removeObject(THINGS, 0), "remove /layers/1/objects/0");
        assertRefused(scope, document, edits.addObject(THINGS, CRATE_OBJECT), "add /layers/1/objects/-");
        assertRefused(scope,
                      document,
                      edits.setValue(THINGS, 0, "/size", json("3")),
                      "replace /layers/1/objects/0/values/size");
        assertEquals(Set.of(), scope.getOperations(LevelFiles.KEY));
    }

    /**
     * A group written by hand cannot shift an index under a later operation, nor place values not allowed.
     */
    @Test
    void testLevelGroupsByHand()
    {
        final PlayerScope scope = all();
        final EditDocument document = LevelFiles.open();

        assertRefused(scope,
                      document,
                      group(Operation.remove("/layers/1/objects/1"), Operation.remove("/layers/1/objects/1")),
                      "remove /layers/1/objects/1");
        assertRefused(scope,
                      document,
                      group(Operation.replace("/layers/1/objects/0/x", 1.0),
                            Operation.remove("/layers/1/objects/0")),
                      "remove /layers/1/objects/0");
        assertRefused(scope,
                      document,
                      group(Operation.add("/layers/1/objects/-",
                                          json("{\"id\": \"test:crate\", \"x\": 1.0, \"y\": 1.0, "
                                               + "\"values\": {\"color\": \"red\"}}"))),
                      "add /layers/1/objects/-");
        assertRefused(scope,
                      document,
                      group(Operation.add("/layers/1/objects/0", json("{\"id\": \"test:crate\", \"x\": 1.0, \"y\": 1.0}"))),
                      "add /layers/1/objects/0");
        assertRefused(scope, document, group(Operation.replace("/layers/1/objects/0/name", "n")),
                      "replace /layers/1/objects/0/name");
        assertRefused(scope, document, group(Operation.replace("/layers/1/objects/9/x", 1.0)),
                      "replace /layers/1/objects/9/x");
        assertRefused(scope, document, group(Operation.replace("/layers/0/objects/0/x", 1.0)),
                      "replace /layers/0/objects/0/x");

        assertAllowed(scope,
                      document,
                      group(Operation.add("/layers/1/objects/-",
                                          json("{\"id\": \"test:crate\", \"x\": 1.0, \"y\": 1.0, "
                                               + "\"values\": {\"size\": 4}}")),
                            Operation.replace("/layers/1/objects/3/values/size", 5L),
                            Operation.replace("/layers/1/objects/3/x", 2.0)));
    }

    /**
     * The levels of the player, the definitions and the operations of a level.
     */
    @Test
    void testPlayerLevels()
    {
        final ResourceKey mine = new ResourceKey("levels/mine.json");
        final PlayerScope scope = new PlayerScope();
        scope.addPlayerLevel(mine, LevelFiles.KEY);
        scope.allowLevel(mine, List.of(POST), EnumSet.of(LevelOperation.PLACE), new Registry<>());

        assertThrows(IllegalArgumentException.class, () -> scope.addPlayerLevel(mine, LevelFiles.KEY));
        assertThrows(IllegalArgumentException.class, () -> scope.addPlayerLevel(LevelFiles.KEY, LevelFiles.KEY));
        assertThrows(IllegalArgumentException.class, () -> scope.addPlayerLevel(TUNING, mine));
        assertThrows(IllegalArgumentException.class, () -> scope.allowFile(mine));
        scope.close();

        assertTrue(scope.isClosed());
        assertEquals(List.of(mine), scope.getPlayerLevels());
        assertEquals(LevelFiles.KEY, scope.getTemplate(mine));
        assertNull(scope.getTemplate(LevelFiles.KEY));
        assertTrue(scope.isLevel(mine));
        assertTrue(scope.isAllowed(mine));
        assertFalse(scope.isLevel(LevelFiles.KEY));
        assertEquals(List.of(POST), scope.getDefinitions(mine));
        assertEquals(List.of(), scope.getDefinitions(LevelFiles.KEY));
        assertEquals(Set.of(LevelOperation.PLACE), scope.getOperations(mine));
        assertThrows(IllegalStateException.class, () -> scope.allowFile(TUNING));
    }

    /**
     * The arguments are checked.
     */
    @Test
    void testArguments()
    {
        final PlayerScope scope = new PlayerScope();
        final Registry<Object> kinds = new Registry<>();
        final List<LevelObject> none = List.of();
        final Set<LevelOperation> place = Set.of(LevelOperation.PLACE);

        assertThrows(IllegalArgumentException.class, () -> scope.allowFile(null));
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(null, none, place, kinds));
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(TUNING, null, place, kinds));
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(TUNING, none, null, kinds));
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(TUNING, none, place, null));
        final List<LevelObject> nulls = Arrays.asList((LevelObject) null);
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(TUNING, nulls, place, kinds));
        assertThrows(IllegalArgumentException.class, () -> scope.addPlayerLevel(null, TUNING));
        assertThrows(IllegalArgumentException.class, () -> scope.addPlayerLevel(TUNING, null));
        scope.allowFile(TUNING);
        assertThrows(IllegalArgumentException.class, () -> scope.allowLevel(TUNING, none, place, kinds));
        scope.allowLevel(LevelFiles.KEY, none, place, kinds);
        assertThrows(IllegalArgumentException.class, () -> scope.allowFile(LevelFiles.KEY));
        final OperationGroup change = group(Operation.replace("/speed", 1.0));
        assertThrows(IllegalArgumentException.class, () -> scope.check(null, change));
        final EditDocument document = tuning();
        assertThrows(IllegalArgumentException.class, () -> scope.check(document, null));
    }
}
