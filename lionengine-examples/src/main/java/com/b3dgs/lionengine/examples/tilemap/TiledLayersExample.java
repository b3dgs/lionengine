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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * A top-down map drawn in Tiled on several tile layers and two tilesets: the ground from one tileset, the things
 * standing on it and the tree tops from another, read together and drawn around the objects of the game (REQ-MAP-004,
 * REQ-MAP-011, ADR-0182, ADR-0291).
 *
 * <p>
 * {@code TiledMapLoader.loadLayers} gives one tile map per tile layer of the file, from the bottom one, by name. The
 * example draws the ground on the render layer {@value #GROUND_LAYER}, the things on {@value #THINGS_LAYER} and the
 * tree tops on {@value #TOPS_LAYER}, which leaves the render layer {@value #OBJECT_LAYER} between the last two for
 * the objects of the game: they walk in front of the trunks and under the tops. Each layer takes its tiles from the
 * tileset of its cells: the ground from {@code grove.tsj}, the things and the tops from {@code trees.tsj}, whose
 * sheet enters the group once for both, each tile counted from {@code 0} in its own tileset. Only the things stop the
 * objects: the collision asks that map alone, although the tops use the same tileset. Headless; the commands are
 * recorded, nothing is shown.
 * </p>
 *
 * @since 11.0.0
 */
public final class TiledLayersExample
{
    /** The map, in the game data. */
    public static final ResourceKey MAP = new ResourceKey("levels/grove.tmj");
    /** Render layer of the ground. */
    public static final int GROUND_LAYER = 0;
    /** Render layer of the things standing on the ground. */
    public static final int THINGS_LAYER = 1;
    /** Render layer of the objects of the game, between the things and the tree tops. */
    public static final int OBJECT_LAYER = 2;
    /** Render layer of the tree tops. */
    public static final int TOPS_LAYER = 3;

    /** Width of the view in pixels. */
    private static final int VIEW_WIDTH = 64;
    /** Height of the view in pixels. */
    private static final int VIEW_HEIGHT = 48;
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 64;
    /** Side of the box asked to the collision, in meters. */
    private static final double SIDE = 0.8;
    /** Center of the cell of the trunk, in meters. */
    private static final double TRUNK_X = 1.5;
    /** Center of the row of the trunk, in meters. */
    private static final double TRUNK_Y = 0.5;
    /** Center of the row of the tree top, in meters. */
    private static final double TOP_Y = 1.5;

    /**
     * Private constructor.
     */
    private TiledLayersExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding the map, its two tilesets and their images.
     * @param textures The textures of the render backend.
     * @return What the map holds and draws.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        final TiledLayers level = new TiledMapLoader(resources).loadLayers(scene, MAP);
        final TileMap ground = level.layers().getMap("ground");
        final TileMap things = level.layers().getMap("things");
        final TileMap tops = level.layers().getMap("tops");
        ground.setLayer(GROUND_LAYER);
        things.setLayer(THINGS_LAYER);
        tops.setLayer(TOPS_LAYER);

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, COMMANDS);
        for (final TileMap map : level.layers().getMaps())
        {
            map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        }

        final Box[] found =
        {
            new Box()
        };
        final int trunk = things.query(new Box(TRUNK_X, TRUNK_Y, SIDE, SIDE), found);
        final int under = things.query(new Box(TRUNK_X, TOP_Y, SIDE, SIDE), found);
        final Result result = new Result(level.layers().getNames().size(),
                                         scene.size(),
                                         commands.size(),
                                         trunk > 0,
                                         under > 0);
        level.layers().close();
        scene.release();
        return result;
    }

    /**
     * What the map holds and draws.
     *
     * @param layers The number of tile layers.
     * @param sheets The number of tileset sheets in the group: one per tileset used, however many layers use it.
     * @param commands The number of render commands of the three layers.
     * @param trunkSolid {@code true} if the trunk of the tree stops an object.
     * @param topSolid {@code true} if the cell under the tree top stops an object.
     */
    public record Result(int layers, int sheets, int commands, boolean trunkSolid, boolean topSolid)
    {
        // Value type of the example.
    }
}
