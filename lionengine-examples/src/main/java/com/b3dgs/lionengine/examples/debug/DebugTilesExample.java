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
package com.b3dgs.lionengine.examples.debug;

import com.b3dgs.lionengine.debug.drawing.LevelMarkersDrawing;
import com.b3dgs.lionengine.debug.drawing.TileCollisionDrawing;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws what the collision sees of a tile map and what a level holds, over the game, each family on a key of its own
 * (REQ-DEBUG-005, REQ-DOC-001, ADR-0431, ADR-0477).
 *
 * <p>
 * A map of {@value DebugTilesMap#WIDTH} by {@value DebugTilesMap#HEIGHT} tiles holds a cell of every kind: a solid
 * tile, a one-way tile, two sided tiles, the slopes of 1:1 (flipped too), {@code (0, 2)} and {@code (-1, 1)}, and cells
 * with marks, with the names {@code HURT}, {@code LAVA} and {@code SPIKES}; a level holds a rectangle, a polygon, a
 * polyline and a point, an entry, a checkpoint and an exit. {@link TileCollisionDrawing} draws the map and
 * {@link LevelMarkersDrawing} the level, over the {@code Shapes} and the font of the overlay, through the view of a
 * camera of {@value #SCALE} pixels per meter, the ground at the bottom of the frame. {@link #run} draws one frame per
 * family alone, then every family, then none, and tells how many entries each added; a game does the same with a key
 * per family ({@link com.b3dgs.lionengine.debug.drawing.WorldDrawing#setFamilies(int)}). Headless;
 * the frames are written to the command buffer, nothing is presented.
 * </p>
 *
 * @since 11.0.0
 */
public final class DebugTilesExample
{
    /** Key of the tileset image, in the game data: 128 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/debug.png");
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 160;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 120;
    /** Pixels per meter of the view. */
    public static final double SCALE = 10.0;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** The families of the floors of the map: the slopes and the tops of the one-way cells. */
    private static final int FLOORS_PLATFORMS = TileCollisionDrawing.FLOORS | TileCollisionDrawing.PLATFORMS;
    /** The families of the marks of the map with their names. */
    private static final int MARKS_NAMES = TileCollisionDrawing.MARKS | TileCollisionDrawing.NAMES;

    /**
     * Private constructor.
     */
    private DebugTilesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the map, the level and their drawings, draws the frames, then closes the map and releases the tileset.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @param font The font of the names, at scale {@code 1}.
     * @return The entries each family added to its frame.
     */
    public static Result run(Resources resources, TextureStore textures, BitmapFont font)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(DebugTilesMap.TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        try (DebugTilesFrames frames = new DebugTilesFrames(scene, textures, font))
        {
            return new Result(frames.count(TileCollisionDrawing.SIDES, 0),
                              frames.count(FLOORS_PLATFORMS, 0),
                              frames.count(TileCollisionDrawing.MARKS, 0),
                              frames.count(MARKS_NAMES, 0),
                              frames.count(0, LevelMarkersDrawing.AREAS),
                              frames.count(0, LevelMarkersDrawing.PATHS),
                              frames.count(0, LevelMarkersDrawing.ENTRIES),
                              frames.count(0, LevelMarkersDrawing.CHECKPOINTS),
                              frames.count(0, LevelMarkersDrawing.EXITS),
                              frames.count(TileCollisionDrawing.ALL, LevelMarkersDrawing.ALL),
                              frames.count(0, 0));
        }
        finally
        {
            scene.release();
        }
    }

    /**
     * The entries each family added to a frame.
     *
     * @param sides The entries of the sides of the map.
     * @param floors The entries of the floors of the map, the tops of the one-way cells included.
     * @param marks The entries of the marks of the map, without names.
     * @param marksNames The entries of the marks of the map with their names.
     * @param areas The entries of the areas of the level.
     * @param paths The entries of the paths of the level.
     * @param entries The entries of the entries of the level.
     * @param checkpoints The entries of the checkpoints of the level.
     * @param exits The entries of the exits of the level.
     * @param all The entries of every family of the map and the level.
     * @param none The entries of a frame with every family off.
     * @since 11.0.0
     */
    public record Result(int sides,
                         int floors,
                         int marks,
                         int marksNames,
                         int areas,
                         int paths,
                         int entries,
                         int checkpoints,
                         int exits,
                         int all,
                         int none)
    {
    }
}
