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
package com.b3dgs.lionengine.tilemap;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads a tileset file of the engine, {@code "format": "lionengine.tileset"}, {@code "version": 1}, and puts its sheet
 * in a {@link SheetGroup} under the key of the file, the id a {@link TileMap} is created over (REQ-MAP-020,
 * REQ-DEF-001, REQ-DEF-002, REQ-MAP-021, REQ-MAP-022, REQ-MAP-023, ADR-0028, ADR-0032, ADR-0388, ADR-0424).
 *
 * <p>
 * Members: {@code format} and {@code version} (ADR-0032); the image and its grid, as a sheet file gives them ({@link
 * com.b3dgs.lionengine.graphics.SheetLoader}): {@code image}, the resource key of the image (required), {@code
 * cellWidth} and {@code cellHeight}, the size of a tile in pixels (required, positive), {@code columns} and {@code
 * rows}, the numbers of tiles (required, positive, unlike a sheet file, so that the tiles are known without the image;
 * at most {@link TileMap#MAX_TILES} tiles), {@code margin} and {@code spacing}, in pixels (optional, zero or positive,
 * {@code 0} by default); {@code autoTileRules}, the resource key of the {@code lionengine.autotile} rules file of the
 * tiles ({@link AutoTileRulesLoader}, optional, none by default); {@code tiles}, an array of entries (optional, empty
 * by default), each {@code tile}, a tile from {@code 0} below {@code columns * rows} given once (required), {@code
 * collision}, {@code "empty"} (the default), {@code "solid"}, {@code "one-way"} or {@code "slope"} (optional), {@code
 * slopeLeft} and {@code slopeRight}, the heights of the surface of a slope tile at its left and right edges as
 * fractions of the side of a cell in {@code [-1, 2]} (required on a slope tile, refused on another), {@code sides}, the
 * solid sides of an empty or slope tile among {@code "left"}, {@code "right"}, {@code "top"} and {@code "bottom"},
 * each at most once (optional, none by default, refused on a solid or one-way tile, the top refused on a slope tile,
 * REQ-MAP-021), {@code marks}, the marks of the tile, numbers in {@code [0, 31]} (optional, none by default,
 * REQ-MAP-023), and {@code animation} (optional), an object of the members of an animation of a sheet file:
 * {@code frames} (tiles of the tileset, at least one), {@code frameDuration} (seconds, positive), {@code
 * frameDurations} (optional, seconds, positive, one per frame, over {@code frameDuration}) and {@code loop}
 * ({@code once}, {@code loop} or {@code ping-pong}); {@code comment}, at any level. A tile not listed is empty and
 * still. Any other member is an error.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable file, rules file or image raises the {@link ResourceException} of its key; invalid
 * content raises a {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of
 * the faulty value: a tile or a frame outside the tileset, a tile given twice, a slope height outside {@code [-1, 2]}
 * or missing on a slope tile, a side given twice or refused by the collision of its tile, a mark outside
 * {@code [0, 31]}, a duration that is not positive, a rules file that is not valid for the tiles. Every check
 * is made before the sheet enters the group, so a failed load adds nothing to the group, but for an image that cannot
 * be decoded or whose grid does not fit, which fails while the sheet enters the group and adds nothing either. The
 * file is read whole, up to the document limit of the JSON reader, and its stream closed.
 * </p>
 *
 * <p>
 * The definition read ({@link TilesetDefinition}) gives the properties of the tiles to the tileset of each map created
 * over the sheet ({@link TilesetDefinition#apply(Tileset)}), so that several maps and several levels share one sheet.
 * The loader keeps no state between loads. {@link #read(ResourceKey)} reads no image and may run on a loading worker
 * (ADR-0019); {@link #load(SheetGroup, ResourceKey)} runs on the runtime thread, like the group, and so does
 * {@link #load(SheetGroup, ResourceKey, TilesetDefinition)}, which makes the sheet of a definition read before.
 * </p>
 *
 * @since 11.0.0
 */
public final class TilesetLoader
{
    /** Kind of the file. */
    public static final String FORMAT = "lionengine.tileset";
    /** Newest version read. */
    public static final int VERSION = 1;

    /** Name of the key argument, for the messages. */
    private static final String NAME_KEY = "Key";

    /**
     * Returns the schema of the root of a tileset file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The tiles and frames are also checked against the number of tiles, the heights
     * against the collision of their tile, and the grid against the image, which the schema cannot state.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return TilesetSchema.SCHEMA;
    }

    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;
    /** The reader of the auto-tiling rules files. */
    private final AutoTileRulesLoader rulesLoader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public TilesetLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TilesetLoader(Resources resources, JsonReader reader)
    {
        super();

        TiledMapLoader.checkNotNull(resources, "Resources");
        TiledMapLoader.checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
        rulesLoader = new AutoTileRulesLoader(resources, reader);
    }

    /**
     * Reads a tileset file and its rules file, without its image: for a tool that checks or writes files, or a level
     * whose tiles are checked before any image is read.
     *
     * @param key The key of the tileset file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws DefinitionException If the file or its rules file is not valid.
     * @throws ResourceException If the file or its rules file is missing or cannot be read.
     * @since 11.0.0
     */
    public TilesetDefinition read(ResourceKey key)
    {
        TiledMapLoader.checkNotNull(key, NAME_KEY);
        return readDefinition(readRoot(key));
    }

    /**
     * Reads a tileset file and its rules file, then puts its sheet in a group under the key of the file, unless the
     * group already holds a sheet under that key: that sheet is used as is, after a check that it has the cell size
     * and the number of tiles of the file, so that the maps of several levels share it. Give the result to the
     * tileset of each map created over the sheet ({@link TilesetDefinition#apply(Tileset)}).
     *
     * @param group The sheet group of the caller, receiving the sheet (never {@code null}).
     * @param key The key of the tileset file, also the id of the sheet (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released, used on another thread than its owner, or the image
     *             would exceed the limit of the cache.
     * @throws DefinitionException If the file or its rules file is not valid, the sheet of the group under the key
     *             differs from the file, or the grid does not fit in the image.
     * @throws ResourceException If the file, its rules file or its image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     * @since 11.0.0
     */
    public TilesetDefinition load(SheetGroup group, ResourceKey key)
    {
        checkUsable(group, key);
        final TilesetDefinition definition = read(key);
        load(group, key, definition);
        return definition;
    }

    /**
     * Puts the sheet of a tileset file already read in a group under the key of the file, as
     * {@link #load(SheetGroup, ResourceKey)} does, without reading the file or its rules file again: for a definition
     * read on a loading worker ({@link #read(ResourceKey)}), whose sheet is made on the runtime thread (ADR-0462).
     * Reads the image only, and only when the cache of the group does not hold it.
     *
     * @param group The sheet group of the caller, receiving the sheet (never {@code null}).
     * @param key The key of the tileset file, also the id of the sheet (never {@code null}).
     * @param definition The definition read from that file (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released, used on another thread than its owner, or the image
     *             would exceed the limit of the cache.
     * @throws DefinitionException If the sheet of the group under the key differs from the definition, or the grid does
     *             not fit in the image; located in the file the definition was read from.
     * @throws ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     * @since 11.0.0
     */
    public static void load(SheetGroup group, ResourceKey key, TilesetDefinition definition)
    {
        checkUsable(group, key);
        TiledMapLoader.checkNotNull(definition, "Definition");
        final TilesetSheet sheet = new TilesetSheet(key,
                                                    definition,
                                                    true,
                                                    definition.getSource(),
                                                    TilesetSchema.COLUMNS.getName(),
                                                    TilesetSchema.IMAGE.getName());
        if (group.has(key))
        {
            sheet.checkSheet(group.get(key));
        }
        else
        {
            sheet.addTo(group);
        }
    }

    /**
     * Checks the group and the key of a load.
     *
     * @param group The sheet group.
     * @param key The key of the tileset file.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner.
     */
    private static void checkUsable(SheetGroup group, ResourceKey key)
    {
        TiledMapLoader.checkNotNull(group, "Group");
        TiledMapLoader.checkNotNull(key, NAME_KEY);
        TiledMapLoader.checkUsable(group);
    }

    /**
     * Reads the root of a tileset file already parsed, and its rules file.
     *
     * @param root The root of the file.
     * @return The definition.
     * @throws DefinitionException If the file or its rules file is not valid.
     * @throws ResourceException If the rules file is missing or cannot be read.
     */
    TilesetDefinition readDefinition(Configuration root)
    {
        return TilesetReader.read(root, rulesLoader);
    }

    /**
     * Reads a JSON file whose root is an object.
     *
     * @param key The key of the file.
     * @return The root object.
     * @throws DefinitionException If the file is not valid JSON or its root is not an object.
     * @throws ResourceException If the file is missing or cannot be read.
     */
    private Configuration readRoot(ResourceKey key)
    {
        return new Configuration(resources.readJson(key, reader).asObject());
    }
}
