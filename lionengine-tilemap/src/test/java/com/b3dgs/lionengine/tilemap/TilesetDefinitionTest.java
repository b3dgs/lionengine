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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TilesetDefinition}: the properties of a tileset file set on the tileset of each map created over
 * its sheet, a tileset shared by two maps, the definition of the tileset of a map, its equality, and the key of the
 * rules file kept by a {@link Tileset} (REQ-MAP-020, ADR-0028, ADR-0388).
 */
final class TilesetDefinitionTest
{
    /** The provider of the resources. */
    private FakeResourceProvider provider;
    /** The image cache. */
    private ImageCache cache;
    /** The group of the caller. */
    private SheetGroup group;
    /** The loader. */
    private TilesetLoader loader;

    /**
     * Creates the test.
     */
    TilesetDefinitionTest()
    {
        super();
    }

    /**
     * Prepares the tileset file, its image, its rules file, the group and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(TilesetLoaderTest.IMAGE, TilesetLoaderTest.png(64, 32));
        provider.put(TilesetLoaderTest.RULES, TiledJson.utf8(TilesetLoaderTest.RULES_FILE));
        provider.put(TilesetLoaderTest.KEY, TiledJson.utf8(TilesetLoaderTest.FULL));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new TilesetLoader(resources);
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
     * Two maps created over the sheet of one tileset file each get its properties on their own tileset: a change of
     * the tileset of one map changes no other.
     */
    @Test
    void testShared()
    {
        final TilesetDefinition definition = loader.load(group, TilesetLoaderTest.KEY);
        final TileMap first = new TileMap(group, TilesetLoaderTest.KEY, 3, 2);
        final TileMap second = new TileMap(group, TilesetLoaderTest.KEY, 5, 1);
        definition.apply(first.getTileset());
        definition.apply(second.getTileset());

        for (final TileMap map : new TileMap[]
        {
            first, second
        })
        {
            final Tileset tileset = map.getTileset();
            assertSame(TileCollision.SOLID, tileset.getCollision(0));
            assertSame(TileCollision.ONE_WAY, tileset.getCollision(1));
            assertSame(TileCollision.SLOPE, tileset.getCollision(2));
            assertEquals(0.5, tileset.getSlopeRight(2));
            assertEquals(definition.getAnimation(3), tileset.getAnimation(3));
            assertEquals(definition.getAnimation(4), tileset.getAnimation(4));
            assertNull(tileset.getAnimation(5));
            assertSame(definition.getAutoTileRules(), tileset.getAutoTileRules());
            assertEquals(TilesetLoaderTest.RULES, tileset.getAutoTileRulesKey());
        }
        assertNotSame(first.getTileset(), second.getTileset());
        first.getTileset().setCollision(0, TileCollision.EMPTY);
        assertSame(TileCollision.SOLID, second.getTileset().getCollision(0));
        assertEquals(1, group.size());
        first.close();
        second.close();
    }

    /**
     * A definition sets every tile: a tile the file leaves empty and still loses the collision and the animation it
     * had, and rules set in code are replaced, with their key.
     */
    @Test
    void testApplyResets()
    {
        provider.put(TilesetLoaderTest.KEY, TiledJson.utf8(TilesetLoaderTest.MINIMAL));
        final TilesetDefinition definition = loader.load(group, TilesetLoaderTest.KEY);
        final TileMap map = new TileMap(group, TilesetLoaderTest.KEY, 2, 2);
        final Tileset tileset = map.getTileset();
        tileset.setSlope(7, 0.0, 1.0);
        tileset.setAnimation(6, new Animation(new int[]
        {
            6, 7
        }, 1.0, AnimationLoop.ONCE));
        tileset.setAutoTileRules(new AutoTileRules.Builder().add(0, 0, 1).build());

        definition.apply(tileset);

        assertSame(TileCollision.EMPTY, tileset.getCollision(7));
        assertEquals(0.0, tileset.getSlopeRight(7));
        assertNull(tileset.getAnimation(6));
        assertSame(AutoTileRules.NONE, tileset.getAutoTileRules());
        assertNull(tileset.getAutoTileRulesKey());
        map.close();
    }

    /**
     * A tileset of another number of tiles, a {@code null} tileset and the tileset of a closed map are refused.
     */
    @Test
    void testApplyRefused()
    {
        final TilesetDefinition definition = loader.load(group, TilesetLoaderTest.KEY);
        final ResourceKey other = new ResourceKey("tiles/other");
        group.add(other, TilesetLoaderTest.IMAGE, new SheetGrid(32, 32, 2, 1, 0, 0));
        final TileMap small = new TileMap(group, other, 1, 1);
        final TileMap closed = new TileMap(group, TilesetLoaderTest.KEY, 1, 1);
        final Tileset tileset = closed.getTileset();
        closed.close();
        final Tileset smaller = small.getTileset();

        assertThrows(IllegalArgumentException.class, () -> definition.apply(smaller));
        assertThrows(IllegalArgumentException.class, () -> definition.apply(null));
        assertThrows(IllegalStateException.class, () -> definition.apply(tileset));
        assertSame(TileCollision.EMPTY, small.getTileset().getCollision(0));
        small.close();
    }

    /**
     * The definition of the tileset of a map holds what the map has: equal to the definition applied to it, its image
     * the one of the sheet, its grid with its columns and rows.
     */
    @Test
    void testOf()
    {
        final TilesetDefinition definition = loader.load(group, TilesetLoaderTest.KEY);
        final TileMap map = new TileMap(group, TilesetLoaderTest.KEY, 1, 1);
        definition.apply(map.getTileset());

        final TilesetDefinition of = TilesetDefinition.of(map.getTileset());

        assertEquals(definition, of);
        assertEquals(definition.hashCode(), of.hashCode());
        assertEquals(TilesetLoaderTest.IMAGE, of.getImage());
        assertEquals(new SheetGrid(16, 16, 4, 2, 0, 0), of.getGrid());
        assertSame(definition.getAutoTileRules(), of.getAutoTileRules());

        map.getTileset().setSlope(2, 0.0, 0.25);
        assertNotEquals(definition, TilesetDefinition.of(map.getTileset()));
        map.getTileset().setAutoTileRules(definition.getAutoTileRules());
        final TilesetDefinition code = TilesetDefinition.of(map.getTileset());
        assertNull(code.getAutoTileRulesKey());
        assertSame(definition.getAutoTileRules(), code.getAutoTileRules());

        final Tileset tileset = map.getTileset();
        map.close();
        assertThrows(IllegalArgumentException.class, () -> TilesetDefinition.of(null));
        assertThrows(IllegalStateException.class, () -> TilesetDefinition.of(tileset));
    }

    /**
     * Definitions differ by their image, their grid, the key of their rules file or a property of a tile.
     */
    @Test
    void testEquals()
    {
        final TilesetDefinition full = loader.read(TilesetLoaderTest.KEY);

        assertEquals(full, loader.read(TilesetLoaderTest.KEY));
        assertNotEquals(full, read(TilesetLoaderTest.MINIMAL));
        assertNotEquals(full, read(TilesetLoaderTest.FULL.replace("tiles/meadow.png", "tiles/other.png")));
        assertNotEquals(full, read(TilesetLoaderTest.FULL.replace("\"spacing\": 0", "\"spacing\": 1")));
        assertNotEquals(full, read(TilesetLoaderTest.FULL.replace("\"autoTileRules\": \"tiles/meadow-rules.json\",",
                                                                  "")));
        assertNotEquals(full, read(TilesetLoaderTest.FULL.replace("one-way", "solid")));
        assertNotEquals(full, read(TilesetLoaderTest.FULL.replace("0.25", "0.5")));
        assertNotEquals(full, new Object());
    }

    /**
     * A tile outside the tileset is refused by the getters.
     */
    @Test
    void testTileOutside()
    {
        final TilesetDefinition definition = loader.read(TilesetLoaderTest.KEY);

        assertThrows(IllegalArgumentException.class, () -> definition.getCollision(-1));
        assertThrows(IllegalArgumentException.class, () -> definition.getCollision(8));
        assertThrows(IllegalArgumentException.class, () -> definition.getSlopeLeft(8));
        assertThrows(IllegalArgumentException.class, () -> definition.getSlopeRight(-1));
        assertThrows(IllegalArgumentException.class, () -> definition.getAnimation(8));
    }

    /**
     * A tileset has no key of a rules file until a loader sets rules read from a file; rules set in code clear it, and
     * a closed map refuses the getter.
     */
    @Test
    void testRulesKey()
    {
        group.add(TilesetLoaderTest.KEY, TilesetLoaderTest.IMAGE, new SheetGrid(16, 16, 4, 2, 0, 0));
        final TileMap map = new TileMap(group, TilesetLoaderTest.KEY, 1, 1);
        final Tileset tileset = map.getTileset();
        assertNull(tileset.getAutoTileRulesKey());

        loader.read(TilesetLoaderTest.KEY).apply(tileset);
        assertEquals(TilesetLoaderTest.RULES, tileset.getAutoTileRulesKey());

        tileset.setAutoTileRules(AutoTileRules.NONE);
        assertNull(tileset.getAutoTileRulesKey());

        map.close();
        assertThrows(IllegalStateException.class, tileset::getAutoTileRulesKey);
    }

    /**
     * Reads a tileset text at another key.
     *
     * @param json The text.
     * @return The definition.
     */
    private TilesetDefinition read(String json)
    {
        final ResourceKey key = new ResourceKey("tiles/copy.json");
        provider.put(key, TiledJson.utf8(json));
        return loader.read(key);
    }
}
