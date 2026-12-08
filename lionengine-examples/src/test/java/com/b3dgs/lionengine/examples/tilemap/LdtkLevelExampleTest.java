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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.LdtkEntity;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link LdtkLevelExample}: the packaged LDtk level loaded and drawn, its layers from the bottom one with the
 * map of the stacked moss, the collision of the enum tags, the slope and its heights, the flipped tiles, and the
 * entities with their fields (REQ-MAP-015, REQ-DOC-001).
 */
final class LdtkLevelExampleTest
{
    /**
     * Creates the test.
     */
    LdtkLevelExampleTest()
    {
        super();
    }

    /**
     * Four maps from the bottom one, the moss over the ground; 110 tiles drawn: 50 of the back wall, 51 of the ground
     * (its slope included), 3 of moss and 6 of decor; a solid floor, a one-way plank, a torch flipped horizontally, a
     * stalagmite flipped vertically and a slope rising from 0 to 1; the start standing on the floor, the bat with its
     * speed and its path, the door naming the lever and locked, the chest with its loot and the crystal tile as icon.
     */
    @Test
    void testRun()
    {
        final Resources resources = LdtkLevelExample.createResources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final LdtkLevelExample.Result result = LdtkLevelExample.run(resources, cache);

        assertEquals(List.of("Background", "Ground", "Ground#2", "Decor"), result.names());
        assertEquals(110, result.commands());
        final LdtkLevelExample.Tiles tiles = result.tiles();
        assertEquals(TileCollision.SOLID, tiles.floor());
        assertEquals(TileCollision.ONE_WAY, tiles.platform());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, tiles.torch());
        assertEquals(TileOrientation.FLIP_VERTICAL, tiles.stalagmite());
        assertEquals(TileCollision.SLOPE, tiles.slope());
        assertEquals(0.0, tiles.left());
        assertEquals(1.0, tiles.right());
        final LdtkLevelExample.Entities entities = result.entities();
        final LdtkEntity start = entities.start();
        assertEquals(2.0, start.x());
        assertEquals(2.0, start.y());
        assertEquals(1.0, start.width());
        assertEquals(1.0, start.height());
        assertEquals(1.5, entities.speed());
        assertEquals(List.of("3.5,5.5", "8.5,5.5", "8.5,3.5"), entities.path());
        assertEquals("Lever", entities.lever());
        assertTrue(entities.locked());
        assertEquals("Crystal", entities.loot());
        assertEquals(5, entities.icon());
        assertEquals(0, cache.size());
    }
}
