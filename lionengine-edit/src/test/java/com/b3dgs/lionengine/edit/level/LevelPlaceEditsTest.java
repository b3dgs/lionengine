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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileHeights;

/**
 * Tests of the groups of the marks, the entries, the checkpoints and the exits of a level document (REQ-EDIT-015,
 * ADR-0436): each added, changed and removed, undone to the same bytes and redone; a used entry name or checkpoint
 * order refused; every other gesture keeping the entries, the checkpoints, the exits and the marks of the level (a
 * regression: they must never be dropped by an edit); the live reloader giving the changed marks and markers to the
 * game.
 */
final class LevelPlaceEditsTest
{
    /** Index of the tile layer. */
    private static final int GROUND = 0;
    /** Index of the object layer with the markers. */
    private static final int THINGS = 1;
    /** Index of the empty object layer. */
    private static final int MARKERS = 2;
    /** The marks of the ground. */
    private static final String MARKS = "/layers/0/marks";
    /** A mark mask. */
    private static final int MASK = 5;

    /**
     * Returns the object layer of a document.
     *
     * @param document The document.
     * @param layer The index of the layer.
     * @return The layer.
     */
    private static ObjectLayer objects(EditDocument document, int layer)
    {
        return (ObjectLayer) level(document).layers().get(layer);
    }

    /**
     * Returns the tile layer of a document.
     *
     * @param document The document.
     * @return The ground.
     */
    private static TileLayer ground(EditDocument document)
    {
        return (TileLayer) level(document).layers().get(GROUND);
    }

    /**
     * Returns the groups of a document.
     *
     * @param document The document.
     * @return The groups.
     */
    private static LevelEdits edits(EditDocument document)
    {
        return new LevelEdits(document.getRoot());
    }

    /**
     * Asserts that a document keeps the markers of the file.
     *
     * @param document The document after a gesture.
     */
    private static void assertMarkersKept(EditDocument document)
    {
        final ObjectLayer things = objects(document, THINGS);
        assertEquals(2, things.entries().size());
        assertEquals(1, things.checkpoints().size());
        assertEquals(1, things.exits().size());
        assertEquals(1, ground(document).getMarks(1, 0));
    }

    /**
     * Marks of a row changed: the test and the replace of that row only; the cells kept.
     */
    @Test
    void testSetMarks()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final OperationGroup group = edits(document).setMarks(GROUND,
                                                              List.of(new LevelEdits.Mark(2, 1, MASK),
                                                                      new LevelEdits.Mark(3, 1, 0)));
        assertEquals(LevelEdits.SET_MARKS, group.getLabel());
        assertEquals(2, group.size());
        assertOperation(group, 0, Operation.Kind.TEST, MARKS + "/1");
        assertOperation(group, 1, Operation.Kind.REPLACE, MARKS + "/1");

        roundTrip(document, group);

        assertEquals(MASK, ground(document).getMarks(2, 1));
        assertEquals(1, ground(document).getMarks(1, 0));
        assertEquals(3, ground(document).getTile(1, 1));
    }

    /**
     * Cells and marks set in one group, as a block put with its marks; without marks, the cells alone; refused marks.
     */
    @Test
    void testCellsAndMarks()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final OperationGroup group = edits(document).setCells(GROUND,
                                                              List.of(new LevelEdits.Cell(2, 1, 1, 0)),
                                                              List.of(new LevelEdits.Mark(2, 1, MASK)));
        assertEquals(LevelEdits.SET_CELLS_AND_MARKS, group.getLabel());
        assertEquals(4, group.size());
        assertOperation(group, 3, Operation.Kind.REPLACE, MARKS + "/1");
        roundTrip(document, group);
        assertEquals(1, ground(document).getTile(2, 1));
        assertEquals(MASK, ground(document).getMarks(2, 1));

        final OperationGroup cells = edits(document).setCells(GROUND,
                                                              List.of(new LevelEdits.Cell(0, 0, 2, 0)),
                                                              List.of());
        assertEquals(LevelEdits.SET_CELLS_AND_MARKS, cells.getLabel());
        assertEquals(2, cells.size());
        final LevelEdits latest = edits(document);
        final List<LevelEdits.Cell> one = List.of(new LevelEdits.Cell(0, 0, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> latest.setCells(GROUND, one, null));
        assertThrows(IllegalArgumentException.class, () -> latest.setCells(THINGS, one, List.of()));
    }

    /**
     * The first mark of a layer adds its member; the last removed removes it; marks that change nothing give tests.
     */
    @Test
    void testMarksMember()
    {
        final EditDocument document = LevelFiles.open();
        final OperationGroup first = edits(document).setMarks(GROUND, List.of(new LevelEdits.Mark(0, 0, MASK)));
        assertOperation(first, 0, Operation.Kind.TEST, "/layers/0/name");
        assertOperation(first, 1, Operation.Kind.ADD, MARKS);
        roundTrip(document, first);
        assertEquals(MASK, ground(document).getMarks(0, 0));

        final OperationGroup last = edits(document).setMarks(GROUND, List.of(new LevelEdits.Mark(0, 0, 0)));
        assertOperation(last, 0, Operation.Kind.TEST, MARKS);
        assertOperation(last, 1, Operation.Kind.REMOVE, MARKS);
        roundTrip(document, last);
        assertFalse(ground(document).hasMarks());
        assertNull(at(document, MARKS));

        final OperationGroup none = edits(document).setMarks(GROUND, List.of(new LevelEdits.Mark(0, 0, 0)));
        assertEquals(1, none.size());
        assertOperation(none, 0, Operation.Kind.TEST, "/layers/0/name");

        final EditDocument marked = LevelFiles.open(LevelFiles.MARKED_FILE);
        final OperationGroup same = edits(marked).setMarks(GROUND, List.of(new LevelEdits.Mark(1, 0, 1)));
        assertEquals(1, same.size());
        assertOperation(same, 0, Operation.Kind.TEST, MARKS + "/0");
    }

    /**
     * Marks refused: not a tile layer, none, {@code null}, outside the layer.
     */
    @Test
    void testMarksRefused()
    {
        final LevelEdits edits = edits(LevelFiles.open(LevelFiles.MARKED_FILE));
        final List<LevelEdits.Mark> one = List.of(new LevelEdits.Mark(0, 0, 1));
        final List<LevelEdits.Mark> none = List.of();
        final List<LevelEdits.Mark> outside = List.of(new LevelEdits.Mark(4, 0, 1));
        final List<LevelEdits.Mark> below = List.of(new LevelEdits.Mark(0, -1, 1));
        final List<LevelEdits.Mark> nothing = new ArrayList<>();
        nothing.add(null);
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(THINGS, one));
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(GROUND, none));
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(GROUND, null));
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(GROUND, outside));
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(GROUND, below));
        assertThrows(IllegalArgumentException.class, () -> edits.setMarks(GROUND, nothing));
    }

    /**
     * An entry added to a layer without entries adds the list; moved; renamed; removed with the list; a used name
     * refused.
     */
    @Test
    void testEntries()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final OperationGroup added = edits(document).addEntry(MARKERS, new LevelEntry("top", 1.0, 2.0));
        assertEquals(LevelEdits.ADD_ENTRY, added.getLabel());
        assertOperation(added, 0, Operation.Kind.TEST, "/layers/2");
        assertOperation(added, 1, Operation.Kind.ADD, "/layers/2/entries");
        roundTrip(document, added);
        assertEquals(List.of(new LevelEntry("top", 1.0, 2.0)), objects(document, MARKERS).entries());

        final OperationGroup second = edits(document).addEntry(MARKERS, new LevelEntry("low", 1.0, 0.0));
        assertOperation(second, 0, Operation.Kind.TEST, "/layers/2/name");
        assertOperation(second, 1, Operation.Kind.ADD, "/layers/2/entries/-");
        roundTrip(document, second);

        final OperationGroup moved = edits(document).setEntry(MARKERS, 1, new LevelEntry("low", 2.0, 0.5));
        assertEquals(LevelEdits.SET_ENTRY, moved.getLabel());
        assertOperation(moved, 1, Operation.Kind.REPLACE, "/layers/2/entries/1");
        roundTrip(document, moved);
        assertEquals(new LevelEntry("low", 2.0, 0.5), objects(document, MARKERS).entries().get(1));

        final OperationGroup same = edits(document).setEntry(MARKERS, 1, new LevelEntry("low", 2.0, 0.5));
        assertEquals(1, same.size());

        final LevelEdits edits = edits(document);
        final LevelEntry used = new LevelEntry("door", 0.0, 0.0);
        final LevelEntry top = new LevelEntry("top", 0.0, 0.0);
        assertThrows(IllegalArgumentException.class, () -> edits.addEntry(MARKERS, used));
        assertThrows(IllegalArgumentException.class, () -> edits.setEntry(MARKERS, 1, top));
        assertThrows(IllegalArgumentException.class, () -> edits.setEntry(MARKERS, 2, top));
        assertThrows(IllegalArgumentException.class, () -> edits.addEntry(GROUND, top));
        assertThrows(IllegalArgumentException.class, () -> edits.addEntry(MARKERS, null));

        roundTrip(document, edits(document).removeEntry(MARKERS, 0));
        final OperationGroup last = edits(document).removeEntry(MARKERS, 0);
        assertEquals(LevelEdits.REMOVE_ENTRY, last.getLabel());
        assertOperation(last, 1, Operation.Kind.REMOVE, "/layers/2/entries");
        roundTrip(document, last);
        assertTrue(objects(document, MARKERS).entries().isEmpty());
        assertNull(at(document, "/layers/2/entries"));
        assertMarkersKept(document);
    }

    /**
     * A checkpoint added, changed and removed; a used order refused.
     */
    @Test
    void testCheckpoints()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final LevelCheckpoint top = new LevelCheckpoint("top", new LevelArea(0.0, 2.0, 2.0, 1.0), 0.5, 2.0, 2);
        final OperationGroup added = edits(document).addCheckpoint(THINGS, top);
        assertEquals(LevelEdits.ADD_CHECKPOINT, added.getLabel());
        assertOperation(added, 1, Operation.Kind.ADD, "/layers/1/checkpoints/-");
        roundTrip(document, added);
        assertEquals(top, objects(document, THINGS).checkpoints().get(1));

        final LevelCheckpoint moved = new LevelCheckpoint("top", new LevelArea(1.0, 2.0, 2.0, 1.0), 1.5, 2.0, 3);
        final OperationGroup set = edits(document).setCheckpoint(THINGS, 1, moved);
        assertEquals(LevelEdits.SET_CHECKPOINT, set.getLabel());
        roundTrip(document, set);
        assertEquals(moved, objects(document, THINGS).checkpoints().get(1));
        assertEquals(1, edits(document).setCheckpoint(THINGS, 1, moved).size());

        final LevelEdits edits = edits(document);
        final LevelCheckpoint usedOrder = new LevelCheckpoint("other", new LevelArea(0.0, 0.0, 1.0, 1.0), 0, 0, 1);
        assertThrows(IllegalArgumentException.class, () -> edits.addCheckpoint(MARKERS, usedOrder));
        assertThrows(IllegalArgumentException.class, () -> edits.setCheckpoint(THINGS, 1, usedOrder));
        assertThrows(IllegalArgumentException.class, () -> edits.setCheckpoint(THINGS, 5, moved));
        assertThrows(IllegalArgumentException.class, () -> edits.addCheckpoint(THINGS, null));

        final OperationGroup removed = edits(document).removeCheckpoint(THINGS, 1);
        assertEquals(LevelEdits.REMOVE_CHECKPOINT, removed.getLabel());
        assertOperation(removed, 1, Operation.Kind.REMOVE, "/layers/1/checkpoints/1");
        roundTrip(document, removed);
        assertEquals(1, objects(document, THINGS).checkpoints().size());
        final LevelEdits latest = edits(document);
        assertThrows(IllegalArgumentException.class, () -> latest.removeCheckpoint(THINGS, 1));
    }

    /**
     * An exit added, changed (its target and transition) and removed with its list.
     */
    @Test
    void testExits()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final LevelExit exit = new LevelExit("up",
                                             new LevelArea(0.0, 2.0, 1.0, 1.0),
                                             new ResourceKey("levels/sky.json"),
                                             "start",
                                             Transition.CUT);
        final OperationGroup added = edits(document).addExit(MARKERS, exit);
        assertEquals(LevelEdits.ADD_EXIT, added.getLabel());
        assertOperation(added, 1, Operation.Kind.ADD, "/layers/2/exits");
        roundTrip(document, added);
        assertEquals(List.of(exit), objects(document, MARKERS).exits());

        final LevelExit changed = new LevelExit("up",
                                                new LevelArea(0.0, 2.0, 1.0, 1.0),
                                                new ResourceKey("levels/cave.json"),
                                                "door",
                                                Transition.SEAMLESS);
        final OperationGroup set = edits(document).setExit(MARKERS, 0, changed);
        assertEquals(LevelEdits.SET_EXIT, set.getLabel());
        roundTrip(document, set);
        assertEquals(changed, objects(document, MARKERS).exits().get(0));
        assertEquals(1, edits(document).setExit(MARKERS, 0, changed).size());
        final LevelEdits current = edits(document);
        assertThrows(IllegalArgumentException.class, () -> current.setExit(MARKERS, 1, changed));
        assertThrows(IllegalArgumentException.class, () -> current.addExit(MARKERS, null));

        final OperationGroup removed = edits(document).removeExit(MARKERS, 0);
        assertEquals(LevelEdits.REMOVE_EXIT, removed.getLabel());
        roundTrip(document, removed);
        assertTrue(objects(document, MARKERS).exits().isEmpty());
        final LevelEdits latest = edits(document);
        assertThrows(IllegalArgumentException.class, () -> latest.removeExit(MARKERS, 0));
        assertMarkersKept(document);
    }

    /**
     * A marker set to the one the file already holds gives its test only, even when the file writes it otherwise than
     * the writer of the level: a whole number for a real, the members in another order.
     */
    @Test
    void testSameWrittenOtherwise()
    {
        final String text = LevelFiles.MARKED_FILE.replace("{\"name\": \"door\", \"point\": [3.0, 1.0]}",
                                                           "{\"point\": [3, 1], \"name\": \"door\"}")
                                                  .replace("\"restart\": [1.5, 1.0]", "\"restart\": [1.5, 1]");
        assertNotEquals(LevelFiles.MARKED_FILE, text);
        final EditDocument document = LevelFiles.open(text);
        final ObjectLayer things = objects(document, THINGS);
        final OperationGroup entry = edits(document).setEntry(THINGS, 1, things.entries().get(1));
        assertEquals(1, entry.size());
        assertOperation(entry, 0, Operation.Kind.TEST, "/layers/1/entries/1");
        assertEquals(1, edits(document).setCheckpoint(THINGS, 0, things.checkpoints().get(0)).size());
        assertEquals(1, edits(document).setExit(THINGS, 0, things.exits().get(0)).size());
    }

    /**
     * Regression: every gesture of the objects, the shapes, the cells, the size and the layers keeps the entries, the
     * checkpoints, the exits and the marks of the level.
     */
    @Test
    void testOtherGesturesKeepMarkers()
    {
        final EditDocument document = LevelFiles.open(LevelFiles.MARKED_FILE);
        final List<OperationGroup> groups = new ArrayList<>();
        groups.add(edits(document).setCells(GROUND, List.of(new LevelEdits.Cell(1, 0, 3, 0))));
        groups.add(edits(document).moveObject(THINGS, 0, 2.0, 1.0));
        groups.add(edits(document).addObject(THINGS, new LevelObject(new ResourceKey("o.json"), null, null, 0, 0, null)));
        groups.add(edits(document).removeObject(THINGS, 0));
        groups.add(edits(document).moveShape(THINGS, 0, 1.0, 0.0));
        groups.add(edits(document).addShape(THINGS, new LevelShape("p", LevelShape.Kind.POINT, List.of(1.0, 1.0))));
        groups.add(edits(document).renameLayer(THINGS, "stuff"));
        groups.add(edits(document).moveLayer(MARKERS, THINGS));
        for (final OperationGroup group : groups)
        {
            final EditDocument copy = LevelFiles.open(LevelFiles.MARKED_FILE);
            copy.apply(group);
            final Level level = level(copy);
            int entries = 0;
            for (int i = 0; i < level.layers().size(); i++)
            {
                if (level.layers().get(i) instanceof final ObjectLayer layer)
                {
                    entries += layer.entries().size() + layer.checkpoints().size() + layer.exits().size();
                }
            }
            assertEquals(4, entries, group.getLabel());
            assertEquals(1, ground(copy).getMarks(1, 0), group.getLabel());
        }
        final EditDocument resized = LevelFiles.open(LevelFiles.MARKED_FILE);
        resized.apply(edits(resized).resize(5, 4));
        assertMarkersKept(resized);
    }

    /**
     * The heights of the ground: the member added with the first one, of steps of half a cell, the rows touched
     * replaced, cut and filled by a resize, a gesture that changes nothing of tests only; each undone byte for byte.
     */
    @Test
    void testHeights()
    {
        final String grid = "\"height\": 3,"
                            + "\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 64, \"cellHeight\": 32},";
        final EditDocument document = LevelFiles.open(LevelFiles.FILE.replace("\"height\": 3,", grid));
        final LevelEdits.Height flat = new LevelEdits.Height(1, 0, 0);
        assertEquals(1, edits(document).setHeights(List.of(flat)).getOperations().size());

        roundTrip(document, edits(document).setHeights(List.of(new LevelEdits.Height(3, 2, 4), flat)));
        final int[] corner = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4};
        assertEquals(new TileHeights(4, 3, 16, corner), level(document).heights());

        final OperationGroup second = edits(document).setHeights(List.of(new LevelEdits.Height(0, 1, 2), flat));
        assertEquals(3, second.getOperations().size());
        roundTrip(document, second);
        assertEquals("2 . . .", at(document, "/heights/rows/1").asString());

        roundTrip(document, edits(document).resize(5, 2));
        assertEquals(new TileHeights(5, 2, 16, new int[] {0, 0, 0, 0, 0, 2, 0, 0, 0, 0}), level(document).heights());

        roundTrip(document, edits(document).setHeights(List.of(new LevelEdits.Height(0, 1, 0))));
        assertEquals(new TileHeights(5, 2, 16, new int[10]), level(document).heights());
    }

    /**
     * Heights on a square grid, without cell, outside the level or negative are refused.
     */
    @Test
    void testHeightsRefused()
    {
        final LevelEdits square = edits(LevelFiles.open());
        final List<LevelEdits.Height> cells = List.of(new LevelEdits.Height(0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> square.setHeights(cells));
        final String grid = "\"height\": 3,"
                            + "\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 64, \"cellHeight\": 32},";
        final LevelEdits edits = edits(LevelFiles.open(LevelFiles.FILE.replace("\"height\": 3,", grid)));
        final List<LevelEdits.Height> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> edits.setHeights(null));
        assertThrows(IllegalArgumentException.class, () -> edits.setHeights(none));
        for (final LevelEdits.Height cell : List.of(new LevelEdits.Height(-1, 0, 1),
                                                    new LevelEdits.Height(4, 0, 1),
                                                    new LevelEdits.Height(0, -1, 1),
                                                    new LevelEdits.Height(0, 3, 1),
                                                    new LevelEdits.Height(0, 0, -1)))
        {
            final List<LevelEdits.Height> refused = List.of(cell);
            assertThrows(IllegalArgumentException.class, () -> edits.setHeights(refused));
        }
    }

    /**
     * On an isometric grid, a wider level moves its cells up on the image: every object, shape, entry, checkpoint and
     * exit moves with them, sideways never; another height moves nothing (REQ-MAP-028).
     */
    @Test
    void testResizeIsometric()
    {
        final String grid = "\"height\": 3,"
                            + "\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 64, \"cellHeight\": 32},";
        for (final String file : List.of(LevelFiles.FILE, LevelFiles.MARKED_FILE))
        {
            final EditDocument document = LevelFiles.open(file.replace("\"height\": 3,", grid));
            final ObjectLayer before = objects(document, THINGS);

            roundTrip(document, edits(document).resize(6, 3));

            final ObjectLayer after = objects(document, THINGS);
            for (int i = 0; i < before.objects().size(); i++)
            {
                assertEquals(before.objects().get(i).x(), after.objects().get(i).x());
                assertEquals(before.objects().get(i).y() + 0.5, after.objects().get(i).y());
            }
            for (int i = 0; i < before.shapes().size(); i++)
            {
                assertEquals(ShapeMoves.translate(before.shapes().get(i), 0.0, 0.5), after.shapes().get(i));
            }
            for (int i = 0; i < before.entries().size(); i++)
            {
                assertEquals(before.entries().get(i).y() + 0.5, after.entries().get(i).y());
            }
            for (int i = 0; i < before.checkpoints().size(); i++)
            {
                assertEquals(before.checkpoints().get(i).area().y() + 0.5, after.checkpoints().get(i).area().y());
                assertEquals(before.checkpoints().get(i).restartY() + 0.5, after.checkpoints().get(i).restartY());
                assertEquals(before.exits().get(i).area().y() + 0.5, after.exits().get(i).area().y());
            }

            roundTrip(document, edits(document).resize(6, 2));
            assertEquals(after, objects(document, THINGS));
        }
    }
}
