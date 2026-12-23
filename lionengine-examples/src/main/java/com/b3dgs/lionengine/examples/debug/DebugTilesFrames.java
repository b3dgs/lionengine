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
package com.b3dgs.lionengine.examples.debug;

import java.util.List;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.drawing.LevelMarkersDrawing;
import com.b3dgs.lionengine.debug.drawing.TileCollisionDrawing;
import com.b3dgs.lionengine.debug.drawing.WorldDrawing;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The map, the level and their drawings of {@link DebugTilesExample}, and the frames drawn with the families chosen
 * (REQ-DEBUG-005, ADR-0431, ADR-0477); {@link #close()} closes the map and the shapes.
 *
 * @since 11.0.0
 */
final class DebugTilesFrames implements AutoCloseable
{
    /** Capacity of the command buffer. */
    private static final int CAPACITY = 4096;
    /** Color of the names of the second level: gray. */
    private static final int NEIGHBOUR_NAMES = 0xFFA0A0A0;

    /** The map. */
    private final TileMap map;
    /** The shapes. */
    private final Shapes shapes;
    /** The drawing of the map. */
    private final TileCollisionDrawing tiles;
    /** The drawing of the level. */
    private final LevelMarkersDrawing markers;
    /** The drawing of a second level, placed at the right of the first one. */
    private final LevelMarkersDrawing neighbour;
    /** The drawings of a frame, in their order. */
    private final List<WorldDrawing> drawings;
    /** The view of the camera, with a meter under the map. */
    private final CameraView view = StillView.create(DebugTilesExample.WIDTH,
                                                     DebugTilesExample.HEIGHT,
                                                     DebugTilesExample.SCALE,
                                                     -1.0);

    /**
     * Creates the map, the level and their drawings.
     *
     * @param scene The sheets, holding the tileset {@link DebugTilesMap#TILES}.
     * @param textures The textures of the render backend.
     * @param font The font of the names, at scale {@code 1}.
     */
    DebugTilesFrames(SheetGroup scene, TextureStore textures, BitmapFont font)
    {
        map = new TileMap(scene, DebugTilesMap.TILES, DebugTilesMap.WIDTH, DebugTilesMap.HEIGHT);
        shapes = new Shapes(textures);
        tiles = new TileCollisionDrawing(map, DebugTilesMap.build(map), shapes, font);
        tiles.setMarkNames(DebugTilesMap.MARK_NAMES);
        final Level level = DebugTilesLevel.create();
        markers = new LevelMarkersDrawing(level, shapes, font);
        neighbour = new LevelMarkersDrawing(level, level.width() * level.tileSize(), 0.0, shapes, font);
        neighbour.setColor(LevelMarkersDrawing.NAMES, NEIGHBOUR_NAMES);
        drawings = List.of(tiles, markers, neighbour);
    }

    /**
     * Draws one frame with the families given and counts its entries.
     *
     * @param tileFamilies The families of the map.
     * @param markerFamilies The families of the level.
     * @return The entries of the frame.
     */
    int count(int tileFamilies, int markerFamilies)
    {
        final CommandBuffer commands = new CommandBuffer(DebugTilesExample.WIDTH, DebugTilesExample.HEIGHT, CAPACITY);
        tiles.setFamilies(tileFamilies);
        markers.setFamilies(markerFamilies);
        neighbour.setFamilies(markerFamilies);
        int added = 0;
        for (final WorldDrawing drawing : drawings)
        {
            added += drawing.draw(commands, view, DebugTilesExample.WIDTH, DebugTilesExample.HEIGHT, 1.0);
        }
        return added;
    }

    /**
     * Closes the map and the shapes.
     */
    @Override
    public void close()
    {
        map.close();
        shapes.close();
    }
}
