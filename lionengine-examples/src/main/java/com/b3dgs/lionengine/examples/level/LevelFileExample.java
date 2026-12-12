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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads a level file of the engine into its model, reports the error of a wrong cell, and writes the model back to the
 * same bytes, headless (level-format.md batch 3, REQ-EDIT-008, ADR-0333, ADR-0380).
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
 *  "layers": [{"name": "ground", "tileset": "level/tiles.json",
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
 * left to the builder of the objects. The level reads no image and creates no tile map and no object: the model is
 * data. A wrong cell is refused at its row with the file, the line, the column and the JSON path. Written by
 * {@link LevelWriter}, the model gives the bytes of the file again, since the file was written in its layout.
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

    /** The cell replaced by a wrong one in the level of the error. */
    private static final String CELL = " 5h ";
    /** The column of the mirrored tile of the ground. */
    private static final int MIRRORED_X = 6;
    /** The row of the mirrored tile of the ground, from {@code 0} at the bottom. */
    private static final int MIRRORED_Y = 1;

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
     * Reads {@link #LEVEL}, reads a copy of it with a wrong cell, and writes the model back.
     *
     * @param resources The resources holding the level file, the resources of the examples under {@link #ROOT} in the
     *            class path.
     * @return What was read, written and refused.
     */
    public static Result run(Resources resources)
    {
        final Level level = LevelReader.load(resources, LEVEL, PROPERTIES, CHECK);
        final TileLayer ground = (TileLayer) level.layers().get(0);
        final ObjectLayer things = (ObjectLayer) level.layers().get(1);
        final int timeLimit = TIME_LIMIT.readInt(new Configuration(level.properties()));

        final byte[] file = resources.readBytes(LEVEL, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        final byte[] written = LevelWriter.write(level);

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

        return new Result(level.width(),
                          level.height(),
                          level.layers().size(),
                          ground.getTile(MIRRORED_X, MIRRORED_Y),
                          ground.getOrientation(MIRRORED_X, MIRRORED_Y),
                          things.objects().size(),
                          things.shapes().size(),
                          timeLimit,
                          level.references().music(),
                          Arrays.equals(file, written),
                          error);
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
                         DefinitionException error)
    {
        // Value type of the example.
    }
}
