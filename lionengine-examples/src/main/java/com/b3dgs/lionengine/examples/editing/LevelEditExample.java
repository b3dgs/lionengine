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
package com.b3dgs.lionengine.examples.editing;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LevelReloader;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * A level followed by a running game while its in-game editor changes it (REQ-EDIT-004, ADR-0335 decision 2,
 * ADR-0385, decisions 25 and 26 of the level format).
 *
 * <p>
 * The game loads the level {@value #LEVEL_PATH}: a yard of 8 by 4 tiles over the tileset of the hills, and two crates
 * of an object file. It creates the tile map of the level ({@link com.b3dgs.lionengine.level.LevelMaps}), builds the
 * objects with the builder of {@code composition} ({@link com.b3dgs.lionengine.composition.LevelObjects}), and creates
 * a player that is not part of the level. In a development build it creates a {@link LiveEditor} with the inbox of
 * its loop and the edit format of the level files, and registers a {@link LevelReloader} over the level, the IDs of its
 * objects, its world and the game as {@link com.b3dgs.lionengine.edit.live.LevelGame}: the game sets a cell in its
 * map, builds the objects of a level with its builder, and lists the objects of the level for the interface of the
 * editor ({@link com.b3dgs.lionengine.edit.live.LiveObjects#setLevel(ResourceKey, List)}).
 * </p>
 *
 * <p>
 * After step {@value #CHANGE_STEP} the runtime thread builds two groups over the level document
 * ({@link com.b3dgs.lionengine.edit.live.LevelEdits}): the first crate moved to {@value #MOVED_X} m, and the cell
 * ({@value #CELL_X}, {@value #CELL_Y}) set to tile {@value #TILE}; a worker thread posts them, as a tool would
 * ({@link LevelEditTool}). They are not applied during a step: at the start of the next iteration, before step
 * {@value #CHANGE_STEP} + 1, each one is applied to the document, checked by the level reader, and given to the
 * reloader. The move removes the objects of the level and builds them again at their new positions; the cell is set
 * in the map without building the objects again. The player is not
 * touched. Closing the editor writes the journal of the run to the storage; the game's files are never written.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelEditExample
{
    /** The path of the level file, in the resources of the example. */
    public static final String LEVEL_PATH = "editing/level/yard.json";
    /** The key of the level file. */
    public static final ResourceKey LEVEL = new ResourceKey(LEVEL_PATH);
    /** The key of the object file of the crates. */
    public static final ResourceKey CRATE = new ResourceKey("composition/level/crate.json");
    /** The name of the tile layer. */
    public static final String GROUND = "ground";
    /** Step after which the groups are posted, from 1. */
    public static final int CHANGE_STEP = 10;
    /** Steps run. */
    public static final int STEPS = 20;
    /** Horizontal position of the first crate in the level file, in meters. */
    public static final double CRATE_X = 2.5;
    /** Vertical position of the crates, in meters. */
    public static final double CRATE_Y = 2.5;
    /** Horizontal position the first crate is moved to, in meters. */
    public static final double MOVED_X = 4.5;
    /** Horizontal coordinate of the cell set. */
    public static final int CELL_X = 3;
    /** Vertical coordinate of the cell set, from the bottom. */
    public static final int CELL_Y = 2;
    /** The tile the cell is set to. */
    public static final int TILE = 2;

    /** Root of the keys: the package of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Private constructor.
     */
    private LevelEditExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the game: the files of the examples, over the class path.
     *
     * @return The resources, read only.
     */
    public static Resources resources()
    {
        return Files.resources();
    }

    /**
     * Loads the yard with the loader of the levels and returns the position of its first crate.
     *
     * @param game The resources of the game.
     * @return The horizontal position of the first crate, in meters.
     */
    static double firstCrateX(Resources game)
    {
        final Level level = new LevelLoader(game).load(LEVEL);
        return level.getObjects().get(0).x();
    }

    /**
     * Runs the game with its editor for {@value #STEPS} steps, the groups posted after step {@value #CHANGE_STEP},
     * then closes the editor and the game.
     *
     * @param textures The textures of the render backend, for the tileset image.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Result run(TextureStore textures, ResourceProvider storage, Log log)
    {
        final Resources resources = resources();
        try (LevelEditGame game = new LevelEditGame(resources, textures))
        {
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.getClock(), log, game, game);
            final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                     loop.getInbox(),
                                                     resources,
                                                     List.of(game.getFormat()),
                                                     new SaveStore(storage),
                                                     log);
            editor.register(LevelReader.FORMAT, game.getReloader());
            game.setEditor(editor);
            final long[] built = game.getObjects();
            loop.iterate();
            while (game.getSteps() < STEPS)
            {
                if (game.getSteps() == CHANGE_STEP)
                {
                    LevelEditTool.post(editor);
                }
                game.getClock().advance(LoopConfig.DEFAULT.stepNanos());
                loop.iterate();
            }
            final String document = new String(editor.getDocument(LEVEL).toBytes(), StandardCharsets.UTF_8);
            final int refusals = editor.getRefusalCount();
            editor.close();
            return new Result(game.getMovedAt(),
                              game.getCrateX(),
                              built[0] != game.getObjects()[0],
                              game.isPlayerKept(),
                              game.getTile(CELL_X, CELL_Y),
                              refusals,
                              document);
        }
    }

    /**
     * What the game saw.
     *
     * @param movedAt The first step at which the first crate of the level was at {@link #MOVED_X}, {@code 0} if
     *            none.
     * @param crateX The horizontal position of the first crate of the level at the end, in meters.
     * @param rebuilt {@code true} if the objects of the level were built again.
     * @param playerKept {@code true} if the player, not part of the level, kept its ID and its position.
     * @param tile The tile of the cell ({@link #CELL_X}, {@link #CELL_Y}) of the map at the end, {@code -1} if empty.
     * @param refusals The refusals of the editor.
     * @param document The level file as the editor holds it, in its canonical form.
     * @since 11.0.0
     */
    public record Result(int movedAt,
                         double crateX,
                         boolean rebuilt,
                         boolean playerKept,
                         int tile,
                         int refusals,
                         String document)
    {
        // Value type of the example.
    }

    /**
     * The resources of the example.
     */
    private static final class Files
    {
        /**
         * Returns the resources of the game.
         *
         * @return The resources: the files of the examples, over the class path.
         */
        static Resources resources()
        {
            return new Resources(new ClassPathProvider(LevelEditExample.class.getClassLoader(), ROOT));
        }

        /**
         * Private constructor.
         */
        private Files()
        {
            throw new UnsupportedOperationException();
        }
    }
}
