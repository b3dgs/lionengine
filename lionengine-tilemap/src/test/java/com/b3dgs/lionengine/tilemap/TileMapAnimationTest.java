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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the animated tiles of a map: the animations of the tileset ({@link Tileset#setAnimation(int, Animation)}),
 * their clock ({@link TileMap#update(double)}, {@link MapLayers#update(double)}), the frame drawn by every cell of a
 * tile with its own orientation, and the map left unchanged by a frame change (REQ-MAP-013, REQ-ANIM-003, ADR-0229,
 * ADR-0236).
 */
final class TileMapAnimationTest
{
    /** Key of the tileset image: 12 by 8 pixels, 3 by 2 tiles of 4 by 4 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 4;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 6;
    /** Width and height of the map in tiles. */
    private static final int SIZE = 3;
    /** Side of the view in pixels: the whole map. */
    private static final int VIEW = SIZE * TILE;
    /** Duration of a frame of the tested animations, in seconds. */
    private static final double FRAME = 0.2;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The sheet group. */
    private SheetGroup group;
    /** The map: the tile 0 in every cell, each with its own orientation. */
    private TileMap map;
    /** The command buffer of the frame. */
    private CommandBuffer commands;
    /** The changes reported by the listener, each {@code tx, ty, old, new}. */
    private List<int[]> changes;

    /**
     * Creates the test.
     */
    TileMapAnimationTest()
    {
        super();
    }

    /**
     * Prepares the tileset, the map and its listener.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(SIZE * TILE, 2 * TILE, new int[TILE_COUNT * TILE * TILE]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        map = create();
        changes = new ArrayList<>();
        map.addTileChangedListener((tx, ty, old, tile) -> changes.add(new int[]
        {
            tx, ty, old, tile
        }));
        commands = new CommandBuffer(VIEW, VIEW, 1);
    }

    /**
     * Closes the map.
     */
    @AfterEach
    void cleanUp()
    {
        map.close();
    }

    /**
     * Creates a map holding the tile 0 in every cell, each cell with its own orientation.
     *
     * @return The map.
     */
    private TileMap create()
    {
        final TileMap created = new TileMap(group, TILES, SIZE, SIZE);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                created.set(tx, ty, 0, (ty * SIZE + tx) % TileOrientation.COUNT);
            }
        }
        return created;
    }

    /**
     * Returns the tile drawn by the cell {@code (0, 0)}: the tile whose sheet cell is the source of the last entry of
     * the bottom row, drawn last.
     *
     * @param drawn The map.
     * @return The tile drawn.
     */
    private int drawn(TileMap drawn)
    {
        commands.clear();
        drawn.render(commands, 0, 0, TILE, TILE);
        final SpriteSheet sheet = drawn.getTileset().getSheet();
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final int x = command.getSourceX();
        final int y = command.getSourceY();
        for (int tile = 0; tile < TILE_COUNT; tile++)
        {
            if (sheet.getCellX(tile) == x && sheet.getCellY(tile) == y)
            {
                return tile;
            }
        }
        throw new AssertionError("No tile at " + x + ", " + y);
    }

    /**
     * After steps of 1/30, 1/60 and 1/120 s, the cells show at the middle of each frame the frame of the loop mode,
     * the one an {@link Animator} fed with the same steps shows.
     *
     * @param loop The loop mode.
     * @param rate The steps per second.
     * @param expected The tiles shown at {@code 0.1 + 0.2 k} seconds, {@code k} from {@code 0} to {@code 7}.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "ONCE, 30, 1 2 3 3 3 3 3 3", "ONCE, 60, 1 2 3 3 3 3 3 3", "ONCE, 120, 1 2 3 3 3 3 3 3",
        "LOOP, 30, 1 2 3 1 2 3 1 2", "LOOP, 60, 1 2 3 1 2 3 1 2", "LOOP, 120, 1 2 3 1 2 3 1 2",
        "PING_PONG, 30, 1 2 3 2 1 2 3 2", "PING_PONG, 60, 1 2 3 2 1 2 3 2", "PING_PONG, 120, 1 2 3 2 1 2 3 2"
    })
    void testFrames(AnimationLoop loop, int rate, String expected)
    {
        final Animation animation = new Animation(new int[]
        {
            1, 2, 3
        }, FRAME, loop);
        map.getTileset().setAnimation(0, animation);
        final Animator animator = new Animator();
        animator.play(animation);
        final double step = 1.0 / rate;
        final String[] tiles = expected.split(" ");

        assertEquals(1, drawn(map));
        int steps = 0;
        for (int k = 0; k < tiles.length; k++)
        {
            final int target = (int) Math.round((FRAME / 2.0 + FRAME * k) * rate);
            while (steps < target)
            {
                map.update(step);
                animator.update(step);
                steps++;
            }
            assertEquals(Integer.parseInt(tiles[k]), drawn(map), "Time " + k);
            assertEquals(animator.getFrame(), drawn(map));
        }
    }

    /**
     * A step of zero, the step of a paused game, keeps the frame; rendering never advances it.
     */
    @Test
    void testPause()
    {
        map.getTileset().setAnimation(0, new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP));
        map.update(FRAME);
        assertEquals(5, drawn(map));

        for (int i = 0; i < 100; i++)
        {
            map.update(0.0);
            assertEquals(5, drawn(map));
        }
    }

    /**
     * A negative, infinite or not-a-number step is refused by the map and by the layers, and changes nothing.
     *
     * @param step The step.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -1.0E-9, -1.0, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN
    })
    void testRefusedStep(double step)
    {
        map.getTileset().setAnimation(0, new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP));
        final MapLayers layers = new MapLayers(List.of(""), List.of(map));
        final MapLayers none = new MapLayers(List.of(), List.of());

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> map.update(step));
        assertEquals(TileAnimations.ERROR_STEP + step, exception.getMessage());
        assertThrows(IllegalArgumentException.class, () -> layers.update(step));
        assertThrows(IllegalArgumentException.class, () -> none.update(step));
        map.update(FRAME / 2.0);
        assertEquals(4, drawn(map));
    }

    /**
     * A tile outside the tileset, the empty tile included, and an animation with a frame outside the tileset are
     * refused; the animation in place stays and keeps its frame.
     */
    @Test
    void testRefusedAnimation()
    {
        final Tileset tileset = map.getTileset();
        final Animation kept = new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP);
        tileset.setAnimation(0, kept);
        map.update(FRAME);
        final Animation outside = new Animation(new int[]
        {
            1, TILE_COUNT
        }, FRAME, AnimationLoop.LOOP);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                          () -> tileset.setAnimation(0, outside));
        assertEquals("Animation frame outside the tileset: 6 (tiles: 6)", exception.getMessage());
        exception = assertThrows(IllegalArgumentException.class, () -> tileset.setAnimation(TileMap.EMPTY, kept));
        assertEquals("Tile outside the tileset: -1 (tiles: 6)", exception.getMessage());
        assertThrows(IllegalArgumentException.class, () -> tileset.setAnimation(TILE_COUNT, kept));
        assertThrows(IllegalArgumentException.class, () -> tileset.getAnimation(TILE_COUNT));
        assertThrows(IllegalArgumentException.class, () -> tileset.getAnimation(TileMap.EMPTY));
        assertSame(kept, tileset.getAnimation(0));
        assertEquals(5, drawn(map));
    }

    /**
     * Once the map is closed, the animations can be neither read, set nor advanced.
     */
    @Test
    void testClosed()
    {
        final Tileset tileset = map.getTileset();
        final Animation animation = new Animation(new int[]
        {
            1
        }, FRAME, AnimationLoop.ONCE);
        map.close();

        assertThrows(IllegalStateException.class, () -> tileset.setAnimation(0, animation));
        assertThrows(IllegalStateException.class, () -> tileset.getAnimation(0));
        assertThrows(IllegalStateException.class, () -> map.update(FRAME));
    }

    /**
     * A tile has no animation by default; a set animation is returned and starts at its first frame, set again it
     * restarts; removed, the tile shows itself; removing the animation of a tile without one changes nothing.
     */
    @Test
    void testSetAndRemove()
    {
        final Tileset tileset = map.getTileset();
        final Animation animation = new Animation(new int[]
        {
            3, 4, 5
        }, FRAME, AnimationLoop.LOOP);
        for (int tile = 0; tile < TILE_COUNT; tile++)
        {
            assertNull(tileset.getAnimation(tile));
        }

        tileset.setAnimation(0, animation);
        tileset.setAnimation(2, animation);
        assertSame(animation, tileset.getAnimation(0));
        assertEquals(3, drawn(map));
        map.update(FRAME);
        assertEquals(4, drawn(map));
        tileset.setAnimation(0, animation);
        assertEquals(3, drawn(map));
        map.update(FRAME * 2.0);
        assertEquals(5, drawn(map));

        tileset.setAnimation(0, null);
        assertNull(tileset.getAnimation(0));
        assertEquals(0, drawn(map));
        tileset.setAnimation(1, null);
        assertNull(tileset.getAnimation(1));
        assertSame(animation, tileset.getAnimation(2));
        map.update(FRAME);
        assertEquals(0, drawn(map));
    }

    /**
     * Every cell of an animated tile shows the same frame, drawn with its own orientation: the entries are those of a
     * map holding the frame in the same orientations.
     */
    @Test
    void testSameFrameEveryCell()
    {
        map.getTileset().setAnimation(0, new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP));
        map.update(FRAME);
        final TileMap reference = new TileMap(group, TILES, SIZE, SIZE);
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                reference.set(tx, ty, 5, map.getOrientation(tx, ty));
            }
        }
        final CommandBuffer expected = new CommandBuffer(VIEW, VIEW, 1);
        reference.render(expected, 0, 0, VIEW, VIEW);
        reference.close();

        commands.clear();
        map.render(commands, 0, 0, VIEW, VIEW);

        assertEquals(SIZE * SIZE, commands.size());
        final RenderCommand entry = new RenderCommand();
        final RenderCommand other = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, entry);
            expected.read(rank, other);
            assertEquals(other.getSourceX(), entry.getSourceX());
            assertEquals(other.getSourceY(), entry.getSourceY());
            assertEquals(other.getX(), entry.getX());
            assertEquals(other.getY(), entry.getY());
            assertEquals(other.getScaleX(), entry.getScaleX());
            assertEquals(other.getScaleY(), entry.getScaleY());
            assertEquals(other.getRotation(), entry.getRotation());
            assertEquals(other.getPivotX(), entry.getPivotX());
            assertEquals(other.getPivotY(), entry.getPivotY());
        }
    }

    /**
     * A frame change is not a change of the map: the cells keep their tile and orientation, the collision follows the
     * tile placed, nothing is reported, and the auto-tiling replaces the placed tile, reported as the old one.
     */
    @Test
    void testDrawingOnly()
    {
        final Tileset tileset = map.getTileset();
        tileset.setCollision(0, TileCollision.SOLID);
        tileset.setAutoTileRules(new AutoTileRules.Builder().add(0, AutoTileRules.SOUTH, 2).build());
        tileset.setAnimation(0, new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP));
        final Box[] boxes = new Box[SIZE * SIZE];
        for (int i = 0; i < boxes.length; i++)
        {
            boxes[i] = new Box();
        }
        final Box area = new Box(SIZE / 2.0, SIZE / 2.0, SIZE, SIZE);

        map.update(FRAME);

        assertEquals(5, drawn(map));
        assertEquals(SIZE * SIZE, map.query(area, boxes));
        for (int ty = 0; ty < SIZE; ty++)
        {
            for (int tx = 0; tx < SIZE; tx++)
            {
                assertEquals(0, map.get(tx, ty));
                assertEquals((ty * SIZE + tx) % TileOrientation.COUNT, map.getOrientation(tx, ty));
            }
        }
        assertTrue(changes.isEmpty());

        map.destroy(1, 0);

        assertEquals(2, map.get(1, 1));
        assertEquals(List.of("1 0 0 -1", "1 1 0 2"), changes.stream().map(TileMapAnimationTest::text).toList());
    }

    /**
     * Writes a reported change as a text.
     *
     * @param change The change.
     * @return The values separated by spaces.
     */
    private static String text(int[] change)
    {
        return change[0] + " " + change[1] + " " + change[2] + " " + change[3];
    }

    /**
     * The layers advance the animations of each of their maps, each with its own tileset.
     */
    @Test
    void testLayers()
    {
        final TileMap other = create();
        final Animation animation = new Animation(new int[]
        {
            1, 2
        }, FRAME, AnimationLoop.ONCE);
        map.getTileset().setAnimation(0, animation);
        other.getTileset().setAnimation(0, animation);
        final MapLayers layers = new MapLayers(List.of("a", "b"), List.of(map, other));

        layers.update(FRAME);

        assertEquals(2, drawn(map));
        assertEquals(2, drawn(other));
        other.close();
        assertThrows(IllegalStateException.class, () -> layers.update(FRAME));
        assertEquals(2, drawn(map));
    }

    /**
     * Advancing the animations and rendering animated cells allocate nothing, measured in steady state by
     * {@link AllocationMeasure}.
     */
    @Test
    void testAllocatesNothing()
    {
        final Tileset tileset = map.getTileset();
        tileset.setAnimation(0, new Animation(new int[]
        {
            1, 2, 3
        }, new double[]
        {
            0.05, 0.1, 0.02
        }, AnimationLoop.PING_PONG));
        tileset.setAnimation(1, new Animation(new int[]
        {
            4, 5
        }, FRAME, AnimationLoop.LOOP));
        final long[] total = new long[1];
        final MapLayers layers = new MapLayers(List.of("a"), List.of(map));
        final RenderCommand command = new RenderCommand();
        final Runnable round = () ->
        {
            for (int frame = 0; frame < 1000; frame++)
            {
                layers.update(1.0 / 60.0);
                commands.clear();
                map.render(commands, 0, 0, VIEW, VIEW);
                commands.readEntry(0, command);
                total[0] += command.getSourceX();
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0L);
    }
}
