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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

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
 * Tests of {@link TileShadows} on the cells of a {@link TileLayoutView}: the borders of random solids against the
 * shapes of the cells, joined in line for diamonds, closed at every height, the walls that rise over their cell, the
 * part covered, the refusals and no allocation (REQ-SPRITE-023, ADR-0628).
 */
final class TileLayoutShadowsTest
{
    /** Key of the tileset image: 3 tiles of 16 by 8 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/town.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/town.tsj");
    /** Width of a cell in pixels. */
    private static final int CELL_WIDTH = 16;
    /** Height of a cell in pixels. */
    private static final int CELL_HEIGHT = 8;
    /** Width of the map in cells. */
    private static final int WIDTH = 7;
    /** Height of the map in cells. */
    private static final int HEIGHT = 6;
    /** Size of the frame, larger than the map. */
    private static final int FRAME = 160;
    /** A solid tile. */
    private static final int HOUSE = 0;
    /** Another solid tile. */
    private static final int TOWER = 1;
    /** A tile without collision. */
    private static final int GRASS = 2;
    /** Number of random maps. */
    private static final int ROUNDS = 20;
    /** Values of an edge. */
    private static final int EDGE = 4;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The map, empty. */
    private TileMap map;
    /** The command buffer. */
    private final CommandBuffer commands = new CommandBuffer(FRAME, FRAME, 4);

    /**
     * Creates the test.
     */
    TileLayoutShadowsTest()
    {
        super();
    }

    /**
     * Gives the layouts of the size of the map.
     *
     * @return The layouts.
     */
    static List<TileLayout> layouts()
    {
        return List.of(new IsometricLayout(WIDTH, HEIGHT, CELL_WIDTH, CELL_HEIGHT),
                       new HexagonalLayout(WIDTH, HEIGHT, CELL_WIDTH, CELL_HEIGHT, 0, TileStagger.ODD_ROWS),
                       new HexagonalLayout(WIDTH, HEIGHT, CELL_WIDTH, CELL_HEIGHT, 0, TileStagger.EVEN_COLUMNS),
                       new HexagonalLayout(WIDTH, HEIGHT, CELL_WIDTH, CELL_HEIGHT, 4, TileStagger.EVEN_ROWS),
                       new HexagonalLayout(WIDTH, HEIGHT, CELL_WIDTH, CELL_HEIGHT, 6, TileStagger.ODD_COLUMNS));
    }

    /**
     * Prepares an empty map.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int width = 3 * CELL_WIDTH;
        provider.put(IMAGE, PngWriter.rgba(width, CELL_HEIGHT, new int[width * CELL_HEIGHT]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), backend));
        group.add(TILES, IMAGE, new SheetGrid(CELL_WIDTH, CELL_HEIGHT));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(HOUSE, TileCollision.SOLID);
        map.getTileset().setCollision(TOWER, TileCollision.SOLID);
    }

    /**
     * Fills the map with random tiles.
     *
     * @param random The random generator.
     */
    private void fill(SplittableRandom random)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, random.nextInt(-1, 3));
            }
        }
    }

    /**
     * Presents the shadows of a view.
     *
     * @param shadows The shadows.
     * @param x The left edge of the view.
     * @param y The bottom edge of the view.
     * @param size The width and the height of the view.
     * @param margin The margin of the view.
     * @return The edges, four values each.
     */
    private List<Float> present(TileShadows shadows, int x, int y, int size, int margin)
    {
        commands.clear();
        commands.lighting(0, 0);
        shadows.render(commands, x, y, size, size, margin);
        backend.present(commands);

        final List<RecordedOccluder> occluders = backend.getStages(backend.getFrameCount() - 1).get(0).occluders();
        assertEquals(1, occluders.size());
        assertEquals(0.0F, occluders.get(0).x());
        assertEquals(0.0F, occluders.get(0).y());
        return occluders.get(0).edges();
    }

    /**
     * Presents the shadows of the whole map, its bottom-left corner at the one of the frame.
     *
     * @param shadows The shadows.
     * @return The edges, four values each.
     */
    private List<Float> present(TileShadows shadows)
    {
        return present(shadows, 0, 0, FRAME, 0);
    }

    /**
     * Tells how many times the edges turn clockwise on the screen round a point, by the crossings on its right.
     *
     * @param edges The edges.
     * @param x The horizontal place, on no corner.
     * @param y The vertical place, Y down, on no corner.
     * @return The number of turns.
     */
    private static int turns(List<Float> edges, double x, double y)
    {
        int turns = 0;
        for (int i = 0; i < edges.size(); i += EDGE)
        {
            final double startX = edges.get(i);
            final double startY = edges.get(i + 1);
            final double endX = edges.get(i + 2);
            final double endY = edges.get(i + 3);
            if (startY > y != endY > y && startX + (y - startY) / (endY - startY) * (endX - startX) > x)
            {
                turns += endY > startY ? 1 : -1;
            }
        }
        return turns;
    }

    /**
     * Checks that as many edges start as end at each corner.
     *
     * @param edges The edges.
     */
    private static void checkClosed(List<Float> edges)
    {
        final Map<String, Integer> corners = new TreeMap<>();
        for (int i = 0; i < edges.size(); i += 2)
        {
            corners.merge(edges.get(i) + ", " + edges.get(i + 1), i % EDGE == 0 ? 1 : -1, Integer::sum);
        }
        corners.forEach((corner, count) -> assertEquals(0, count, corner));
    }

    /**
     * The borders of a flat map go once round the points of the solid cells, and round no other point.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testSolids(TileLayout layout)
    {
        final TileShadows shadows = new TileShadows(new TileLayoutView(map, layout), 0);
        final SplittableRandom random = new SplittableRandom(1L);
        for (int round = 0; round < ROUNDS; round++)
        {
            fill(random);
            final List<Float> edges = present(shadows);

            checkClosed(edges);
            for (int row = 0; row < layout.getPixelHeight() + 2; row++)
            {
                for (int column = 0; column < layout.getPixelWidth() + 2; column++)
                {
                    // On no side of a cell, the outside of the map included.
                    final double x = column - 0.71;
                    final double y = row - 0.77;
                    final int cell = layout.getCellAt(x, y);
                    final int tile = cell == TileLayout.NONE ? TileMap.EMPTY
                                                             : map.get(layout.getColumn(cell), layout.getRow(cell));
                    final boolean solid = tile == HOUSE || tile == TOWER;
                    assertEquals(solid ? 1 : 0, turns(edges, x, FRAME - y), x + ", " + y);
                }
            }
        }
    }

    /**
     * The borders are closed whatever the heights of the ground and of the walls.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testHeights(TileLayout layout)
    {
        final TileLayoutView view = new TileLayoutView(map, layout);
        final TileShadows shadows = new TileShadows(view, 5);
        shadows.setWallHeight(TOWER, 11);
        final SplittableRandom random = new SplittableRandom(2L);
        for (int round = 0; round < ROUNDS; round++)
        {
            fill(random);
            for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
            {
                view.setHeight(cell % WIDTH, cell / WIDTH, 3 * random.nextInt(3));
            }
            checkClosed(present(shadows));
        }
    }

    /**
     * A wall alone goes from its foot to its top: the front sides at the ground, the back ones at the top of the wall,
     * a vertical face on each side, the solid on the right of each.
     */
    @Test
    void testWall()
    {
        final TileLayoutView view = new TileLayoutView(map, layouts().get(0));
        final TileShadows shadows = new TileShadows(view, 0);
        shadows.setWallHeight(TOWER, 20);
        map.set(0, 0, TOWER);
        view.setHeight(0, 0, 4);

        // The box of the cell goes from 0 to 16, and from 24 to 32 of the map, 28 to 36 raised.
        final List<Float> edges = present(shadows);
        assertEquals(List.of(16.0F, 128.0F, 8.0F, 132.0F), edges.subList(0, 4));
        assertEquals(List.of(8.0F, 104.0F, 16.0F, 108.0F, 16.0F, 108.0F, 16.0F, 128.0F), edges.subList(4, 12));
        assertEquals(List.of(0.0F, 108.0F, 8.0F, 104.0F), edges.subList(12, 16));
        assertEquals(List.of(8.0F, 132.0F, 0.0F, 128.0F, 0.0F, 128.0F, 0.0F, 108.0F), edges.subList(16, 24));
        assertEquals(24, edges.size());
    }

    /**
     * A vertical wall of hexagons, whose sides are vertical, keeps them and goes up from them.
     */
    @Test
    void testHexagonWall()
    {
        final TileShadows shadows = new TileShadows(new TileLayoutView(map, layouts().get(3)), 10);
        map.set(1, 1, HOUSE);

        final List<Float> edges = present(shadows);
        checkClosed(edges);
        assertEquals(8 * EDGE, edges.size());
        // The cell goes from 16 to 32 and from 6 to 14: its right side from 8 to 12, then 10 pixels of wall.
        assertTrue(contains(edges, 32.0F, FRAME - 12.0F, 32.0F, FRAME - 8.0F), edges::toString);
        assertTrue(contains(edges, 32.0F, FRAME - 22.0F, 32.0F, FRAME - 12.0F), edges::toString);
        assertTrue(contains(edges, 24.0F, FRAME - 24.0F, 32.0F, FRAME - 22.0F), edges::toString);
    }

    /**
     * Tells whether edges hold one.
     *
     * @param edges The edges.
     * @param edge The edge looked for.
     * @return {@code true} if they do.
     */
    private static boolean contains(List<Float> edges, Float... edge)
    {
        boolean found = false;
        for (int i = 0; i < edges.size(); i += EDGE)
        {
            found = found || edges.subList(i, i + EDGE).equals(List.of(edge));
        }
        return found;
    }

    /**
     * The borders in line of diamonds side by side are one face, and one more where the walls are not of the same
     * height; the tiles without collision have none.
     */
    @Test
    void testRuns()
    {
        final TileShadows shadows = new TileShadows(new TileLayoutView(map, layouts().get(0)), 0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 1, HOUSE);
            map.set(tx, 2, HOUSE);
            map.set(tx, 4, GRASS);
        }
        assertEquals(4 * EDGE, present(shadows).size());

        shadows.setWallHeight(TOWER, 6);
        for (int tx = 3; tx < WIDTH; tx++)
        {
            map.set(tx, 1, TOWER);
            map.set(tx, 2, TOWER);
        }
        final List<Float> edges = present(shadows);
        checkClosed(edges);
        // The back of the houses, the step up to the towers, the back of the towers and their right side.
        assertEquals(7 * EDGE, edges.size());
    }

    /**
     * Only the cells of the view and of its margin have borders, those whose wall reaches it included, at the place
     * they are drawn; a wall that goes on outside is cut without a border.
     */
    @Test
    void testView()
    {
        final TileLayout layout = layouts().get(0);
        final TileLayoutView view = new TileLayoutView(map, layout);
        final TileShadows shadows = new TileShadows(view, 0);
        map.set(3, 3, HOUSE);
        final int left = layout.getCellLeft(3, 3);
        final int bottom = layout.getCellBottom(3, 3);
        final int above = bottom + CELL_HEIGHT;

        assertEquals(4 * EDGE, present(shadows, left + CELL_WIDTH - 1, above - 1, 10, 0).size());
        assertEquals(List.of(), present(shadows, left + CELL_WIDTH, above - 1, 10, 0));
        assertEquals(List.of(), present(shadows, left + CELL_WIDTH - 1, above, 10, 0));
        assertEquals(List.of(), present(shadows, left - 10, bottom, 10, 0));
        assertEquals(List.of(), present(shadows, left, bottom - 10, 10, 0));
        assertEquals(4 * EDGE, present(shadows, left - 10, bottom - 10, 10, 1).size());
        assertEquals(List.of(26.0F, -4.0F, 18.0F, 0.0F),
                     present(shadows, left - 10, bottom - 10, 10, 1).subList(0, EDGE));

        shadows.setWallHeight(HOUSE, 9);
        view.setHeight(3, 3, 2);
        assertEquals(6 * EDGE, present(shadows, left, above + 10, 10, 0).size());
        assertEquals(List.of(), present(shadows, left, above + 11, 10, 0));

        assertEquals(6 * EDGE, present(shadows, 0, 0, 1, Integer.MAX_VALUE).size());
        assertEquals(List.of(), present(shadows, Integer.MAX_VALUE, Integer.MAX_VALUE, 10, 0));
        assertEquals(List.of(), present(shadows, Integer.MIN_VALUE, Integer.MIN_VALUE, 10, 0));
    }

    /**
     * A wall cut by the edge of the view keeps the borders of its cells in view, and has none across.
     */
    @Test
    void testCut()
    {
        final TileLayout layout = layouts().get(0);
        final TileShadows shadows = new TileShadows(new TileLayoutView(map, layout), 0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 2, HOUSE);
        }
        final int x = layout.getCellLeft(3, 2);
        final int y = layout.getCellBottom(3, 2);

        // The cells 2, 3 and 4 touch the box of the middle one.
        final List<Float> edges = present(shadows, x, y, CELL_HEIGHT, 0);
        final List<Float> widths = new ArrayList<>();
        for (int i = 0; i < edges.size(); i += EDGE)
        {
            widths.add(Math.abs(edges.get(i + 2) - edges.get(i)));
        }
        assertEquals(2, widths.size());
        assertEquals(widths.get(0), widths.get(1));
        assertEquals(0.0F, widths.get(0) % (CELL_WIDTH / 2));
        assertTrue(widths.get(0) < WIDTH * CELL_WIDTH / 2.0F);
    }

    /**
     * Wrong values, a map without a layout and a closed map are refused.
     */
    @Test
    void testRefused()
    {
        final TileLayoutView view = new TileLayoutView(map, layouts().get(0));
        final TileShadows shadows = new TileShadows(view, 0);
        final TileShadows square = new TileShadows(map);
        assertThrows(IllegalArgumentException.class, () -> new TileShadows(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new TileShadows(view, -1));
        assertThrows(IllegalArgumentException.class, () -> shadows.setWallHeight(HOUSE, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> shadows.setWallHeight(-1, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> shadows.setWallHeight(3, 1));
        assertThrows(IllegalStateException.class, () -> square.setWallHeight(HOUSE, 1));
        assertThrows(IllegalStateException.class, () -> shadows.render(commands, 0, 0, 1, 1, 0));

        commands.lighting(0, 0);
        map.close();
        assertThrows(IllegalStateException.class, () -> shadows.render(commands, 0, 0, 1, 1, 0));
        assertThrows(IllegalStateException.class, () -> new TileShadows(view, 0));
    }

    /**
     * Frames of a moving view allocate nothing once the shape fits.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testNoAllocation(TileLayout layout)
    {
        final TileShadows shadows = new TileShadows(new TileLayoutView(map, layout), 7);
        fill(new SplittableRandom(3L));
        final Runnable frames = () ->
        {
            for (int i = 0; i < 500; i++)
            {
                commands.clear();
                commands.lighting(0, 0);
                shadows.render(commands, i % CELL_WIDTH, 0, FRAME, FRAME, 0);
            }
        };
        frames.run();

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
