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

import java.util.List;
import java.util.Map;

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
 * Tests of {@link LdtkLevel} and {@link LdtkEntity}: the maps by name, the first of a repeated name, the entities by
 * identifier and by instance identifier, the center and the fields of an entity, and the close of every map
 * (REQ-MAP-015, ADR-0264, ADR-0267).
 */
final class LdtkLevelTest
{
    /** Key of the tileset image. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles.png");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Name of the ground map. */
    private static final String GROUND = "Ground";

    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;

    /**
     * Creates the test.
     */
    LdtkLevelTest()
    {
        super();
    }

    /**
     * Returns an entity.
     *
     * @param identifier The identifier of its definition.
     * @param iid Its instance identifier.
     * @return The entity.
     */
    private static LdtkEntity entity(String identifier, String iid)
    {
        return new LdtkEntity(identifier, iid, 1.0, 2.0, 1.0, 1.0, Map.of(), Map.of());
    }

    /**
     * Prepares a group holding the tileset sheet.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(2 * TILE, TILE, new int[2 * TILE * TILE]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        group.add(IMAGE, IMAGE, new SheetGrid(TILE, TILE, 2, 1, 0, 0));
    }

    /**
     * A map is found by its name, the first one of a repeated name; an unknown name is refused.
     */
    @Test
    void testMaps()
    {
        final TileMap ground = new TileMap(group, IMAGE, 2, 2);
        final TileMap stacked = new TileMap(group, IMAGE, 2, 2);
        final TileMap twice = new TileMap(group, IMAGE, 2, 2);
        final LdtkLevel level = new LdtkLevel(List.of(GROUND, "Ground#2", GROUND),
                                              List.of(ground, stacked, twice),
                                              List.of());

        assertTrue(level.hasMap(GROUND));
        assertTrue(level.hasMap("Ground#2"));
        assertFalse(level.hasMap("Sky"));
        assertSame(ground, level.getMap(GROUND));
        assertSame(stacked, level.getMap("Ground#2"));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> level.getMap("Sky"));
        assertEquals("No tile map: Sky", exception.getMessage());
        level.close();
    }

    /**
     * The entities of a definition are returned in their order, in a new list.
     */
    @Test
    void testObjects()
    {
        final LdtkEntity first = entity("Coin", "a");
        final LdtkEntity player = entity("Player", "b");
        final LdtkEntity second = entity("Coin", "c");
        final LdtkLevel level = new LdtkLevel(List.of(), List.of(), List.of(first, player, second));

        final List<LdtkEntity> coins = level.getObjects("Coin");

        assertEquals(List.of(first, second), coins);
        assertEquals(List.of(player), level.getObjects("Player"));
        assertTrue(level.getObjects("Door").isEmpty());
        coins.clear();
        assertEquals(2, level.getObjects("Coin").size());
        assertEquals("c", second.iid());
        assertEquals(2.0, second.y());
    }

    /**
     * An entity is found by its instance identifier, the first one of a repeated identifier; an unknown one is refused.
     */
    @Test
    void testObjectByIid()
    {
        final LdtkEntity coin = entity("Coin", "a");
        final LdtkEntity again = entity("Gem", "a");
        final LdtkEntity door = entity("Door", "b");
        final LdtkLevel level = new LdtkLevel(List.of(), List.of(), List.of(coin, again, door));

        assertTrue(level.hasObject("a"));
        assertTrue(level.hasObject("b"));
        assertFalse(level.hasObject("c"));
        assertSame(coin, level.getObject("a"));
        assertSame(door, level.getObject("b"));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> level.getObject("c"));
        assertEquals("No object: c", exception.getMessage());
    }

    /**
     * The center of an entity is the middle of its rectangle; a field is its text, or the default value without it.
     */
    @Test
    void testEntity()
    {
        final LdtkEntity entity = new LdtkEntity("Door",
                                                 "d",
                                                 1.0,
                                                 2.0,
                                                 3.0,
                                                 0.5,
                                                 Map.of("locked", "true"),
                                                 Map.of("keys", List.of("a")));

        assertEquals(2.5, entity.getCenterX());
        assertEquals(2.25, entity.getCenterY());
        assertEquals("true", entity.getProperty("locked", "false"));
        assertEquals("none", entity.getProperty("keys", "none"));
        assertEquals(List.of("a"), entity.arrays().get("keys"));
    }

    /**
     * The update advances the animated tiles of every map, each with its own clock; an invalid step advances none
     * (REQ-MAP-013, ADR-0462).
     */
    @Test
    void testUpdate()
    {
        final TileMap ground = new TileMap(group, IMAGE, 2, 2);
        final TileMap sky = new TileMap(group, IMAGE, 2, 2);
        final Animation animation = new Animation(new int[] {0, 1}, 0.5, AnimationLoop.LOOP);
        ground.getTileset().setAnimation(0, animation);
        sky.getTileset().setAnimation(0, animation);
        final LdtkLevel level = new LdtkLevel(List.of(GROUND, "Sky"), List.of(ground, sky), List.of());

        level.update(0.5);
        assertEquals(1, ground.getTileset().getFrames()[0]);
        assertEquals(1, sky.getTileset().getFrames()[0]);

        assertThrows(IllegalArgumentException.class, () -> level.update(Double.NaN));
        assertEquals(1, ground.getTileset().getFrames()[0]);
        level.close();
        assertThrows(IllegalStateException.class, () -> level.update(0.5));
    }

    /**
     * The close closes every map, the last one releasing the handle of the maps; it is idempotent.
     */
    @Test
    void testClose()
    {
        final TileMap ground = new TileMap(group, IMAGE, 2, 2);
        final TileMap sky = new TileMap(group, IMAGE, 2, 2);
        final LdtkLevel level = new LdtkLevel(List.of(GROUND, "Sky"), List.of(ground, sky), List.of());

        level.close();

        assertTrue(ground.isClosed());
        assertTrue(sky.isClosed());
        level.close();
        group.release();
        assertEquals(0, cache.size());
    }
}
