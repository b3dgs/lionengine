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
package com.b3dgs.lionengine.examples.level;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Reads a level file of the engine into its model with the tileset of its tile layer, draws its tile maps, reports the
 * error of a wrong cell, and writes the model back to the same bytes, headless (level-format.md, "Reading and writing"
 * and "Tile maps of a level", REQ-EDIT-008, ADR-0333, ADR-0380, ADR-0381).
 *
 * <p>
 * The level {@value #LEVEL_PATH} is a meadow of 8 by 3 tiles of 1 m. Its tile layer {@code ground} gives a row of text
 * per row of cells, from the bottom row, the cells separated by a space: {@code .} for an empty cell, else the index
 * of the tile in its tileset followed by the letters of its flips ({@code 5h} mirrored, {@code 7dv} turned by a
 * quarter). Its object layer {@code things} places a crate of an object definition file of the examples with a value
 * over its trait, and two coins of the registry id {@value #COIN} of the game, and names four shapes; the level gives a
 * time limit, a particle emitter, a background and a music by key:
 * </p>
 *
 * <pre>
 * {"format": "lionengine.level", "version": 1, "width": 8, "height": 3,
 *  "layers": [{"name": "ground", "tileset": "tilemap/tileset/meadow.json",
 *              "rows": ["0 0 1 1 2 . . 3", ". . . . . . 5h .", ". . 7dv . . . . ."]},
 *             {"name": "things",
 *              "objects": [{"file": "editor/objects/crate.json", "name": "gate-crate", "x": 6.5, "y": 1.0,
 *                           "values": {"lionengine:collidable": {"trigger": false}}},
 *                          {"id": "examples:coin", "x": 3.5, "y": 2.0, "values": {"points": 10}},
 *                          {"id": "examples:coin", "name": "secret", "x": 7.5, "y": 2.5}],
 *              "shapes": [{"name": "start", "point": [0.5, 1.0]}, ...]}],
 *  "properties": {"timeLimit": 300},
 *  "particles": [{"file": "editor/particles/dust.json", "x": 3.0, "y": 0.5}],
 *  "backgrounds": ["graphics/background/valley.json"], "music": "audio/sounds/music.ogg"}
 * </pre>
 *
 * <p>
 * The game gives the reader the schema of its level properties ({@link #PROPERTIES}), through which each property is
 * read, and the check of the values of its objects ({@link #CHECK}): here, the values of a coin read through the schema
 * of the coin, a value out of its range refused where the level file writes it; the values over an object file are
 * left to the builder of the objects. The reader also reads the tileset file of the tile layer, the meadow tileset
 * of the examples, without its image, so that a tile outside the tileset would be refused at its row. The model is
 * data: no image, no tile map and no object. A wrong cell is refused at its row with the file, the line, the column
 * and the JSON path. Written by {@link LevelWriter}, the model gives the bytes of the file again, since the file was
 * written in its layout.
 * </p>
 *
 * <p>
 * {@link LevelMaps} then creates the tile map of the tile layer in the scene's {@link SheetGroup}: the tileset file
 * loaded once, its sheet under the key of the file, the map named {@code ground}, placed at the origin with the tile
 * size of the level, its tileset given the collision of the file, its cells and orientations those of the rows. The
 * game owns the maps: it draws them, here into a command buffer of the size of the level in pixels, gives its
 * collision those that stop its objects, and closes them.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelFileExample
{
    /** Path of the level file in the resources of the examples. */
    public static final String LEVEL_PATH = "level/meadow.json";
    /** Key of the level file. */
    public static final ResourceKey LEVEL = new ResourceKey(LEVEL_PATH);
    /** Folder of the resources of the examples in the class path. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Registry id of a coin, an object kind of the game. */
    public static final String COIN = "examples:coin";

    /** The schema of the level properties of the game. */
    public static final Schema PROPERTIES = new Schema();
    /** The time to finish a level. */
    public static final Parameter<Integer> TIME_LIMIT = PROPERTIES.integer("timeLimit")
                                                                  .description("Time to finish the level.")
                                                                  .unit(Unit.SECONDS)
                                                                  .min(1)
                                                                  .defaultValue(Integer.valueOf(120));

    /** The schema of the parameters of a coin. */
    public static final Schema COIN_SCHEMA = new Schema();
    /** The points of a coin. */
    public static final Parameter<Integer> POINTS = COIN_SCHEMA.integer("points")
                                                               .description("Points given when taken.")
                                                               .min(1)
                                                               .defaultValue(Integer.valueOf(1));

    /** The check of the values of the objects of the game. */
    public static final ValuesCheck CHECK = LevelFileExample::check;
    /** The name of the tile layer of the level. */
    public static final String GROUND = "ground";

    /** The cell replaced by a wrong one in the level of the error. */
    private static final String CELL = " 5h ";
    /** The column of the mirrored tile of the ground. */
    private static final int MIRRORED_X = 6;
    /** The row of the mirrored tile of the ground, from {@code 0} at the bottom. */
    private static final int MIRRORED_Y = 1;
    /** Side of a tile of the tileset, in pixels. */
    private static final int TILE_PIXELS = 32;
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    static
    {
        PROPERTIES.close();
        COIN_SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private LevelFileExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks the values of an object: those of a coin through the schema of a coin, an unknown registry id refused.
     *
     * @param object The object.
     * @param source The object in the level file.
     * @throws DefinitionException If a value is refused, or the registry id is not an object kind of the game.
     */
    private static void check(LevelObject object, JsonObject source)
    {
        if (object.id() != null)
        {
            if (!COIN.equals(object.id()))
            {
                throw new DefinitionException("Unknown object kind", source.get("id"), object.id(), null);
            }
            final Configuration values = new Configuration(object.values());
            POINTS.readInt(values);
            values.checkAllRead();
        }
    }

    /**
     * Reads {@link #LEVEL} with its tileset, draws its tile maps, reads a copy of it with a wrong cell, and writes the
     * model back.
     *
     * @param resources The resources holding the level file, its tileset and its image, the resources of the examples
     *            under {@link #ROOT} in the class path.
     * @param cache The image cache of the game, over the same resources.
     * @return What was read, drawn, written and refused.
     */
    public static Result run(Resources resources, ImageCache cache)
    {
        final Level level = new LevelLoader(resources).withProperties(PROPERTIES).withCheck(CHECK).load(LEVEL);
        final Drawn drawn = Drawn.of(level, resources, cache);
        final int timeLimit = TIME_LIMIT.readInt(new Configuration(level.properties()));

        final byte[] file = resources.readBytes(LEVEL, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        final byte[] written = new LevelWriter().write(level);

        final String wrong = new String(file, StandardCharsets.UTF_8).replace(CELL, " 5x ");
        DefinitionException error = null;
        try
        {
            LevelReader.read(new JsonReader().read(wrong, LEVEL_PATH), PROPERTIES, CHECK);
        }
        catch (final DefinitionException exception)
        {
            error = exception;
        }

        return Result.of(level, timeLimit, Arrays.equals(file, written), error, drawn);
    }

    /**
     * Result of the example.
     *
     * @param width The width of the level, in tiles.
     * @param height The height of the level, in tiles.
     * @param layers The number of layers.
     * @param tile The tile of the cell {@code (6, 1)} of the ground: {@code 5}.
     * @param orientation The orientation of that tile: mirrored.
     * @param objects The number of objects of the object layer.
     * @param shapes The number of shapes of the object layer.
     * @param timeLimit The time limit of the level, in seconds, read through the schema of the properties.
     * @param music The key of the music.
     * @param sameBytes {@code true} if the model written gives the bytes of the file.
     * @param error The error of the wrong cell: its message gives the file, the line, the column and the JSON path.
     * @param drawn What the tile maps of the level drew.
     * @since 11.0.0
     */
    public record Result(int width,
                         int height,
                         int layers,
                         int tile,
                         int orientation,
                         int objects,
                         int shapes,
                         int timeLimit,
                         ResourceKey music,
                         boolean sameBytes,
                         DefinitionException error,
                         Drawn drawn)
    {
        /**
         * Reads the values of a level: its size, the mirrored cell of its ground, its objects and its music.
         *
         * @param level The level.
         * @param timeLimit The time limit of the level, in seconds.
         * @param sameBytes {@code true} if the model written gives the bytes of the file.
         * @param error The error of the wrong cell.
         * @param drawn What the tile maps of the level drew.
         * @return The result.
         */
        static Result of(Level level, int timeLimit, boolean sameBytes, DefinitionException error, Drawn drawn)
        {
            final TileLayer ground = level.getTileLayer(GROUND);
            final ObjectLayer things = level.getObjectLayer("things");
            return new Result(level.width(),
                              level.height(),
                              level.layers().size(),
                              ground.getTile(MIRRORED_X, MIRRORED_Y),
                              ground.getOrientation(MIRRORED_X, MIRRORED_Y),
                              things.objects().size(),
                              things.shapes().size(),
                              timeLimit,
                              level.references().music(),
                              sameBytes,
                              error,
                              drawn);
        }
    }

    /**
     * What the tile maps of the level drew.
     *
     * @param names The names of the maps, those of the tile layers: {@code ground}.
     * @param sheets The number of sheets of the scene: one, the tileset.
     * @param commands The number of render commands of the maps: one per tile, eight.
     * @param tileSize The side of a cell of the ground in the world, in meters: the tile size of the level, 1.
     * @param collision The collision of the tile of the cell {@code (0, 0)} of the ground, from the tileset file:
     *            {@link TileCollision#SOLID}.
     * @param orientation The orientation of the cell {@code (6, 1)} of the ground: mirrored.
     * @since 11.0.0
     */
    public record Drawn(List<String> names,
                        int sheets,
                        int commands,
                        double tileSize,
                        TileCollision collision,
                        int orientation)
    {
        /**
         * Creates the tile maps of a level in a scene, draws them, then closes them and releases the scene's handle.
         *
         * @param level The level.
         * @param resources The resources of its tileset.
         * @param cache The image cache of the game.
         * @return What the maps drew.
         */
        static Drawn of(Level level, Resources resources, ImageCache cache)
        {
            final SheetGroup scene = new SheetGroup(cache);
            final LevelMaps maps = LevelMaps.create(level, scene, resources);
            final TileMap ground = maps.getLayers().getMap(GROUND);
            final int width = level.width() * TILE_PIXELS;
            final int height = level.height() * TILE_PIXELS;
            final CommandBuffer commands = new CommandBuffer(width, height, COMMANDS);
            for (final TileMap map : maps.getLayers().getMaps())
            {
                map.render(commands, 0, 0, width, height);
            }
            final Drawn drawn = new Drawn(maps.getLayers().getNames(),
                                          scene.size(),
                                          commands.size(),
                                          ground.getTileSize(),
                                          ground.getTileset().getCollision(ground.get(0, 0)),
                                          ground.getOrientation(MIRRORED_X, MIRRORED_Y));
            maps.getLayers().close();
            scene.release();
            return drawn;
        }
    }
}
