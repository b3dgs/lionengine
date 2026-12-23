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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.level.TileBlocks;
import com.b3dgs.lionengine.level.TileBlocksLoader;
import com.b3dgs.lionengine.level.TileBlocksWriter;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.LdtkEntity;
import com.b3dgs.lionengine.tilemap.LdtkLevel;
import com.b3dgs.lionengine.tilemap.LdtkMapLoader;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileFill;
import com.b3dgs.lionengine.tilemap.TileFillResult;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.tilemap.TileMapOverview;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Runs {@code tilemap} on Android API 26 (ADR-0044): a new map is empty, tiles are set, read and cleared by tile
 * coordinates from the bottom-left cell, a cell beyond each edge and a tile outside the tileset are refused, invalid
 * sizes and a number of cells above {@code Integer.MAX_VALUE} are refused without acquiring the tileset, and the map
 * keeps the tileset image after the scene released its group until it is closed, once, after which it refuses every
 * use; rendering adds one command per visible non-empty tile, the bottom row at the bottom of the view, with the
 * margin, and nothing for a rectangle outside the map (ADR-0087); a Tiled JSON map loads with its rows flipped from
 * a JSON array and from base64 data, uncompressed, zlib and gzip through {@code java.util.zip}, and corrupt or
 * truncated compressed data is refused (ADR-0088); destroying a tile empties it, its neighbors take the tiles of the
 * auto-tiling rules, given in code or by the Tiled tileset property {@code autotile}, and the tile-changed listener
 * receives each change in order, the next rendering drawing the hole (ADR-0089); the shape query finds one box per
 * solid cell in the world placement, row by row from the bottom-left, nothing outside the map, and follows set,
 * clear and destroy, the collision coming from the code or from the Tiled tile property {@code collision}
 * (ADR-0090), the one-way platforms found apart by the platform query (ADR-0132), and the objects of the object
 * layers (ADR-0136); a cell holds one of eight orientations, drawn turned about the center of its tile and read from
 * the flip flags of Tiled (ADR-0229, ADR-0231); an animated tile shows the frame its steps reached in every cell, the
 * chunks drawing it over their bake, and the Tiled loader reads the {@code animation} arrays (ADR-0236); an LDtk
 * level saved in its own file loads as one tile map per layer with a tileset, from the bottom one, its rows turned,
 * its flips read, its stacked tiles in an extra map and the collision of the enum tags, and an invalid project is
 * refused at its JSON path, the group unchanged (ADR-0229, ADR-0264); an area and the whole map are auto-tiled, and a
 * placed cell takes the tile of its rule with its neighbors (ADR-0275); the overview of two layers composes their
 * colors, shows a change after its update in a new texture, is drawn by one entry and turns a point into a cell
 * (ADR-0282). Expected values are the ones of the JVM tests
 * of {@code lionengine-tilemap} (TileMapTest, TileMapRenderTest, TiledMapLoaderTest, TileMapDestroyTest,
 * TileMapAutoTileTest, TileMapOverviewTest, AutoTileRulesLoaderTest, TileMapCollisionTest, TileMapOrientationTest,
 * TileMapAnimationTest, TileMapAnimationRenderTest, LdtkMapLoaderTest); the terrain auto-tiling of a map of two
 * terrains with a join, in code and from a version 2 rules file, with the tiles of TileMapTerrainTest and
 * AutoTileRulesLoaderTerrainTest computed on the JVM (REQ-MAP-018, ADR-0318), and the terrain rules of the edge wang
 * set of a Tiled tileset with the values of TiledWangSetTest (REQ-MAP-019, ADR-0319). The classes, the adjacency, the
 * fill of a hole and the blocks of the learnt tiling run with the values of TileClassesTest, TileAdjacencyTest,
 * TileFillTest, TileBlockTest and TileBlocksLoaderTest (REQ-MAP-024, REQ-MAP-025, ADR-0434). The tileset image comes
 * from a stand-in decoder, so that the test needs no image encoder.
 */
@RunWith(AndroidJUnit4.class)
public final class TileMapTest
{
    /** Key of the tileset image, decoded by the stand-in decoder. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.raw");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Width of the map in tiles. */
    private static final int WIDTH = 5;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 3;
    /** Number of tiles of the tileset: 3 by 2 cells of 16 pixels in a 48 by 32 image. */
    private static final int TILE_COUNT = 6;
    /** Key of the Tiled map, next to the tileset image. */
    private static final ResourceKey LEVEL = new ResourceKey("tiles/level.tmj");
    /** Tiled map of 3 by 2 tiles with an embedded tileset, the image next to the map; DATA is the layer data. */
    private static final String TILED = "{\"orientation\": \"orthogonal\", \"infinite\": false, \"width\": 3, "
                                        + "\"height\": 2, \"tilewidth\": 16, \"tileheight\": 16, \"layers\": "
                                        + "[{\"type\": \"tilelayer\", \"width\": 3, \"height\": 2, DATA}], "
                                        + "\"tilesets\": [{\"firstgid\": 1, \"image\": \"ground.raw\", "
                                        + "\"tilewidth\": 16, \"tileheight\": 16, \"columns\": 3, "
                                        + "\"tilecount\": 6}]}";
    /** Key of the LDtk project, next to the tileset image. */
    private static final ResourceKey PROJECT = new ResourceKey("tiles/world.ldtk");
    /** Key of the file of its level, relative to the project: {@code world/Level_0.ldtkl}. */
    private static final ResourceKey LEVEL_FILE = new ResourceKey("tiles/world/Level_0.ldtkl");
    /** LDtk project of one level saved in its own file; its tileset, the 3 by 2 tiles of the image, tagged. */
    private static final String LDTK = "{\"jsonVersion\": \"1.5.3\", \"worlds\": [], \"defs\": {\"tilesets\": "
                                       + "[{\"__cWid\": 3, \"__cHei\": 2, \"identifier\": \"Ground\", \"uid\": 1, "
                                       + "\"relPath\": \"ground.raw\", \"embedAtlas\": null, \"tileGridSize\": 16, "
                                       + "\"spacing\": 0, \"padding\": 0, \"tagsSourceEnumUid\": 2, \"enumTags\": "
                                       + "[{\"enumValueId\": \"Solid\", \"tileIds\": [0]}, {\"enumValueId\": "
                                       + "\"One_way\", \"tileIds\": [1]}]}]}, \"levels\": [{\"identifier\": "
                                       + "\"Level_0\", \"externalRelPath\": \"world/Level_0.ldtkl\", "
                                       + "\"layerInstances\": null}]}";
    /** Its level, from the top layer: tiles with TILE, an integer grid without tileset, auto tiles two in a cell. */
    private static final String LDTK_LEVEL = "{\"identifier\": \"Level_0\", \"layerInstances\": "
                                             + "[{\"__identifier\": \"Top\", \"__type\": \"Tiles\", "
                                             + "\"__cWid\": 3, \"__cHei\": 2, \"__gridSize\": 16, "
                                             + "\"__tilesetDefUid\": 1, \"gridTiles\": [TILE], "
                                             + "\"autoLayerTiles\": []}, {\"__identifier\": \"Values\", "
                                             + "\"__type\": \"IntGrid\", \"__tilesetDefUid\": null, "
                                             + "\"gridTiles\": [], \"autoLayerTiles\": []}, "
                                             + "{\"__identifier\": \"Ground\", \"__type\": \"AutoLayer\", "
                                             + "\"__cWid\": 3, \"__cHei\": 2, \"__gridSize\": 16, "
                                             + "\"__tilesetDefUid\": 1, \"gridTiles\": [], \"autoLayerTiles\": "
                                             + "[{\"px\": [0, 16], \"t\": 0, \"f\": 0}, {\"px\": [0, 16], "
                                             + "\"t\": 4, \"f\": 0}, {\"px\": [32, 0], \"t\": 1, \"f\": 0}]}]}";
    /** Global tile ids 1, 2, 0, 0, 3, 6 as 32-bit little-endian values in base64, from the JVM. */
    private static final String BASE64 = "AQAAAAIAAAAAAAAAAAAAAAMAAAAGAAAA";
    /** The same ids compressed with zlib by {@code java.util.zip.Deflater} on the JVM, in base64. */
    private static final String ZLIB = "eJxjZGBgYGJAAGYgZgNiAACIAA0=";
    /** The same ids compressed with {@code java.util.zip.GZIPOutputStream} on the JVM, in base64. */
    private static final String GZIP = "H4sIAAAAAAAA/2NkYGBgYkAAZiBmA2IAtIHOQxgAAAA=";

    /**
     * Creates the test.
     */
    public TileMapTest()
    {
        super();
    }

    /**
     * Creates a cache whose stand-in decoder gives a 48 by 32 image to the keys ending with {@code raw}, with the
     * tileset image in memory.
     *
     * @param textures The texture store.
     * @return The cache.
     * @throws IOException If the image cannot be written.
     */
    private static ImageCache createCache(TextureStore textures) throws IOException
    {
        return createCache(textures, new MemoryProvider());
    }

    /**
     * Creates a cache over a memory provider, with the tileset image written into it, whose stand-in decoder gives a
     * 48 by 32 image to the keys ending with {@code raw}.
     *
     * @param textures The texture store.
     * @param memory The memory provider.
     * @return The cache.
     * @throws IOException If the image cannot be written.
     */
    private static ImageCache createCache(TextureStore textures, MemoryProvider memory) throws IOException
    {
        try (OutputStream output = memory.openWrite(IMAGE))
        {
            output.write(0);
        }
        final ImageCache cache = new ImageCache(new Resources(memory), textures);
        cache.setDecoder("raw", input -> new PixelBuffer(48, 32));
        return cache;
    }

    /**
     * A new map has its size, the tile size of the sheet and only empty cells; set, get and clear work at the four
     * corners from the bottom-left cell, a cell beyond each edge and a tile outside the tileset are refused, and a
     * refused change changes nothing (REQ-MAP-001, REQ-MAP-003).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testGrid() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);

        assertEquals(WIDTH, map.getWidth());
        assertEquals(HEIGHT, map.getHeight());
        assertEquals(16, map.getTileWidth());
        assertEquals(16, map.getTileHeight());
        assertEquals(TILE_COUNT, map.getTileset().getTileCount());
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                assertTrue(map.isEmpty(tx, ty));
            }
        }

        map.set(0, 0, 1);
        map.set(WIDTH - 1, 0, 2);
        map.set(0, HEIGHT - 1, 3);
        map.set(WIDTH - 1, HEIGHT - 1, TILE_COUNT - 1);
        map.clear(0, HEIGHT - 1);
        map.set(2, 1, TileMap.EMPTY);

        assertEquals(1, map.get(0, 0));
        assertEquals(2, map.get(WIDTH - 1, 0));
        assertEquals(TileMap.EMPTY, map.get(0, HEIGHT - 1));
        assertEquals(TILE_COUNT - 1, map.get(WIDTH - 1, HEIGHT - 1));
        assertTrue(map.isEmpty(2, 1));
        final int[][] outside = {{-1, 0}, {WIDTH, 0}, {0, -1}, {0, HEIGHT}, {Integer.MIN_VALUE, Integer.MAX_VALUE}};
        for (final int[] cell : outside)
        {
            assertThrows(IndexOutOfBoundsException.class, () -> map.get(cell[0], cell[1]));
            assertThrows(IndexOutOfBoundsException.class, () -> map.set(cell[0], cell[1], 1));
            assertThrows(IndexOutOfBoundsException.class, () -> map.clear(cell[0], cell[1]));
        }
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, TILE_COUNT));
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, -2));
        assertEquals(1, map.get(0, 0));
        map.close();
        group.release();
    }

    /**
     * Sizes below {@code 1}, a number of cells above {@code Integer.MAX_VALUE} and a tileset not in the group are
     * refused without acquiring a handle on the group.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testRefusedMaps() throws IOException
    {
        final ImageCache cache = createCache(new Textures());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final ResourceKey unknown = new ResourceKey("tiles/water.tsj");

        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, 65_536, 65_536));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(group, TILES, Integer.MAX_VALUE, 2));
        assertThrows(IllegalArgumentException.class, () -> new TileMap(null, TILES, 1, 1));
        assertThrows(IllegalStateException.class, () -> new TileMap(group, unknown, 1, 1));

        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * The map keeps the tileset image after the scene released its group, releases it with its texture when closed,
     * once, and then refuses every use, on the map and its tileset (REQ-RES-003, REQ-RES-005, ADR-0028).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testTilesetRelease() throws IOException
    {
        final Textures textures = new Textures();
        final ImageCache cache = createCache(textures);
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();

        group.release();
        assertEquals(1, cache.size());
        assertEquals(1, textures.alive.size());
        assertEquals(TILES, tileset.getId());

        map.close();
        map.close();

        assertTrue(map.isClosed());
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
        assertThrows(IllegalStateException.class, map::getWidth);
        assertThrows(IllegalStateException.class, () -> map.get(0, 0));
        assertThrows(IllegalStateException.class, () -> map.set(0, 0, 1));
        assertThrows(IllegalStateException.class, () -> map.clear(0, 0));
        assertThrows(IllegalStateException.class, tileset::getSheet);
    }

    /**
     * Rendering adds one command per non-empty tile of the rectangle plus the margin, with the source rectangle of its
     * sheet cell, its position relative to the view with the bottom row at the bottom (Y flip) and the layer of the
     * map; a rectangle outside the map, even at the ends of the {@code int} range, adds nothing; rendering never
     * changes the map, and a closed map refuses it (REQ-MAP-005, REQ-LOOP-006, ADR-0087).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testRender() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, (tx + ty * WIDTH) % TILE_COUNT);
            }
        }
        map.clear(1, 1);
        final CommandBuffer commands = new CommandBuffer(320, 320, 1);

        assertEquals(TileMap.DEFAULT_RENDER_MARGIN, map.getRenderMargin());
        map.setRenderMargin(0);
        map.setLayer(2);
        map.render(commands, 0, 0, WIDTH * 16, HEIGHT * 16);

        assertEquals(WIDTH * HEIGHT - 1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX(), 0.0F);
        assertEquals(0.0F, command.getY(), 0.0F);
        assertEquals(16, command.getSourceX());
        assertEquals(16, command.getSourceY());
        assertEquals(2, command.getLayer());
        final int last = commands.size() - 1;
        commands.readEntry(last, command);
        assertEquals((WIDTH - 1) * 16.0F, command.getX(), 0.0F);
        assertEquals((HEIGHT - 1) * 16.0F, command.getY(), 0.0F);
        assertEquals(16, command.getSourceX());
        assertEquals(16, command.getSourceY());

        commands.clear();
        map.render(commands, 8, 4, 32, 16);
        assertEquals(5, commands.size());
        commands.readEntry(2, command);
        assertEquals(-8.0F, command.getX(), 0.0F);
        assertEquals(4.0F, command.getY(), 0.0F);

        commands.clear();
        map.setRenderMargin(1);
        map.render(commands, 16, 16, 16, 16);
        assertEquals(8, commands.size());
        commands.readEntry(0, command);
        assertEquals(-16.0F, command.getX(), 0.0F);
        assertEquals(-16.0F, command.getY(), 0.0F);

        commands.clear();
        map.setRenderMargin(0);
        map.render(commands, -1000, -1000, 900, 900);
        map.render(commands, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        map.render(commands, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(0, commands.size());
        assertThrows(IllegalArgumentException.class, () -> map.setRenderMargin(-1));
        assertThrows(IllegalArgumentException.class, () -> map.render(commands, 0, 0, 0, 1));
        assertTrue(map.isEmpty(1, 1));
        assertEquals(1, map.get(1, 0));

        map.close();
        assertThrows(IllegalStateException.class, () -> map.render(commands, 0, 0, 1, 1));
        group.release();
    }

    /**
     * Loads a Tiled map whose layer data is given.
     *
     * @param data The data fields of the tile layer.
     * @return The map, open.
     * @throws IOException If a resource cannot be written.
     */
    private static TileMap loadTiled(String data) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(LEVEL))
        {
            output.write(TILED.replace("DATA", data).getBytes(StandardCharsets.UTF_8));
        }
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final TileMap map = new TiledMapLoader(new Resources(memory)).load(group, LEVEL);
        group.release();
        return map;
    }

    /**
     * A Tiled map loads from a JSON array and from base64 data, uncompressed, zlib and gzip through
     * {@code java.util.zip}, with the same cells: the top row of the file is the top row of the map, a global tile id
     * of {@code 0} is empty and any other is {@code gid - 1} (REQ-MAP-004, ADR-0028, ADR-0088).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadTiled() throws IOException
    {
        final String[] data =
        {
            "\"data\": [1, 2, 0, 0, 3, 6]",
            "\"encoding\": \"base64\", \"data\": \"" + BASE64 + "\"",
            "\"encoding\": \"base64\", \"compression\": \"zlib\", \"data\": \"" + ZLIB + "\"",
            "\"encoding\": \"base64\", \"compression\": \"gzip\", \"data\": \"" + GZIP + "\""
        };
        for (final String fields : data)
        {
            final TileMap map = loadTiled(fields);

            assertEquals(3, map.getWidth());
            assertEquals(2, map.getHeight());
            assertEquals(LEVEL, map.getTileset().getId());
            assertEquals(0, map.get(0, 1));
            assertEquals(1, map.get(1, 1));
            assertEquals(TileMap.EMPTY, map.get(2, 1));
            assertEquals(TileMap.EMPTY, map.get(0, 0));
            assertEquals(2, map.get(1, 0));
            assertEquals(5, map.get(2, 0));
            map.close();
        }
    }

    /**
     * Corrupt and truncated zlib and gzip data, the hexagonal rotation flag and a flip flag on an empty cell are
     * refused with a definition exception (ADR-0032, ADR-0088, ADR-0231).
     */
    @Test
    public void testRefusedTiled()
    {
        final String zlib = "\"encoding\": \"base64\", \"compression\": \"zlib\", \"data\": ";
        final String gzip = "\"encoding\": \"base64\", \"compression\": \"gzip\", \"data\": ";
        final String[][] cases =
        {
            {zlib + "\"AQIDBAUGBwg=\"", "Invalid zlib data: "},
            {zlib + '"' + ZLIB.substring(0, 16) + '"', "Invalid zlib data: "},
            {gzip + "\"AQIDBAUGBwg=\"", "Invalid gzip data: "},
            {gzip + '"' + GZIP.substring(0, 32) + '"', "Invalid gzip data: "},
            {"\"data\": [1, 2, 0, 0, 3, 268435462]", "Hexagonal rotation flag is not supported: gid 268435462"},
            {"\"data\": [1, 2, 0, 0, 3, 2147483648]", "Flip flags on an empty cell: gid 2147483648"}
        };
        for (final String[] refused : cases)
        {
            final DefinitionException exception = assertThrows(DefinitionException.class,
                                                               () -> loadTiled(refused[0]));
            assertTrue(exception.getMessage(), exception.getMessage().startsWith(refused[1]));
        }
    }

    /**
     * A cell holds a tile and one of eight orientations, an empty cell none; an orientation outside {@code [0, 7]} or
     * with an empty cell is refused, nothing changed; a change of the orientation alone is reported with the same old
     * and new tile; an upright cell is drawn at its top-left corner as before, an oriented one turned about the center
     * of its tile by the scale and rotation of its orientation; the Tiled loader reads the flip flags, bit 31
     * horizontal, bit 30 vertical, bit 29 diagonal (REQ-MAP-012, ADR-0229, ADR-0231).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testOrientations() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, TileOrientation.COUNT, 1);
        final int[] changes = new int[1];
        map.addTileChangedListener((tx, ty, old, tile) -> changes[0]++);
        for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
        {
            map.set(orientation, 0, 4, orientation);
            assertEquals(4, map.get(orientation, 0));
            assertEquals(orientation, map.getOrientation(orientation, 0));
        }
        assertEquals(TileOrientation.COUNT, changes[0]);
        map.set(1, 0, 4, TileOrientation.FLIP_HORIZONTAL);
        assertEquals(TileOrientation.COUNT, changes[0]);
        map.set(1, 0, 4);
        assertEquals(TileOrientation.COUNT + 1, changes[0]);
        assertEquals(TileOrientation.NONE, map.getOrientation(1, 0));
        map.set(1, 0, 4, TileOrientation.FLIP_HORIZONTAL);
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, 4, TileOrientation.COUNT));
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, 4, -1));
        assertThrows(IllegalArgumentException.class, () -> map.set(0, 0, TileMap.EMPTY, 1));
        assertEquals(TileOrientation.NONE, map.getOrientation(0, 0));

        final CommandBuffer commands = new CommandBuffer(320, 320, 1);
        map.setRenderMargin(0);
        map.render(commands, 0, 0, TileOrientation.COUNT * 16, 16);
        assertEquals(TileOrientation.COUNT, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX(), 0.0F);
        assertEquals(0.0F, command.getPivotX(), 0.0F);
        assertEquals(1.0F, command.getScaleX(), 0.0F);
        final float[] scaleX =
        {
            1.0F, -1.0F, 1.0F, -1.0F, -1.0F, 1.0F, 1.0F, -1.0F
        };
        final float[] scaleY =
        {
            1.0F, 1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F, 1.0F
        };
        final float[] rotation =
        {
            0.0F, 0.0F, 0.0F, 0.0F, 90.0F, 270.0F, 90.0F, 270.0F
        };
        for (int orientation = 1; orientation < TileOrientation.COUNT; orientation++)
        {
            commands.readEntry(orientation, command);
            assertEquals(orientation * 16.0F + 8.0F, command.getX(), 0.0F);
            assertEquals(8.0F, command.getY(), 0.0F);
            assertEquals(8.0F, command.getPivotX(), 0.0F);
            assertEquals(8.0F, command.getPivotY(), 0.0F);
            assertEquals(scaleX[orientation], command.getScaleX(), 0.0F);
            assertEquals(scaleY[orientation], command.getScaleY(), 0.0F);
            assertEquals(rotation[orientation], command.getRotation(), 0.0F);
        }
        map.close();
        group.release();

        final TileMap loaded = loadTiled("\"data\": [2147483649, 1073741826, 536870915, 0, 3758096387, 6]");
        try
        {
            assertEquals(0, loaded.get(0, 1));
            assertEquals(TileOrientation.FLIP_HORIZONTAL, loaded.getOrientation(0, 1));
            assertEquals(TileOrientation.FLIP_VERTICAL, loaded.getOrientation(1, 1));
            assertEquals(TileOrientation.FLIP_DIAGONAL, loaded.getOrientation(2, 1));
            assertEquals(2, loaded.get(1, 0));
            assertEquals(TileOrientation.COUNT - 1, loaded.getOrientation(1, 0));
            assertEquals(TileOrientation.NONE, loaded.getOrientation(2, 0));
        }
        finally
        {
            loaded.close();
        }
    }

    /**
     * Every cell of an animated tile shows the frame reached by the steps of {@link TileMap#update(double)}, each with
     * its own orientation, while {@link TileMap#get(int, int)} and the listener see the placed tile; a step of zero
     * keeps the frame, a negative or not-a-number step and a frame outside the tileset are refused; the chunks draw the
     * animated cells over their bake and bake nothing at a frame change; the Tiled loader reads the {@code animation}
     * arrays, durations in milliseconds, and refuses a duration that is not positive (REQ-MAP-013, ADR-0229, ADR-0236).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testAnimatedTiles() throws IOException
    {
        final Textures textures = new Textures();
        final SheetGroup group = new SheetGroup(createCache(textures));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, 3, 1);
        final int[] changes = new int[1];
        map.set(0, 0, 0);
        map.set(1, 0, 0, TileOrientation.FLIP_HORIZONTAL);
        map.set(2, 0, 0, TileOrientation.ROTATE_90);
        map.addTileChangedListener((tx, ty, old, tile) -> changes[0]++);
        final Tileset tileset = map.getTileset();
        final SpriteSheet sheet = tileset.getSheet();
        final Animation animation = new Animation(new int[]
        {
            3, 4, 5
        }, 0.2, AnimationLoop.PING_PONG);
        tileset.setAnimation(0, animation);
        assertThrows(IllegalArgumentException.class, () -> tileset.setAnimation(1, new Animation(new int[]
        {
            TILE_COUNT
        }, 0.2, AnimationLoop.LOOP)));
        assertThrows(IllegalArgumentException.class, () -> map.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> map.update(Double.NaN));

        final CommandBuffer commands = new CommandBuffer(48, 16, 1);
        map.setRenderMargin(0);
        map.render(commands, 0, 0, 48, 16);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(sheet.getCellX(3), command.getSourceX());
        // 0.5 s at 60 steps per second: frames 3, 4 and 5 of 0.2 s each, the third shown from 0.4 s to 0.6 s.
        for (int step = 0; step < 30; step++)
        {
            map.update(1.0 / 60.0);
        }
        map.update(0.0);
        commands.clear();
        map.render(commands, 0, 0, 48, 16);
        for (int tx = 0; tx < 3; tx++)
        {
            commands.readEntry(tx, command);
            assertEquals(sheet.getCellX(5), command.getSourceX());
            assertEquals(sheet.getCellY(5), command.getSourceY());
            assertEquals(0, map.get(tx, 0));
        }
        commands.readEntry(1, command);
        assertEquals(-1.0F, command.getScaleX(), 0.0F);
        commands.readEntry(2, command);
        assertEquals(90.0F, command.getRotation(), 0.0F);
        assertEquals(0, changes[0]);
        assertSame(animation, tileset.getAnimation(0));

        final TileMapChunks chunks = TileMapChunks.create(map, textures, 4, 1);
        commands.clear();
        chunks.render(commands, 0, 0, 48, 16);
        commands.readEntry(0, command);
        final int baked = command.getTexture();
        assertEquals(4, commands.size());
        map.update(0.2);
        commands.clear();
        chunks.render(commands, 0, 0, 48, 16);
        commands.readEntry(0, command);
        assertEquals(baked, command.getTexture());
        // 0.7 s: back to the second frame, ping-pong.
        commands.readEntry(1, command);
        assertEquals(sheet.getCellX(4), command.getSourceX());
        assertEquals(sheet.getCellY(4), command.getSourceY());
        map.close();
        group.release();

        final MemoryProvider memory = new MemoryProvider();
        final String frames = "\"tilecount\": 6, \"tiles\": [{\"id\": 0, \"animation\": [{\"tileid\": 2, "
                              + "\"duration\": 100}, {\"tileid\": 5, \"duration\": DURATION}]}]}";
        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}", frames.replace("DURATION", "250")));
        final SheetGroup loadedGroup = new SheetGroup(createCache(new Textures(), memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));
        final TileMap loaded = loader.load(loadedGroup, LEVEL);
        final Animation read = loaded.getTileset().getAnimation(0);
        assertEquals(2, read.getFrameCount());
        assertEquals(5, read.getFrame(1));
        assertEquals(0.25, read.getFrameDuration(1), 0.0);
        assertEquals(AnimationLoop.LOOP, read.getLoop());
        loaded.close();

        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}", frames.replace("DURATION", "0")));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.load(loadedGroup, LEVEL));
        assertTrue(exception.getMessage(),
                   exception.getMessage().startsWith("Animation frame duration not positive: 0"));
        loadedGroup.release();
    }

    /**
     * Destroying the center of a full 3 by 3 map empties it, the 4 sides take the tile of their rule and the corners
     * stay; the listener receives the destroyed cell, then the changed neighbors from north, clockwise; the next
     * rendering draws 8 tiles; an empty cell and a cell outside the map are not destroyed, and the listener cannot
     * change the map (REQ-MAP-006, REQ-MAP-007, ADR-0089).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testDestroy() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, 3, 3);
        for (int ty = 0; ty < 3; ty++)
        {
            for (int tx = 0; tx < 3; tx++)
            {
                map.set(tx, ty, 0);
            }
        }
        map.getTileset()
           .setAutoTileRules(new AutoTileRules.Builder().add(0, AutoTileRules.SOUTH, 1)
                                                        .add(0, AutoTileRules.NORTH, 2)
                                                        .add(0, AutoTileRules.EAST, 3)
                                                        .add(0, AutoTileRules.WEST, 4)
                                                        .build());
        final StringBuilder log = new StringBuilder();
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
            assertThrows(IllegalStateException.class, () -> map.set(0, 0, 1));
        });

        map.destroy(1, 1);

        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;", log.toString());
        assertEquals(0, map.get(0, 0));
        assertEquals(0, map.get(2, 2));
        map.destroy(1, 1);
        assertThrows(IndexOutOfBoundsException.class, () -> map.destroy(3, 0));
        assertEquals("1,1,0,-1;1,2,0,1;2,1,0,4;1,0,0,2;0,1,0,3;", log.toString());
        final CommandBuffer commands = new CommandBuffer(48, 48, 16);
        map.setRenderMargin(0);
        map.render(commands, 0, 0, 48, 48);
        assertEquals(8, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(16, command.getSourceX());
        commands.readEntry(3, command);
        assertEquals(16, command.getSourceY());

        map.close();
        group.release();
    }

    /**
     * Auto-tiling an area changes its non-empty cells by rows from the bottom one, the cells outside it read and kept;
     * the whole map auto-tiled again changes nothing; a placed cell takes the tile of its rule in one change, then its
     * neighbors change from north clockwise; a neighbor that keeps its tile keeps its orientation; the refusals change
     * nothing; the next rendering draws the cells (REQ-MAP-016, ADR-0275). The values of TileMapAutoTileTest.
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testAutoTile() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, 3, 3);
        map.getTileset()
           .setAutoTileRules(new AutoTileRules.Builder().add(0, AutoTileRules.NORTH, 1)
                                                        .add(0, AutoTileRules.EAST, 2)
                                                        .add(0, AutoTileRules.SOUTH, 3)
                                                        .add(0, AutoTileRules.WEST, 4)
                                                        .add(0, 0, 0)
                                                        .build());
        map.set(0, 0, 5);
        map.set(1, 0, 5);
        map.set(2, 0, 5);
        map.set(0, 1, 5);
        map.set(2, 1, 5);
        map.set(1, 2, 5);
        final StringBuilder log = new StringBuilder();
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
            assertThrows(IllegalStateException.class, () -> map.autoTile());
        });

        map.autoTile(0, 0, 2, 2);

        assertEquals("0,0,5,0;1,0,5,1;0,1,5,1;", log.toString());
        assertEquals(5, map.get(2, 0));

        log.setLength(0);
        map.clear(2, 0);
        map.set(0, 0, 5);
        map.autoTile();
        map.set(0, 0, 0, TileOrientation.FLIP_HORIZONTAL);
        log.setLength(0);
        map.autoTile();
        assertEquals("", log.toString());

        map.place(1, 1, 5);

        assertEquals("1,1,-1,0;1,0,1,2;", log.toString());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(0, 0));
        assertThrows(IllegalArgumentException.class, () -> map.autoTile(0, 0, 0, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> map.autoTile(3, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> map.place(2, 0, TileMap.EMPTY));
        assertThrows(IndexOutOfBoundsException.class, () -> map.place(3, 0, 1));
        assertTrue(map.isEmpty(2, 0));
        final CommandBuffer commands = new CommandBuffer(48, 48, 16);
        map.setRenderMargin(0);
        map.render(commands, 0, 0, 48, 48);
        assertEquals(6, commands.size());

        map.close();
        group.release();
    }

    /**
     * Terrain auto-tiling of a map of 4 by 2 cells, two terrains (mud: tiles 0 to 2, joining the water; water: tiles 3
     * to 5) with a rule of both neighbors, a rule of the east one and a rule for any cell each, built in code and read
     * from a text of version 2 of {@code lionengine.autotile}: the whole map, one area (the notifications of its two
     * cells only) and one placement with the neighbors it changes. The expected tiles and notifications were computed
     * on the JVM (TileMapTerrainTest.testSideBySide, testWholeMap, testPlaceOrder; AutoTileRulesLoaderTerrainTest.
     * testTerrains; REQ-MAP-018, ADR-0318). Then the terrain rules of the edge wang set of a Tiled tileset, read from
     * a text with the map they shape (TiledWangSetTest.testEdgeSetMap; REQ-MAP-019, ADR-0319).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testTerrainAutoTile() throws IOException
    {
        final int both = AutoTileRules.EAST | AutoTileRules.WEST;
        final AutoTileRules built = new AutoTileRules.Builder().terrain(0, 0, 2)
                                                               .terrain(1, 3, 5)
                                                               .join(0, 1)
                                                               .add(0, both, both, 2)
                                                               .add(0, AutoTileRules.EAST, AutoTileRules.EAST, 1)
                                                               .add(0, 0, 0, 0)
                                                               .add(1, both, both, 5)
                                                               .add(1, AutoTileRules.EAST, AutoTileRules.EAST, 4)
                                                               .add(1, 0, 0, 3)
                                                               .build();
        final ResourceKey key = new ResourceKey("tiles/terrains.autotile.json");
        final MemoryProvider memory = new MemoryProvider();
        write(memory,
              key,
              "{\"format\": \"lionengine.autotile\", \"version\": 2, \"terrains\": ["
                    + "{\"name\": \"mud\", \"tiles\": [{\"first\": 0, \"last\": 2}], \"joins\": [\"water\"]}, "
                    + "{\"name\": \"water\", \"tiles\": [{\"first\": 3, \"last\": 5}]}], \"rules\": ["
                    + "{\"terrain\": \"mud\", \"neighbors\": 68, \"care\": 68, \"tile\": 2}, "
                    + "{\"terrain\": \"mud\", \"neighbors\": 4, \"care\": 4, \"tile\": 1}, "
                    + "{\"terrain\": \"mud\", \"neighbors\": 0, \"care\": 0, \"tile\": 0}, "
                    + "{\"terrain\": \"water\", \"neighbors\": 68, \"care\": 68, \"tile\": 5}, "
                    + "{\"terrain\": \"water\", \"neighbors\": 4, \"care\": 4, \"tile\": 4}, "
                    + "{\"terrain\": \"water\", \"neighbors\": 0, \"care\": 0, \"tile\": 3}]}");
        final AutoTileRules read = new AutoTileRulesLoader(new Resources(memory)).load(key, TILE_COUNT);

        assertEquals(built.size(), read.size());
        assertEquals(68, both);
        for (int i = 0; i < built.size(); i++)
        {
            assertEquals(built.getNeighbors(i), read.getNeighbors(i));
            assertEquals(built.getCare(i), read.getCare(i));
            assertEquals(built.getTile(i), read.getTile(i));
            assertEquals(built.getRuleTerrain(i), read.getRuleTerrain(i));
        }
        assertTrue(read.joins(0, 1));
        assertFalse(read.joins(1, 0));
        assertEquals(1, read.getTerrain(3));
        assertEquals(AutoTileRules.NO_TERRAIN, read.getTerrain(TILE_COUNT));
        checkTerrainMap(built);
        checkTerrainMap(read);
        checkWangSet();
    }

    /**
     * Loads a Tiled map of 3 by 2 cells whose tileset has an edge wang set of grass (tile 0, its variant 5) and road
     * (the vertical road 1, its variant 4, the horizontal road 2, the crossing 3), a vertical road over grass, and
     * auto-tiles it: only its top cell changes, to the vertical road, the variants kept.
     *
     * @throws IOException If a resource cannot be written.
     */
    private static void checkWangSet() throws IOException
    {
        final String tiles = "{\"tileid\": 0, \"wangid\": [1, 0, 1, 0, 1, 0, 1, 0]}, "
                             + "{\"tileid\": 1, \"wangid\": [2, 0, 1, 0, 2, 0, 1, 0]}, "
                             + "{\"tileid\": 2, \"wangid\": [1, 0, 2, 0, 1, 0, 2, 0]}, "
                             + "{\"tileid\": 3, \"wangid\": [2, 0, 2, 0, 2, 0, 2, 0]}, "
                             + "{\"tileid\": 4, \"wangid\": [2, 0, 1, 0, 2, 0, 1, 0]}, "
                             + "{\"tileid\": 5, \"wangid\": [1, 0, 1, 0, 1, 0, 1, 0]}";
        final MemoryProvider memory = new MemoryProvider();
        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [6, 3, 1, 1, 5, 1]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"wangsets\": [{\"name\": \"roads\", \"type\": \"edge\", "
                                            + "\"colors\": [{\"name\": \"grass\"}, {\"name\": \"road\"}], "
                                            + "\"wangtiles\": ["
                                            + tiles
                                            + "]}]}"));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final TileMap map = new TiledMapLoader(new Resources(memory)).load(group, LEVEL);
        final AutoTileRules rules = map.getTileset().getAutoTileRules();
        final StringBuilder log = new StringBuilder();
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
        });

        assertEquals(4, rules.size());
        assertEquals(0, rules.match(0, AutoTileRules.ALL));
        assertEquals(1, rules.match(1, AutoTileRules.NORTH | AutoTileRules.SOUTH));
        assertEquals(2, rules.match(1, AutoTileRules.EAST | AutoTileRules.WEST));
        assertEquals(3, rules.match(1, AutoTileRules.ALL));
        assertEquals(1, rules.getBaseTile(4));
        assertEquals(0, rules.getBaseTile(5));
        assertTrue(rules.joins(0, 1));
        assertFalse(rules.joins(1, 0));

        map.autoTile();

        assertEquals("1,1,2,1;", log.toString());
        assertEquals(5, map.get(0, 1));
        assertEquals(4, map.get(1, 0));
        map.close();
        group.release();
    }

    /**
     * Auto-tiles a map of 4 by 2 cells of mud and water with the rules of the terrain test, whole, by area, then by
     * placement.
     *
     * @param rules The rules.
     * @throws IOException If the image cannot be written.
     */
    private static void checkTerrainMap(AutoTileRules rules) throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, 4, 2);
        map.getTileset().setAutoTileRules(rules);
        final int[] row = {0, 0, 3, 3};
        final int[] expected = {2, 2, 4, 5};
        final StringBuilder log = new StringBuilder();
        map.addTileChangedListener((tx, ty, oldTile, newTile) ->
        {
            log.append(tx).append(',').append(ty).append(',').append(oldTile).append(',').append(newTile).append(';');
        });
        for (int ty = 0; ty < 2; ty++)
        {
            for (int tx = 0; tx < 4; tx++)
            {
                map.set(tx, ty, row[tx]);
            }
        }
        log.setLength(0);

        map.autoTile();

        assertEquals("0,0,0,2;1,0,0,2;2,0,3,4;3,0,3,5;0,1,0,2;1,1,0,2;2,1,3,4;3,1,3,5;", log.toString());
        for (int tx = 0; tx < 4; tx++)
        {
            assertEquals(expected[tx], map.get(tx, 0));
            assertEquals(expected[tx], map.get(tx, 1));
        }

        for (int tx = 0; tx < 4; tx++)
        {
            map.set(tx, 0, row[tx]);
        }
        log.setLength(0);
        map.autoTile(2, 0, 2, 1);

        assertEquals("2,0,3,4;3,0,3,5;", log.toString());
        assertEquals(0, map.get(0, 0));
        assertEquals(0, map.get(1, 0));
        assertEquals(4, map.get(2, 0));
        assertEquals(5, map.get(3, 0));

        log.setLength(0);
        map.place(1, 1, 3);

        assertEquals("1,1,2,4;2,1,4,5;1,0,0,2;0,0,0,2;", log.toString());
        assertEquals(2, map.get(0, 1));
        assertEquals(4, map.get(1, 1));
        assertEquals(5, map.get(2, 1));
        assertEquals(5, map.get(3, 1));
        assertEquals(2, map.get(0, 0));
        assertEquals(2, map.get(1, 0));
        map.close();
        group.release();
    }

    /**
     * The overview of two layers composes the colors of their cells from the bottom one with the straight-alpha over
     * operator, the top row first, an empty cell transparent; the means of a transparent tileset are transparent; a
     * change is shown after the next update, in a new texture, the previous one released, and an update without
     * change keeps it; one entry is drawn at scale 2 and a point turned into a cell at the edges; the refusals; closing
     * releases the texture and unhooks the maps (REQ-MAP-017, ADR-0282).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testOverview() throws IOException
    {
        final Textures textures = new Textures();
        final SheetGroup group = new SheetGroup(createCache(textures));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap ground = new TileMap(group, TILES, 3, 2);
        final TileMap forest = new TileMap(group, TILES, 3, 2);
        ground.set(0, 0, 0);
        ground.set(1, 0, 0);
        ground.set(0, 1, 0);
        forest.set(1, 0, 1);
        final int[] colors =
        {
            0xFF0000FF, 0x80FF0000, 0, 0, 0, 0
        };
        assertEquals(TILE_COUNT, TileMapOverview.getMeanColors(ground).length);
        assertEquals(0, TileMapOverview.getMeanColors(ground)[0]);
        final List<TileMap> maps = List.of(ground, forest);
        final List<int[]> given = List.of(colors, colors);

        final TileMapOverview overview = TileMapOverview.create(maps, textures, given);

        // The top row (ty 1) first; 128 of red over blue: alpha 255, red 128, blue 127.
        assertEquals(0xFF0000FF, textures.last[0]);
        assertEquals(0, textures.last[1]);
        assertEquals(0xFF80007F, textures.last[4]);
        final int first = overview.getTexture();
        forest.clear(1, 0);
        assertEquals(first, overview.getTexture());
        overview.update();
        final int second = overview.getTexture();
        assertTrue(first != second);
        assertFalse(textures.alive.contains(Integer.valueOf(first)));
        assertEquals(0xFF0000FF, textures.last[4]);
        overview.update();
        assertEquals(second, overview.getTexture());

        final CommandBuffer commands = new CommandBuffer(320, 240, 1);
        overview.render(commands, 0, 12, 2);
        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(second, command.getTexture());
        assertEquals(3, command.getSourceWidth());
        assertEquals(2.0F, command.getScaleX(), 0.0F);
        assertEquals(12.0F, command.getY(), 0.0F);
        assertEquals(2, overview.getCellX(5, 0, 2));
        assertEquals(-1, overview.getCellX(6, 0, 2));
        assertEquals(-1, overview.getCellX(-1, 0, 2));
        assertEquals(1, overview.getCellY(12, 12, 2));
        assertEquals(0, overview.getCellY(15, 12, 2));
        assertEquals(-1, overview.getCellY(16, 12, 2));
        assertThrows(IllegalArgumentException.class, () -> overview.render(commands, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> TileMapOverview.create(List.of(), textures));

        overview.close();
        assertTrue(overview.isClosed());
        assertFalse(textures.alive.contains(Integer.valueOf(second)));
        assertThrows(IllegalStateException.class, () -> overview.update());
        final TileMapOverview again = TileMapOverview.create(maps, textures, given);
        forest.close();
        assertThrows(IllegalStateException.class, () -> again.update());
        again.close();
        ground.close();
        group.release();
    }

    /**
     * The Tiled tileset property {@code autotile} names a {@code lionengine.autotile} file relative to the map, whose
     * rules a destroy applies; a rule tile beyond the tileset is refused (REQ-MAP-006, ADR-0032, ADR-0089).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadAutoTile() throws IOException
    {
        final ResourceKey rules = new ResourceKey("tiles/ground.autotile.json");
        final String json = TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                                 .replace("\"tilecount\": 6}",
                                          "\"tilecount\": 6, \"properties\": [{\"name\": \"autotile\", "
                                                          + "\"type\": \"file\", "
                                                          + "\"value\": \"ground.autotile.json\"}]}");
        final MemoryProvider memory = new MemoryProvider();
        write(memory, LEVEL, json);
        write(memory,
              rules,
              "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
                     + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 5}]}");
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));
        final TileMap map = loader.load(group, LEVEL);

        assertEquals(1, map.getTileset().getAutoTileRules().size());
        map.destroy(1, 1);
        assertTrue(map.isEmpty(1, 1));
        assertEquals(5, map.get(0, 1));
        assertEquals(5, map.get(1, 0));
        assertEquals(5, map.get(2, 0));
        map.close();

        write(memory,
              rules,
              "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
                     + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 6}]}");
        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, LEVEL));
        assertTrue(exception.getMessage(), exception.getMessage().startsWith("Tile outside the tileset: 6"));
        group.release();
    }

    /**
     * The shape query finds the solid cells overlapping an area, one box each in the world placement, rows from the
     * bottom up and each row from the left, nothing outside the map, and follows set, clear and destroy at once
     * (REQ-MAP-008, REQ-MAP-002, ADR-0090).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testCollision() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(0, TileCollision.SOLID);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, 0);
        }
        map.set(1, 1, 1);
        map.set(2, 1, 0);
        map.setPlacement(-2.0, 1.0, 0.5);
        final Box[] results =
        {
            new Box(), new Box(), new Box(), new Box()
        };
        final Box area = new Box(-1.0, 1.5, 1.0, 1.0);

        assertEquals(3, map.query(area, results));
        assertEquals(-1.25, results[0].getX(), 0.0);
        assertEquals(1.25, results[0].getY(), 0.0);
        assertEquals(-0.75, results[1].getX(), 0.0);
        assertEquals(1.25, results[1].getY(), 0.0);
        assertEquals(-0.75, results[2].getX(), 0.0);
        assertEquals(1.75, results[2].getY(), 0.0);
        assertEquals(0.5, results[2].getWidth(), 0.0);
        assertEquals(0, map.query(new Box(-2.5, 1.25, 1.0, 0.5), results));
        assertEquals(WIDTH, map.query(new Box(0.0, 0.0, 100.0, 2.5), results));

        map.clear(2, 1);
        assertEquals(2, map.query(area, results));
        map.destroy(1, 0);
        assertEquals(1, map.query(area, results));
        map.set(1, 0, 0);
        assertEquals(2, map.query(area, results));
        assertEquals(TileCollision.EMPTY, map.getTileset().getCollision(1));

        map.close();
        assertThrows(IllegalStateException.class, () -> map.query(area, results));
        group.release();
    }

    /**
     * The Tiled tile property {@code collision} makes its tile solid; an unknown value is refused (REQ-MAP-008,
     * ADR-0032, ADR-0090).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadCollision() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"tiles\": [{\"id\": 0, \"properties\": [{\"name\": "
                                                + "\"collision\", \"type\": \"string\", \"value\": \"solid\"}]}]}"));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));
        final TileMap map = loader.load(group, LEVEL);
        final Box[] results =
        {
            new Box(), new Box()
        };

        assertEquals(TileCollision.SOLID, map.getTileset().getCollision(0));
        assertEquals(TileCollision.EMPTY, map.getTileset().getCollision(1));
        assertEquals(1, map.query(new Box(1.5, 1.0, 3.0, 2.0), results));
        assertEquals(0.5, results[0].getX(), 0.0);
        assertEquals(1.5, results[0].getY(), 0.0);
        map.close();

        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"tiles\": [{\"id\": 0, \"properties\": [{\"name\": "
                                                + "\"collision\", \"value\": \"one-way\"}]}]}"));
        final TileMap platforms = loader.load(group, LEVEL);
        final Box area = new Box(1.5, 1.0, 3.0, 2.0);
        assertEquals(TileCollision.ONE_WAY, platforms.getTileset().getCollision(0));
        assertEquals(0, platforms.query(area, results));
        assertEquals(1, platforms.queryPlatforms(area, results));
        assertEquals(0.5, results[0].getX(), 0.0);
        assertEquals(1.5, results[0].getY(), 0.0);
        platforms.close();

        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"tiles\": [{\"id\": 0, \"properties\": [{\"name\": "
                                                + "\"collision\", \"value\": \"one_way\"}]}]}"));
        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, LEVEL));
        assertTrue(exception.getMessage(),
                   exception.getMessage().startsWith("Collision neither empty, solid, one-way nor slope: one_way"));
        group.release();
    }

    /**
     * Slope tiles: the heights of a tile, the slope query with the world placement, the horizontal flip swapping the
     * heights, the solid query leaving slopes out, the Tiled properties {@code slope-left} and {@code slope-right} read
     * and refused (REQ-MAP-014, ADR-0229, ADR-0240).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSlopes() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(0, TileCollision.SOLID);
        tileset.setSlope(1, 0.0, 0.5);
        tileset.setSlope(2, 0.5, 1.0);
        assertThrows(IllegalArgumentException.class, () -> tileset.setCollision(3, TileCollision.SLOPE));
        assertThrows(IllegalArgumentException.class, () -> tileset.setSlope(3, 0.0, Double.NaN));
        assertEquals(TileCollision.SLOPE, tileset.getCollision(1));
        assertEquals(0.5, tileset.getSlopeLeft(2), 0.0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, 0);
        }
        map.set(1, 1, 1);
        map.set(2, 1, 2);
        map.set(3, 1, 2, TileOrientation.FLIP_HORIZONTAL);
        map.setPlacement(-2.0, 1.0, 0.5);
        final Slope[] results =
        {
            new Slope(), new Slope(), new Slope(), new Slope()
        };
        final Box row = new Box(-0.75, 1.75, 2.5, 0.5);

        assertEquals(3, map.querySlopes(row, results));
        assertEquals(-1.25, results[0].getX(), 0.0);
        assertEquals(1.75, results[0].getY(), 0.0);
        assertEquals(0.5, results[0].getWidth(), 0.0);
        assertEquals(1.625, results[0].getSurfaceY(-1.25), 0.0);
        assertEquals(1.0, results[2].getLeft(), 0.0);
        assertEquals(0.5, results[2].getRight(), 0.0);
        assertEquals(1.9375, results[2].getSurfaceY(-0.375), 0.0);
        assertEquals(0, map.query(row, new Box[0]));
        map.close();
        assertThrows(IllegalStateException.class, () -> map.querySlopes(row, results));

        final MemoryProvider memory = new MemoryProvider();
        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"tiles\": [{\"id\": 2, \"properties\": ["
                                                + "{\"name\": \"collision\", \"value\": \"slope\"},"
                                                + "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 0.25},"
                                                + "{\"name\": \"slope-right\", \"type\": \"int\", \"value\": 1}]}]}"));
        final SheetGroup loaded = new SheetGroup(createCache(new Textures(), memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));
        final TileMap level = loader.load(loaded, LEVEL);

        assertEquals(1, level.querySlopes(new Box(1.5, 1.0, 3.0, 2.0), results));
        assertEquals(1.5, results[0].getX(), 0.0);
        assertEquals(0.5, results[0].getY(), 0.0);
        assertEquals(0.25, results[0].getLeft(), 0.0);
        assertEquals(1.0, results[0].getRight(), 0.0);
        level.close();

        write(memory,
              LEVEL,
              TILED.replace("DATA", "\"data\": [1, 2, 0, 0, 3, 6]")
                   .replace("\"tilecount\": 6}",
                            "\"tilecount\": 6, \"tiles\": [{\"id\": 2, \"properties\": ["
                                                + "{\"name\": \"collision\", \"value\": \"slope\"},"
                                                + "{\"name\": \"slope-left\", \"type\": \"float\", \"value\": 2.5},"
                                                + "{\"name\": \"slope-right\", \"type\": \"int\", \"value\": 1}]}]}"));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                            () -> loader.load(loaded, LEVEL));
        assertTrue(exception.getMessage(), exception.getMessage().startsWith("Slope height not in [-1, 2]: 2.5"));
        loaded.release();
        group.release();
    }

    /**
     * Sides, steep slopes and marks: a tile solid on its left only found by the side query with its sides, a steep
     * slope tile clipped to its cell, the marks of a tile and the own marks of a cell read together at a point, the
     * values refused, the queries refused once the map is closed (REQ-MAP-021 to REQ-MAP-023, ADR-0424,
     * TileSidesMarksTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSidesAndMarks() throws IOException
    {
        final SheetGroup group = new SheetGroup(createCache(new Textures()));
        group.add(TILES, IMAGE, new SheetGrid(16, 16));
        final TileMap map = new TileMap(group, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setSides(1, TileSides.LEFT);
        tileset.setMarks(1, 1 << 3);
        tileset.setSlope(2, 0.0, 2.0);
        tileset.setSlope(3, -1.0, 1.0);
        assertEquals(TileSides.LEFT, tileset.getSides(1));
        assertEquals(TileSides.NONE, tileset.getSides(0));
        assertEquals(1 << 3, tileset.getMarks(1));
        assertEquals(2.0, tileset.getSlopeRight(2), 0.0);
        assertThrows(IllegalArgumentException.class, () -> tileset.setSlope(3, 0.0, 2.5));
        assertThrows(IllegalArgumentException.class, () -> tileset.setSlope(3, -1.5, 0.0));
        map.set(1, 1, 1);
        map.set(2, 1, 2);
        map.set(3, 1, 3);
        map.setPlacement(-2.0, 1.0, 0.5);
        final Box row = new Box(-0.75, 1.75, 2.5, 0.5);

        final SidedBox[] sides =
        {
            new SidedBox(), new SidedBox()
        };
        assertEquals(1, map.querySides(row, sides));
        assertEquals(-1.25, sides[0].getX(), 0.0);
        assertEquals(1.75, sides[0].getY(), 0.0);
        assertTrue(sides[0].has(TileSides.LEFT));
        assertFalse(sides[0].has(TileSides.RIGHT));
        assertEquals(TileSides.LEFT, sides[0].getSides());

        final Slope[] slopes =
        {
            new Slope(), new Slope(), new Slope()
        };
        assertEquals(2, map.querySlopes(row, slopes));
        assertEquals(0.0, slopes[0].getLeft(), 0.0);
        assertEquals(2.0, slopes[0].getRight(), 0.0);
        assertEquals(1.75, slopes[0].getSurfaceY(-0.875), 1.0E-12);
        assertEquals(2.0, slopes[0].getSurfaceY(-0.6), 0.0);
        assertTrue(slopes[1].hasFloor(-0.1));
        assertFalse(slopes[1].hasFloor(-0.4));
        assertEquals(1.5, slopes[1].getSurfaceY(-0.25), 1.0E-12);

        final TileMarks marks = new TileMarks(map);
        marks.set(0, 1, 1);
        marks.add(1, 1, 1 << 5);
        assertEquals(1, marks.getOwn(0, 1));
        assertEquals(1 << 3, marks.get(1, 1) & (1 << 3));
        assertEquals((1 << 3) | (1 << 5), marks.get(1, 1));
        assertEquals(1, marks.getMarks(-1.75, 1.75));
        assertEquals((1 << 3) | (1 << 5), marks.getMarks(-1.25, 1.75));
        assertEquals(0, marks.getMarks(0.25, 1.75));
        marks.remove(1, 1, 1 << 5);
        assertEquals(1 << 3, marks.get(1, 1));
        final Box[] found =
        {
            new Box()
        };
        assertEquals(1, marks.query(row, 1 << 3, found));
        assertEquals(-1.25, found[0].getX(), 0.0);

        map.close();
        assertThrows(IllegalStateException.class, () -> map.querySides(row, sides));
        assertThrows(IllegalStateException.class, () -> marks.get(1, 1));
        group.release();
    }

    /**
     * A Tiled map with an object layer loads its objects in tiles from the bottom-left, Y up, with their types and
     * properties as text; a polygon is refused (REQ-MAP-010, ADR-0136, TiledObjectsTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadLevel() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final String objects = ", {\"type\": \"objectgroup\", \"objects\": [{\"type\": \"player\", \"x\": 8, "
                               + "\"y\": 24, \"point\": true}, {\"type\": \"enemy\", \"x\": 16, \"y\": 0, "
                               + "\"width\": 32, \"height\": 16, \"properties\": [{\"name\": \"speed\", "
                               + "\"type\": \"float\", \"value\": 2.5}]}]}]";
        write(memory, LEVEL, TILED.replace("DATA}]", "\"data\": [1, 2, 0, 0, 3, 6]}" + objects));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));

        final TiledLayers level = loader.loadLayers(group, LEVEL);

        assertEquals(2, level.objects().size());
        final TiledObject player = level.getObjects("player").get(0);
        assertEquals(0.5, player.x(), 0.0);
        assertEquals(0.5, player.y(), 0.0);
        final TiledObject enemy = level.getObjects("enemy").get(0);
        assertEquals(1.0, enemy.x(), 0.0);
        assertEquals(1.0, enemy.y(), 0.0);
        assertEquals(2.0, enemy.width(), 0.0);
        assertEquals("2.5", enemy.getProperty("speed", null));
        level.layers().close();

        write(memory, LEVEL, TILED.replace("DATA}]", "\"data\": [1, 2, 0, 0, 3, 6]}, {\"type\": \"objectgroup\", "
                                                     + "\"objects\": [{\"x\": 0, \"y\": 0, \"polygon\": []}]}]"));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLayers(group, LEVEL));
        assertTrue(exception.getMessage(), exception.getMessage().startsWith("Object shape not supported: polygon"));
        group.release();
    }

    /**
     * A Tiled map of two tile layers and an object layer loads as one tile map per tile layer, in the order of the
     * file, found by their names, with the objects; the maps share the sheet of the tileset, released by the last
     * close, and the loader of one map still refuses the second layer (REQ-MAP-011, ADR-0182, TiledLayersTest). A map
     * of two tilesets, one embedded and one in its {@code .tsj} file, gives each layer the tiles, the sheet and the
     * collision of its tileset, and a layer using both is refused with the group unchanged (REQ-MAP-004, ADR-0291,
     * TiledTilesetsTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadLayers() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final String layers = "\"name\": \"ground\", \"data\": [1, 2, 0, 0, 3, 6]}, {\"type\": \"tilelayer\", "
                              + "\"name\": \"tops\", \"width\": 3, \"height\": 2, \"data\": [0, 0, 4, 5, 0, 0]}, "
                              + "{\"type\": \"objectgroup\", \"objects\": [{\"type\": \"player\", \"x\": 8, "
                              + "\"y\": 24, \"point\": true}]}]";
        write(memory, LEVEL, TILED.replace("DATA}]", layers));
        final Textures textures = new Textures();
        final SheetGroup group = new SheetGroup(createCache(textures, memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));

        final TiledLayers loaded = loader.loadLayers(group, LEVEL);

        assertEquals(2, loaded.layers().getMaps().size());
        assertEquals("ground", loaded.layers().getNames().get(0));
        assertEquals("tops", loaded.layers().getNames().get(1));
        assertTrue(loaded.layers().hasMap("tops"));
        final TileMap ground = loaded.layers().getMap("ground");
        final TileMap tops = loaded.layers().getMap("tops");
        assertEquals(0, ground.get(0, 1));
        assertEquals(5, ground.get(2, 0));
        assertTrue(ground.isEmpty(2, 1));
        assertEquals(3, tops.get(2, 1));
        assertEquals(4, tops.get(0, 0));
        assertTrue(tops.isEmpty(0, 1));
        assertEquals(1, loaded.getObjects("player").size());
        assertEquals(0.5, loaded.getObjects("player").get(0).x(), 0.0);
        ground.set(2, 1, 1);
        assertTrue(tops.isEmpty(1, 1));
        assertEquals(3, tops.get(2, 1));

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(group, LEVEL));
        assertTrue(exception.getMessage(), exception.getMessage().startsWith("Several tile layers are not supported"));
        loaded.layers().close();
        assertTrue(ground.isClosed());
        assertTrue(tops.isClosed());
        group.release();

        checkTwoTilesets(memory, textures);
    }

    /**
     * Loads a map of two tilesets: the ground from the embedded one, the trees from {@code trees.tsj} from the global
     * id 7, its tile 1 solid; then a layer using both is refused, the group unchanged (ADR-0291).
     *
     * @param memory The memory provider, holding the image of the embedded tileset.
     * @param textures The texture store.
     * @throws IOException If a resource cannot be written.
     */
    private static void checkTwoTilesets(MemoryProvider memory, Textures textures) throws IOException
    {
        final ResourceKey trees = new ResourceKey("tiles/trees.tsj");
        write(memory, trees, "{\"name\": \"trees\", \"image\": \"trees.raw\", \"tilewidth\": 16, "
                             + "\"tileheight\": 16, \"columns\": 3, \"tilecount\": 6, \"tiles\": [{\"id\": 1, "
                             + "\"properties\": [{\"name\": \"collision\", \"value\": \"solid\"}]}]}");
        write(memory, new ResourceKey("tiles/trees.raw"), "0");
        final String twoTilesets = TILED.replace("\"tilecount\": 6}]", "\"tilecount\": 6}, {\"firstgid\": 7, "
                                                                     + "\"source\": \"trees.tsj\"}]");
        final String layers = "\"name\": \"ground\", \"data\": [1, 2, 0, 0, 3, 6]}, {\"type\": \"tilelayer\", "
                              + "\"name\": \"trees\", \"width\": 3, \"height\": 2, \"data\": [8, 0, 0, 0, 0, 12]}]";
        write(memory, LEVEL, twoTilesets.replace("DATA}]", layers));
        final SheetGroup group = new SheetGroup(createCache(textures, memory));
        final TiledMapLoader loader = new TiledMapLoader(new Resources(memory));

        final TiledLayers loaded = loader.loadLayers(group, LEVEL);

        final TileMap ground = loaded.layers().getMap("ground");
        final TileMap forest = loaded.layers().getMap("trees");
        assertEquals(2, group.size());
        assertEquals(LEVEL, ground.getTileset().getId());
        assertEquals(trees, forest.getTileset().getId());
        assertEquals(5, ground.get(2, 0));
        assertEquals(1, forest.get(0, 1));
        assertEquals(5, forest.get(2, 0));
        assertEquals(TileCollision.SOLID, forest.getTileset().getCollision(1));
        assertEquals(TileCollision.EMPTY, ground.getTileset().getCollision(1));
        loaded.layers().close();
        group.release();

        write(memory, LEVEL, twoTilesets.replace("DATA", "\"name\": \"mixed\", \"data\": [1, 8, 0, 0, 0, 0]"));
        final SheetGroup empty = new SheetGroup(createCache(textures, memory));
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLayers(empty, LEVEL));
        assertTrue(exception.getMessage(), exception.getMessage().startsWith("Layer \"mixed\" uses two tilesets"));
        assertEquals(0, empty.size());
        empty.release();
    }

    /**
     * An LDtk level saved in its own file loads as one tile map per layer with a tileset, from the bottom one, the
     * integer grid without tileset ignored: its rows turned, the second tile of a cell in the extra map
     * {@code Ground#2}, a tile flipped both ways turned by half a turn, the collision of the enum tags, one sheet under
     * the key of the image for both layers (REQ-MAP-015, ADR-0264, LdtkMapLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLoadLdtk() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, PROJECT, LDTK);
        write(memory, LEVEL_FILE, LDTK_LEVEL.replace("TILE", "{\"px\": [32, 16], \"t\": 5, \"f\": 3}"));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));

        final LdtkLevel level = new LdtkMapLoader(new Resources(memory)).load(group, PROJECT, "Level_0");

        assertEquals(3, level.layers().getMaps().size());
        assertEquals("Ground", level.layers().getNames().get(0));
        assertEquals("Ground#2", level.layers().getNames().get(1));
        assertEquals("Top", level.layers().getNames().get(2));
        assertTrue(level.objects().isEmpty());
        final TileMap ground = level.layers().getMap("Ground");
        final TileMap stacked = level.layers().getMap("Ground#2");
        final TileMap top = level.layers().getMap("Top");
        assertEquals(0, ground.get(0, 0));
        assertEquals(1, ground.get(2, 1));
        assertEquals(4, stacked.get(0, 0));
        assertTrue(stacked.isEmpty(2, 1));
        assertEquals(5, top.get(2, 0));
        assertEquals(TileOrientation.ROTATE_180, top.getOrientation(2, 0));
        assertEquals(TileCollision.SOLID, ground.getTileset().getCollision(0));
        assertEquals(TileCollision.ONE_WAY, ground.getTileset().getCollision(1));
        assertEquals(TileCollision.EMPTY, ground.getTileset().getCollision(4));
        assertEquals(1, group.size());
        assertSame(group.get(new ResourceKey("tiles/ground.raw")), top.getTileset().getSheet());
        assertSame(ground.getTileset().getSheet(), stacked.getTileset().getSheet());
        level.layers().close();
        assertTrue(ground.isClosed());
        assertTrue(top.isClosed());
        group.release();
    }

    /**
     * The entities of an LDtk level are objects in cells of their layer from the bottom-left corner, placed from their
     * pivot, their fields as text: a reference to another entity, a number, the points of an array, a tile of the
     * tileset; a tile tagged {@code Slope} is a slope with the heights of its custom data (REQ-MAP-015, ADR-0267,
     * LdtkEntitiesTest, LdtkMapLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLdtkEntitiesAndSlopes() throws IOException
    {
        final String slope = "{\"enumValueId\": \"One_way\", \"tileIds\": [1]}, {\"enumValueId\": \"Slope\", "
                             + "\"tileIds\": [3]}], \"customData\": [{\"tileId\": 3, \"data\": "
                             + "\"{\\\"slope-left\\\": 0.25, \\\"slope-right\\\": 0.75}\"}]";
        final String fields = "{\"__identifier\": \"lever\", \"__type\": \"EntityRef\", \"__value\": "
                              + "{\"entityIid\": \"lever\"}}, {\"__identifier\": \"speed\", \"__type\": "
                              + "\"Float\", \"__value\": 2.5}, {\"__identifier\": \"path\", \"__type\": "
                              + "\"Array<Point>\", \"__value\": [{\"cx\": 2, \"cy\": 0}]}, {\"__identifier\": "
                              + "\"icon\", \"__type\": \"Tile\", \"__value\": {\"tilesetUid\": 1, \"x\": 16, "
                              + "\"y\": 16, \"w\": 16, \"h\": 16}}";
        final String things = "{\"__identifier\": \"Things\", \"__type\": \"Entities\", \"__cWid\": 3, "
                              + "\"__cHei\": 2, \"__gridSize\": 16, \"__tilesetDefUid\": null, "
                              + "\"entityInstances\": [{\"__identifier\": \"Door\", \"iid\": \"door\", "
                              + "\"px\": [24, 32], \"__pivot\": [0.5, 1], \"width\": 16, \"height\": 32, "
                              + "\"fieldInstances\": [" + fields + "]}, {\"__identifier\": \"Lever\", "
                              + "\"iid\": \"lever\", \"px\": [40, 32], \"__pivot\": [0.5, 1], \"width\": 16, "
                              + "\"height\": 16, \"fieldInstances\": []}]}, ";
        final MemoryProvider memory = new MemoryProvider();
        write(memory, PROJECT, LDTK.replace("{\"enumValueId\": \"One_way\", \"tileIds\": [1]}]", slope));
        write(memory,
              LEVEL_FILE,
              LDTK_LEVEL.replace("\"layerInstances\": [", "\"layerInstances\": [" + things)
                        .replace("TILE", "{\"px\": [32, 16], \"t\": 5, \"f\": 0}"));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));

        final LdtkLevel level = new LdtkMapLoader(new Resources(memory)).load(group, PROJECT, "Level_0");

        assertEquals(2, level.objects().size());
        final LdtkEntity door = level.getObject("door");
        assertEquals(1.0, door.x(), 0.0);
        assertEquals(0.0, door.y(), 0.0);
        assertEquals(1.0, door.width(), 0.0);
        assertEquals(2.0, door.height(), 0.0);
        assertEquals("Lever", level.getObject(door.getProperty("lever", "")).identifier());
        assertEquals("2.5", door.getProperty("speed", ""));
        assertEquals("2.5,1.5", door.arrays().get("path").get(0));
        assertEquals("4", door.getProperty("icon", ""));
        assertEquals(2.0, level.getObject("lever").x(), 0.0);
        final Tileset tileset = level.layers().getMap("Ground").getTileset();
        assertEquals(TileCollision.SLOPE, tileset.getCollision(3));
        assertEquals(0.25, tileset.getSlopeLeft(3), 0.0);
        assertEquals(0.75, tileset.getSlopeRight(3), 0.0);
        assertEquals(TileCollision.ONE_WAY, tileset.getCollision(1));
        level.layers().close();
        group.release();
    }

    /**
     * An LDtk project of another major version, an unknown level and a tile with other bits than the two flips are
     * refused at their JSON path, in the file that holds them, the group unchanged (REQ-MAP-015, ADR-0264,
     * LdtkMapLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testRefusedLdtk() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, PROJECT, LDTK.replace("1.5.3", "2.0.0"));
        write(memory, LEVEL_FILE, LDTK_LEVEL.replace("TILE", "{\"px\": [32, 16], \"t\": 5, \"f\": 4}"));
        final SheetGroup group = new SheetGroup(createCache(new Textures(), memory));
        final LdtkMapLoader loader = new LdtkMapLoader(new Resources(memory));

        final DefinitionException version = assertThrows(DefinitionException.class,
                                                         () -> loader.load(group, PROJECT, "Level_0"));
        assertTrue(version.getMessage(), version.getMessage().startsWith("Unsupported LDtk version: 2.0.0"));
        assertEquals("$.jsonVersion", version.getPath());

        write(memory, PROJECT, LDTK);
        final DefinitionException level = assertThrows(DefinitionException.class,
                                                       () -> loader.load(group, PROJECT, "Level_9"));
        assertTrue(level.getMessage(), level.getMessage().startsWith("Unknown level: Level_9"));
        final DefinitionException flips = assertThrows(DefinitionException.class,
                                                       () -> loader.load(group, PROJECT, "Level_0"));
        assertTrue(flips.getMessage(), flips.getMessage().startsWith("Unsupported flip bits: 4"));
        assertEquals("$.layerInstances[0].gridTiles[0].f", flips.getPath());
        assertEquals(LEVEL_FILE.path(), flips.getSource());
        assertEquals(0, group.size());
        group.release();
    }

    /**
     * The classes of a tileset are numbered empty first then by the first value of each, a horizontal flip swaps the
     * heights of a slope and the sides left and right, a value is read back as its tile and orientation, and the
     * classes are read once (REQ-MAP-024, ADR-0434, TileClassesTest).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testLearntClasses() throws IOException
    {
        try (DeviceLearntTiles tiles = new DeviceLearntTiles())
        {
            final TileMap map = tiles.map(".");
            final TileClasses classes = new TileClasses(map.getTileset());
            assertEquals(TileClasses.EMPTY_VALUE, TileClasses.valueOf(TileMap.EMPTY, TileOrientation.NONE));
            assertEquals(DeviceLearntTiles.HILL * TileOrientation.COUNT + TileOrientation.ROTATE_180,
                         TileClasses.valueOf(DeviceLearntTiles.HILL, TileOrientation.ROTATE_180));
            final int value = TileClasses.valueOf(DeviceLearntTiles.WALL, TileOrientation.FLIP_VERTICAL);
            assertEquals(DeviceLearntTiles.WALL, TileClasses.tileOf(value));
            assertEquals(TileOrientation.FLIP_VERTICAL, TileClasses.orientationOf(value));
            assertThrows(IllegalArgumentException.class, () -> TileClasses.valueOf(0, TileOrientation.COUNT));

            assertEquals(DeviceLearntTiles.TILES, classes.getTilesetId());
            assertEquals(DeviceLearntTiles.COUNT, classes.getTileCount());
            assertEquals(DeviceLearntTiles.COUNT * TileOrientation.COUNT, classes.getValueCount());
            assertEquals(8, classes.getCount());
            assertEquals(TileClasses.EMPTY, classes.classOf(TileClasses.EMPTY_VALUE));
            assertEquals(TileClasses.EMPTY, classOf(classes, DeviceLearntTiles.SKY, TileOrientation.NONE));
            assertEquals(1, classOf(classes, DeviceLearntTiles.ROCK, TileOrientation.NONE));
            assertEquals(1, classOf(classes, DeviceLearntTiles.GRASS, TileOrientation.FLIP_HORIZONTAL));
            assertEquals(2, classOf(classes, DeviceLearntTiles.PLANK, TileOrientation.NONE));
            assertEquals(3, classOf(classes, DeviceLearntTiles.HILL, TileOrientation.NONE));
            assertEquals(4, classOf(classes, DeviceLearntTiles.HILL, TileOrientation.FLIP_HORIZONTAL));
            assertEquals(5, classOf(classes, DeviceLearntTiles.WALL, TileOrientation.NONE));
            assertEquals(6, classOf(classes, DeviceLearntTiles.WALL, TileOrientation.FLIP_HORIZONTAL));
            assertEquals(7, classOf(classes, DeviceLearntTiles.SPIKE, TileOrientation.NONE));
            assertEquals(TileCollision.SOLID, classes.getCollision(1));
            assertEquals(TileCollision.ONE_WAY, classes.getCollision(2));
            assertEquals(DeviceLearntTiles.HURT, classes.getMarks(7));
            assertEquals(TileCollision.SLOPE, classes.getCollision(3));
            assertEquals(0.0, classes.getSlopeLeft(3), 0.0);
            assertEquals(1.0, classes.getSlopeRight(3), 0.0);
            assertEquals(1.0, classes.getSlopeLeft(4), 0.0);
            assertEquals(0.0, classes.getSlopeRight(4), 0.0);
            assertEquals(TileSides.LEFT, classes.getSides(5));
            assertEquals(TileSides.RIGHT, classes.getSides(6));
            assertEquals(5, classOf(classes, DeviceLearntTiles.WALL, TileOrientation.FLIP_VERTICAL));

            map.getTileset().setCollision(DeviceLearntTiles.SKY, TileCollision.SOLID);
            assertEquals(TileClasses.EMPTY, classes.classOf(TileClasses.valueOf(DeviceLearntTiles.SKY, 0)));
            assertEquals(1,
                         new TileClasses(map.getTileset()).classOf(TileClasses.valueOf(DeviceLearntTiles.SKY, 0)));
            assertThrows(IllegalArgumentException.class, () -> classes.classOf(classes.getValueCount()));
            assertThrows(IllegalArgumentException.class, () -> new TileClasses(null));
        }
    }

    /**
     * Returns the class of a tile with an orientation.
     *
     * @param classes The classes.
     * @param tile The tile.
     * @param orientation The orientation.
     * @return The class.
     */
    private static int classOf(TileClasses classes, int tile, int orientation)
    {
        return classes.classOf(TileClasses.valueOf(tile, orientation));
    }

    /**
     * A map counts its values and its pairs of rows and of columns, a neighbor outside counts nothing, the pairs are
     * read back in the order first seen, a second map adds its counts, and a map of another tileset is refused
     * (REQ-MAP-024, ADR-0434, TileAdjacencyTest).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testLearntAdjacency() throws IOException
    {
        try (DeviceLearntTiles tiles = new DeviceLearntTiles())
        {
            final int rock = TileClasses.valueOf(DeviceLearntTiles.ROCK, TileOrientation.NONE);
            final int grass = TileClasses.valueOf(DeviceLearntTiles.GRASS, TileOrientation.NONE);
            final int flipped = TileClasses.valueOf(DeviceLearntTiles.GRASS, TileOrientation.FLIP_HORIZONTAL);
            final int empty = TileClasses.EMPTY_VALUE;
            final TileAdjacency adjacency = new TileAdjacency(new TileClasses(tiles.map(".").getTileset()));
            adjacency.learn(tiles.map(". 1h", "0 0"));
            assertEquals(2, adjacency.getSeen(rock));
            assertEquals(1, adjacency.getSeen(flipped));
            assertEquals(1, adjacency.getSeen(empty));
            assertEquals(0, adjacency.getSeen(grass));
            assertEquals(1, adjacency.getCount(TileAdjacency.HORIZONTAL, rock, rock));
            assertEquals(1, adjacency.getCount(TileAdjacency.HORIZONTAL, empty, flipped));
            assertEquals(0, adjacency.getCount(TileAdjacency.HORIZONTAL, flipped, empty));
            assertEquals(1, adjacency.getCount(TileAdjacency.VERTICAL, rock, empty));
            assertEquals(1, adjacency.getCount(TileAdjacency.VERTICAL, rock, flipped));
            assertEquals(0, adjacency.getCount(TileAdjacency.VERTICAL, empty, rock));
            assertEquals(2, adjacency.getPairs(TileAdjacency.HORIZONTAL));
            assertEquals(rock, adjacency.getPairFirst(TileAdjacency.HORIZONTAL, 0));
            assertEquals(empty, adjacency.getPairFirst(TileAdjacency.HORIZONTAL, 1));
            assertEquals(flipped, adjacency.getPairSecond(TileAdjacency.HORIZONTAL, 1));
            assertEquals(2, adjacency.getPairs(TileAdjacency.VERTICAL));

            final TileMap row = tiles.map("0 0 1");
            adjacency.learn(row);
            assertEquals(2, adjacency.getCount(TileAdjacency.HORIZONTAL, rock, rock));
            assertEquals(1, adjacency.getCount(TileAdjacency.HORIZONTAL, rock, grass));
            final TileMap closed = tiles.map("0 0");
            closed.close();
            assertThrows(IllegalStateException.class, () -> adjacency.learn(closed));
            assertThrows(IllegalArgumentException.class, () -> adjacency.learn(null));
        }
    }

    /**
     * A hole erased in a learnt map and filled with the classes of its cells: every pair of the cells filled was seen,
     * each cell has its class, the cells outside are unchanged, nothing is reported; the same seed gives the same map
     * (REQ-MAP-024, ADR-0434, TileFillTest).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testLearntFill() throws IOException
    {
        final String[] source =
        {
            "2 2 3 2 2 2 2 3 2 2 2 2", "2 4 4 4 2 2 2 2 2 4 4 2", "2 2 2 2 2 5 1 1 2 2 2 2",
            "1 1 1 1 1 0 0 0 1 1 1 1", "0 0 0 0 0 0 0 0 0 0 0 0", "0 0 0 0 0 0 0 0 0 0 0 0"
        };
        final int holeX = 2;
        final int holeY = 1;
        final int holeWidth = 6;
        final int holeHeight = 4;
        try (DeviceLearntTiles tiles = new DeviceLearntTiles())
        {
            final TileMap learnt = tiles.map(source);
            final TileClasses classes = new TileClasses(learnt.getTileset());
            final TileAdjacency adjacency = new TileAdjacency(classes);
            adjacency.learn(learnt);
            final TileFill fill = new TileFill(adjacency);
            final int[] types = new int[holeWidth * holeHeight];
            for (int i = 0; i < types.length; i++)
            {
                types[i] = classes.classOf(TileClasses.valueAt(learnt, holeX + i % holeWidth, holeY + i / holeWidth));
            }

            final String[] texts = new String[2];
            for (int run = 0; run < texts.length; run++)
            {
                final TileMap map = tiles.map(source);
                for (int i = 0; i < types.length; i++)
                {
                    map.clear(holeX + i % holeWidth, holeY + i / holeWidth);
                }
                final TileFillResult result = fill.fill(map, holeX, holeY, holeWidth, holeHeight, types, 1L);
                assertEquals(holeWidth * holeHeight, result.getCells());
                assertEquals(0, result.getReported());
                assertFalse(result.isRelaxed());
                for (int ty = 0; ty < map.getHeight(); ty++)
                {
                    for (int tx = 0; tx < map.getWidth(); tx++)
                    {
                        final int value = TileClasses.valueAt(map, tx, ty);
                        if (tx + 1 < map.getWidth())
                        {
                            final int right = TileClasses.valueAt(map, tx + 1, ty);
                            assertTrue(tx + ", " + ty,
                                       adjacency.getCount(TileAdjacency.HORIZONTAL, value, right) > 0);
                        }
                        if (ty + 1 < map.getHeight())
                        {
                            final int upper = TileClasses.valueAt(map, tx, ty + 1);
                            assertTrue(tx + ", " + ty, adjacency.getCount(TileAdjacency.VERTICAL, value, upper) > 0);
                        }
                    }
                }
                for (int i = 0; i < types.length; i++)
                {
                    assertEquals(types[i],
                                 classes.classOf(TileClasses.valueAt(map,
                                                                    holeX + i % holeWidth,
                                                                    holeY + i / holeWidth)));
                }
                for (int ty = 0; ty < map.getHeight(); ty++)
                {
                    for (int tx = 0; tx < map.getWidth(); tx++)
                    {
                        final boolean inside = tx >= holeX
                                               && tx < holeX + holeWidth
                                               && ty >= holeY
                                               && ty < holeY + holeHeight;
                        if (!inside)
                        {
                            assertEquals(learnt.get(tx, ty), map.get(tx, ty));
                            assertEquals(learnt.getOrientation(tx, ty), map.getOrientation(tx, ty));
                        }
                    }
                }
                texts[run] = DeviceLearntTiles.text(map);
            }
            assertEquals(texts[0], texts[1]);
        }
    }

    /**
     * A block cut with marks holds the values of its rectangle and its own marks, put into another map every cell
     * takes them with one notification per real change in order, named sides decide which blocks meet, and a blocks
     * file is written and read back the same (REQ-MAP-025, ADR-0434, TileBlockTest, TileBlocksLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testBlocks() throws IOException
    {
        final int mark = 1 << 5;
        try (DeviceLearntTiles tiles = new DeviceLearntTiles())
        {
            final TileMap source = tiles.map("2 5h .", "1 1 0");
            final TileMarks sourceMarks = new TileMarks(source);
            sourceMarks.set(1, 1, mark);
            final TileBlock block = TileBlock.cut("hill", source, sourceMarks, 0, 0, 3, 2);
            assertEquals("hill", block.getName());
            assertEquals(3, block.getWidth());
            assertEquals(2, block.getHeight());
            assertEquals(TileClasses.valueOf(DeviceLearntTiles.GRASS, 0), block.getValue(0, 0));
            assertEquals(TileClasses.valueOf(DeviceLearntTiles.HILL, TileOrientation.FLIP_HORIZONTAL),
                         block.getValue(1, 1));
            assertEquals(TileClasses.EMPTY_VALUE, block.getValue(2, 1));
            assertTrue(block.hasMarks());
            assertEquals(mark, block.getMarks(1, 1));

            final TileMap target = tiles.map("3 3 3 3", "3 3 3 3", "3 1 0 3");
            final TileMarks targetMarks = new TileMarks(target);
            targetMarks.set(2, 1, mark << 1);
            final List<String> changes = new ArrayList<>();
            target.addTileChangedListener((tx, ty, oldTile, newTile) -> changes.add(tx + "," + ty));
            block.put(target, targetMarks, 1, 0);
            assertEquals("3 3 3 3\n3 2 5h .\n3 1 1 0\n", DeviceLearntTiles.text(target));
            assertEquals(List.of("2,0", "3,0", "1,1", "2,1", "3,1"), changes);
            assertEquals(mark, targetMarks.getOwn(2, 1));
            assertEquals(0, targetMarks.getOwn(1, 0));
            assertEquals(block, TileBlock.cut("hill", target, targetMarks, 1, 0, 3, 2));

            final TileBlock base = new TileBlock("a", 1, 1, new int[]
            {
                0
            }, null);
            final TileBlock left = base.withSide(TileSides.RIGHT, "grass").withSide(TileSides.TOP, "sky");
            final TileBlock right = new TileBlock("b", 1, 1, new int[]
            {
                TileClasses.EMPTY_VALUE
            }, null).withSide(TileSides.LEFT, "grass").withSide(TileSides.BOTTOM, "rock");
            assertNull(base.getSide(TileSides.RIGHT));
            assertEquals("grass", left.getSide(TileSides.RIGHT));
            assertTrue(left.meets(TileSides.RIGHT, right));
            assertTrue(right.meets(TileSides.LEFT, left));
            assertFalse(left.meets(TileSides.LEFT, right));
            assertNull(left.withSide(TileSides.TOP, null).getSide(TileSides.TOP));

            final ResourceKey tileset = new ResourceKey("tiles/meadow.json");
            final ResourceKey file = new ResourceKey("tiles/blocks.json");
            final MemoryProvider memory = new MemoryProvider();
            write(memory,
                  tileset,
                  "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"tiles/meadow.png\", "
                  + "\"cellWidth\": 16, \"cellHeight\": 16, \"columns\": 4, \"rows\": 2}");
            final TileBlocks blocks = new TileBlocks(tileset);
            blocks.add(new TileBlock("hut", 3, 2, new int[]
            {
                0, 8, TileClasses.EMPTY_VALUE, TileClasses.valueOf(2, TileOrientation.FLIP_HORIZONTAL), 7 * 8 + 7, 3 * 8
            }, new int[]
            {
                0, 0x1f, 0, 1, 0, 0x10
            }).withSide(TileSides.LEFT, "grass").withSide(TileSides.TOP, "sky"));
            blocks.add(new TileBlock("post", 1, 1, new int[]
            {
                TileClasses.valueOf(5, TileOrientation.FLIP_VERTICAL)
            }, null).withSide(TileSides.RIGHT, "a").withSide(TileSides.BOTTOM, "b"));
            final TileBlocksWriter writer = new TileBlocksWriter();
            final byte[] bytes = writer.write(blocks);
            try (OutputStream output = memory.openWrite(file))
            {
                output.write(bytes);
            }
            final TileBlocks read = new TileBlocksLoader(new Resources(memory)).load(file);
            assertEquals(tileset, read.getTileset());
            assertEquals(2, read.size());
            assertEquals(blocks.get(0), read.get(0));
            assertEquals(blocks.get(1), read.find("post"));
            assertArrayEquals(bytes, writer.write(read));
            final String text = new String(bytes, StandardCharsets.UTF_8);
            assertTrue(text, text.contains("\"0 1 .\""));
            assertTrue(text, text.contains("\"2h 7dhv 3\""));
        }
    }

    /**
     * Writes a text resource.
     *
     * @param memory The provider.
     * @param key The key.
     * @param text The text, in UTF-8.
     * @throws IOException If the resource cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Texture store that only counts the textures alive.
     */
    private static final class Textures implements TextureStore
    {
        /** Textures created and not released. */
        private final Set<Integer> alive = new HashSet<>();
        /** Next texture handle. */
        private int next = 1;
        /** Pixels of the last texture created. */
        private int[] last;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            final int texture = next++;
            alive.add(Integer.valueOf(texture));
            last = argb;
            return texture;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            alive.remove(Integer.valueOf(texture));
        }
    }
}
