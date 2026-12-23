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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.LevelData;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.LevelMarker;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The view of a level file in the desktop editor, headless (level-format.md "The level view", decisions 19 to 21,
 * REQ-EDIT-006, REQ-EDIT-012, ADR-0387).
 *
 * <p>
 * The extension of a game gives the editor what the view of its levels needs: the scale of the game,
 * {@value #PIXELS_PER_METER} pixels per meter (the cells of 32 pixels of the meadow tileset on tiles of one meter),
 * the schema of its level properties, its object kinds with the schemas of their values, and the sprites it draws its
 * objects with: the walk of the sheet {@value #SHEET} for the object file {@value #CRATE}
 * ({@link EditorRegistry#addObjectSprite(ResourceKey, ResourceKey, String)}), its {@value #COIN_ANIMATION} for the
 * object kind {@value #COIN} ({@link LevelData#addSprite(String, ResourceKey, String)}). The editor opens the
 * project folder in a {@link Workspace}, opens the level file {@value #LEVEL} as a document, and runs a view of the
 * engine ({@link EngineView}) whose scene is the {@link LevelPreview} of the document over the resources of the file
 * ({@link Workspace#getResources(File)}): the backgrounds of the level, its tile map, the crate built from its file in
 * a world of the view as the game builds it with the sprite of its file, the coins never created (their factory is
 * game code) but drawn with the sprite of their kind, the dust of the emitter, and the outline of the box of the crate.
 * The view is paused and run one step at a time, each step followed by a frame, as the step button of the level tab
 * does: the animated sprites play, no system of the world runs. After step {@value #PAINT_STEP} a group paints the
 * cell ({@value #COLUMN}, 0) with the tile {@value #TILE} ({@link LevelEdits#setCells(int, List)}): the workspace
 * checks it with the level reader of the engine, then the view sets the cell in its map, the same map, and the next
 * frame shows it. After step {@value #REMOVE_STEP} a group removes the crate: the view removes it from its world and
 * the next frame draws it no more. The file on the disk is not written: saving is the user's choice.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelPreviewExample
{
    /** Path of the level file in the project folder, which is its resource root. */
    public static final String LEVEL = "level/meadow.json";
    /** Path of the object file of the crate, the first object of the level. */
    public static final String CRATE = "editor/objects/crate.json";
    /** Path of the sheet of the sprites. */
    public static final String SHEET = "hero.json";
    /** The object kind of the coins. */
    public static final String COIN = "examples:coin";
    /** Name of the animation of the sheet the coins are drawn with. */
    public static final String COIN_ANIMATION = "attack";
    /** The scale of the game, in pixels per meter. */
    public static final double PIXELS_PER_METER = 32.0;
    /** Index of the tile layer of the level. */
    public static final int GROUND = 0;
    /** Index of the object layer of the level. */
    public static final int THINGS = 1;
    /** Column of the painted cell, in the bottom row. */
    public static final int COLUMN = 5;
    /** The tile painted. */
    public static final int TILE = 4;
    /** Step after which the cell is painted, from 1. */
    public static final int PAINT_STEP = 20;
    /** Step after which the crate is removed, from 1. */
    public static final int REMOVE_STEP = 40;
    /** Steps run, one frame after each. */
    public static final int STEPS = 60;

    /**
     * Private constructor.
     */
    private LevelPreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the level file of a project, runs its view for {@value #STEPS} steps, the cell painted after step
     * {@value #PAINT_STEP} and the crate removed after step {@value #REMOVE_STEP}, then closes the view.
     *
     * @param folder The project folder, holding {@value #LEVEL}, the files it names and their images, the sheet
     *            {@value #SHEET} and its image.
     * @param backend The render backend of the view, which presents a frame after each step.
     * @param log The log of the loop of the view.
     * @return What the editor saw.
     * @throws IOException If the level file cannot be read.
     */
    public static Result run(File folder, RenderBackend backend, Log log) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        LevelPreviewData.register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = folder.toPath().resolve(LEVEL).toFile();
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        // #region level-preview
        final EditDocument document = workspace.open(file);
        final Resources resources = workspace.getResources(file);
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new LevelPreview(document,
                                                                            registry,
                                                                            resources,
                                                                            renderer.getTextureStore(),
                                                                            width,
                                                                            height),
                                               () -> 0L,
                                               log);
        final LevelPreview preview = (LevelPreview) view.getScene();
        view.pause();
        final TileMap map = preview.getMap(GROUND);
        final long crate = preview.getObjects()[0];
        for (int step = 1; step <= STEPS; step++)
        {
            view.step();
            view.getLoop().iterate();
            if (step == PAINT_STEP)
            {
                final LevelEdits.Cell cell = new LevelEdits.Cell(COLUMN, 0, TILE, 0);
                final OperationGroup paint = new LevelEdits(document.getRoot()).setCells(GROUND, List.of(cell));
                change(workspace, file, document, preview, paint);
            }
            if (step == REMOVE_STEP)
            {
                change(workspace, file, document, preview, new LevelEdits(document.getRoot()).removeObject(THINGS, 0));
            }
        }
        // #endregion level-preview
        final Result result = Result.of(preview, map, crate, document);
        view.close();
        return result;
    }

    /**
     * Applies a group to the level file through the workspace, as a tool of the level tab does, then gives the
     * document, which the workspace changed, to the view.
     *
     * @param workspace The workspace.
     * @param file The level file.
     * @param document Its document, as the workspace opened it.
     * @param preview The view of the file.
     * @param group The group of one gesture.
     */
    private static void change(Workspace workspace,
                               File file,
                               EditDocument document,
                               LevelPreview preview,
                               OperationGroup group)
    {
        workspace.apply(file, group);
        preview.reload(document);
    }

    /**
     * What the editor saw.
     *
     * @param sameMap {@code true} if the view drew the painted cell with the map of the opening.
     * @param tile The tile of the painted cell in the map of the view at the end.
     * @param crateRemoved {@code true} if the crate built at the opening was removed from the world of the view.
     * @param objects The objects of the world of the view at the end.
     * @param markers The markers of the objects of a registry id at the end, the coins.
     * @param refusal The refusal of the view at the end, {@code null} if it shows the level.
     * @param document The level file as the workspace holds it, in its canonical form, not saved.
     * @since 11.0.0
     */
    public record Result(boolean sameMap,
                         int tile,
                         boolean crateRemoved,
                         int objects,
                         List<LevelMarker> markers,
                         String refusal,
                         String document)
    {
        /**
         * Reads what the editor saw at the end of the run.
         *
         * @param preview The view, still open.
         * @param map The map of the tile layer at the opening.
         * @param crate The crate built at the opening.
         * @param document The document of the level file.
         * @return What the editor saw.
         */
        static Result of(LevelPreview preview, TileMap map, long crate, EditDocument document)
        {
            final TileMap last = preview.getMap(GROUND);
            return new Result(last == map,
                              last.get(COLUMN, 0),
                              !preview.getWorld().isAlive(crate),
                              preview.getWorld().getObjectCount(),
                              preview.getMarkers(),
                              preview.getRefusal(),
                              new String(document.toBytes(), StandardCharsets.UTF_8));
        }
    }
}
