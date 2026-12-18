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

import static com.b3dgs.lionengine.edit.live.LevelFiles.assertOperation;
import static com.b3dgs.lionengine.edit.live.LevelFiles.at;
import static com.b3dgs.lionengine.edit.live.LevelFiles.level;
import static com.b3dgs.lionengine.edit.live.LevelFiles.roundTrip;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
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

/**
 * Tests of the groups of the marks, the entries, the checkpoints and the exits of a level document (REQ-EDIT-015,
 * ADR-0436): each added, changed and removed, undone to the same bytes and redone; a used entry name or checkpoint
 * order refused; every other gesture keeping the entries, the checkpoints, the exits and the marks of the level (a
 * regression: they must never be dropped by an edit); the live reloader giving the changed marks and markers to the
 * game.
 */
final class LevelPlaceEditsTest
{
    /** A level with marks, entries, a checkpoint and an exit. */
    static final String FILE = """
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
        final EditDocument document = LevelFiles.open(FILE);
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
        final EditDocument document = LevelFiles.open(FILE);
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

        final EditDocument marked = LevelFiles.open(FILE);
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
        final LevelEdits edits = edits(LevelFiles.open(FILE));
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
        final EditDocument document = LevelFiles.open(FILE);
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
        final EditDocument document = LevelFiles.open(FILE);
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
        final EditDocument document = LevelFiles.open(FILE);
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
     * Regression: every gesture of the objects, the shapes, the cells, the size and the layers keeps the entries, the
     * checkpoints, the exits and the marks of the level.
     */
    @Test
    void testOtherGesturesKeepMarkers()
    {
        final EditDocument document = LevelFiles.open(FILE);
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
            final EditDocument copy = LevelFiles.open(FILE);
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
        final EditDocument resized = LevelFiles.open(FILE);
        resized.apply(edits(resized).resize(5, 4));
        assertMarkersKept(resized);
    }

    /**
     * The live reloader gives the changed marks to the game, cell by cell, and a checkpoint added with the level; a
     * layer that gains its first marks is refused, nothing changed.
     */
    @Test
    void testReloader()
    {
        final EditDocument document = LevelFiles.open(FILE);
        final World world = new World();
        final Marks game = new Marks();
        final LevelReloader reloader = new LevelReloader(LevelFiles.KEY,
                                                         level(document),
                                                         new long[0],
                                                         null,
                                                         world,
                                                         game);
        document.apply(edits(document).setMarks(GROUND,
                                                List.of(new LevelEdits.Mark(1, 0, 0), new LevelEdits.Mark(2, 2, MASK))));
        final LevelCheckpoint added = new LevelCheckpoint("end", new LevelArea(0.0, 0.0, 1.0, 1.0), 0.5, 0.5, 2);
        document.apply(edits(document).addCheckpoint(MARKERS, added));

        reloader.reload(document);

        assertEquals(List.of("ground 1 0 0", "ground 2 2 5"), game.marks);
        assertEquals(added, ((ObjectLayer) game.level.layers().get(MARKERS)).checkpoints().get(0));
        assertEquals(1, ((ObjectLayer) game.level.layers().get(THINGS)).exits().size());

        final EditDocument plain = LevelFiles.open();
        final LevelReloader other = new LevelReloader(LevelFiles.KEY,
                                                      level(plain),
                                                      new long[0],
                                                      LevelFiles.PROPERTIES,
                                                      world,
                                                      game);
        plain.apply(edits(plain).setMarks(GROUND, List.of(new LevelEdits.Mark(0, 0, 1))));
        assertThrows(IllegalArgumentException.class, () -> other.reload(plain));
        assertFalse(((TileLayer) other.getLevel().layers().get(GROUND)).hasMarks());

        final long[] none = new long[0];
        assertArrayEquals(none, reloader.getObjects());
    }

    /**
     * A game that records the marks set.
     */
    private static final class Marks implements LevelGame
    {
        /** The marks set, as {@code layer tx ty marks}. */
        private final List<String> marks = new ArrayList<>();
        /** The level given. */
        private Level level;

        /**
         * Creates the game.
         */
        Marks()
        {
            super();
        }

        @Override
        public void setCell(String layer, int tx, int ty, int tile, int orientation)
        {
            // No cell changes in these tests.
        }

        @Override
        public void setMarks(String layer, int tx, int ty, int mask)
        {
            marks.add(layer + " " + tx + " " + ty + " " + mask);
        }

        @Override
        public long[] build(Level built)
        {
            return new long[0];
        }

        @Override
        public void setLevel(Level shown, long[] objects)
        {
            level = shown;
        }
    }
}
