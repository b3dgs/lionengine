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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Reads a level file, {@code lionengine.level} version {@value #VERSION}, into its model (ADR-0333, ADR-0380,
 * ADR-0381, REQ-EDIT-008).
 *
 * <pre>
 * {
 *   "format": "lionengine.level",
 *   "version": 1,
 *   "width": 8,
 *   "height": 3,
 *   "layers": [
 *     {"name": "ground", "tileset": "levels/tiles.json", "rows": ["0 0 1 1 2 . . 3", ". . . . . . 5h .", ...]},
 *     {"name": "objects",
 *      "objects": [{"id": "game:monster", "x": 5.0, "y": 1.0, "values": {"kind": "hedgehog"}},
 *                  {"file": "objects/crate.json", "name": "gate", "x": 6.5, "y": 1.0,
 *                   "values": {"game:health": {"points": 5}}}],
 *      "shapes": [{"name": "start", "point": [1.5, 1.0]}, {"name": "pit", "rectangle": [3.0, 0.0, 1.0, 1.0]}],
 *      "entries": [{"name": "start", "point": [1.5, 1.0]}],
 *      "checkpoints": [{"name": "middle", "area": [4.0, 1.0, 0.5, 2.0], "restart": [4.0, 1.0], "order": 1}],
 *      "exits": [{"name": "door", "area": [7.0, 1.0, 1.0, 2.0], "level": "levels/cave.json", "entry": "start",
 *                 "transition": "CUT"}]}
 *   ],
 *   "properties": {"timeLimit": 300},
 *   "particles": [{"file": "particles/dust.json", "x": 3.0, "y": 0.5}],
 *   "backgrounds": ["backgrounds/meadow.json"],
 *   "music": "music/meadow.ogg"
 * }
 * </pre>
 *
 * <p>
 * <b>Size.</b> {@code width} and {@code height} in tiles, from {@code 1}, required; {@code tileSize}, the side of a
 * tile in meters, positive, {@link TileMap#DEFAULT_TILE_SIZE} by default. Positions, sizes and shapes are in meters
 * from the origin of the level, the bottom-left corner of its cell {@code (0, 0)}, Y up.
 * </p>
 *
 * <p>
 * <b>Layers.</b> {@code layers}, in drawing order from the bottom, each with a {@code name} unique in the level, is a
 * tile layer or an object layer. A tile layer gives the resource key of its tileset file ({@code tileset}) and its
 * cells ({@code rows}): {@code height} texts, {@code rows[ty]} the row {@code ty} from the bottom, each the
 * {@code width} cells of its row separated by one space; a cell is {@code .} when empty, else the index of its tile in
 * the tileset, from {@code 0}, without leading zero, followed by the letters of its orientation, {@code d}, {@code h}
 * and {@code v} in that order for the diagonal, horizontal and vertical flips ({@code 5h} mirrored, {@code 7dv} turned
 * by a quarter). A tile layer may give the own marks of its cells ({@code marks}, REQ-MAP-023, ADR-0424), rows as
 * {@code rows}, a cell {@code .} without mark, else its mask of 32 marks in lower-case hexadecimal without prefix nor
 * leading zero ({@link TileLayer}). An object layer gives its {@code objects}, required, possibly empty, and its
 * {@code shapes}. An object names its definition by {@code file}, the key of an object definition file, or {@code id},
 * a registry id ({@code namespace:name}); it has an optional {@code name}, a position {@code x}, {@code y}, and
 * optional {@code values}, an object, checked by the {@link ValuesCheck} the caller gives. A shape has a {@code name}
 * and one of {@code point} ({@code [x, y]}), {@code rectangle} ({@code [x, y, width, height]}, its size positive),
 * {@code polygon} (three points {@code [x, y]} or more) and {@code polyline} (two points or more).
 * </p>
 *
 * <p>
 * <b>Entries, checkpoints and exits</b> (REQ-EDIT-014, ADR-0428). An object layer may give its {@code entries}, each a
 * {@code name} of {@code 1} to {@value LevelEntry#MAX_NAME_LENGTH} characters, unique among the entries of the level,
 * and a {@code point}; its {@code checkpoints}, each a {@code name}, an {@code area} ({@code [x, y, width, height]},
 * its size positive), a {@code restart} point and an {@code order}, a whole number from {@code 0}, unique among the
 * checkpoints of the level; and its {@code exits}, each a {@code name}, an {@code area}, the resource key of a target
 * {@code level} (possibly the level itself), the name of an {@code entry} of the target and a {@code transition},
 * {@code CUT}, {@code FADE} (the default) or {@code SEAMLESS} ({@link Transition}). A level read by
 * {@link #load(Resources, ResourceKey, Schema, ValuesCheck)} checks the links of its exits; a level read from its
 * document alone does not.
 * </p>
 *
 * <p>
 * <b>Properties and references.</b> {@code properties} holds the values of the schema the caller gives for its levels,
 * each read through its parameter, a member no parameter reads refused; without a schema, a level has no property. The
 * references are resource keys of the resources the level is read with: {@code particles}, emitters each a particle
 * file and a position; {@code backgrounds}, background files drawn from the first; {@code music}, a long sound. The
 * level gives them as keys; the game loads them with the loaders it uses.
 * </p>
 *
 * <p>
 * <b>Errors</b> ({@code REQ-DEF-002}): each refusal is a {@link DefinitionException} naming the file, the line, the
 * column and the JSON path of the faulty value, and the member: an unknown format, a newer version, a missing,
 * unknown or wrongly typed member, a value out of its range, a key that is not valid, two layers of one name, a tile
 * layer of another number of rows or of marks than the height, a row of another number of cells than the width or with
 * a token that is not a cell or a mask of marks (at the row), a rectangle or an area of a size that is not positive, an
 * entry name or a checkpoint order given twice in the level (at the second), an unknown transition. A member
 * {@code comment} is allowed anywhere.
 * </p>
 *
 * <p>
 * <b>Limits.</b> The format has no limit of its own; those of the engine apply. The {@link JsonReader} of {@code core}
 * reads a document of at most {@value JsonReader#DEFAULT_MAX_DOCUMENT_SIZE} bytes (16 MiB), a text of at most
 * {@value JsonReader#DEFAULT_MAX_STRING_LENGTH} characters (1 MiB, the longest row) and a depth of at most
 * {@value JsonReader#DEFAULT_MAX_DEPTH}; a tile layer has at most {@link Integer#MAX_VALUE} cells, the product of the
 * width and the height, refused at {@code height}; a tile index is below {@link TileMap#MAX_TILES}, refused at its row.
 * At about 2.5 bytes a cell, a document holds some 6.7 million cells. A level past a limit is refused with the limit
 * named.
 * </p>
 *
 * <p>
 * <b>Tilesets</b> (ADR-0381). Read with a {@link TilesetLoader}, as {@link #load(Resources, ResourceKey, Schema,
 * ValuesCheck)} reads it, the level reads the tileset file of each tile layer, once per key and without its image, and
 * refuses at its row a tile outside its tileset or a tile flipped on its diagonal ({@code d}) while the tiles are not
 * square, and at the {@code tileset} of its layer a tileset whose cells have another size in pixels than those of the
 * tilesets of the layers before it: the tilesets of a level have one cell size. A tileset file that is missing or not
 * valid raises the error of its loader, located in that file. Read without one, the tiles are checked when the tile
 * maps of the level are created ({@link LevelMaps}).
 * </p>
 *
 * <p>
 * Stateless: any thread may read a level, a loading worker included (ADR-0019); the model read is immutable.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelReader
{
    /** Format of a level file. */
    public static final String FORMAT = "lionengine.level";
    /** Newest version of the format this reader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a level file, the one this reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return LevelSchema.SCHEMA;
    }

    /**
     * Reads a level from the root of its document, without its tileset files: the tiles are not checked against their
     * tilesets (for a check of the file alone, or a level whose tilesets are checked by {@link LevelMaps}).
     *
     * @param root The root value of the level file, read by a {@link JsonReader} (never {@code null}).
     * @param properties The schema of the level properties of the game, {@code null} for none (a level then has no
     *            property). Read through, never changed.
     * @param check The check of the values of the objects, called for each object in the order of the file;
     *            {@code null} to keep the values as they are.
     * @return The level.
     * @throws IllegalArgumentException If {@code root} is {@code null}.
     * @throws DefinitionException If the level is not valid, located in its file; or the check refuses values.
     * @throws ResourceException If the check cannot read a definition.
     * @since 11.0.0
     */
    public static Level read(JsonValue root, Schema properties, ValuesCheck check)
    {
        return read(root, properties, check, null);
    }

    /**
     * Reads a level from the root of its document, with the tileset files of its tile layers: each read once, without
     * its image, the tiles of each layer checked against its tileset at their row, the cell sizes of the tilesets
     * checked to be one.
     *
     * @param root The root value of the level file, read by a {@link JsonReader} (never {@code null}).
     * @param properties The schema of the level properties of the game, {@code null} for none (a level then has no
     *            property). Read through, never changed.
     * @param check The check of the values of the objects, called for each object in the order of the file;
     *            {@code null} to keep the values as they are.
     * @param tilesets The loader of the tileset files, over the resources of the level; {@code null} to leave the tiles
     *            unchecked, as {@link #read(JsonValue, Schema, ValuesCheck)}.
     * @return The level.
     * @throws IllegalArgumentException If {@code root} is {@code null}.
     * @throws DefinitionException If the level is not valid, located in its file, a tile is refused by its tileset,
     *             located at its row, or a tileset has another cell size, located at its layer; if a tileset file is
     *             not valid, located in that file; or the check refuses values.
     * @throws ResourceException If a tileset file is missing or cannot be read, or the check cannot read a definition.
     * @since 11.0.0
     */
    public static Level read(JsonValue root, Schema properties, ValuesCheck check, TilesetLoader tilesets)
    {
        LevelChecks.checkNotNull(root, "Root");
        return read(root, properties, check, tilesets, null);
    }

    /**
     * Loads a level file with the tileset files of its tile layers, as
     * {@link #read(JsonValue, Schema, ValuesCheck, TilesetLoader)} reads them, and the links of its exits checked:
     * the target level of each exit is read from the same resources for its entries only, once per key, and must have
     * the entry of the exit; an exit to the level itself is checked against its own entries. Each file is read with
     * the default limits of the {@link JsonReader} of {@code core}. To read a level alone, without the other files,
     * read its document with {@link #read(JsonValue, Schema, ValuesCheck, TilesetLoader)}.
     *
     * @param resources The resources the level is read from (never {@code null}).
     * @param key The resource key of the level file (never {@code null}).
     * @param properties The schema of the level properties of the game, {@code null} for none.
     * @param check The check of the values of the objects, {@code null} to keep the values as they are.
     * @return The level.
     * @throws IllegalArgumentException If {@code resources} or {@code key} is {@code null}.
     * @throws ResourceException If the file or a tileset file is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}), or the check cannot read a definition.
     * @throws DefinitionException If the file is not valid JSON or past a limit, the level is not valid, a tile is
     *             refused by its tileset or a tileset file is not valid; a target level of an exit cannot be read
     *             (missing, not valid), located at the {@code level} of the exit, its cause the error of the target, or
     *             has no entry of the name, located at the {@code entry} of the exit; or the check refuses values.
     * @since 11.0.0
     */
    public static Level load(Resources resources, ResourceKey key, Schema properties, ValuesCheck check)
    {
        LevelChecks.checkNotNull(resources, "Resources");
        LevelChecks.checkNotNull(key, "Key");
        final JsonReader reader = new JsonReader();
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        return read(reader.read(bytes, key.path()),
                    properties,
                    check,
                    new TilesetLoader(resources, reader),
                    new LevelLinks(resources, key, reader));
    }

    /**
     * Reads a level from the root of its document.
     *
     * @param root The root value of the level file.
     * @param properties The schema of the level properties of the game, {@code null} for none.
     * @param check The check of the values of the objects, {@code null} for none.
     * @param tilesets The loader of the tileset files, {@code null} to leave the tiles unchecked.
     * @param links The check of the links of the exits, {@code null} to leave them unchecked.
     * @return The level.
     */
    private static Level read(JsonValue root,
                              Schema properties,
                              ValuesCheck check,
                              TilesetLoader tilesets,
                              LevelLinks links)
    {
        LevelTilesets read = null;
        if (tilesets != null)
        {
            read = new LevelTilesets(tilesets);
        }
        return LevelFile.read(new Configuration(root.asObject()), properties, check, read, links);
    }

    /**
     * Private constructor.
     */
    private LevelReader()
    {
        throw new UnsupportedOperationException();
    }
}
