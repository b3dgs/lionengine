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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Test the surface of the tiles an actor stands on.
 */
final class GroundSurfaceTest
{
    /** The tiles: solid, one way, a slope, then nothing. */
    private static final String TILES = """
        {"format": "lionengine.tileset", "version": 1, "image": "tiles.png", "cellWidth": 16, "cellHeight": 16,
         "columns": 4, "rows": 1, "tiles": [{"tile": 0, "collision": "solid"}, {"tile": 1, "collision": "one-way"},
         {"tile": 2, "collision": "slope", "slopeLeft": 0.0, "slopeRight": 0.5}]}
        """;

    /**
     * Test the surface of each kind of tile, and which one is inside a ground.
     * 
     * @param folder The data folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTiles(@TempDir Path folder) throws IOException
    {
        ImageIO.write(new BufferedImage(64, 16, BufferedImage.TYPE_INT_ARGB), "png", folder.resolve("tiles.png").toFile());
        final Path file = folder.resolve("tiles.json");
        Files.write(file, TILES.getBytes(StandardCharsets.UTF_8));
        final Workspace workspace = new Workspace(Projects.engine(), List.of(folder.toFile()));
        final TilesetDefinition tiles = new TilesetLoader(workspace.getResources(file.toFile()))
            .read(new ResourceKey("tiles.json"));

        assertEquals(GroundSurface.FLOOR, GroundSurface.of(tiles, 0));
        assertEquals(GroundSurface.FLOOR, GroundSurface.of(tiles, 1));
        assertEquals(new GroundSurface(0.0, 0.5), GroundSurface.of(tiles, 2));
        assertNull(GroundSurface.of(tiles, 3));
        assertNull(GroundSurface.of(tiles, -1));
        assertTrue(GroundSurface.isInside(tiles, 0, 0));
        assertTrue(GroundSurface.isInside(tiles, 0, 2));
        assertFalse(GroundSurface.isInside(tiles, 0, 1));
        assertFalse(GroundSurface.isInside(tiles, 1, 0));
        assertFalse(GroundSurface.isInside(tiles, 0, -1));
    }
}
