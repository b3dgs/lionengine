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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of several tilesets in one Tiled map (REQ-MAP-004, REQ-MAP-011, ADR-0291, ADR-0295): each tile layer takes its
 * tiles from the one tileset whose range of global ids holds its non-empty cells, with the collision, the animations
 * and the auto-tiling rules of that tileset; the sheet of each used tileset enters the group once; an empty layer
 * takes the first tileset; an unused tileset is checked but does not enter the group; every refusal leaves the group
 * unchanged; {@code load} follows the same rule; the sheets are released when the maps close.
 */
final class TiledTilesetsTest
{
    /** Key of the map. */
    private static final ResourceKey MAP = new ResourceKey("levels/marsh.tmj");
    /** Key of the ground tileset file. */
    private static final ResourceKey GROUND = new ResourceKey("levels/ground.tsj");
    /** Key of the trees tileset file. */
    private static final ResourceKey TREES = new ResourceKey("levels/trees.tsj");
    /** Key of the ground image. */
    private static final ResourceKey GROUND_IMAGE = new ResourceKey("levels/ground.png");
    /** Key of the trees image. */
    private static final ResourceKey TREES_IMAGE = new ResourceKey("levels/trees.png");
    /** Key of the image of the embedded tileset {@link TiledJson#EMBEDDED}. */
    private static final ResourceKey EMBEDDED_IMAGE = new ResourceKey("levels/tiles.png");
    /** Ground tileset: 6 tiles of 16 pixels, the tile 0 solid. */
    private static final String GROUND_TSJ = """
        {"type": "tileset", "name": "ground", "image": "ground.png", "imagewidth": 48, "imageheight": 32,
         "tilewidth": 16, "tileheight": 16, "columns": 3, "tilecount": 6,
         "tiles": [{"id": 0, "properties": [{"name": "collision", "value": "solid"}]}]}""";
    /** Trees tileset: 4 tiles of TILE pixels, the tile 1 solid, the tile 2 animated, with its auto-tiling rules. */
    private static final String TREES_TSJ = """
        {"type": "tileset", "name": "trees", "image": "trees.png", "imagewidth": 32, "imageheight": 32,
         "tilewidth": TILE, "tileheight": 16, "columns": 2, "tilecount": 4,
         "properties": [{"name": "autotile", "type": "file", "value": "trees.json"}],
         "tiles": [{"id": 1, "properties": [{"name": "collision", "value": "solid"}]},
                   {"id": 2, "animation": [{"tileid": 3, "duration": 200}, {"tileid": 2, "duration": 200}]}]}""";
    /** Auto-tiling rules of the trees tileset. */
    private static final String TREES_RULES = """
        {"format": "lionengine.autotile", "version": 1, "rules": [{"neighbors": 0, "care": 0, "tile": 3}]}""";
    /** The two external tilesets, ground from the global id 1 and trees from 7. */
    private static final String EXTERNAL = """
        {"firstgid": 1, "source": "ground.tsj"}, {"firstgid": 7, "source": "trees.tsj"}""";
    /** Ground layer of the ground tileset: top row 1, 2, 0, bottom row 0, 3, 6. */
    private static final String GROUND_LAYER = TiledJson.LAYER.replace("DATA", TiledJson.DATA);
    /** Trees layer of the trees tileset: top row 7, 0, 10, bottom row 0, 9, 0. */
    private static final String TREES_LAYER = """
        {"id": 2, "name": "trees", "type": "tilelayer", "width": 3, "height": 2, "data": [7, 0, 10, 0, 9, 0]}""";
    /** Details layer of the ground tileset: top row 0, 0, 0, bottom row 4, 0, 0. */
    private static final String DETAILS_LAYER = """
        {"id": 3, "name": "details", "type": "tilelayer", "width": 3, "height": 2, "data": [0, 0, 0, 4, 0, 0]}""";
    /** Empty layer. */
    private static final String EMPTY_LAYER = """
        {"id": 4, "name": "empty", "type": "tilelayer", "width": 3, "height": 2, "data": [0, 0, 0, 0, 0, 0]}""";

    /** The provider. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The group. */
    private SheetGroup group;
    /** The loader. */
    private TiledMapLoader loader;

    /**
     * Creates the test.
     */
    TiledTilesetsTest()
    {
        super();
    }

    /**
     * Returns a PNG image.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The bytes.
     */
    private static byte[] png(int width, int height)
    {
        return PngWriter.rgba(width, height, new int[width * height]).write();
    }

    /**
     * Prepares the tilesets, their images and the rules next to the map.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(GROUND, TiledJson.utf8(GROUND_TSJ));
        provider.put(TREES, TiledJson.utf8(TREES_TSJ.replace("TILE", "16")));
        provider.put(new ResourceKey("levels/trees.json"), TiledJson.utf8(TREES_RULES));
        provider.put(GROUND_IMAGE, png(48, 32));
        provider.put(TREES_IMAGE, png(32, 32));
        provider.put(EMBEDDED_IMAGE, png(48, 32));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new TiledMapLoader(resources);
    }

    /**
     * Writes the map.
     *
     * @param layers The layers, comma separated.
     * @param tilesets The tileset entries, comma separated.
     */
    private void put(String layers, String tilesets)
    {
        provider.put(MAP, TiledJson.utf8(TiledJson.map(layers, tilesets)));
    }

    /**
     * Loads the layers of a map.
     *
     * @param layers The layers, comma separated.
     * @param tilesets The tileset entries, comma separated.
     * @return The layers loaded.
     */
    private TiledLayers load(String layers, String tilesets)
    {
        put(layers, tilesets);
        return loader.loadLayers(group, MAP);
    }

    /**
     * Two tilesets on two layers: each layer has the cells of its tileset counted from its first global id, the sheet
     * of its tileset, and the collision, the animations and the auto-tiling rules of that tileset only.
     */
    @Test
    void testTwoTilesets()
    {
        final TiledLayers layers = load(GROUND_LAYER + ", " + TREES_LAYER, EXTERNAL);
        final TileMap ground = layers.layers().getMap("ground");
        final TileMap trees = layers.layers().getMap("trees");

        assertEquals(List.of("ground", "trees"), layers.layers().getNames());
        assertEquals(0, ground.get(0, 1));
        assertEquals(1, ground.get(1, 1));
        assertEquals(5, ground.get(2, 0));
        assertEquals(0, trees.get(0, 1));
        assertTrue(trees.isEmpty(1, 1));
        assertEquals(3, trees.get(2, 1));
        assertEquals(2, trees.get(1, 0));
        assertEquals(2, group.size());
        assertEquals(GROUND, ground.getTileset().getId());
        assertEquals(TREES, trees.getTileset().getId());
        assertSame(group.get(GROUND), ground.getTileset().getSheet());
        assertSame(group.get(TREES), trees.getTileset().getSheet());
        assertEquals(4, trees.getTileset().getTileCount());

        assertEquals(TileCollision.SOLID, ground.getTileset().getCollision(0));
        assertEquals(TileCollision.EMPTY, ground.getTileset().getCollision(1));
        assertEquals(TileCollision.EMPTY, trees.getTileset().getCollision(0));
        assertEquals(TileCollision.SOLID, trees.getTileset().getCollision(1));
        assertNull(ground.getTileset().getAnimation(2));
        assertNotNull(trees.getTileset().getAnimation(2));
        assertEquals(3, trees.getTileset().getAnimation(2).getFrame(0));
        assertSame(AutoTileRules.NONE, ground.getTileset().getAutoTileRules());
        assertEquals(1, trees.getTileset().getAutoTileRules().size());
        assertEquals(3, trees.getTileset().getAutoTileRules().getTile(0));
        assertEquals(0, provider.getUnclosed());
        layers.layers().close();
    }

    /**
     * One tileset used by two layers enters the group once; each layer has its own tileset over the shared sheet.
     */
    @Test
    void testSharedTileset()
    {
        final TiledLayers layers = load(GROUND_LAYER + ", " + TREES_LAYER + ", " + DETAILS_LAYER, EXTERNAL);
        final TileMap ground = layers.layers().getMap("ground");
        final TileMap details = layers.layers().getMap("details");

        assertEquals(2, group.size());
        assertEquals(GROUND, details.getTileset().getId());
        assertNotSame(ground.getTileset(), details.getTileset());
        assertSame(ground.getTileset().getSheet(), details.getTileset().getSheet());
        assertEquals(3, details.get(0, 0));
        assertEquals(TileCollision.SOLID, details.getTileset().getCollision(0));
        layers.layers().close();
    }

    /**
     * An embedded tileset beside an external one: the embedded one has the key of the map as sheet id.
     */
    @Test
    void testEmbeddedAndExternal()
    {
        final TiledLayers layers = load(GROUND_LAYER + ", " + TREES_LAYER,
                                        TiledJson.EMBEDDED + ", {\"firstgid\": 7, \"source\": \"trees.tsj\"}");

        assertEquals(MAP, layers.layers().getMap("ground").getTileset().getId());
        assertEquals(TREES, layers.layers().getMap("trees").getTileset().getId());
        assertEquals(2, group.size());
        assertTrue(group.has(MAP));
        layers.layers().close();
    }

    /**
     * An empty layer takes the first tileset of the file; a tileset no layer uses does not enter the group.
     */
    @Test
    void testEmptyLayerAndUnusedTileset()
    {
        final TiledLayers layers = load(EMPTY_LAYER, "{\"firstgid\": 1, \"source\": \"trees.tsj\"}, "
                                                     + "{\"firstgid\": 5, \"source\": \"ground.tsj\"}");
        final TileMap empty = layers.layers().getMap("empty");

        assertEquals(TREES, empty.getTileset().getId());
        assertTrue(empty.isEmpty(0, 0));
        assertEquals(1, group.size());
        assertFalse(group.has(GROUND));
        layers.layers().close();
    }

    /**
     * The same {@code .tsj} file named twice is one sheet, entered once, each entry with its own range.
     */
    @Test
    void testSameFileTwice()
    {
        final TiledLayers layers = load(GROUND_LAYER + ", " + DETAILS_LAYER.replace("[0, 0, 0, 4,", "[0, 0, 0, 11,"),
                                        "{\"firstgid\": 1, \"source\": \"ground.tsj\"}, "
                                                                                                   + "{\"firstgid\": 8, \"source\": \"ground.tsj\"}");

        assertEquals(1, group.size());
        assertEquals(3, layers.layers().getMap("details").get(0, 0));
        assertEquals(GROUND, layers.layers().getMap("details").getTileset().getId());
        layers.layers().close();
    }

    /**
     * Each refusal of several tilesets leaves the group and the cache unchanged: a layer using two tilesets, naming
     * the layer and the tilesets; a tileset of another tile size, even unused; two embedded tilesets used by the
     * layers; a global id outside every tileset; first global ids that do not increase.
     */
    @Test
    void testRefused()
    {
        assertRefused(GROUND_LAYER.replace("[1, 2, 0,", "[1, 8, 0,"),
                      EXTERNAL,
                      "Layer \"ground\" uses two tilesets: \"ground\" (firstgid 1) and \"trees\" (firstgid 7) at cell 1");
        provider.put(TREES, TiledJson.utf8(TREES_TSJ.replace("TILE", "8")));
        assertRefused(GROUND_LAYER, EXTERNAL, "Tile size differs from the map: 8x16, map 16x16");
        provider.put(TREES, TiledJson.utf8(TREES_TSJ.replace("TILE", "16")));
        assertRefused(GROUND_LAYER + ", " + TREES_LAYER,
                      TiledJson.EMBEDDED + ", " + TiledJson.EMBEDDED.replace("\"firstgid\": 1", "\"firstgid\": 7")
                                                                    .replace("\"ground\"", "\"rocks\""),
                      "Two embedded tilesets used by the layers: \"ground\" (firstgid 1) and \"rocks\" (firstgid 7)");
        assertRefused(GROUND_LAYER,
                      "{\"firstgid\": 3, \"source\": \"ground.tsj\"}, {\"firstgid\": 9, \"source\": \"trees.tsj\"}",
                      "Tile outside the tileset: gid 1 at cell 0");
        assertRefused(TREES_LAYER.replace("[7,", "[11,"), EXTERNAL, "Tile outside the tileset: gid 11 at cell 0");
        assertRefused(GROUND_LAYER,
                      "{\"firstgid\": 7, \"source\": \"trees.tsj\"}, {\"firstgid\": 1, \"source\": \"ground.tsj\"}",
                      "Tileset firstgid not above the one before it: 1, before 7");
        assertRefused(GROUND_LAYER,
                      "{\"firstgid\": 1, \"source\": \"ground.tsj\"}, {\"firstgid\": 1, \"source\": \"trees.tsj\"}",
                      "Tileset firstgid not above the one before it: 1, before 1");
    }

    /**
     * Checks that a map is refused and leaves the group and the cache unchanged.
     *
     * @param layers The layers.
     * @param tilesets The tileset entries.
     * @param message The start of the message.
     */
    private void assertRefused(String layers, String tilesets, String message)
    {
        put(layers, tilesets);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLayers(group, MAP));

        assertTrue(exception.getMessage().startsWith(message), exception.getMessage());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The image of the second used tileset missing: refused before the sheet of the first one enters the group.
     */
    @Test
    void testMissingSecondImage()
    {
        provider.put(TREES, TiledJson.utf8(TREES_TSJ.replace("TILE", "16").replace("trees.png", "missing.png")));
        put(GROUND_LAYER + ", " + TREES_LAYER, EXTERNAL);

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> loader.loadLayers(group, MAP));

        assertEquals(new ResourceKey("levels/missing.png"), exception.getKey());
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
    }

    /**
     * A sheet of the group under the id of the second tileset that does not fit it: refused before the sheet of the
     * first one enters the group.
     */
    @Test
    void testDifferentSheetInGroup()
    {
        group.add(TREES, TREES_IMAGE, new SheetGrid(8, 8, 4, 4, 0, 0));
        put(GROUND_LAYER + ", " + TREES_LAYER, EXTERNAL);

        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> loader.loadLayers(group, MAP));

        assertTrue(exception.getMessage().startsWith("Tileset differs from the sheet of the group: levels/trees.tsj"),
                   exception.getMessage());
        assertEquals(1, group.size());
        assertFalse(group.has(GROUND));
    }

    /**
     * {@code load} and {@code loadLayers} on a map of several tilesets with one layer: it takes the tiles of its
     * tileset, only its sheet entering the group; a layer using two tilesets is refused by both.
     */
    @Test
    void testLoadOneLayer()
    {
        put(TREES_LAYER + ", {\"type\": \"objectgroup\", \"objects\": [{\"type\": \"tree\", \"x\": 0, \"y\": 0}]}",
            EXTERNAL);

        final TileMap map = loader.load(group, MAP);
        assertEquals(TREES, map.getTileset().getId());
        assertEquals(3, map.get(2, 1));
        assertEquals(TileCollision.SOLID, map.getTileset().getCollision(1));
        assertEquals(1, group.size());
        map.close();

        final TiledLayers level = loader.loadLayers(group, MAP);
        assertEquals(TREES, level.layers().getMaps().get(0).getTileset().getId());
        assertEquals(1, level.objects().size());
        assertEquals(1, group.size());
        level.layers().close();

        put(GROUND_LAYER.replace("[1, 2, 0,", "[1, 8, 0,"), EXTERNAL);
        assertTrue(assertThrows(DefinitionException.class, () -> loader.load(group, MAP)).getMessage()
                                                                                        .startsWith("Layer \"ground\" uses two tilesets"));
        assertTrue(assertThrows(DefinitionException.class,
                                () -> loader.loadLayers(group, MAP)).getMessage()
                                                                     .startsWith("Layer \"ground\" uses two tilesets"));
    }

    /**
     * The sheets of the tilesets are released when the caller released its handle and the maps are closed: the maps
     * of one tileset each and those sharing one.
     */
    @Test
    void testRelease()
    {
        final TiledLayers layers = load(GROUND_LAYER + ", " + TREES_LAYER + ", " + DETAILS_LAYER, EXTERNAL);
        group.release();
        assertEquals(2, cache.size());

        layers.layers().getMaps().get(0).close();
        layers.layers().getMaps().get(1).close();
        assertEquals(2, cache.size());

        layers.layers().close();
        assertEquals(0, cache.size());
    }
}
