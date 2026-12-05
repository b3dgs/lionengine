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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Tests of the tiles of the tileset: the water and the tall tiles an arrow cannot cross, and their agreement with the
 * collisions of the tileset of the game (REQ-DOC-001, ADR-0188).
 */
final class TilesTest
{
    /** The assets. */
    private final Assets assets = LevelTest.load();

    /**
     * Creates the test.
     */
    TilesTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Water is the sixteen tiles from the first one of the water, and not their neighbors.
     */
    @Test
    void testWater()
    {
        assertTrue(Tiles.isWater(Tiles.WATER));
        assertTrue(Tiles.isWater(Tiles.WATER + 1));
        assertTrue(Tiles.isWater(Tiles.WATER + Tiles.MASKS - 1));
        assertFalse(Tiles.isWater(Tiles.WATER - 1));
        assertFalse(Tiles.isWater(Tiles.WATER + Tiles.MASKS));
        assertFalse(Tiles.isWater(Tiles.GRASS));
        assertFalse(Tiles.isWater(Tiles.BEAM));
    }

    /**
     * Tall tiles are the walls, the pillar, the cliffs and the rock, and not their neighbors.
     */
    @Test
    void testTall()
    {
        assertTrue(Tiles.isTall(Tiles.WALL));
        assertTrue(Tiles.isTall(Tiles.WALL_TOP));
        assertTrue(Tiles.isTall(Tiles.PILLAR));
        assertTrue(Tiles.isTall(Tiles.CLIFF));
        assertTrue(Tiles.isTall(Tiles.CLIFF_TOP));
        assertTrue(Tiles.isTall(Tiles.CLIFF_TOP_2));
        assertTrue(Tiles.isTall(Tiles.ROCK));
        assertFalse(Tiles.isTall(Tiles.CLIFF - 1));
        assertFalse(Tiles.isTall(Tiles.CLIFF_TOP_2 + 1));
        assertFalse(Tiles.isTall(Tiles.WALL + 1));
        assertFalse(Tiles.isTall(Tiles.WALL_TOP_EDGE));
        assertFalse(Tiles.isTall(Tiles.STONES));
        assertFalse(Tiles.isTall(Tiles.GRASS));
        assertFalse(Tiles.isTall(Tiles.WATER));
    }

    /**
     * In the tileset of the game, water and tall tiles are solid, and the low things a walker crosses are not.
     */
    @Test
    void testCollisions()
    {
        final Tileset tileset = assets.getLevel().getThings().getTileset();

        for (int tile = 0; tile < tileset.getTileCount(); tile++)
        {
            if (Tiles.isWater(tile) || Tiles.isTall(tile))
            {
                assertEquals(TileCollision.SOLID, tileset.getCollision(tile), "Tile " + tile);
            }
        }
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(Tiles.FENCE_BROKEN));
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(Tiles.BONES));
        assertNotEquals(TileCollision.SOLID, tileset.getCollision(Tiles.CAMPFIRE));
    }

    /**
     * The class of tiles only holds constants and functions, and cannot be created.
     *
     * @throws ReflectiveOperationException If the constructor cannot be called.
     */
    @Test
    void testPrivateConstructor() throws ReflectiveOperationException
    {
        final Constructor<Tiles> constructor = Tiles.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                                                              constructor::newInstance);

        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }
}
