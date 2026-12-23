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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.MapLayers;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Tests of {@link LevelMaps} and {@link TileLayer#of(String, ResourceKey, TileMap)}: the tile maps of a level created
 * over its tileset files, placed, named, filled with every encoding case of a cell, a shared tileset loaded once, a
 * failed creation adding nothing to the group, and a map written to a layer and back equal (ADR-0381, level-format.md,
 * "Tile maps of a level", REQ-EDIT-008).
 */
final class LevelMapsTest
{
    /** Side of a tile, in pixels. */
    private static final int CELL = 16;
    /** Number of tiles of the tileset of the full level. */
    private static final int TILES = 8;

    /**
     * Returns the bytes of a PNG image of one row of tiles.
     *
     * @param cellWidth The width of a tile, in pixels.
     * @param cellHeight The height of a tile, in pixels.
     * @param tiles The number of tiles.
     * @return The bytes.
     */
    private static byte[] png(int cellWidth, int cellHeight, int tiles)
    {
        final int width = cellWidth * tiles;
        return PngWriter.rgba(width, cellHeight, new int[width * cellHeight]).write();
    }

    /**
     * Reads a level text without properties and without its tilesets.
     *
     * @param text The text.
     * @return The level.
     */
    private static Level level(String text)
    {
        return LevelReader.read(LevelReaderTest.json(text), null, null);
    }

    /**
     * Reads the full level of the reader tests without its tilesets.
     *
     * @return The level.
     */
    private static Level full()
    {
        return LevelReader.read(LevelReaderTest.json(LevelReaderTest.FULL), LevelReaderPropertiesTest.TIME, null);
    }

    /** The provider of the files. */
    private FakeResourceProvider provider;
    /** The resources of the files. */
    private Resources resources;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group of the scene. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    LevelMapsTest()
    {
        super();
    }

    /**
     * Prepares the files, the cache and the group: the tileset of the full level, of 8 square tiles, with its image.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(CELL, CELL, TILES));
        provider.put(LevelTilesetsTest.IMAGE, png(CELL, CELL, TILES));
        resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
    }

    /**
     * Releases the group.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Puts the second tileset of two tiles and its image.
     *
     * @param cellWidth The width of a tile, in pixels.
     * @param cellHeight The height of a tile, in pixels.
     */
    private void putOther(int cellWidth, int cellHeight)
    {
        provider.put(LevelTilesetsTest.OTHER,
                     LevelTilesetsTest.tileset(LevelTilesetsTest.OTHER_IMAGE, cellWidth, cellHeight, 2));
        provider.put(LevelTilesetsTest.OTHER_IMAGE, png(cellWidth, cellHeight, 2));
    }

    /**
     * Checks that the cells of a map are those of a layer.
     *
     * @param layer The layer.
     * @param map The map.
     */
    private static void assertCells(TileLayer layer, TileMap map)
    {
        assertEquals(layer.width(), map.getWidth());
        assertEquals(layer.height(), map.getHeight());
        for (int ty = 0; ty < layer.height(); ty++)
        {
            for (int tx = 0; tx < layer.width(); tx++)
            {
                assertEquals(layer.getTile(tx, ty), map.get(tx, ty), tx + ", " + ty);
                assertEquals(layer.getOrientation(tx, ty), map.getOrientation(tx, ty), tx + ", " + ty);
            }
        }
    }

    /**
     * The map of the tile layer of the full level: named, of the size of the level, placed at the origin with its tile
     * size, its cells those of the layer in every encoding case, its tileset given the properties of the file.
     */
    @Test
    void testCreate()
    {
        final Level level = full();
        final TileLayer ground = (TileLayer) level.layers().get(0);

        final LevelMaps maps = LevelMaps.create(level, group, resources);

        assertEquals(List.of("ground"), maps.getLayers().getNames());
        assertEquals(1, maps.getLayers().getMaps().size());
        final TileMap map = maps.getLayers().getMap("ground");
        assertCells(ground, map);
        assertEquals(0, map.get(0, 0));
        assertTrue(map.isEmpty(5, 0));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(6, 1));
        assertEquals(TileOrientation.ROTATE_90, map.getOrientation(2, 2));
        assertEquals(0.0, map.getOriginX());
        assertEquals(0.0, map.getOriginY());
        assertEquals(0.5, map.getTileSize());
        assertEquals(TileCollision.SOLID, map.getTileset().getCollision(0));
        assertEquals(TileCollision.EMPTY, map.getTileset().getCollision(1));
        assertEquals(1, group.size());

        maps.getLayers().close();
        assertTrue(map.isClosed());
        maps.getLayers().close();
    }

    /**
     * Two layers of one tileset share its sheet, loaded once; two tilesets give two sheets.
     */
    @Test
    void testShared()
    {
        final String shared = LevelTilesetsTest.TWO_TILESETS.replace(LevelTilesetsTest.OTHER.path(),
                                                                     LevelTilesetsTest.TILESET.path());
        final LevelMaps maps = LevelMaps.create(level(shared), group, resources);

        assertEquals(List.of("ground", "details"), maps.getLayers().getNames());
        assertEquals(1, group.size());
        assertEquals(0, maps.getLayers().getMap("details").get(1, 0));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, maps.getLayers().getMap("details").getOrientation(1, 0));
        maps.getLayers().close();

        putOther(CELL, CELL);
        final LevelMaps two = LevelMaps.create(level(LevelTilesetsTest.TWO_TILESETS), group, resources);
        assertEquals(2, group.size());
        assertEquals(LevelTilesetsTest.OTHER, two.getLayers().getMap("details").getTileset().getId());
        two.getLayers().close();
    }

    /**
     * A level whose tile is outside its tileset, or flipped on its diagonal on tiles that are not square, is refused
     * with its layer, row and column, nothing added to the group.
     */
    @Test
    void testRefusedCells()
    {
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(CELL, CELL, 6));
        final Level level = full();

        final IllegalArgumentException outside = assertThrows(IllegalArgumentException.class,
                                                              () -> LevelMaps.create(level, group, resources));
        assertEquals(LevelMaps.ERROR_LAYER
                     + "ground at ty 2: Tile 7 at tx 2 outside the tileset levels/tiles.json of 6 tiles",
                     outside.getMessage());
        assertEquals(0, group.size());

        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(CELL, CELL / 2, TILES));
        final IllegalArgumentException diagonal = assertThrows(IllegalArgumentException.class,
                                                               () -> LevelMaps.create(level, group, resources));
        assertTrue(diagonal.getMessage().startsWith(LevelMaps.ERROR_LAYER + "ground at ty 2: "
                                                    + LevelTilesets.ERROR_DIAGONAL + "2"),
                   diagonal.getMessage());
        assertEquals(0, group.size());
    }

    /**
     * Tilesets of different cell sizes are refused at the layer of the second, nothing added to the group.
     */
    @Test
    void testRefusedCellSizes()
    {
        putOther(CELL * 2, CELL * 2);
        final Level level = level(LevelTilesetsTest.TWO_TILESETS);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> LevelMaps.create(level, group, resources));

        assertTrue(error.getMessage().startsWith(LevelMaps.ERROR_LAYER + "details: " + LevelTilesets.ERROR_CELL_SIZE),
                   error.getMessage());
        assertEquals(0, group.size());
    }

    /**
     * A missing tileset file, a missing image of the second tileset, and a sheet of the group under the key of the
     * second tileset that differs from its file each fail with nothing added to the group.
     */
    @Test
    void testFailedLoadAddsNothing()
    {
        final Level level = level(LevelTilesetsTest.TWO_TILESETS);

        final ResourceException file = assertThrows(ResourceException.class,
                                                    () -> LevelMaps.create(level, group, resources));
        assertEquals(LevelTilesetsTest.OTHER, file.getKey());
        assertEquals(0, group.size());

        provider.put(LevelTilesetsTest.OTHER,
                     LevelTilesetsTest.tileset(LevelTilesetsTest.OTHER_IMAGE, CELL, CELL, 2));
        final ResourceException image = assertThrows(ResourceException.class,
                                                     () -> LevelMaps.create(level, group, resources));
        assertEquals(LevelTilesetsTest.OTHER_IMAGE, image.getKey());
        assertEquals(0, group.size());

        provider.put(LevelTilesetsTest.OTHER_IMAGE, png(CELL, CELL, 4));
        group.add(LevelTilesetsTest.OTHER, LevelTilesetsTest.OTHER_IMAGE, new SheetGrid(CELL, CELL));
        assertThrows(DefinitionException.class, () -> LevelMaps.create(level, group, resources));
        assertEquals(1, group.size());
        assertFalse(group.has(LevelTilesetsTest.TILESET));
    }

    /**
     * A level of an extent in meters that is not finite is refused, nothing added to the group.
     */
    @Test
    void testExtent()
    {
        final TileLayer ground = (TileLayer) full().layers().get(0);
        final Level level = new Level(8, 3, Double.MAX_VALUE, List.of(ground), null, null);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> LevelMaps.create(level, group, resources));

        assertTrue(error.getMessage().startsWith(LevelMaps.ERROR_EXTENT), error.getMessage());
        assertEquals(0, group.size());
    }

    /**
     * A map changed by the game, written to a layer, then created again from a level of that layer, gives the same
     * layer.
     */
    @Test
    void testRoundTrip()
    {
        final LevelMaps maps = LevelMaps.create(full(), group, resources);
        final TileMap map = maps.getLayers().getMap("ground");
        map.set(4, 2, 6, TileOrientation.ROTATE_270);
        map.set(0, 1, 3, TileOrientation.ROTATE_180);
        map.clear(0, 0);

        final TileLayer layer = TileLayer.of("ground", LevelTilesetsTest.TILESET, map);
        assertCells(layer, map);
        final ObjectLayer things = new ObjectLayer("things", List.of(), List.of());
        final Level level = new Level(8, 3, 0.5, List.of(layer, things), null, null);
        final LevelMaps again = LevelMaps.create(level, group, resources);

        assertEquals(List.of("ground"), again.getLayers().getNames());
        assertEquals(layer, TileLayer.of("ground", LevelTilesetsTest.TILESET, again.getLayers().getMap("ground")));
        assertEquals(1, group.size());
        final String written = new String(new LevelWriter().write(level), StandardCharsets.UTF_8);
        assertEquals(level, LevelReader.read(LevelReaderTest.json(written), null, null, new TilesetLoader(resources)));
        maps.getLayers().close();
        again.getLayers().close();
    }

    /**
     * A level without tile layer gives no map; an unknown layer name, a closed map and missing arguments are refused.
     */
    @Test
    void testRefusals()
    {
        final ObjectLayer things = new ObjectLayer("things", List.of(), List.of());
        final Level objects = new Level(2, 2, 1.0, List.of(things), null, null);
        final LevelMaps none = LevelMaps.create(objects, group, resources);
        final MapLayers noLayers = none.getLayers();
        assertTrue(noLayers.getMaps().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> noLayers.getMap("things"));
        assertEquals(0, group.size());

        final Level level = full();
        assertThrows(IllegalArgumentException.class, () -> LevelMaps.create(null, group, resources));
        assertThrows(IllegalArgumentException.class, () -> LevelMaps.create(level, null, resources));
        assertThrows(IllegalArgumentException.class, () -> LevelMaps.create(level, group, null));

        final LevelMaps maps = LevelMaps.create(level, group, resources);
        final TileMap map = maps.getLayers().getMap("ground");
        maps.getLayers().close();
        assertThrows(IllegalStateException.class, () -> TileLayer.of("ground", LevelTilesetsTest.TILESET, map));
        assertThrows(IllegalArgumentException.class, () -> TileLayer.of("ground", LevelTilesetsTest.TILESET, null));
    }

    /**
     * The own marks of the cells of a map, written to a layer, give the marks of the map created from it; a layer
     * without marks gives marks without any own mark (REQ-MAP-023, ADR-0424, ADR-0462).
     */
    @Test
    void testMarks()
    {
        final LevelMaps maps = LevelMaps.create(full(), group, resources);
        assertEquals(0, maps.getMarks("ground").getOwn(0, 0));
        assertTrue(maps.getLayers().hasMap("ground"));
        assertFalse(maps.getLayers().hasMap("things"));
        assertThrows(IllegalArgumentException.class, () -> maps.getMarks("things"));
        final TileMarks marks = new TileMarks(maps.getLayers().getMap("ground"));
        marks.set(0, 0, 1);
        marks.set(7, 2, 0x8000_0000);
        marks.add(3, 1, 0xa);

        final TileLayer layer = TileLayer.ofMarks("ground", LevelTilesetsTest.TILESET, marks);
        assertTrue(layer.hasMarks());
        assertEquals(0xa, layer.getMarks(3, 1));
        final Level level = new Level(8, 3, 0.5, List.of(layer), null, null);
        final LevelMaps again = LevelMaps.create(level, group, resources);
        final TileMarks read = again.getMarks("ground");

        assertEquals(again.getLayers().getMap("ground"), read.getMap());
        assertEquals(1, read.getOwn(0, 0));
        assertEquals(0x8000_0000, read.getOwn(7, 2));
        assertEquals(0xa, read.get(3, 1));
        assertEquals(0, read.getOwn(1, 0));
        assertEquals(layer, TileLayer.ofMarks("ground", LevelTilesetsTest.TILESET, read));
        assertEquals(TileLayer.of("ground", LevelTilesetsTest.TILESET, again.getLayers().getMap("ground")),
                     new TileLayer("ground", LevelTilesetsTest.TILESET, 8, 3, tiles(layer), orientations(layer)));
        assertThrows(IllegalArgumentException.class, () -> TileLayer.ofMarks("ground", LevelTilesetsTest.TILESET, null));
        maps.getLayers().close();
        again.getLayers().close();
        assertThrows(IllegalStateException.class, () -> TileLayer.ofMarks("ground", LevelTilesetsTest.TILESET, read));
    }

    /**
     * A layer whose tiles have marks and whose cells have none of their own has marks too, those of its tiles, the
     * same at each call; every layer has its marks (REQ-MAP-023, ADR-0424, ADR-0462).
     */
    @Test
    void testMarksOfTiles()
    {
        provider.put(LevelTilesetsTest.TILESET,
                     ("{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"levels/tiles.png\", "
                      + "\"cellWidth\": 16, \"cellHeight\": 16, \"columns\": 8, \"rows\": 1, "
                      + "\"tiles\": [{\"tile\": 1, \"marks\": [3]}]}").getBytes(StandardCharsets.UTF_8));
        final TileLayer layer = new TileLayer("ground", LevelTilesetsTest.TILESET, 2, 1, new int[] {0, 1}, null);
        assertFalse(layer.hasMarks());

        final LevelMaps maps = LevelMaps.create(new Level(2, 1, 1.0, List.of(layer), null, null), group, resources);
        final TileMarks marks = maps.getMarks("ground");

        assertEquals(0, marks.get(0, 0));
        assertEquals(1 << 3, marks.get(1, 0));
        assertEquals(0, marks.getOwn(1, 0));
        assertSame(marks, maps.getMarks("ground"));
        maps.getLayers().close();
    }

    /**
     * The step advances the animated tiles of every map, each on its own clock; a step that is not valid or a closed
     * map is refused (REQ-MAP-013, ADR-0462).
     */
    @Test
    void testUpdate()
    {
        final LevelMaps maps = LevelMaps.create(full(), group, resources);
        final MapLayers layers = maps.getLayers();
        final TileMap map = layers.getMap("ground");
        map.getTileset().setAnimation(0, new Animation(new int[] {1, 2}, 0.5, AnimationLoop.LOOP));
        map.set(0, 0, 0);
        final CommandBuffer commands = new CommandBuffer(CELL, CELL, 1);
        map.setRenderMargin(0);

        layers.update(0.25);
        map.render(commands, 0, 0, CELL, CELL);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(CELL, command.getSourceX());
        layers.update(0.25);
        commands.clear();
        map.render(commands, 0, 0, CELL, CELL);
        commands.readEntry(0, command);
        assertEquals(2 * CELL, command.getSourceX());

        assertThrows(IllegalArgumentException.class, () -> layers.update(-1.0));
        layers.close();
        assertThrows(IllegalStateException.class, () -> layers.update(0.25));
    }

    /**
     * Returns the tiles of a layer.
     *
     * @param layer The layer.
     * @return The tiles, row by row from the bottom.
     */
    private static int[] tiles(TileLayer layer)
    {
        final int[] tiles = new int[layer.width() * layer.height()];
        for (int i = 0; i < tiles.length; i++)
        {
            tiles[i] = layer.getTile(i % layer.width(), i / layer.width());
        }
        return tiles;
    }

    /**
     * Returns the orientations of a layer.
     *
     * @param layer The layer.
     * @return The orientations, row by row from the bottom.
     */
    private static int[] orientations(TileLayer layer)
    {
        final int[] orientations = new int[layer.width() * layer.height()];
        for (int i = 0; i < orientations.length; i++)
        {
            orientations[i] = layer.getOrientation(i % layer.width(), i / layer.width());
        }
        return orientations;
    }
}
