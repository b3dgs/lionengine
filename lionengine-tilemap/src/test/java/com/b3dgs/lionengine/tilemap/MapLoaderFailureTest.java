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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of a load of {@link TiledMapLoader} and {@link LdtkMapLoader} that fails late: on the image of its last
 * tileset, found only when the image is read (not an image, unreadable, smaller than its grid, above the limit of the
 * cache), or on the name of a Tiled layer (REQ-MAP-015, REQ-MAP-019, tile-map-extensions.md, "Files and formats").
 *
 * <p>
 * The map uses three tilesets, from the bottom layer: a new valid one, one whose sheet is in the group before the load,
 * the faulty one. After the failure the group and the cache hold what they held before, no more and no less.
 * </p>
 */
final class MapLoaderFailureTest
{
    /** Key of the Tiled map. */
    private static final ResourceKey TILED = new ResourceKey("maps/world.tmj");
    /** Key of the LDtk project. */
    private static final ResourceKey LDTK = new ResourceKey("maps/world.ldtk");
    /** Name of the valid tileset, not in the group before the load. */
    private static final String FRESH = "fresh";
    /** Name of the tileset whose sheet is in the group before the load. */
    private static final String HELD = "held";
    /** Name of the tileset whose image is faulty. */
    private static final String FAULTY = "faulty";
    /** Extension of the images, the sheet ids of LDtk. */
    private static final String PNG = ".png";
    /** Extension of the Tiled tilesets, the sheet ids of Tiled. */
    private static final String TSJ = ".tsj";
    /** The tilesets of the Tiled map, of two tiles each. */
    private static final String TILESETS = """
        {"firstgid": 1, "source": "fresh.tsj"}, {"firstgid": 3, "source": "held.tsj"},
        {"firstgid": 5, "source": "faulty.tsj"}""";
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Bytes of the image of a tileset in the cache: 2 by 1 tiles, 4 bytes per pixel. */
    private static final long IMAGE_BYTES = 2L * TILE * TILE * 4L;
    /** Color of the images. */
    private static final int COLOR = 0xFF20_4060;

    /** The provider. */
    private FakeResourceProvider provider;
    /** The texture store. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The group. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    MapLoaderFailureTest()
    {
        super();
    }

    /**
     * Returns the key of a file next to the maps.
     *
     * @param name The name of the tileset.
     * @param extension The extension.
     * @return The key.
     */
    private static ResourceKey key(String name, String extension)
    {
        return new ResourceKey("maps/" + name + extension);
    }

    /**
     * Returns a PNG image of one color.
     *
     * @param columns The width in tiles.
     * @return The bytes, one tile high.
     */
    private static byte[] png(int columns)
    {
        final int[] pixels = new int[columns * TILE * TILE];
        Arrays.fill(pixels, COLOR);
        return PngWriter.rgba(columns * TILE, TILE, pixels).write();
    }

    /**
     * Returns a Tiled tileset of 2 by 1 tiles.
     *
     * @param name The name of the tileset and of its image.
     * @return The file.
     */
    private static byte[] tsj(String name)
    {
        return TiledJson.utf8("""
            {"type": "tileset", "name": "NAME", "image": "NAME.png", "imagewidth": 32, "imageheight": 16,
             "tilewidth": 16, "tileheight": 16, "columns": 2, "tilecount": 2}""".replace("NAME", name));
    }

    /**
     * Returns a Tiled layer whose first cell is not empty.
     *
     * @param name The name of the layer.
     * @param gid The global tile id of the cell.
     * @return The layer.
     */
    private static String tiledLayer(String name, int gid)
    {
        return "{\"name\": \"" + name + "\", \"type\": \"tilelayer\", \"width\": 3, \"height\": 2, \"data\": [" + gid
               + ", 0, 0, 0, 0, 0]}";
    }

    /**
     * Returns an LDtk tileset of 2 by 1 tiles.
     *
     * @param name The name of the tileset and of its image.
     * @param uid The uid.
     * @return The tileset definition.
     */
    private static String ldtkTileset(String name, int uid)
    {
        return """
            {"__cWid": 2, "__cHei": 1, "identifier": "NAME", "uid": UID, "relPath": "NAME.png", "embedAtlas": null,
             "pxWid": 32, "pxHei": 16, "tileGridSize": 16, "spacing": 0, "padding": 0}""".replace("NAME", name)
                                                                                         .replace("UID",
                                                                                                  String.valueOf(uid));
    }

    /**
     * Returns an LDtk layer whose first cell is not empty.
     *
     * @param name The name of the layer.
     * @param uid The uid of its tileset.
     * @return The layer.
     */
    private static String ldtkLayer(String name, int uid)
    {
        return LdtkJson.layer(name, "Tiles", uid, LdtkJson.tile(0, 0, 0, 0));
    }

    /**
     * Prepares the two maps, their tilesets and their images, the last one valid too.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(TILED,
                     TiledJson.utf8(TiledJson.map(tiledLayer(FRESH, 1) + ", " + tiledLayer(HELD, 3) + ", "
                                                  + tiledLayer(FAULTY, 5),
                                                  TILESETS)));
        // LDtk writes the layers from the top one.
        provider.put(LDTK,
                     LdtkJson.utf8(LdtkJson.project(ldtkTileset(FRESH, 1) + ", " + ldtkTileset(HELD, 2) + ", "
                                                    + ldtkTileset(FAULTY, 3),
                                                    LdtkJson.level(LdtkJson.LEVEL,
                                                                   ldtkLayer(FAULTY, 3) + ", " + ldtkLayer(HELD, 2)
                                                                                   + ", " + ldtkLayer(FRESH, 1)))));
        for (final String name : new String[]
        {
            FRESH, HELD, FAULTY
        })
        {
            provider.put(key(name, TSJ), tsj(name));
            provider.put(key(name, PNG), png(2));
        }
        backend = new RecordingBackend();
        prepare(ImageCache.NO_LIMIT);
    }

    /**
     * Prepares an empty group over a new cache.
     *
     * @param limit The limit of the cache in bytes.
     */
    private void prepare(long limit)
    {
        cache = new ImageCache(new Resources(provider), backend, limit);
        group = new SheetGroup(cache);
    }

    /**
     * Loads the Tiled map into the group.
     *
     * @return The maps.
     */
    private MapLayers loadTiled()
    {
        return new TiledMapLoader(new Resources(provider)).loadLayers(group, TILED).layers();
    }

    /**
     * Loads the LDtk level into the group.
     *
     * @return The maps.
     */
    private MapLayers loadLdtk()
    {
        return new LdtkMapLoader(new Resources(provider)).load(group, LDTK, LdtkJson.LEVEL).layers();
    }

    /**
     * Checks that a load fails and leaves the group and the cache as they were before: the sheet of the group, which
     * the map names too, is the same and usable, no other sheet is in the group, no other image in the cache, no
     * stream open.
     *
     * @param <T> The type of the failure.
     * @param type The type of the failure.
     * @param extension The extension of the sheet ids of the loader.
     * @param load The load.
     * @return The failure.
     */
    private <T extends RuntimeException> T assertUnchanged(Class<T> type, String extension, Runnable load)
    {
        final ResourceKey id = key(HELD, extension);
        final SpriteSheet held = group.add(id, key(HELD, PNG), new SheetGrid(TILE, TILE, 2, 1, 0, 0));

        final T failure = assertThrows(type, load::run);

        assertFalse(group.has(key(FRESH, extension)), "Sheet of the failed load left in the group");
        assertFalse(group.has(key(FAULTY, extension)));
        assertEquals(1, group.size());
        assertSame(held, group.get(id));
        assertFalse(held.getImage().isReleased());
        assertEquals(COLOR, held.getImage().getPixel(0, 0));
        assertTrue(backend.isAlive(held.getImage().getTexture()));
        assertEquals(1, cache.size());
        assertEquals(IMAGE_BYTES, cache.getUsedBytes());
        assertEquals(0, provider.getUnclosed());
        return failure;
    }

    /**
     * Checks that the maps of a load that succeeds after a failed one share the sheets of the group, among them the one
     * of before the failure.
     *
     * @param extension The extension of the sheet ids of the loader.
     * @param held The sheet of before the failure.
     * @param maps The maps.
     */
    private void assertLoaded(String extension, SpriteSheet held, MapLayers maps)
    {
        assertEquals(3, group.size());
        assertEquals(3, cache.size());
        assertSame(held, maps.getMap(HELD).getTileset().getSheet());
        assertSame(group.get(key(FRESH, extension)), maps.getMap(FRESH).getTileset().getSheet());
        assertSame(group.get(key(FAULTY, extension)), maps.getMap(FAULTY).getTileset().getSheet());
        maps.close();
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * Tiled, an image that is not one: the group is unchanged, and once the image is repaired the same load into the
     * same group succeeds and uses the sheet it held.
     */
    @Test
    void testTiledUndecodable()
    {
        provider.put(key(FAULTY, PNG), TiledJson.utf8("not an image"));

        final ImageDecodingException failure = assertUnchanged(ImageDecodingException.class, TSJ, this::loadTiled);

        assertTrue(failure.getMessage().startsWith("maps/faulty.png"), failure.getMessage());
        provider.put(key(FAULTY, PNG), png(2));
        assertLoaded(TSJ, group.get(key(HELD, TSJ)), loadTiled());
    }

    /**
     * Tiled, an image smaller than its grid: refused at the image of its tileset, the group unchanged.
     */
    @Test
    void testTiledSmallImage()
    {
        provider.put(key(FAULTY, PNG), png(1));

        final DefinitionException failure = assertUnchanged(DefinitionException.class, TSJ, this::loadTiled);

        assertEquals("$.image", failure.getPath());
        assertEquals("maps/faulty.tsj", failure.getSource());
    }

    /**
     * Tiled, an image that exists but cannot be read: the group is unchanged.
     */
    @Test
    void testTiledUnreadable()
    {
        provider.failOn(key(FAULTY, PNG));

        final ResourceException failure = assertUnchanged(ResourceException.class, TSJ, this::loadTiled);

        assertEquals(ResourceException.Reason.INACCESSIBLE, failure.getReason());
        assertEquals(key(FAULTY, PNG), failure.getKey());
    }

    /**
     * Tiled, an image above the limit of the cache: the group is unchanged.
     */
    @Test
    void testTiledLimit()
    {
        prepare(2L * IMAGE_BYTES);

        final IllegalStateException failure = assertUnchanged(IllegalStateException.class, TSJ, this::loadTiled);

        assertTrue(failure.getMessage().startsWith("Image cache limit exceeded by maps/faulty.png"),
                   failure.getMessage());
    }

    /**
     * Tiled, a tile layer whose name is not a text: refused at its name, the group unchanged and no map left open,
     * which would keep the images after the release of the group.
     */
    @Test
    void testTiledLayerName()
    {
        final String layers = tiledLayer(FRESH, 1) + ", " + tiledLayer(HELD, 3).replace('"' + HELD + '"', "5");
        provider.put(TILED, TiledJson.utf8(TiledJson.map(layers, TILESETS)));

        final DefinitionException failure = assertUnchanged(DefinitionException.class, TSJ, this::loadTiled);

        assertEquals("$.layers[1].name", failure.getPath());
        assertEquals(TILED.path(), failure.getSource());
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * LDtk, an image that is not one: the group is unchanged, and once the image is repaired the same load into the
     * same group succeeds and uses the sheet it held.
     */
    @Test
    void testLdtkUndecodable()
    {
        provider.put(key(FAULTY, PNG), LdtkJson.utf8("not an image"));

        final ImageDecodingException failure = assertUnchanged(ImageDecodingException.class, PNG, this::loadLdtk);

        assertTrue(failure.getMessage().startsWith("maps/faulty.png"), failure.getMessage());
        provider.put(key(FAULTY, PNG), png(2));
        assertLoaded(PNG, group.get(key(HELD, PNG)), loadLdtk());
    }

    /**
     * LDtk, an image smaller than its grid: refused at the image of its tileset, the group unchanged.
     */
    @Test
    void testLdtkSmallImage()
    {
        provider.put(key(FAULTY, PNG), png(1));

        final DefinitionException failure = assertUnchanged(DefinitionException.class, PNG, this::loadLdtk);

        assertEquals("$.defs.tilesets[2].relPath", failure.getPath());
        assertEquals(LDTK.path(), failure.getSource());
    }

    /**
     * LDtk, an image that exists but cannot be read: the group is unchanged.
     */
    @Test
    void testLdtkUnreadable()
    {
        provider.failOn(key(FAULTY, PNG));

        final ResourceException failure = assertUnchanged(ResourceException.class, PNG, this::loadLdtk);

        assertEquals(ResourceException.Reason.INACCESSIBLE, failure.getReason());
        assertEquals(key(FAULTY, PNG), failure.getKey());
    }

    /**
     * LDtk, an image above the limit of the cache: the group is unchanged.
     */
    @Test
    void testLdtkLimit()
    {
        prepare(2L * IMAGE_BYTES);

        final IllegalStateException failure = assertUnchanged(IllegalStateException.class, PNG, this::loadLdtk);

        assertTrue(failure.getMessage().startsWith("Image cache limit exceeded by maps/faulty.png"),
                   failure.getMessage());
    }
}
