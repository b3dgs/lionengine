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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Tests of the data the rules read: the maps and the catalog of the crops, with the numbers of the shots.
 */
final class RidgeDataTest
{
    /** Tolerance of the numbers read. */
    private static final double EPSILON = 1.0e-9;

    /** The data. */
    private Fixtures fixtures;

    /**
     * Loads the data.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Test the map of a landscape: its size, its scale, its tiles all solid.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testMaps(Landscape landscape)
    {
        final TileMap map = fixtures.getData().getMap(landscape);

        assertEquals(Tuning.COLUMNS, map.getWidth());
        assertEquals(Tuning.ROWS, map.getHeight());
        assertEquals(Tuning.TILE, map.getTileSize());
        assertEquals(Tuning.WIDTH, map.getWidth() * map.getTileSize());
        assertEquals(Tuning.HEIGHT, map.getHeight() * map.getTileSize());
        assertEquals(32, map.getTileset().getTileCount());
        for (int tile = 0; tile < map.getTileset().getTileCount(); tile++)
        {
            assertEquals(TileCollision.SOLID, map.getTileset().getCollision(tile));
        }
    }

    /**
     * Test the numbers of the plain shells, and those a crop does not give.
     */
    @Test
    void testShells()
    {
        final CropData apple = fixtures.getData().getCrops().get(Crop.APPLE);
        final CropData pumpkin = fixtures.getData().getCrops().get(Crop.PUMPKIN);

        assertEquals(CropKind.SHELL, apple.getKind());
        assertFalse(apple.isLimited());
        assertEquals(new Burst(1.5, 40.0, 7.0), apple.getBurst());
        assertEquals(20.0, apple.getMuzzleSpeed(), EPSILON);
        assertEquals(1.0, apple.getWind(), EPSILON);
        assertEquals(0.0, apple.getFuse(), EPSILON);
        assertEquals(CropKind.SHELL, pumpkin.getKind());
        assertTrue(pumpkin.isLimited());
        assertEquals(new Burst(3.0, 80.0, 11.0), pumpkin.getBurst());
        assertEquals(15.0, pumpkin.getMuzzleSpeed(), EPSILON);
        assertEquals(0.4, pumpkin.getWind(), EPSILON);
    }

    /**
     * Test the numbers of the crops that do more than a blast.
     */
    @Test
    void testOthers()
    {
        final CropTable crops = fixtures.getData().getCrops();
        final CropData grapes = crops.get(Crop.GRAPES);
        final CropData chestnut = crops.get(Crop.CHESTNUT);
        final CropData carrot = crops.get(Crop.CARROT);

        assertEquals(CropKind.CLUSTER, grapes.getKind());
        assertEquals(new Burst(0.75, 12.0, 3.0), grapes.getBurst());
        assertEquals(6, grapes.getBerries());
        assertEquals(new Burst(0.9, 16.0, 4.0), grapes.getBerry());
        assertEquals(CropKind.BOUNCER, chestnut.getKind());
        assertEquals(new Burst(1.75, 50.0, 8.0), chestnut.getBurst());
        assertEquals(0.55, chestnut.getRestitution(), EPSILON);
        assertEquals(3.0, chestnut.getFuse(), EPSILON);
        assertEquals(CropKind.DRILL, carrot.getKind());
        assertEquals(new Burst(1.25, 45.0, 6.0), carrot.getBurst());
        assertEquals(3.5, carrot.getBoreLength(), EPSILON);
        assertEquals(9.0, carrot.getBoreSpeed(), EPSILON);
        assertEquals(0.3, carrot.getBoreRadius(), EPSILON);
        assertEquals(CropKind.EARTH, crops.get(Crop.CLOD).getKind());
        assertEquals(CropKind.LEAP, crops.get(Crop.BEAN).getKind());
        assertEquals(11.0, crops.get(Crop.BEAN).getMuzzleSpeed(), EPSILON);
    }

    /**
     * Test that a kind the rules do not know is refused.
     */
    @Test
    void testUnknownKind()
    {
        assertThrows(IllegalArgumentException.class, () -> CropKind.of("rocket"));
    }

    /**
     * Test the pouch: the stock of the start, the counts going down to none, the apple never used up, and the crops
     * added up to a full stack.
     */
    @Test
    void testPouch()
    {
        final Pouch pouch = new Pouch(fixtures.getData().getCrops());

        assertEquals(Pouch.UNLIMITED, pouch.getCount(Crop.APPLE));
        assertEquals(3, pouch.getCount(Crop.GRAPES));
        assertEquals(3, pouch.getCount(Crop.CHESTNUT));
        assertEquals(2, pouch.getCount(Crop.CARROT));
        assertEquals(1, pouch.getCount(Crop.PUMPKIN));
        assertEquals(2, pouch.getCount(Crop.CLOD));
        assertEquals(2, pouch.getCount(Crop.BEAN));
        assertTrue(pouch.use(Crop.APPLE));
        assertTrue(pouch.has(Crop.APPLE));
        assertTrue(pouch.use(Crop.PUMPKIN));
        assertFalse(pouch.has(Crop.PUMPKIN));
        assertFalse(pouch.use(Crop.PUMPKIN));
        pouch.add(Crop.PUMPKIN, 1);
        assertEquals(1, pouch.getCount(Crop.PUMPKIN));
        pouch.add(Crop.GRAPES, 20);
        assertEquals(9, pouch.getCount(Crop.GRAPES));
        pouch.add(Crop.GRAPES, 1);
        assertEquals(9, pouch.getCount(Crop.GRAPES));
    }

    /**
     * Test the item of each crop: its name and the cell of its icon, one after the other.
     */
    @Test
    void testIcons()
    {
        for (int i = 0; i < Crop.COUNT; i++)
        {
            final var definition = fixtures.getData().getCrops().getDefinition(Crop.get(i));

            assertEquals(Crop.get(i).getId(), definition.getId());
            assertEquals(i * 24, definition.getIcon().x());
        }
        assertEquals(Crop.COUNT, fixtures.getData().getCatalog().getDefinitions().size());
    }
}
