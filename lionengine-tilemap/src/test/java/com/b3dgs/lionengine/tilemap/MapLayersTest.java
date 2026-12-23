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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link MapLayers}, the maps every loader gives: the maps by name, the first of a repeated name, the lists
 * that never change, the refused arguments, the update of every map and the close of every map (REQ-MAP-011,
 * REQ-MAP-013, ADR-0475).
 */
final class MapLayersTest
{
    /** Key of the tileset image. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles.png");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Name of the ground map. */
    private static final String GROUND = "ground";
    /** Name of the sky map. */
    private static final String SKY = "sky";

    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The ground map. */
    private TileMap ground;
    /** The sky map. */
    private TileMap sky;

    /**
     * Creates the test.
     */
    MapLayersTest()
    {
        super();
    }

    /**
     * Prepares two maps over the sheet of a group.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2 * TILE, TILE, new int[2 * TILE * TILE]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        group.add(IMAGE, IMAGE, new SheetGrid(TILE, TILE, 2, 1, 0, 0));
        ground = new TileMap(group, IMAGE, 2, 2);
        sky = new TileMap(group, IMAGE, 2, 2);
    }

    /**
     * A map is found by the name of its layer, an empty one included, the first one of a repeated name; an unknown name
     * is refused by its name.
     */
    @Test
    void testNames()
    {
        final TileMap again = new TileMap(group, IMAGE, 2, 2);
        final MapLayers layers = new MapLayers(List.of(GROUND, "", GROUND), List.of(ground, sky, again));

        assertEquals(List.of(GROUND, "", GROUND), layers.getNames());
        assertEquals(3, layers.getMaps().size());
        assertSame(again, layers.getMaps().get(2));
        assertTrue(layers.hasMap(GROUND));
        assertTrue(layers.hasMap(""));
        assertFalse(layers.hasMap(SKY));
        assertFalse(layers.hasMap(null));
        assertSame(ground, layers.getMap(GROUND));
        assertSame(sky, layers.getMap(""));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> layers.getMap(SKY));
        assertEquals("No tile layer: sky", exception.getMessage());
    }

    /**
     * The lists given are copied and the lists returned cannot be changed.
     */
    @Test
    void testCopies()
    {
        final List<String> names = new ArrayList<>(List.of(GROUND));
        final List<TileMap> maps = new ArrayList<>(List.of(ground));
        final MapLayers layers = new MapLayers(names, maps);
        names.clear();
        maps.clear();

        assertSame(ground, layers.getMap(GROUND));
        final List<String> returnedNames = layers.getNames();
        final List<TileMap> returnedMaps = layers.getMaps();
        assertThrows(UnsupportedOperationException.class, () -> returnedNames.add(SKY));
        assertThrows(UnsupportedOperationException.class, () -> returnedMaps.add(sky));
    }

    /**
     * A {@code null} list or element, and another number of names than of maps, are refused.
     */
    @Test
    void testRefused()
    {
        final List<String> names = List.of(GROUND);
        final List<TileMap> maps = List.of(ground);
        final List<TileMap> two = List.of(ground, sky);
        final List<String> noName = Arrays.asList((String) null);
        final List<TileMap> noMap = Arrays.asList((TileMap) null);

        assertThrows(IllegalArgumentException.class, () -> new MapLayers(null, maps));
        assertThrows(IllegalArgumentException.class, () -> new MapLayers(names, null));
        assertThrows(IllegalArgumentException.class, () -> new MapLayers(noName, maps));
        assertThrows(IllegalArgumentException.class, () -> new MapLayers(names, noMap));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new MapLayers(names, two));
        assertEquals("Names of the layers: 1, expected one per map: 2", exception.getMessage());
    }

    /**
     * The update advances the animated tiles of every map, each with its own clock; an invalid step advances none, and
     * is refused even without a map; a closed map is refused.
     */
    @Test
    void testUpdate()
    {
        final Animation animation = new Animation(new int[] {0, 1}, 0.5, AnimationLoop.LOOP);
        ground.getTileset().setAnimation(0, animation);
        sky.getTileset().setAnimation(0, animation);
        final MapLayers layers = new MapLayers(List.of(GROUND, SKY), List.of(ground, sky));
        final MapLayers none = new MapLayers(List.of(), List.of());

        layers.update(0.5);
        assertEquals(1, ground.getTileset().getFrames()[0]);
        assertEquals(1, sky.getTileset().getFrames()[0]);

        assertThrows(IllegalArgumentException.class, () -> layers.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> none.update(-1.0));
        assertEquals(1, ground.getTileset().getFrames()[0]);
        none.update(0.5);

        layers.close();
        assertThrows(IllegalStateException.class, () -> layers.update(0.5));
    }

    /**
     * The close closes every map, the last one releasing the handle of the maps on the group; it is idempotent.
     */
    @Test
    void testClose()
    {
        final MapLayers layers = new MapLayers(List.of(GROUND, SKY), List.of(ground, sky));

        layers.close();

        assertTrue(ground.isClosed());
        assertTrue(sky.isClosed());
        layers.close();
        group.release();
        assertEquals(0, cache.size());
    }
}
