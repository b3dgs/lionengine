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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedOccluder;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link TileShadows}: the borders of the solid cells as faces, joined in line, none between two solid cells,
 * none for the other tiles, the place and the margin of a view, a changed map, the refusals and no allocation
 * (REQ-SPRITE-023, ADR-0603).
 */
final class TileShadowsTest
{
    /** Key of the tileset image: 4 tiles of 8 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/cave.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/cave.tsj");
    /** Width of a tile in pixels. */
    private static final int TILE_WIDTH = 8;
    /** Height of a tile in pixels. */
    private static final int TILE_HEIGHT = 4;
    /** Width of the map in tiles. */
    private static final int WIDTH = 6;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 5;
    /** Width of the whole map in pixels. */
    private static final int MAP_WIDTH = WIDTH * TILE_WIDTH;
    /** Height of the whole map in pixels. */
    private static final int MAP_HEIGHT = HEIGHT * TILE_HEIGHT;
    /** A solid tile. */
    private static final int ROCK = 0;
    /** A one-way platform tile. */
    private static final int PLANK = 1;
    /** A slope tile. */
    private static final int RISE = 2;
    /** A tile without collision. */
    private static final int GRASS = 3;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend. */
    private RecordingBackend backend;
    /** The map, empty. */
    private TileMap map;
    /** The shadows of the map. */
    private TileShadows shadows;
    /** The command buffer, with a lighting. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    TileShadowsTest()
    {
        super();
    }

    /**
     * Prepares an empty map and a buffer with a lighting.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(4 * TILE_WIDTH, TILE_HEIGHT, new int[4 * TILE_WIDTH * TILE_HEIGHT]).write());
        backend = new RecordingBackend();
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), backend));
        group.add(TILES, IMAGE, new SheetGrid(TILE_WIDTH, TILE_HEIGHT));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        map.getTileset().setCollision(PLANK, TileCollision.ONE_WAY);
        map.getTileset().setSlope(RISE, 0.0, 1.0);
        shadows = new TileShadows(map);
        commands = new CommandBuffer(MAP_WIDTH, MAP_HEIGHT, 4);
        commands.lighting(0, 0);
    }

    /**
     * Presents the shadows of a view.
     *
     * @param x The left edge of the view.
     * @param y The bottom edge of the view.
     * @param width The width of the view.
     * @param height The height of the view.
     * @param margin The margin of the view.
     * @return The only occluder of the lighting.
     */
    private RecordedOccluder present(int x, int y, int width, int height, int margin)
    {
        commands.clear();
        commands.lighting(0, 0);
        shadows.render(commands, x, y, width, height, margin);
        backend.present(commands);

        final List<RecordedOccluder> occluders = backend.getStages(backend.getFrameCount() - 1).get(0).occluders();
        assertEquals(1, occluders.size());
        return occluders.get(0);
    }

    /**
     * Checks an occluder.
     *
     * @param occluder The occluder.
     * @param x The expected horizontal place.
     * @param y The expected vertical place.
     * @param edges The expected edges: start then end of each.
     */
    private static void check(RecordedOccluder occluder, float x, float y, Float... edges)
    {
        assertEquals(x, occluder.x());
        assertEquals(y, occluder.y());
        assertEquals(List.of(edges), occluder.edges());
    }

    /**
     * One solid cell has its four sides, the solid on the right of each: top, bottom, right then left.
     */
    @Test
    void testCell()
    {
        map.set(1, 2, ROCK);

        final RecordedOccluder occluder = present(0, 0, MAP_WIDTH, MAP_HEIGHT, 0);
        assertEquals(0.0F, occluder.x());
        assertEquals(20.0F, occluder.y());
        assertEquals(List.of(8.0F, -12.0F, 16.0F, -12.0F), occluder.edges().subList(0, 4));
        assertEquals(List.of(16.0F, -8.0F, 8.0F, -8.0F), occluder.edges().subList(4, 8));
        assertEquals(List.of(16.0F, -12.0F, 16.0F, -8.0F), occluder.edges().subList(8, 12));
        assertEquals(List.of(8.0F, -8.0F, 8.0F, -12.0F), occluder.edges().subList(12, 16));
    }

    /**
     * Solid cells side by side have one border in line, and none between them; the border of the map is one.
     */
    @Test
    void testRuns()
    {
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
            map.set(tx, 1, ROCK);
        }
        map.set(3, 1, TileMap.EMPTY);

        final List<Float> edges = present(0, 0, MAP_WIDTH, MAP_HEIGHT, 0).edges();

        // Under the map, the bottom of the hole, the top on each side of the hole, and four sides.
        assertEquals(8 * 4, edges.size());
        assertEquals(List.of(24.0F, -4.0F, 32.0F, -4.0F, 48.0F, 0.0F, 0.0F, 0.0F), edges.subList(0, 8));
        assertEquals(List.of(0.0F, -8.0F, 24.0F, -8.0F, 32.0F, -8.0F, 48.0F, -8.0F), edges.subList(8, 16));
        assertEquals(List.of(0.0F, 0.0F, 0.0F, -8.0F), edges.subList(16, 20));
    }

    /**
     * Platforms, slopes and tiles without collision stop no light.
     */
    @Test
    void testOtherTiles()
    {
        map.set(0, 0, PLANK);
        map.set(1, 0, RISE);
        map.set(2, 0, GRASS);

        assertEquals(List.of(), present(0, 0, MAP_WIDTH, MAP_HEIGHT, 0).edges());
    }

    /**
     * The shape is placed where the tiles are drawn, from the first cell of the view, and holds the cells of the view
     * and of the margin only; a wall that goes on outside has no border where the view ends.
     */
    @Test
    void testView()
    {
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 1, ROCK);
        }
        // Cells 1 to 2 by 1 to 2: the first one starts at 8, 4 of the map.
        check(present(10, 5, 10, 6, 0), -2.0F, 7.0F, 0.0F, -4.0F, 16.0F, -4.0F, 16.0F, 0.0F, 0.0F, 0.0F);
        // Cells 0 to 2 by 0 to 3: the left of the map ends the wall, the right of the view does not.
        check(present(10, 5, 10, 6, 4), -10.0F, 11.0F, 0.0F, -8.0F, 24.0F, -8.0F, 24.0F, -4.0F, 0.0F, -4.0F, 0.0F, -4.0F,
              0.0F, -8.0F);
        // The whole map.
        assertEquals(List.of(0.0F, -8.0F, 48.0F, -8.0F),
                     present(10, 5, 10, 6, Integer.MAX_VALUE).edges().subList(0, 4));
        assertEquals(List.of(), present(-100, -100, 10, 10, 0).edges());
        assertEquals(List.of(), present(Integer.MAX_VALUE, Integer.MAX_VALUE, 10, 10, 0).edges());
    }

    /**
     * A tile destroyed no longer stops the light of the next frame.
     */
    @Test
    void testChange()
    {
        map.set(1, 1, ROCK);
        assertEquals(16, present(0, 0, MAP_WIDTH, MAP_HEIGHT, 0).edges().size());

        map.destroy(1, 1);
        assertEquals(List.of(), present(0, 0, MAP_WIDTH, MAP_HEIGHT, 0).edges());
    }

    /**
     * Wrong values, a buffer without lighting and a closed map are refused.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new TileShadows(null));
        assertThrows(IllegalArgumentException.class, () -> shadows.render(null, 0, 0, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> shadows.render(commands, 0, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> shadows.render(commands, 0, 0, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> shadows.render(commands, 0, 0, 1, 1, -1));

        commands.clear();
        assertThrows(IllegalStateException.class, () -> shadows.render(commands, 0, 0, 1, 1, 0));
        commands.lighting(0, 0);
        map.close();
        assertThrows(IllegalStateException.class, () -> shadows.render(commands, 0, 0, 1, 1, 0));
    }

    /**
     * Frames of a moving view allocate nothing once the shape fits.
     */
    @Test
    void testNoAllocation()
    {
        for (int tx = 0; tx < WIDTH; tx += 2)
        {
            map.set(tx, tx / 2, ROCK);
        }
        final Runnable frames = () ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                commands.lighting(0, 0);
                shadows.render(commands, i % TILE_WIDTH, 0, MAP_WIDTH, MAP_HEIGHT, 0);
            }
        };
        frames.run();

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
