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
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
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
import com.b3dgs.lionengine.tilemap.MapLayers;

/**
 * Tests of a creation of {@link LevelMaps} that fails late: on the image of its last tileset, found only when the image
 * is read (not an image, unreadable, smaller than its grid, above the limit of the cache) (ADR-0499, level-format.md,
 * "Tile maps of a level").
 *
 * <p>
 * The level has three tile layers, each over its tileset, from the bottom: a new valid one, one whose sheet is in the
 * group before the creation, the faulty one. After the failure the group and the cache hold what they held before, no
 * more and no less.
 * </p>
 */
final class LevelMapsFailureTest
{
    /** Name of the valid tileset, not in the group before the creation. */
    private static final String FRESH = "fresh";
    /** Name of the tileset whose sheet is in the group before the creation. */
    private static final String HELD = "held";
    /** Name of the tileset whose image is faulty. */
    private static final String FAULTY = "faulty";
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Bytes of the image of a tileset in the cache: 2 by 1 tiles, 4 bytes per pixel. */
    private static final long IMAGE_BYTES = 2L * TILE * TILE * 4L;
    /** Color of the images. */
    private static final int COLOR = 0xFF20_4060;

    /** The level. */
    private final Level level = new Level(2,
                                          1,
                                          1.0,
                                          List.of(layer(FRESH), layer(HELD), layer(FAULTY)),
                                          null,
                                          null);
    /** The provider. */
    private FakeResourceProvider provider;
    /** The resources of the files. */
    private Resources resources;
    /** The texture store. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The group. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    LevelMapsFailureTest()
    {
        super();
    }

    /**
     * Returns the key of a tileset file, the id of its sheet.
     *
     * @param name The name of the tileset.
     * @return The key.
     */
    private static ResourceKey tileset(String name)
    {
        return new ResourceKey("levels/" + name + ".json");
    }

    /**
     * Returns the key of the image of a tileset.
     *
     * @param name The name of the tileset.
     * @return The key.
     */
    private static ResourceKey image(String name)
    {
        return new ResourceKey("levels/" + name + ".png");
    }

    /**
     * Returns a tile layer of 2 by 1 cells named as its tileset.
     *
     * @param name The name of the tileset.
     * @return The layer.
     */
    private static TileLayer layer(String name)
    {
        return new TileLayer(name, tileset(name), 2, 1, new int[] {0, 1}, null);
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
     * Prepares the tilesets of two tiles and their images, the last one valid too.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        for (final TileLayer layer : level.getTileLayers())
        {
            final ResourceKey image = image(layer.name());
            provider.put(layer.tileset(), LevelTilesetsTest.tileset(image, TILE, TILE, 2));
            provider.put(image, png(2));
        }
        resources = new Resources(provider);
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
        cache = new ImageCache(resources, backend, limit);
        group = new SheetGroup(cache);
    }

    /**
     * Releases the group: no map left open keeps its images in the cache.
     */
    @AfterEach
    void release()
    {
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * Checks that the creation fails and leaves the group and the cache as they were before: the sheet of the group,
     * which the level names too, is the same and usable, no other sheet is in the group, no other image in the cache,
     * no stream open.
     *
     * @param <T> The type of the failure.
     * @param type The type of the failure.
     * @return The failure.
     */
    private <T extends RuntimeException> T assertUnchanged(Class<T> type)
    {
        final ResourceKey id = tileset(HELD);
        final SpriteSheet held = group.add(id, image(HELD), new SheetGrid(TILE, TILE, 2, 1, 0, 0));

        final T failure = assertThrows(type, () -> LevelMaps.create(level, group, resources));

        assertFalse(group.has(tileset(FRESH)), "Sheet of the failed creation left in the group");
        assertFalse(group.has(tileset(FAULTY)));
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
     * An image that is not one: the group is unchanged, and once the image is repaired the same creation in the same
     * group succeeds, uses the sheet it held and reads each tileset file and each new image once.
     */
    @Test
    void testUndecodable()
    {
        provider.put(image(FAULTY), "not an image".getBytes(StandardCharsets.UTF_8));

        final ImageDecodingException failure = assertUnchanged(ImageDecodingException.class);

        assertTrue(failure.getMessage().startsWith(image(FAULTY).path()), failure.getMessage());
        provider.put(image(FAULTY), png(2));
        final SpriteSheet held = group.get(tileset(HELD));
        final int opened = provider.getOpened();

        final MapLayers maps = LevelMaps.create(level, group, resources).getLayers();

        assertEquals(5, provider.getOpened() - opened);
        assertEquals(3, group.size());
        assertEquals(3, cache.size());
        assertSame(held, maps.getMap(HELD).getTileset().getSheet());
        assertSame(group.get(tileset(FRESH)), maps.getMap(FRESH).getTileset().getSheet());
        assertSame(group.get(tileset(FAULTY)), maps.getMap(FAULTY).getTileset().getSheet());
        maps.close();
    }

    /**
     * An image smaller than its grid: refused at the image of its tileset file, the group unchanged.
     */
    @Test
    void testSmallImage()
    {
        provider.put(image(FAULTY), png(1));

        final DefinitionException failure = assertUnchanged(DefinitionException.class);

        assertEquals("$.image", failure.getPath());
        assertEquals(tileset(FAULTY).path(), failure.getSource());
    }

    /**
     * An image that exists but cannot be read: the group is unchanged.
     */
    @Test
    void testUnreadable()
    {
        provider.failOn(image(FAULTY));

        final ResourceException failure = assertUnchanged(ResourceException.class);

        assertEquals(ResourceException.Reason.INACCESSIBLE, failure.getReason());
        assertEquals(image(FAULTY), failure.getKey());
    }

    /**
     * An image above the limit of the cache: the group is unchanged.
     */
    @Test
    void testLimit()
    {
        group.release();
        prepare(2L * IMAGE_BYTES);

        final IllegalStateException failure = assertUnchanged(IllegalStateException.class);

        assertTrue(failure.getMessage().startsWith("Image cache limit exceeded by " + image(FAULTY).path()),
                   failure.getMessage());
    }
}
