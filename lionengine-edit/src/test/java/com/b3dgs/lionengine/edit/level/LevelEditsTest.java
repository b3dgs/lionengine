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

import static com.b3dgs.lionengine.edit.level.LevelFiles.assertOperation;
import static com.b3dgs.lionengine.edit.level.LevelFiles.at;
import static com.b3dgs.lionengine.edit.level.LevelFiles.level;
import static com.b3dgs.lionengine.edit.level.LevelFiles.roundTrip;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the groups of the cells and the layers of a level document (ADR-0382, level-format.md, "Operations of a
 * level document", REQ-EDIT-007): each gesture applied to an edit document checked by the level reader, undone to the
 * same bytes and redone, with the {@code test} of the old values it replaces; a gesture that changes nothing gives
 * tests only; a journal of gestures replayed on a changed level applies only where the level still holds the old
 * values.
 */
final class LevelEditsTest
{
    /** Tile of an empty cell ({@code TileMap.EMPTY}). */
    private static final int EMPTY = -1;
    /** No orientation ({@code TileOrientation.NONE}). */
    private static final int NONE = 0;
    /** Horizontal flip ({@code TileOrientation.FLIP_HORIZONTAL}). */
    private static final int MIRROR = 1;
    /** A tile index. */
    private static final int TILE = 5;
    /** Another tile index. */
    private static final int OTHER = 6;
    /** The width of the level. */
    private static final int WIDTH = 4;
    /** The height of the level. */
    private static final int HEIGHT = 3;
    /** The rows of the ground. */
    private static final String ROWS = "/layers/0/rows";
    /** The first row of the ground. */
    private static final String ROW_0 = ROWS + "/0";
    /** The second row of the ground. */
    private static final String ROW_1 = ROWS + "/1";
    /** The third row of the ground. */
    private static final String ROW_2 = ROWS + "/2";
    /** The name of the second layer. */
    private static final String NAME_1 = "/layers/1/name";
    /** The name of the third layer. */
    private static final String NAME_2 = "/layers/2/name";
    /** The layers. */
    private static final String LAYERS = "/layers";
    /** The index of the group of the value in the journal of the replay. */
    private static final int VALUE_GROUP = 3;

    /**
     * Returns the names of the layers of a document.
     *
     * @param document The document.
     * @return The names, in order.
     */
    private static List<String> names(EditDocument document)
    {
        final List<String> names = new ArrayList<>();
        for (final LevelLayer layer : level(document).layers())
        {
            names.add(layer.name());
        }
        return names;
    }

    /**
     * Returns the text of a row of the ground.
     *
     * @param document The document.
     * @param pointer The pointer of the row.
     * @return The text.
     */
    private static String row(EditDocument document, String pointer)
    {
        return at(document, pointer).asString();
    }

    /**
     * Returns an empty tile layer of the size of the level.
     *
     * @param name The name.
     * @param width The width.
     * @return The layer.
     */
    private static TileLayer emptyLayer(String name, int width)
    {
        final int[] tiles = new int[width * HEIGHT];
        Arrays.fill(tiles, EMPTY);
        return new TileLayer(name, new ResourceKey("level/water.json"), width, HEIGHT, tiles, null);
    }

    /**
     * The model of the root, its properties left out; a root that is not a level refused.
     */
    @Test
    void testModel()
    {
        final LevelEdits edits = new LevelEdits(LevelFiles.open().getRoot());
        assertEquals(WIDTH, edits.getLevel().width());
        assertEquals(HEIGHT, edits.getLevel().layers().size());
        assertEquals(0, edits.getLevel().properties().size());

        final JsonObject wrong = LevelFiles.json("{\"format\": \"lionengine.level\", \"version\": 1}").asObject();
        assertThrows(IllegalArgumentException.class, () -> new LevelEdits(null));
        assertThrows(DefinitionException.class, () -> new LevelEdits(wrong));
    }

    /**
     * Cells of two rows: a test and a replace per row touched, from the bottom, a later cell of a place winning; the
     * cells written in the encoding of the level, undone to the same bytes and redone.
     */
    @Test
    void testSetCells()
    {
        final EditDocument document = LevelFiles.open();
        final List<LevelEdits.Cell> cells = List.of(new LevelEdits.Cell(0, 2, TILE, MIRROR),
                                                    new LevelEdits.Cell(3, 0, TILE, NONE),
                                                    new LevelEdits.Cell(1, 0, EMPTY, NONE),
                                                    new LevelEdits.Cell(3, 0, OTHER, NONE));
        final OperationGroup group = new LevelEdits(document.getRoot()).setCells(0, cells);
        assertEquals(LevelEdits.SET_CELLS, group.getLabel());
        assertEquals(4, group.size());
        assertOperation(group, 0, Operation.Kind.TEST, ROW_0);
        assertOperation(group, 1, Operation.Kind.REPLACE, ROW_0);
        assertOperation(group, 2, Operation.Kind.TEST, ROW_2);
        assertOperation(group, 3, Operation.Kind.REPLACE, ROW_2);

        roundTrip(document, group);

        assertEquals("0 . 1 6", row(document, ROW_0));
        assertEquals(". 3h . .", row(document, ROW_1));
        assertEquals("5h . . 7dv", row(document, ROW_2));
        final TileLayer ground = (TileLayer) level(document).layers().get(0);
        assertEquals(TILE, ground.getTile(0, 2));
        assertEquals(MIRROR, ground.getOrientation(0, 2));
    }

    /**
     * A cell painted with its own tile changes nothing: the group holds the test of its row only, and adds no undo
     * step.
     */
    @Test
    void testSetCellsUnchanged()
    {
        final EditDocument document = LevelFiles.open();
        final byte[] before = document.toBytes();
        final List<LevelEdits.Cell> same = List.of(new LevelEdits.Cell(1, 1, 3, MIRROR));
        final OperationGroup group = new LevelEdits(document.getRoot()).setCells(0, same);
        assertEquals(1, group.size());
        assertOperation(group, 0, Operation.Kind.TEST, ROW_1);

        document.apply(group);

        assertArrayEquals(before, document.toBytes());
        assertFalse(document.canUndo());
    }

    /**
     * Cells refused before any group: a layer that is not a tile layer, no cell, a cell outside the layer, an invalid
     * tile or orientation.
     */
    @Test
    void testSetCellsRefused()
    {
        final LevelEdits edits = new LevelEdits(LevelFiles.open().getRoot());
        final List<LevelEdits.Cell> one = List.of(new LevelEdits.Cell(0, 0, TILE, NONE));
        final List<LevelEdits.Cell> none = List.of();
        final List<LevelEdits.Cell> right = List.of(new LevelEdits.Cell(WIDTH, 0, TILE, NONE));
        final List<LevelEdits.Cell> above = List.of(new LevelEdits.Cell(0, HEIGHT, TILE, NONE));
        final List<LevelEdits.Cell> left = List.of(new LevelEdits.Cell(-1, 0, TILE, NONE));
        final List<LevelEdits.Cell> tile = List.of(new LevelEdits.Cell(0, 0, -2, NONE));
        final List<LevelEdits.Cell> orientation = List.of(new LevelEdits.Cell(0, 0, EMPTY, MIRROR));
        final List<LevelEdits.Cell> nulls = Arrays.asList((LevelEdits.Cell) null);

        assertThrows(IllegalArgumentException.class, () -> edits.setCells(1, one));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(HEIGHT, one));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(-1, one));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, none));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, null));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, nulls));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, right));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, above));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, left));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, tile));
        assertThrows(IllegalArgumentException.class, () -> edits.setCells(0, orientation));
    }

    /**
     * The level resized from its bottom-left corner: one more column filled with empty cells, the top row cut; the
     * size and the rows tested then replaced; the objects kept.
     */
    @Test
    void testResize()
    {
        final EditDocument document = LevelFiles.open();
        final OperationGroup group = new LevelEdits(document.getRoot()).resize(WIDTH + 1, HEIGHT - 1);
        assertEquals(LevelEdits.RESIZE_LEVEL, group.getLabel());
        assertEquals(6, group.size());
        assertOperation(group, 0, Operation.Kind.TEST, "/width");
        assertOperation(group, 1, Operation.Kind.REPLACE, "/width");
        assertOperation(group, 2, Operation.Kind.TEST, "/height");
        assertOperation(group, 3, Operation.Kind.REPLACE, "/height");
        assertOperation(group, 4, Operation.Kind.TEST, ROWS);
        assertOperation(group, 5, Operation.Kind.REPLACE, ROWS);

        roundTrip(document, group);

        final Level level = level(document);
        assertEquals(WIDTH + 1, level.width());
        assertEquals(HEIGHT - 1, level.height());
        assertEquals(2, at(document, ROWS).asArray().size());
        assertEquals("0 1 1 2 .", row(document, ROW_0));
        assertEquals(". 3h . . .", row(document, ROW_1));
        assertEquals(3, ((ObjectLayer) level.layers().get(1)).objects().size());
    }

    /**
     * Opens the level with marks on its ground: a mark on the cells (0, 0) and (3, 2).
     *
     * @return The document.
     */
    private static EditDocument openMarked()
    {
        return LevelFiles.open(LevelFiles.FILE.replace("\"rows\": [\"0 1 1 2\", \". 3h . .\", \". . . 7dv\"]",
                                                      "\"rows\": [\"0 1 1 2\", \". 3h . .\", \". . . 7dv\"],"
                                                                                                + " \"marks\": [\"1 . . .\", \". . . .\", \". . . 80000000\"]"));
    }

    /**
     * Cells set on a level with marks keep its marks: the group touches the rows only, and the level read again holds
     * the same marks (REQ-MAP-023).
     */
    @Test
    void testSetCellsKeepsMarks()
    {
        final EditDocument document = openMarked();
        final OperationGroup group = new LevelEdits(document.getRoot()).setCells(0, List.of(new LevelEdits.Cell(1,
                                                                                                                 0,
                                                                                                                 TILE,
                                                                                                                 NONE)));

        roundTrip(document, group);

        final TileLayer ground = (TileLayer) level(document).layers().get(0);
        assertEquals(1, ground.getMarks(0, 0));
        assertEquals(0x80000000, ground.getMarks(3, 2));
        assertEquals(TILE, ground.getTile(1, 0));
        assertEquals(". . . 80000000", row(document, ROWS.replace("rows", "marks") + "/2"));
    }

    /**
     * A resize keeps the marks of the cells that stay, cuts the others, and removes the marks when none stays.
     */
    @Test
    void testResizeKeepsMarks()
    {
        final EditDocument wider = openMarked();
        roundTrip(wider, new LevelEdits(wider.getRoot()).resize(WIDTH + 1, HEIGHT - 1));
        final TileLayer cut = (TileLayer) level(wider).layers().get(0);
        assertEquals(1, cut.getMarks(0, 0));
        assertEquals(0, cut.getMarks(3, 1));
        assertEquals("1 . . . .", row(wider, "/layers/0/marks/0"));
        assertEquals(2, at(wider, "/layers/0/marks").asArray().size());

        final EditDocument gone = openMarked();
        final String text = new String(gone.toBytes(), java.nio.charset.StandardCharsets.UTF_8);
        final EditDocument only = LevelFiles.open(text.replace("\"1 . . .\"", "\". . . .\""));
        roundTrip(only, new LevelEdits(only.getRoot()).resize(WIDTH, HEIGHT - 1));
        assertFalse(((TileLayer) level(only).layers().get(0)).hasMarks());
    }

    /**
     * A resize to the size of the level gives the tests of the size only; a width only changes the width and the
     * rows; an invalid size is refused.
     */
    @Test
    void testResizeSameAndRefused()
    {
        final EditDocument document = LevelFiles.open();
        final LevelEdits edits = new LevelEdits(document.getRoot());
        final OperationGroup same = edits.resize(WIDTH, HEIGHT);
        assertEquals(2, same.size());
        assertOperation(same, 0, Operation.Kind.TEST, "/width");
        assertOperation(same, 1, Operation.Kind.TEST, "/height");

        final OperationGroup narrower = edits.resize(2, HEIGHT);
        assertEquals(5, narrower.size());
        assertOperation(narrower, 2, Operation.Kind.TEST, "/height");
        roundTrip(document, narrower);
        assertEquals(". .", row(document, ROW_2));

        assertThrows(IllegalArgumentException.class, () -> edits.resize(0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> edits.resize(WIDTH, 0));
        assertThrows(IllegalArgumentException.class, () -> edits.resize(Integer.MAX_VALUE, 2));
    }

    /**
     * Layers added below and above the others, removed, moved and renamed, each with the test of the layer or name
     * it relies on, undone and redone.
     */
    @Test
    void testLayers()
    {
        final EditDocument document = LevelFiles.open();
        final OperationGroup water = new LevelEdits(document.getRoot()).addLayer(1, emptyLayer("water", WIDTH));
        assertEquals(LevelEdits.ADD_LAYER, water.getLabel());
        assertOperation(water, 0, Operation.Kind.TEST, NAME_1);
        assertOperation(water, 1, Operation.Kind.ADD, "/layers/1");
        roundTrip(document, water);
        assertEquals(List.of("ground", "water", "things", "markers"), names(document));

        final OperationGroup top = new LevelEdits(document.getRoot()).addLayer(4,
                                                                                new ObjectLayer("top",
                                                                                                List.of(),
                                                                                                List.of()));
        assertOperation(top, 0, Operation.Kind.TEST, "/layers/3/name");
        assertOperation(top, 1, Operation.Kind.ADD, "/layers/-");
        roundTrip(document, top);

        final OperationGroup removed = new LevelEdits(document.getRoot()).removeLayer(2);
        assertOperation(removed, 0, Operation.Kind.TEST, "/layers/2");
        assertOperation(removed, 1, Operation.Kind.REMOVE, "/layers/2");
        roundTrip(document, removed);

        final OperationGroup moved = new LevelEdits(document.getRoot()).moveLayer(0, 2);
        assertOperation(moved, 0, Operation.Kind.TEST, "/layers/0");
        assertEquals("/layers/0", moved.get(1).getFrom().getText());
        assertOperation(moved, 1, Operation.Kind.MOVE, "/layers/2");
        roundTrip(document, moved);
        assertEquals(List.of("water", "markers", "ground", "top"), names(document));

        final OperationGroup renamed = new LevelEdits(document.getRoot()).renameLayer(2, "soil");
        assertOperation(renamed, 1, Operation.Kind.REPLACE, NAME_2);
        roundTrip(document, renamed);
        assertEquals(List.of("water", "markers", "soil", "top"), names(document));
    }

    /**
     * Layers refused before any group: an index outside, a name another layer has, a tile layer of another size,
     * no layer, an empty name.
     */
    @Test
    void testLayersRefused()
    {
        final LevelEdits edits = new LevelEdits(LevelFiles.open().getRoot());
        final LevelLayer things = new ObjectLayer("things", List.of(), List.of());
        final LevelLayer other = new ObjectLayer("other", List.of(), List.of());
        final TileLayer narrow = emptyLayer("narrow", WIDTH - 1);

        assertThrows(IllegalArgumentException.class, () -> edits.addLayer(-1, other));
        assertThrows(IllegalArgumentException.class, () -> edits.addLayer(HEIGHT + 1, other));
        assertThrows(IllegalArgumentException.class, () -> edits.addLayer(0, things));
        assertThrows(IllegalArgumentException.class, () -> edits.addLayer(0, narrow));
        assertThrows(IllegalArgumentException.class, () -> edits.addLayer(0, null));
        assertThrows(IllegalArgumentException.class, () -> edits.removeLayer(HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> edits.moveLayer(0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> edits.moveLayer(HEIGHT, 0));
        assertThrows(IllegalArgumentException.class, () -> edits.renameLayer(0, "things"));
        assertThrows(IllegalArgumentException.class, () -> edits.renameLayer(0, ""));
        assertThrows(IllegalArgumentException.class, () -> edits.renameLayer(0, null));
        assertThrows(IllegalArgumentException.class, () -> edits.renameLayer(-1, "soil"));
    }

    /**
     * The first layer of a level without {@code layers} adds the member after the test of the root; the first layer
     * of an empty {@code layers} after the test of the list.
     */
    @Test
    void testFirstLayer()
    {
        final String header = "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 2, \"height\": 1";
        final LevelLayer things = new ObjectLayer("things", List.of(), List.of());
        final EditDocument bare = LevelFiles.open(header + "}");
        final OperationGroup first = new LevelEdits(bare.getRoot()).addLayer(0, things);
        assertOperation(first, 0, Operation.Kind.TEST, "");
        assertOperation(first, 1, Operation.Kind.ADD, LAYERS);
        roundTrip(bare, first);
        assertEquals(List.of("things"), names(bare));

        final EditDocument empty = LevelFiles.open(header + ", \"layers\": []}");
        final OperationGroup listed = new LevelEdits(empty.getRoot()).addLayer(0, things);
        assertOperation(listed, 0, Operation.Kind.TEST, LAYERS);
        assertOperation(listed, 1, Operation.Kind.ADD, "/layers/-");
        roundTrip(empty, listed);
        assertEquals(List.of("things"), names(empty));
    }

    /**
     * A journal of four gestures replayed on a level changed since: a row painted elsewhere and an object moved skip
     * the groups whose tests fail; the other row and the value apply. On a level whose crate was replaced by another
     * object, the value of the crate is skipped: its index names another object.
     */
    @Test
    void testReplayOnChangedLevel()
    {
        final EditDocument document = LevelFiles.open();
        final Journal journal = new Journal();
        journal.apply(document,
                      new LevelEdits(document.getRoot()).setCells(0, List.of(new LevelEdits.Cell(0, 0, TILE, NONE))));
        journal.apply(document,
                      new LevelEdits(document.getRoot()).setCells(0, List.of(new LevelEdits.Cell(2, 1, TILE, NONE))));
        journal.apply(document, new LevelEdits(document.getRoot()).moveObject(1, 1, 2.5, 1.0));
        journal.apply(document, new LevelEdits(document.getRoot()).setValue(1, 0, "/size", LevelFiles.json("4")));

        final EditDocument changed = LevelFiles.open(LevelFiles.FILE.replace("\"0 1 1 2\"", "\"0 1 1 3\"")
                                                                    .replace("\"x\": 3.5", "\"x\": 3.0"));
        final ReplayResult result = journal.replay(List.of(changed));

        assertEquals(List.of(ReplayResult.Status.SKIPPED,
                             ReplayResult.Status.APPLIED,
                             ReplayResult.Status.SKIPPED,
                             ReplayResult.Status.APPLIED),
                     result.getEntries().stream().map(ReplayResult.Entry::status).toList());
        assertEquals("0 1 1 3", row(changed, ROW_0));
        assertEquals(". 3h 5 .", row(changed, ROW_1));
        assertEquals(3.0, at(changed, "/layers/1/objects/1/x").asDouble());
        assertEquals(4, at(changed, "/layers/1/objects/0/values/size").asInt());

        final String crate = "{\"id\": \"test:crate\", \"x\": 1.0, \"y\": 1.0, \"values\": {\"size\": 2}}";
        final String post = "{\"file\": \"objects/post.json\", \"x\": 0.5, \"y\": 1.0}";
        final EditDocument shifted = LevelFiles.open(LevelFiles.FILE.replace(crate, post));
        final ReplayResult moved = journal.replay(List.of(shifted));
        assertEquals(ReplayResult.Status.SKIPPED, moved.getEntries().get(VALUE_GROUP).status());
    }
}
