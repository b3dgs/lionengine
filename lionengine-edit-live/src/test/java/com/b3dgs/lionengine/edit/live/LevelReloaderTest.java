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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Tests of {@link LevelReloader}: the cells a change sets reach the maps of the game, the objects of the level are
 * built again when their records changed and no other object is touched, a change of size, layers or tilesets is
 * refused with nothing changed, a refused build keeps the objects, and through a {@link LiveEditor} a change reaches
 * the game only at the delivery of the inbox (level-format.md, "In a running game", ADR-0385, REQ-EDIT-004).
 */
final class LevelReloaderTest
{
    /** Index of the tile layer. */
    private static final int GROUND = 0;
    /** Index of the object layer with objects. */
    private static final int THINGS = 1;
    /** Index of the post in its layer. */
    private static final int POST = 1;
    /** A tile that the level does not hold. */
    private static final int TILE = 6;
    /** Horizontal position the post moves to. */
    private static final double MOVED_X = 3.0;

    /**
     * Returns the post of a level.
     *
     * @param level The level.
     * @return The horizontal position of the post.
     */
    private static double postX(Level level)
    {
        return ((ObjectLayer) level.layers().get(THINGS)).objects().get(POST).x();
    }

    /** The document of the level. */
    private final EditDocument document = LevelFiles.open();
    /** The world. */
    private final World world = new World();
    /** The game. */
    private final Game game = new Game(world);

    /**
     * Creates the reloader over the level of the document, its objects built.
     *
     * @return The reloader.
     */
    private LevelReloader create()
    {
        final Level level = LevelFiles.level(document);
        return new LevelReloader(LevelFiles.KEY, level, game.build(level), LevelFiles.PROPERTIES, world, game);
    }

    /**
     * The cells a change sets are given to the game, row by row from the bottom, an erased cell as tile {@code -1};
     * the objects are not built again.
     */
    @Test
    void testCells()
    {
        final LevelReloader reloader = create();
        final long[] objects = reloader.getObjects();
        document.apply(new LevelEdits(document.getRoot()).setCells(GROUND,
                                                                   List.of(new LevelEdits.Cell(3, 2, -1, 0),
                                                                           new LevelEdits.Cell(1, 1, TILE, 0),
                                                                           new LevelEdits.Cell(3, 0, -1, 0))));

        reloader.reload(document);

        assertEquals(List.of("ground 3 0 -1 0", "ground 1 1 6 0", "ground 3 2 -1 0"), game.cells);
        assertEquals(1, game.builds);
        assertArrayEquals(objects, reloader.getObjects());
        assertArrayEquals(objects, game.objects);
        assertSame(reloader.getLevel(), game.level);
        assertEquals(TILE, ((TileLayer) reloader.getLevel().layers().get(GROUND)).getTile(1, 1));

        game.cells.clear();
        reloader.reload(document);
        assertTrue(game.cells.isEmpty());
    }

    /**
     * A moved object builds the objects of the level again: the old ones removed, the new ones alive, another object
     * of the world untouched.
     */
    @Test
    void testObjectsBuiltAgain()
    {
        final long other = world.create();
        world.flush();
        final LevelReloader reloader = create();
        final long[] before = reloader.getObjects();
        document.apply(new LevelEdits(document.getRoot()).moveObject(THINGS, POST, MOVED_X, 1.0));

        reloader.reload(document);

        final long[] after = reloader.getObjects();
        assertEquals(2, game.builds);
        assertEquals(before.length, after.length);
        for (int i = 0; i < before.length; i++)
        {
            assertFalse(world.isAlive(before[i]));
            assertTrue(world.isAlive(after[i]));
        }
        assertTrue(world.isAlive(other));
        assertArrayEquals(after, game.objects);
        assertEquals(MOVED_X, postX(game.level));
        assertTrue(game.cells.isEmpty());
    }

    /**
     * A change of size, of a layer name, of the layers or of a tileset is refused: nothing reaches the game, the level
     * and its objects stay.
     */
    @Test
    void testStructureRefused()
    {
        final LevelReloader reloader = create();
        final Level level = reloader.getLevel();
        final long[] objects = reloader.getObjects();
        final LevelEdits edits = new LevelEdits(document.getRoot());
        final List<OperationGroup> groups = List.of(edits.resize(5, 3),
                                                    edits.renameLayer(GROUND, "floor"),
                                                    edits.removeLayer(2),
                                                    edits.moveLayer(THINGS, 2));
        for (final OperationGroup group : groups)
        {
            document.apply(group);
            final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                                  () -> reloader.reload(document));
            assertEquals(LevelReloader.RELOAD_SCENE + LevelFiles.KEY.path(), refused.getMessage());
            document.undo();
        }
        assertTrue(game.cells.isEmpty());
        assertNull(game.level);
        assertSame(level, reloader.getLevel());
        assertArrayEquals(objects, reloader.getObjects());
        assertTrue(world.isAlive(objects[0]));
    }

    /**
     * A tileset or a shape of the grid changed is refused.
     */
    @Test
    void testTilesetRefused()
    {
        final LevelReloader reloader = create();
        final String text = LevelFiles.FILE.replace("level/tiles.json", "level/other.json");
        final EditDocument changed = LevelFiles.open(text);

        assertThrows(IllegalArgumentException.class, () -> reloader.reload(changed));
        final String grid = "\"height\": 3,"
                            + "\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 16},";
        final EditDocument shaped = LevelFiles.open(LevelFiles.FILE.replace("\"height\": 3,", grid));
        assertThrows(IllegalArgumentException.class, () -> reloader.reload(shaped));
        assertNull(game.level);
    }

    /**
     * The heights of the ground changed are given to the game with the level, the objects not built again.
     */
    @Test
    void testHeights()
    {
        final String grid = "\"height\": 3,"
                            + "\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 16},";
        final EditDocument raised = LevelFiles.open(LevelFiles.FILE.replace("\"height\": 3,", grid));
        final LevelReloader reloader = new LevelReloader(LevelFiles.KEY,
                                                         LevelFiles.level(raised),
                                                         new long[0],
                                                         LevelFiles.PROPERTIES,
                                                         world,
                                                         game);
        raised.apply(new LevelEdits(raised.getRoot()).setHeights(List.of(new LevelEdits.Height(1, 2, 3))));

        reloader.reload(raised);

        assertEquals(24, game.level.heights().getPixels(1, 2));
        assertEquals(0, game.builds);
    }

    /**
     * A build the game refuses, or that returns nothing, keeps the objects built; the next change builds them.
     */
    @Test
    void testBuildRefused()
    {
        final LevelReloader reloader = create();
        final long[] objects = reloader.getObjects();
        document.apply(new LevelEdits(document.getRoot()).moveObject(THINGS, POST, MOVED_X, 1.0));
        game.refuse = true;

        assertThrows(DefinitionException.class, () -> reloader.reload(document));
        assertArrayEquals(objects, reloader.getObjects());
        assertTrue(world.isAlive(objects[0]));
        assertNull(game.level);

        game.refuse = false;
        game.none = true;
        assertThrows(IllegalArgumentException.class, () -> reloader.reload(document));
        assertTrue(world.isAlive(objects[0]));

        game.none = false;
        reloader.reload(document);
        assertFalse(world.isAlive(objects[0]));
        assertEquals(MOVED_X, postX(reloader.getLevel()));
    }

    /**
     * An object of the last build already removed by the game is not removed again.
     */
    @Test
    void testObjectGone()
    {
        final LevelReloader reloader = create();
        final long[] objects = reloader.getObjects();
        world.remove(objects[0]);
        world.flush();
        document.apply(new LevelEdits(document.getRoot()).removeObject(THINGS, 0));

        reloader.reload(document);

        assertEquals(objects.length - 1, reloader.getObjects().length);
        assertFalse(world.isAlive(objects[1]));
    }

    /**
     * The document of another file is left alone.
     */
    @Test
    void testOtherFile()
    {
        final LevelReloader reloader = create();
        final EditDocument other = EditDocument.open(LiveTesting.bytes(LevelFiles.FILE),
                                                     new ResourceKey("levels/other.json"),
                                                     LevelFiles.FORMAT,
                                                     new Resources());

        reloader.reload(other);

        assertNull(game.level);
        assertEquals(1, game.builds);
    }

    /**
     * The arguments are checked; the objects given and returned are copies.
     */
    @Test
    void testArguments()
    {
        final Level level = LevelFiles.level(document);
        final long[] objects = new long[0];
        final ResourceKey key = LevelFiles.KEY;
        assertThrows(IllegalArgumentException.class, () -> new LevelReloader(null, level, objects, null, world, game));
        assertThrows(IllegalArgumentException.class, () -> new LevelReloader(key, null, objects, null, world, game));
        assertThrows(IllegalArgumentException.class, () -> new LevelReloader(key, level, null, null, world, game));
        assertThrows(IllegalArgumentException.class, () -> new LevelReloader(key, level, objects, null, null, game));
        assertThrows(IllegalArgumentException.class, () -> new LevelReloader(key, level, objects, null, world, null));

        final long[] built = game.build(level);
        final LevelReloader reloader = new LevelReloader(key, level, built, null, world, game);
        built[0] = -1L;
        reloader.getObjects()[1] = -1L;
        assertTrue(reloader.getObjects()[0] > 0L);
        assertTrue(reloader.getObjects()[1] > 0L);
    }

    /**
     * Through the editor, a change reaches the game at the delivery of the inbox, before any step; undo takes it back;
     * a refused change is reported.
     */
    @Test
    void testThroughEditor()
    {
        final FakeResourceProvider files = new FakeResourceProvider(false);
        files.put(LevelFiles.KEY, LiveTesting.bytes(LevelFiles.FILE));
        final InboxSpy inbox = new InboxSpy();
        final LiveEditor editor = new LiveEditor(inbox,
                                                 new Resources(files),
                                                 List.of(LevelFiles.FORMAT),
                                                 new SaveStore(new FakeResourceProvider(true)),
                                                 new Log());
        try
        {
            final EditDocument opened = editor.getDocument(LevelFiles.KEY);
            final Level level = LevelFiles.level(opened);
            final LevelReloader reloader = new LevelReloader(LevelFiles.KEY,
                                                             level,
                                                             game.build(level),
                                                             LevelFiles.PROPERTIES,
                                                             world,
                                                             game);
            editor.register(LevelReader.FORMAT, reloader);

            assertTrue(editor.post(LevelFiles.KEY,
                                   new LevelEdits(opened.getRoot()).moveObject(THINGS, POST, MOVED_X, 1.0)));
            assertNull(game.level);
            inbox.deliverAll();
            assertEquals(MOVED_X, postX(game.level));

            assertTrue(editor.postUndo(LevelFiles.KEY));
            inbox.deliverAll();
            assertEquals(postX(level), postX(game.level));

            assertTrue(editor.post(LevelFiles.KEY, new LevelEdits(opened.getRoot()).resize(5, 3)));
            inbox.deliverAll();
            assertEquals(1, editor.getRefusalCount());
            assertEquals(3, editor.getJournalSize());
        }
        finally
        {
            editor.close();
        }
    }

    /**
     * A game for the tests: records the cells set and the level given, builds one object of the world per object of
     * the level.
     */
    private static final class Game implements LevelGame
    {
        /** The cells set, as {@code layer tx ty tile orientation}. */
        private final List<String> cells = new ArrayList<>();
        /** The world. */
        private final World world;
        /** The number of builds. */
        private int builds;
        /** {@code true} to refuse the builds. */
        private boolean refuse;
        /** {@code true} to return no IDs. */
        private boolean none;
        /** The level given, {@code null} before. */
        private Level level;
        /** The IDs given, {@code null} before. */
        private long[] objects;

        /**
         * Creates the game.
         *
         * @param world The world.
         */
        Game(World world)
        {
            this.world = world;
        }

        @Override
        public void setCell(String layer, int tx, int ty, int tile, int orientation)
        {
            cells.add(layer + " " + tx + " " + ty + " " + tile + " " + orientation);
        }

        @Override
        public long[] build(Level built)
        {
            if (refuse)
            {
                throw new DefinitionException("Refused", "test:crate", "size");
            }
            long[] ids = null;
            if (!none)
            {
                builds++;
                final List<Long> list = new ArrayList<>();
                for (final LevelLayer layer : built.layers())
                {
                    if (layer instanceof final ObjectLayer objectLayer)
                    {
                        for (int i = 0; i < objectLayer.objects().size(); i++)
                        {
                            list.add(Long.valueOf(world.create()));
                        }
                    }
                }
                world.flush();
                ids = new long[list.size()];
                for (int i = 0; i < ids.length; i++)
                {
                    ids[i] = list.get(i).longValue();
                }
            }
            return ids;
        }

        @Override
        public void setLevel(Level shown, long[] ids)
        {
            level = shown;
            objects = ids;
        }
    }
}
