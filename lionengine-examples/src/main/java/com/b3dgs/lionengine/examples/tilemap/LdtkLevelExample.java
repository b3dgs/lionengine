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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.LdtkEntity;
import com.b3dgs.lionengine.tilemap.LdtkLevel;
import com.b3dgs.lionengine.tilemap.LdtkMapLoader;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A cave drawn in the LDtk level editor: its layers read as tile maps, drawn from the bottom one, with the collision of
 * the enum tags of its tileset, its slope, its flipped and stacked tiles, and its entities with their fields
 * (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267).
 *
 * <p>
 * The project {@link #PROJECT}, packaged with the classes under {@link #ROOT} ({@link #createResources()}), holds the
 * level {@link #LEVEL} of 12 by 8 cells of 16 pixels and its tileset of nine tiles. {@code LdtkMapLoader.load} gives
 * one tile map per layer with tiles, from the bottom one: the back wall, the rock of the room with its grass floor, a
 * plank platform and a slope rising to the right wall, the moss stacked on the floor tiles (a second tile in a cell, so
 * a second map named
 * {@code Ground#2}, drawn over the ground), and the decor. The example draws the back wall on the render layer
 * {@value #BACK_LAYER}, the ground and its moss on {@value #GROUND_LAYER} and the decor on {@value #DECOR_LAYER},
 * which leaves the layers between the ground and the decor to the objects of the game. The tileset tags its rock
 * {@code Solid}, its plank {@code One_way} and its ramp {@code Slope}, the heights of the ramp in the custom data of
 * its tile ({@code {"slope-left": 0, "slope-right": 1}}): the floor stops the objects, the plank holds them from above,
 * the ramp lifts them to the wall. A stalactite flipped vertically stands on the floor as a stalagmite, a torch is
 * flipped horizontally.
 * </p>
 *
 * <p>
 * The entities layer gives the objects of the game, in cells from the bottom-left corner, Y up, like the cells of the
 * maps: the start of the player, standing on the floor; a bat with its speed (a {@code Float} field) and its path (an
 * array of points, each the center of its cell as {@code x,y}); a lever, and a door whose {@code EntityRef} field names
 * it, found with {@link LdtkLevel#getObject(String)}, and whose {@code Bool} field locks it; a chest on the plank with
 * its loot (an enum value), its icon (a {@code Tile} field: the index of the crystal tile in the tileset), its gold and
 * its tint. Every field is a text the game parses. Headless; the commands are recorded, nothing is shown.
 * </p>
 *
 * @since 11.0.0
 */
public final class LdtkLevelExample
{
    /** Folder of the packaged files of the example, the root of its resources. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/tilemap";
    /** The LDtk project. */
    public static final ResourceKey PROJECT = new ResourceKey("ldtk/cave.ldtk");
    /** The identifier of the level. */
    public static final String LEVEL = "Cave";
    /** Render layer of the back wall. */
    public static final int BACK_LAYER = 0;
    /** Render layer of the ground and of its stacked moss. */
    public static final int GROUND_LAYER = 1;
    /** Render layer of the decor, over the objects of the game. */
    public static final int DECOR_LAYER = 3;

    /** Name of the map of the back wall. */
    private static final String BACKGROUND = "Background";
    /** Name of the map of the ground. */
    private static final String GROUND = "Ground";
    /** Name of the map of the decor. */
    private static final String DECOR = "Decor";
    /** Width of the view in pixels: the whole level. */
    private static final int VIEW_WIDTH = 192;
    /** Height of the view in pixels: the whole level. */
    private static final int VIEW_HEIGHT = 128;
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 128;
    /** Column of a floor tile. */
    private static final int FLOOR_X = 5;
    /** Row of the floor, from the bottom. */
    private static final int FLOOR_Y = 1;
    /** Row of the plank platform, from the bottom. */
    private static final int PLANK_Y = 4;
    /** Column of the flipped torch. */
    private static final int TORCH_X = 10;
    /** Row of the torches, from the bottom. */
    private static final int TORCH_Y = 5;
    /** Column of the stalagmite. */
    private static final int STALAGMITE_X = 6;
    /** Row of the stalagmite, from the bottom. */
    private static final int STALAGMITE_Y = 2;
    /** Column of the slope. */
    private static final int SLOPE_X = 10;
    /** Row of the slope, from the bottom. */
    private static final int SLOPE_Y = 2;

    /**
     * Private constructor.
     */
    private LdtkLevelExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the example: the files of {@link #ROOT}, packaged with the classes.
     *
     * @return The resources holding {@link #PROJECT} and its tileset image.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(LdtkLevelExample.class.getClassLoader(), ROOT));
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding the project and its tileset image.
     * @param cache The image cache of the game, over the same resources.
     * @return What the level holds and draws.
     */
    public static Result run(Resources resources, ImageCache cache)
    {
        final SheetGroup scene = new SheetGroup(cache);
        final LdtkLevel level = new LdtkMapLoader(resources).load(scene, PROJECT, LEVEL);
        final TileMap ground = level.layers().getMap(GROUND);
        final TileMap decor = level.layers().getMap(DECOR);
        level.layers().getMap(BACKGROUND).setLayer(BACK_LAYER);
        ground.setLayer(GROUND_LAYER);
        level.layers().getMap(GROUND + "#2").setLayer(GROUND_LAYER);
        decor.setLayer(DECOR_LAYER);

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, COMMANDS);
        for (final TileMap map : level.layers().getMaps())
        {
            map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        }

        final Result result = new Result(level.layers().getNames(),
                                         commands.size(),
                                         Tiles.of(ground, decor),
                                         Entities.of(level));
        level.layers().close();
        scene.release();
        return result;
    }

    /**
     * What the level holds and draws.
     *
     * @param names The names of the tile maps, from the bottom one.
     * @param commands The number of render commands of the maps.
     * @param tiles What some tiles of the maps are.
     * @param entities What the entities of the level give the game.
     */
    public record Result(List<String> names, int commands, Tiles tiles, Entities entities)
    {
        // Value type of the example.
    }

    /**
     * What some tiles of the maps are.
     *
     * @param floor The collision of a floor tile.
     * @param platform The collision of a plank of the platform.
     * @param torch The orientation of the right torch.
     * @param stalagmite The orientation of the stalagmite.
     * @param slope The collision of the ramp.
     * @param left The height of the ramp at its left edge, a fraction of a cell.
     * @param right The height of the ramp at its right edge, a fraction of a cell.
     */
    public record Tiles(TileCollision floor,
                        TileCollision platform,
                        int torch,
                        int stalagmite,
                        TileCollision slope,
                        double left,
                        double right)
    {
        /**
         * Reads the tiles of the maps.
         *
         * @param ground The map of the ground.
         * @param decor The map of the decor.
         * @return The tiles.
         */
        static Tiles of(TileMap ground, TileMap decor)
        {
            final int ramp = ground.get(SLOPE_X, SLOPE_Y);
            return new Tiles(ground.getTileset().getCollision(ground.get(FLOOR_X, FLOOR_Y)),
                             ground.getTileset().getCollision(ground.get(FLOOR_X, PLANK_Y)),
                             decor.getOrientation(TORCH_X, TORCH_Y),
                             decor.getOrientation(STALAGMITE_X, STALAGMITE_Y),
                             ground.getTileset().getCollision(ramp),
                             ground.getTileset().getSlopeLeft(ramp),
                             ground.getTileset().getSlopeRight(ramp));
        }
    }

    /**
     * What the entities of the level give the game, their fields parsed from their texts.
     *
     * @param start The start of the player.
     * @param speed The speed of the bat, in cells per second.
     * @param path The path of the bat: the center of each cell, {@code x,y} in cells, Y up.
     * @param lever The identifier of the entity the door names: the lever.
     * @param locked Whether the door is locked.
     * @param loot The loot of the chest, a value of the enum {@code Item}.
     * @param icon The tile of the icon of the chest, in the tileset.
     */
    public record Entities(LdtkEntity start,
                          double speed,
                          List<String> path,
                          String lever,
                          boolean locked,
                          String loot,
                          int icon)
    {
        /**
         * Reads the entities of a level.
         *
         * @param level The level.
         * @return The entities.
         */
        static Entities of(LdtkLevel level)
        {
            final LdtkEntity bat = level.getObjects("Bat").get(0);
            final LdtkEntity door = level.getObjects("Door").get(0);
            final LdtkEntity chest = level.getObjects("Chest").get(0);
            return new Entities(level.getObjects("Start").get(0),
                               bat.getDouble("speed", 1.0),
                               bat.arrays().get("path"),
                               level.getObject(door.getProperty("lever", "")).identifier(),
                               door.getBoolean("locked", false),
                               chest.getProperty("loot", "None"),
                               chest.getInt("icon", -1));
        }
    }
}
