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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.List;

import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapOverview;

/**
 * Shows the three layers of a level in an overview, one pixel per cell, kept up to date as trees are felled: the
 * minimap of a strategy game (REQ-MAP-017, REQ-DOC-001, ADR-0272, ADR-0282).
 *
 * <p>
 * The level is three maps of 64 by 64 cells over one tileset of 16 by 16 pixels: the ground, all grass; the water, a
 * lake; the forest, a wood east of the lake. The scene builds a {@link TileMapOverview} over the three maps, the bottom
 * one first, with the texture store of the render backend: the ground and the water take the mean colors of their
 * tiles ({@link TileMapOverview#getMeanColors(TileMap)}), the forest the same with a darker green given for its trees,
 * so that the wood stands out. The overview composes the three layers once and creates its texture.
 * </p>
 *
 * <p>
 * In the update phase, workers fell a row of ten trees: each change of a cell marks it in the overview, and
 * {@link TileMapOverview#update()}, called four times a second by a game, composes the marked cells again into a new
 * texture and releases the previous one; an update with nothing changed does nothing. In the render phase, the
 * overview is drawn at scale {@link #SCALE} under a bar of {@link #TOP} pixels, 128 by 128 pixels, by one entry; the
 * game draws its units and its view frame over it. A click on it is turned into the cell under the pointer, here a
 * felled tree, where the game would move its view.
 * </p>
 *
 * @since 11.0.0
 */
public final class MapOverviewExample
{
    /** Key of the tileset image, in the game data: 64 by 16 pixels, 4 tiles. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/overview.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/overview");
    /** Tile of grass. */
    public static final int GRASS = 0;
    /** Tile of water. */
    public static final int WATER = 1;
    /** Tile of a tree. */
    public static final int TREE = 2;
    /** Color of the trees in the overview, given by the game: a dark green. */
    public static final int TREE_COLOR = 0xFF1F4A24;
    /** Side of the maps, in cells. */
    public static final int SIZE = 64;
    /** Scale of the overview: a cell is a square of 2 pixels. */
    public static final int SCALE = 2;
    /** Top edge of the overview in the frame, under a bar. */
    public static final int TOP = 12;
    /** Row of the felled trees. */
    public static final int FELLED_ROW = 20;
    /** First column of the felled trees. */
    public static final int FELLED_FIRST = 40;
    /** Number of felled trees. */
    public static final int FELLED = 10;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Horizontal coordinate of the middle of the lake. */
    private static final int LAKE_X = 18;
    /** Vertical coordinate of the middle of the lake. */
    private static final int LAKE_Y = 40;
    /** Radius of the lake, in cells. */
    private static final int LAKE_RADIUS = 10;
    /** First column of the wood. */
    private static final int WOOD_LEFT = 34;
    /** Last column of the wood. */
    private static final int WOOD_RIGHT = 58;
    /** First row of the wood. */
    private static final int WOOD_BOTTOM = 8;
    /** Last row of the wood. */
    private static final int WOOD_TOP = 50;
    /** Width of the frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int FRAME_HEIGHT = 240;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 8;

    /**
     * Private constructor.
     */
    private MapOverviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the three layers and their overview, renders a frame, fells the trees, updates the overview twice,
     * renders again and turns a click into a cell, then closes the overview and the maps and releases the scene's
     * handle.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The values of the frames.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap ground = new TileMap(scene, TILES, SIZE, SIZE);
        final TileMap water = new TileMap(scene, TILES, SIZE, SIZE);
        final TileMap forest = new TileMap(scene, TILES, SIZE, SIZE);
        drawLevel(ground, water, forest);

        // Once, with the scene: the overview of the three layers.
        final TileMapOverview overview = createOverview(textures, ground, water, forest);
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        commands.clear();
        overview.render(commands, 0, TOP, SCALE);
        final int first = DrawnEntries.added(commands, 0).getTexture();

        // Update phase: a row of trees felled, then the overview updated, a new texture made; again, nothing to do.
        for (int tx = FELLED_FIRST; tx < FELLED_FIRST + FELLED; tx++)
        {
            forest.clear(tx, FELLED_ROW);
        }
        overview.update();
        final int updated = overview.getTexture();
        overview.update();

        // Render phase: one entry, the game drawing its units over it; a click turned into a cell.
        commands.clear();
        overview.render(commands, 0, TOP, SCALE);
        final int pointX = FELLED_FIRST * SCALE + 1;
        final int pointY = TOP + (SIZE - 1 - FELLED_ROW) * SCALE;
        final int cellX = overview.getCellX(pointX, 0, SCALE);
        final int cellY = overview.getCellY(pointY, TOP, SCALE);

        final RenderCommand command = DrawnEntries.added(commands, 0);
        final Result result = new Result(commands.size(),
                                         command.getSourceWidth(),
                                         command.getScaleX(),
                                         first != updated,
                                         command.getTexture() == updated,
                                         cellX,
                                         cellY,
                                         forest.isEmpty(cellX, cellY));
        overview.close();
        ground.close();
        water.close();
        forest.close();
        scene.release();
        return result;
    }

    /**
     * Creates the overview of the three layers, the bottom one first: the mean colors of their tiles, the trees
     * darker.
     *
     * @param textures The texture store of the render backend.
     * @param ground The ground.
     * @param water The water.
     * @param forest The forest.
     * @return The overview, composed.
     */
    private static TileMapOverview createOverview(TextureStore textures, TileMap ground, TileMap water, TileMap forest)
    {
        final int[] forestColors = TileMapOverview.getMeanColors(forest);
        forestColors[TREE] = TREE_COLOR;
        return TileMapOverview.create(List.of(ground, water, forest),
                                      textures,
                                      List.of(TileMapOverview.getMeanColors(ground),
                                              TileMapOverview.getMeanColors(water),
                                              forestColors));
    }

    /**
     * Draws the level: grass everywhere, a disc of water, a rectangle of trees.
     *
     * @param ground The ground.
     * @param water The water.
     * @param forest The forest.
     */
    private static void drawLevel(TileMap ground, TileMap water, TileMap forest)
    {
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                ground.set(tx, ty, GRASS);
                final int dx = tx - LAKE_X;
                final int dy = ty - LAKE_Y;
                if (dx * dx + dy * dy <= LAKE_RADIUS * LAKE_RADIUS)
                {
                    water.set(tx, ty, WATER);
                }
                if (tx >= WOOD_LEFT && tx <= WOOD_RIGHT && ty >= WOOD_BOTTOM && ty <= WOOD_TOP)
                {
                    forest.set(tx, ty, TREE);
                }
            }
        }
    }

    /**
     * Result of the example.
     *
     * @param commands The number of render commands of the overview: one.
     * @param width The width of the drawn image, in pixels of the texture: one per cell.
     * @param scale The scale of the entry.
     * @param updated {@code true} if the update after the felling made a new texture.
     * @param kept {@code true} if the update without change kept that texture, drawn by the second frame.
     * @param cellX The column under the click.
     * @param cellY The row under the click, from the bottom.
     * @param felled {@code true} if the clicked cell of the forest is empty, a felled tree.
     * @since 11.0.0
     */
    public record Result(int commands,
                         int width,
                         float scale,
                         boolean updated,
                         boolean kept,
                         int cellX,
                         int cellY,
                         boolean felled)
    {
        // Value type of the example.
    }
}
