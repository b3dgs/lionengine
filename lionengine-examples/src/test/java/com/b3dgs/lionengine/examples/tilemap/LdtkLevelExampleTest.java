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

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Tests of {@link LdtkLevelExample}: the packaged LDtk level loaded and drawn, its layers from the bottom one with the
 * map of the stacked moss, the collision of the enum tags and the flipped tiles (REQ-MAP-015, REQ-DOC-001).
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
     * Four maps from the bottom one, the moss over the ground; 109 tiles drawn: 50 of the back wall, 50 of the ground,
     * 3 of moss and 6 of decor; a solid floor, a one-way plank, a torch flipped horizontally and a stalagmite flipped
     * vertically.
     */
    @Test
    void testRun()
    {
        final Resources resources = LdtkLevelExample.createResources();
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        final LdtkLevelExample.Result result = LdtkLevelExample.run(resources, cache);

        assertEquals(List.of("Background", "Ground", "Ground#2", "Decor"), result.names());
        assertEquals(109, result.commands());
        assertEquals(TileCollision.SOLID, result.floor());
        assertEquals(TileCollision.ONE_WAY, result.platform());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, result.torch());
        assertEquals(TileOrientation.FLIP_VERTICAL, result.stalagmite());
        assertEquals(0, cache.size());
    }
}
