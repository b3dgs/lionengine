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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the levels of the LDtk level editor, from its JSON project file ({@code .ldtk}), within the subset of the
 * engine (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267); the JSON is read by the reader of {@code core}, with no
 * library.
 *
 * <p>
 * Accepted: a project of {@code jsonVersion} of major version {@code 1} and of one world, a level chosen by its
 * {@code identifier}, held in the project or saved in its own file ({@code .ldtkl}, named by the
 * {@code externalRelPath} of the level, relative to the project file). Each layer with a tileset
 * ({@code __tilesetDefUid}) is a {@link TileMap} of {@code __cWid} x {@code __cHei} cells, named by its
 * {@code __identifier}: a {@code Tiles} layer with its {@code gridTiles}, an {@code AutoLayer} or an {@code IntGrid}
 * layer with its {@code autoLayerTiles}. A layer with a tileset and no tile is an empty map. Each entity of an
 * {@code Entities} layer is an {@link LdtkEntity} of {@link LdtkLevel#objects()}, with its fields: those of the bottom
 * layer first, each layer in the order of the file.
 * </p>
 *
 * <p>
 * Refused with a {@link DefinitionException}: another major version, a project of several worlds ({@code worlds} not
 * empty), an unknown level, an unknown layer type, tiles in a layer without tileset, an unknown tileset uid, a tileset
 * without image ({@code relPath}) or of LDtk's embedded atlas ({@code embedAtlas}), a tileset whose
 * {@code tileGridSize} differs from the {@code __gridSize} of its layer, two tilesets of one image with different
 * grids, a tile position that is not two integers, a multiple of the grid, inside the layer, a tile {@code t} outside
 * the tileset, flips {@code f} with other bits than the two flips, a tile of a tag outside the tileset, a tile tagged
 * with two of solid, one-way and slope, a slope tile without valid heights; an entity whose position or pivot is not
 * two numbers, whose pivot is outside {@code [0, 1]}, whose size is negative; a field of an unknown type, of a value of
 * the wrong JSON kind, a point without its cell, a reference without its {@code entityIid}, a tile that is not one cell
 * of the grid of its tileset. Ignored: an {@code IntGrid} layer without tileset (its values), the level fields and its
 * background, the layer fields (visibility, opacity, offsets, parallax), the alpha {@code a} and the source
 * {@code src} of a tile, the tags, the tile and the color of an entity, the tilesets no layer uses, and every field
 * this list does not name, so that files of newer LDtk 1.x versions still load.
 * </p>
 *
 * <p>
 * Conversions: LDtk lists the layers from the top one; the maps are returned from the bottom one, so that the first
 * one is drawn first. LDtk places a tile by its pixel position {@code px} from the top-left corner of the layer; the
 * rows are turned, so the bottom row of the editor is the bottom row of the map ({@code ty = __cHei - 1 - y / grid}),
 * and the cells start from the bottom-left one (ADR-0028, decision 2). The tile {@code t} is the cell index of the
 * tileset sheet; its flips {@code f} give the orientation of the cell ({@link TileMap#getOrientation(int, int)}): bit
 * {@code 0} {@link TileOrientation#FLIP_HORIZONTAL}, bit {@code 1} {@link TileOrientation#FLIP_VERTICAL}. Stacked tiles
 * (several tiles in one cell, as the rules of an auto layer make them): the first of a cell in the order of the file
 * stays in the map of its layer, the second goes to a second map, and so on; the extra maps follow their layer, drawn
 * over it, named after it with the suffix {@code #2}, {@code #3} and so on. The maps keep the default placement
 * ({@link TileMap#setPlacement(double, double, double)}): a game places the layers of another grid size itself. An
 * entity is placed from its pivot ({@code px}, {@code __pivot}, {@code width}, {@code height}) in cells of the grid of
 * its layer from the bottom-left corner, Y up, as {@link TiledObject}; its fields are texts ({@link LdtkEntity}).
 * </p>
 *
 * <p>
 * Tilesets: the {@code relPath} of a tileset is resolved relative to the project file, even for a level in its own
 * file; {@code ..} is allowed while the path stays inside the root of the resources. The grid of its sheet has square
 * cells of {@code tileGridSize} pixels, {@code __cWid} columns, {@code __cHei} rows, {@code padding} as margin and
 * {@code spacing}. The sheet id is the key of the image: the sheet enters the group once, and a sheet already there
 * under that id is shared after a check of its cell size and cell count (ADR-0088). Each map has its own
 * {@link Tileset}, with the collision of the enum tags of its tileset ({@code tagsSourceEnumUid}, {@code enumTags}):
 * the tiles of a value {@code solid} are {@link TileCollision#SOLID}, those of {@code one-way} or {@code one_way}
 * {@link TileCollision#ONE_WAY}, those of {@code slope} {@link TileCollision#SLOPE}, case ignored; other values are
 * ignored. The heights of a slope tile are in the {@code customData} of its tileset: the {@code data} of the entry of
 * its {@code tileId} is the JSON object {@code {"slope-left": 0, "slope-right": 1}}, two numbers in {@code [-1, 2]},
 * named as the properties of a Tiled slope (ADR-0240).
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable project, level file or image raises the
 * {@link com.b3dgs.lionengine.resources.ResourceException} of its key; invalid content raises a
 * {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of the faulty value.
 * The project, the level, every layer, tile, tileset and entity are read and checked, a sheet already in the group
 * compared and the existence of every new image checked, before a sheet enters the group: such a failed load leaves
 * the group unchanged and holds no handle. An image that exists but cannot be read or decoded, or whose grid does not
 * fit, fails while the sheets enter the group: the sheets of the tilesets before it stay in the group, released with
 * it. Each file is read whole, up to the document limit of the JSON reader. Threads: runtime thread only, like the
 * group; the loader keeps no state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class LdtkMapLoader
{
    /** Field of the layers of a level. */
    private static final String LAYERS = "layerInstances";
    /** Field of the file of a level saved in its own file. */
    private static final String EXTERNAL_PATH = "externalRelPath";

    /** The resources of the projects. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the projects are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public LdtkMapLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the projects are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public LdtkMapLoader(Resources resources, JsonReader reader)
    {
        super();

        TiledMapLoader.checkNotNull(resources, "Resources");
        TiledMapLoader.checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads a level of a project: one tile map per layer with a tileset, from the bottom layer, the extra maps of
     * stacked tiles after their layer, and the entities.
     *
     * @param group The sheet group of the caller, receiving the sheets of the tilesets.
     * @param key The key of the project, a {@code .ldtk} file.
     * @param level The identifier of the level.
     * @return The tile maps, their names and the entities; the caller closes the maps ({@link LdtkLevel#close()}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner, or an image
     *             would exceed the limit of the cache.
     * @throws DefinitionException If the project, the level, a layer, a tile, a tileset, an entity or a field is not
     *             valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the project, the file of the level or an image is
     *             missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @since 11.0.0
     */
    public LdtkLevel load(SheetGroup group, ResourceKey key, String level)
    {
        TiledMapLoader.checkNotNull(group, "Group");
        TiledMapLoader.checkNotNull(key, "Key");
        TiledMapLoader.checkNotNull(level, "Level");
        TiledMapLoader.checkUsable(group);
        final LdtkProject project = new LdtkProject(key, read(key));
        final Configuration found = readLevel(project, project.findLevel(level));
        final JsonArray instances = found.getArray(LAYERS);
        final List<LdtkLayer> layers = LdtkLayer.read(instances, project);
        final List<LdtkEntity> objects = LdtkEntities.read(instances, project);
        final List<LdtkTileset> tilesets = distinct(layers);
        check(group, tilesets);
        for (final LdtkTileset tileset : tilesets)
        {
            tileset.addTo(group);
        }
        return build(group, layers, objects);
    }

    /**
     * Checks every tileset against the group before any sheet enters it: its image exists, and a sheet of its key
     * already in the group fits its grid.
     *
     * @param group The sheet group.
     * @param tilesets The tilesets, one per image.
     * @throws DefinitionException If a sheet of the group does not fit its tileset.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or cannot be read.
     */
    private void check(SheetGroup group, List<LdtkTileset> tilesets)
    {
        for (final LdtkTileset tileset : tilesets)
        {
            tileset.check(group, resources);
        }
    }

    /**
     * Returns the tilesets of the layers, one per image, checking that the tilesets of one image have the same grid.
     *
     * @param layers The layers.
     * @return The tilesets, one per image, in the order of their first layer.
     * @throws DefinitionException If two tilesets of one image have different grids.
     */
    private static List<LdtkTileset> distinct(List<LdtkLayer> layers)
    {
        final Map<ResourceKey, LdtkTileset> tilesets = new LinkedHashMap<>();
        for (final LdtkLayer layer : layers)
        {
            final LdtkTileset tileset = layer.getTileset();
            final LdtkTileset first = tilesets.putIfAbsent(tileset.getId(), tileset);
            if (first != null)
            {
                first.checkSameGrid(tileset);
            }
        }
        return new ArrayList<>(tilesets.values());
    }

    /**
     * Creates the tile map of each layer and of its stacked tiles, over the sheets of the group.
     *
     * @param group The sheet group, holding the sheets of the tilesets.
     * @param layers The layers, from the bottom one.
     * @param objects The entities; unmodifiable.
     * @return The level.
     */
    private static LdtkLevel build(SheetGroup group, List<LdtkLayer> layers, List<LdtkEntity> objects)
    {
        final List<String> names = new ArrayList<>();
        final List<TileMap> maps = new ArrayList<>();
        for (final LdtkLayer layer : layers)
        {
            final LdtkTileset tileset = layer.getTileset();
            final List<int[]> stacks = layer.getCells();
            final int count = stacks.size();
            for (int i = 0; i < count; i++)
            {
                final int[] cells = stacks.get(i);
                final TileMap map = new TileMap(group, tileset.getId(), layer.getWidth(), layer.getHeight());
                System.arraycopy(cells, 0, map.getCells(), 0, cells.length);
                tileset.setCollisions(map.getTileset());
                names.add(layer.getName(i));
                maps.add(map);
            }
        }
        return new LdtkLevel(Collections.unmodifiableList(names), Collections.unmodifiableList(maps), objects);
    }

    /**
     * Returns the level object, from its own file when the level is saved in one.
     *
     * @param project The project.
     * @param level The level object of the project.
     * @return The level object holding its layers.
     * @throws DefinitionException If the path of the file is not valid, or the file is not a JSON object.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    private Configuration readLevel(LdtkProject project, JsonObject level)
    {
        final Configuration configuration = new Configuration(level);
        final String path = LdtkProject.readText(level, EXTERNAL_PATH);
        if (path == null)
        {
            return configuration;
        }
        final ResourceKey file = TiledTileset.resolve(configuration, EXTERNAL_PATH, project.getKey(), path);
        return new Configuration(read(file));
    }

    /**
     * Reads a JSON file whose root is an object.
     *
     * @param key The key of the file.
     * @return The root object.
     * @throws DefinitionException If the file is not valid JSON or its root is not an object.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    private JsonObject read(ResourceKey key)
    {
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        return reader.read(bytes, key.path()).asObject();
    }
}
