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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the tile layers of {@link TiledMapLoader#loadLayers(SheetGroup, ResourceKey)}: one tile map per tile layer
 * in the order of the file, their names, their own cells and tileset over one shared sheet, the objects, the close,
 * a map of one layer, the refused maps leaving the group unchanged, and {@code load} and {@code loadLevel} still
 * refusing several tile layers (REQ-MAP-011, ADR-0182).
 */
final class TiledLayersTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("levels/layers.tmj");
    /** Key of the tileset image, next to the map. */
    private static final ResourceKey IMAGE = new ResourceKey("levels/tiles.png");
    /** The ground layer of the 3 by 2 map: top row 1, 2, 0, bottom row 0, 3, 6. */
    private static final String GROUND = TiledJson.LAYER.replace("DATA", TiledJson.DATA);
    /** A second layer, named {@code things}, hidden and half opaque: top row 0, 0, 4, bottom row 1, 0, 0. */
    private static final String THINGS = """
        {"id": 2, "name": "things", "type": "tilelayer", "width": 3, "height": 2, "visible": false, "opacity": 0.5,
         "offsetx": 4, "parallaxx": 0.5, "data": [0, 0, 4, 1, 0, 0]}""";
    /** A third layer without name, base64: top row 5, 0, 0, bottom row 0, 0, 0. */
    private static final String UNNAMED = "{\"id\": 3, \"type\": \"tilelayer\", "
                                          + TiledJson.base64(TiledJson.bytes(5L, 0L, 0L, 0L, 0L, 0L), null)
                                          + "}";
    /** An object layer between the tile layers. */
    private static final String OBJECTS = """
        {"id": 4, "name": "spawns", "type": "objectgroup", "objects": [
          {"id": 1, "name": "start", "type": "player", "x": 8, "y": 24, "point": true},
          {"id": 2, "type": "enemy", "x": 16, "y": 0, "width": 32, "height": 16},
          {"id": 3, "type": "enemy", "x": 0, "y": 0, "width": 16, "height": 16}]}""";

    /** The provider. */
    private FakeResourceProvider provider;
    /** The group. */
    private SheetGroup group;
    /** The loader. */
    private TiledMapLoader loader;

    /**
     * Creates the test.
     */
    TiledLayersTest()
    {
        super();
    }

    /**
     * Prepares the resources with the tileset image next to the map.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(48, 32, new int[48 * 32]).write());
        final Resources resources = new Resources(provider);
        group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        loader = new TiledMapLoader(resources);
    }

    /**
     * Loads the layers of a map.
     *
     * @param layers The layers.
     * @return The layers loaded.
     */
    private TiledLayers load(String layers)
    {
        provider.put(MAP, TiledJson.utf8(TiledJson.map(layers, TiledJson.EMBEDDED)));
        return loader.loadLayers(group, MAP);
    }

    /**
     * One tile map per tile layer, in the order of the file, with its name and its cells flipped from the top rows;
     * the fields of presentation of a layer are ignored; the objects are those of the object layers.
     */
    @Test
    void testLayers()
    {
        final TiledLayers layers = load(GROUND + ", " + OBJECTS + ", " + THINGS + ", " + UNNAMED);

        assertEquals(List.of("ground", "things", ""), layers.names());
        assertEquals(3, layers.maps().size());
        final TileMap ground = layers.maps().get(0);
        final TileMap things = layers.maps().get(1);
        final TileMap unnamed = layers.maps().get(2);
        assertEquals(3, things.getWidth());
        assertEquals(2, things.getHeight());
        assertEquals(0, ground.get(0, 1));
        assertEquals(1, ground.get(1, 1));
        assertEquals(TileMap.EMPTY, ground.get(2, 1));
        assertEquals(2, ground.get(1, 0));
        assertEquals(5, ground.get(2, 0));
        assertEquals(3, things.get(2, 1));
        assertEquals(0, things.get(0, 0));
        assertEquals(TileMap.EMPTY, things.get(1, 0));
        assertEquals(4, unnamed.get(0, 1));
        assertEquals(TileMap.EMPTY, unnamed.get(0, 0));
        assertSame(ground, layers.getMap("ground"));
        assertSame(things, layers.getMap("things"));
        assertSame(unnamed, layers.getMap(""));
        assertTrue(layers.hasMap("things"));
        assertFalse(layers.hasMap("roof"));
        assertEquals(3, layers.objects().size());
        assertEquals(2, layers.getObjects("enemy").size());
        assertEquals("start", layers.getObjects("player").get(0).name());
        assertTrue(layers.getObjects("goal").isEmpty());
        layers.close();
    }

    /**
     * The tile maps share one sheet and each has its own cells, its own tileset and the collision of the tiles: a
     * change of one layer, of its cells or of its collision, changes no other.
     */
    @Test
    void testIndependent()
    {
        final TiledLayers layers = load(GROUND + ", " + THINGS);
        final TileMap ground = layers.getMap("ground");
        final TileMap things = layers.getMap("things");

        assertEquals(1, group.size());
        assertNotSame(ground.getTileset(), things.getTileset());
        assertSame(ground.getTileset().getSheet(), things.getTileset().getSheet());
        assertEquals(TileCollision.SOLID, ground.getTileset().getCollision(0));
        assertEquals(TileCollision.SOLID, things.getTileset().getCollision(0));
        assertEquals(TileCollision.EMPTY, things.getTileset().getCollision(3));
        assertTrue(solid(ground, 0, 1));
        assertTrue(solid(things, 0, 0));
        assertFalse(solid(things, 2, 1));

        things.set(1, 1, 0);
        things.getTileset().setCollision(3, TileCollision.SOLID);

        assertTrue(solid(things, 1, 1));
        assertTrue(solid(things, 2, 1));
        assertEquals(1, ground.get(1, 1));
        assertFalse(solid(ground, 1, 1));
        assertEquals(TileCollision.EMPTY, ground.getTileset().getCollision(3));
        layers.close();
    }

    /**
     * Tells whether a cell is solid.
     *
     * @param map The map.
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if the cell holds a solid tile.
     */
    private static boolean solid(TileMap map, int tx, int ty)
    {
        return !map.isEmpty(tx, ty) && map.getTileset().getCollision(map.get(tx, ty)) == TileCollision.SOLID;
    }

    /**
     * Closing the layers closes every map, twice without harm; the sheet stays in the group of the caller.
     */
    @Test
    void testClose()
    {
        final TiledLayers layers = load(GROUND + ", " + THINGS);

        layers.close();
        layers.close();

        assertTrue(layers.maps().get(0).isClosed());
        assertTrue(layers.maps().get(1).isClosed());
        assertEquals(1, group.size());
        group.release();
    }

    /**
     * A map of one tile layer gives one tile map; layers of one name give the first one; the lists cannot be changed.
     */
    @Test
    void testOneLayerAndSameNames()
    {
        final TiledLayers one = load(GROUND);
        assertEquals(1, one.maps().size());
        assertTrue(one.objects().isEmpty());
        one.close();

        final TiledLayers twice = load(GROUND + ", " + GROUND);
        assertEquals(List.of("ground", "ground"), twice.names());
        assertSame(twice.maps().get(0), twice.getMap("ground"));
        final TileMap first = twice.maps().get(0);
        final List<TileMap> maps = twice.maps();
        final List<String> names = twice.names();
        assertThrows(UnsupportedOperationException.class, () -> maps.add(first));
        assertThrows(UnsupportedOperationException.class, () -> names.add("more"));
        twice.close();
    }

    /**
     * An unknown layer name is refused.
     */
    @Test
    void testUnknownName()
    {
        final TiledLayers layers = load(GROUND);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> layers.getMap("roof"));

        assertEquals("No tile layer: roof", exception.getMessage());
        layers.close();
    }

    /**
     * A map without tile layer, an invalid second layer and an invalid object are refused before the tileset enters
     * the group.
     */
    @Test
    void testRefused()
    {
        assertRefused(OBJECTS, "No tile layer");
        assertRefused(GROUND + ", {\"type\": \"tilelayer\", \"data\": [1, 2, 3]}", "Wrong number of cells: 3");
        assertRefused(GROUND + ", {\"type\": \"tilelayer\", \"width\": 4, \"data\": [0, 0, 0, 0, 0, 0]}",
                      "Layer size differs from the map: 4");
        assertRefused(GROUND + ", {\"type\": \"tilelayer\", \"data\": [0, 0, 0, 0, 0, 9]}",
                      "Tile outside the tileset: gid 9");
        assertRefused(GROUND + ", " + THINGS + ", {\"type\": \"objectgroup\", \"objects\": [{\"x\": 0, \"y\": 0, "
                      + "\"polygon\": []}]}",
                      "Object shape not supported: polygon");
        assertRefused(GROUND + ", {\"type\": \"other\"}", "Unknown layer type: other");
    }

    /**
     * Checks that a map is refused and leaves the group unchanged.
     *
     * @param layers The layers of the map.
     * @param message The start of the message.
     */
    private void assertRefused(String layers, String message)
    {
        provider.put(MAP, TiledJson.utf8(TiledJson.map(layers, TiledJson.EMBEDDED)));

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLayers(group, MAP));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(0, group.size());
    }

    /**
     * {@code load} and {@code loadLevel} still refuse several tile layers.
     */
    @Test
    void testSingleLayerLoads()
    {
        provider.put(MAP, TiledJson.utf8(TiledJson.map(GROUND + ", " + THINGS, TiledJson.EMBEDDED)));

        assertTrue(assertThrows(DefinitionException.class, () -> loader.load(group, MAP)).getMessage()
                                                                                        .startsWith("Several tile"));
        assertTrue(assertThrows(DefinitionException.class,
                                () -> loader.loadLevel(group, MAP)).getMessage().startsWith("Several tile"));
        assertEquals(0, group.size());
    }

    /**
     * {@code null} arguments and a released group are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> loader.loadLayers(null, MAP));
        assertThrows(IllegalArgumentException.class, () -> loader.loadLayers(group, null));
        group.release();
        assertThrows(IllegalStateException.class, () -> loader.loadLayers(group, MAP));
    }
}
