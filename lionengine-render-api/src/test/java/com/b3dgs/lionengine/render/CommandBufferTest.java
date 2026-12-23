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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link CommandBuffer}: entries, defaults, presentation order, viewports, blend modes, rasters, stages, growth
 * and allocation (REQ-SPRITE-008, REQ-SPRITE-010, REQ-SPRITE-014, REQ-FILTER-009, REQ-SPRITE-016, REQ-RASTER-001).
 */
final class CommandBufferTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Texture of the tests. */
    private static final int TEXTURE = 7;
    /** Size of a source rectangle. */
    private static final int SIZE = 16;
    /** Value of the setters. */
    private static final float VALUE = 1.5F;
    /** Blend modes, kept to read them without allocation. */
    private static final BlendMode[] MODES = BlendMode.values();
    /** Custom post filter of the effect stages. */
    private static final OutputFilter EFFECT = new OutputFilter("game:effect", FilterKind.POST);
    /** Another custom post filter. */
    private static final OutputFilter OTHER = new OutputFilter("game:other", FilterKind.POST);

    /**
     * Returns the entries in presentation order, by their texture.
     *
     * @param buffer The buffer.
     * @return The textures by rank.
     */
    private static int[] order(CommandBuffer buffer)
    {
        final int[] order = new int[buffer.size()];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < order.length; rank++)
        {
            buffer.read(rank, command);
            order[rank] = command.getTexture();
        }
        return order;
    }

    /**
     * An entry keeps its source rectangle and gets the default values.
     */
    @Test
    void testDefaults()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);

        assertSame(buffer, buffer.add(TEXTURE, 1, 2, SIZE, SIZE + 1));

        assertEquals(1, buffer.size());
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(TEXTURE, drawn.getTexture());
        assertEquals(1, drawn.getSourceX());
        assertEquals(2, drawn.getSourceY());
        assertEquals(SIZE, drawn.getSourceWidth());
        assertEquals(SIZE + 1, drawn.getSourceHeight());
        assertEquals(0.0F, drawn.getX());
        assertEquals(0.0F, drawn.getY());
        assertEquals(1.0F, drawn.getScaleX());
        assertEquals(1.0F, drawn.getScaleY());
        assertEquals(0.0F, drawn.getRotation());
        assertEquals(0.0F, drawn.getPivotX());
        assertEquals(0.0F, drawn.getPivotY());
        assertEquals(CommandBuffer.NO_TINT, drawn.getTint());
        assertEquals(1.0F, drawn.getAlpha());
        assertEquals(0, drawn.getLayer());
        assertEquals(BlendMode.NORMAL, drawn.getBlend());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
        final RenderCommand command = new RenderCommand();
        buffer.read(0, command);
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        assertEquals(0, drawn.getViewportX());
        assertEquals(0, drawn.getViewportY());
        assertEquals(WIDTH, drawn.getViewportWidth());
        assertEquals(HEIGHT, drawn.getViewportHeight());
    }

    /**
     * The chained setters complete the last entry only.
     */
    @Test
    void testSetters()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE)
              .position(VALUE, -VALUE)
              .scale(-1.0F, 2.0F)
              .rotation(90.0F)
              .pivot(8.0F, 4.0F)
              .tint(0x80FF0000)
              .alpha(0.5F)
              .layer(3)
              .blend(BlendMode.MULTIPLY)
              .normalMap(TEXTURE + 1)
              .raster(TEXTURE + 2, TEXTURE + 3);

        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(1, drawn);
        assertEquals(VALUE, drawn.getX());
        assertEquals(-VALUE, drawn.getY());
        assertEquals(-1.0F, drawn.getScaleX());
        assertEquals(2.0F, drawn.getScaleY());
        assertEquals(90.0F, drawn.getRotation());
        assertEquals(8.0F, drawn.getPivotX());
        assertEquals(4.0F, drawn.getPivotY());
        assertEquals(0x80FF0000, drawn.getTint());
        assertEquals(0.5F, drawn.getAlpha());
        assertEquals(3, drawn.getLayer());
        assertEquals(BlendMode.MULTIPLY, drawn.getBlend());
        assertEquals(TEXTURE + 1, drawn.getNormalMap());
        final RenderCommand command = new RenderCommand();
        buffer.read(buffer.size() - 1, command);
        assertEquals(TEXTURE + 2, command.getIndexMap());
        assertEquals(TEXTURE + 3, command.getLinePalette());
        buffer.readEntry(0, drawn);
        assertEquals(0.0F, drawn.getX());
        assertEquals(0, drawn.getLayer());
        assertEquals(BlendMode.NORMAL, drawn.getBlend());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
    }

    /**
     * The normal map is a chained setter of the last entry: a second call replaces the first,
     * {@link CommandBuffer#NO_NORMAL_MAP} removes it, each {@code add} starts without one, it survives the growth and
     * a read gives it (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMap()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, () -> buffer.normalMap(TEXTURE));
        assertSame(buffer, buffer.add(TEXTURE, 0, 0, SIZE, SIZE).normalMap(TEXTURE + 1));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).normalMap(TEXTURE + 1).normalMap(TEXTURE + 2).layer(-1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).normalMap(TEXTURE + 3).normalMap(CommandBuffer.NO_NORMAL_MAP);

        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(TEXTURE + 1, drawn.getNormalMap());
        buffer.readEntry(1, drawn);
        assertEquals(TEXTURE + 2, drawn.getNormalMap());
        buffer.readEntry(2, drawn);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
        final RenderCommand command = new RenderCommand();
        buffer.read(0, command);
        assertEquals(TEXTURE + 2, command.getNormalMap());
        buffer.read(1, command);
        assertEquals(TEXTURE + 1, command.getNormalMap());
        buffer.read(2, command);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(3, command));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(-1, command));

        buffer.clear();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.readEntry(0, drawn);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, drawn.getNormalMap());
    }

    /**
     * The raster is a chained setter of the last entry: a second call replaces the first,
     * {@link CommandBuffer#NO_RASTER} removes it, each {@code add} starts without one, it survives the growth and a
     * read gives it; its handles are kept as given, alive or not, negative or huge (ADR-0245, REQ-RASTER-001).
     */
    @Test
    void testRaster()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, () -> buffer.raster(TEXTURE, TEXTURE + 1));
        assertSame(buffer, buffer.add(TEXTURE, 0, 0, SIZE, SIZE).raster(TEXTURE + 1, TEXTURE + 2));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).raster(TEXTURE + 1, TEXTURE + 2).raster(TEXTURE + 3, -TEXTURE).layer(-1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE)
              .raster(TEXTURE + 1, TEXTURE + 2)
              .raster(CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(2).raster(Integer.MIN_VALUE, Integer.MAX_VALUE);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(3).raster(-1, -1);

        final RenderCommand command = new RenderCommand();
        buffer.read(0, command);
        assertEquals(TEXTURE + 3, command.getIndexMap());
        assertEquals(-TEXTURE, command.getLinePalette());
        buffer.read(1, command);
        assertEquals(TEXTURE + 1, command.getIndexMap());
        assertEquals(TEXTURE + 2, command.getLinePalette());
        buffer.read(2, command);
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        buffer.read(3, command);
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
        buffer.read(4, command);
        assertEquals(Integer.MIN_VALUE, command.getIndexMap());
        assertEquals(Integer.MAX_VALUE, command.getLinePalette());
        buffer.read(5, command);
        assertEquals(-1, command.getIndexMap());
        assertEquals(-1, command.getLinePalette());

        buffer.clear();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.read(0, command);
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
    }

    /**
     * Each blend mode is stored and read back, by the getter and by a read; a second call replaces the first, a
     * {@code null} mode is refused and leaves the entry unchanged, and the mode never changes the drawing order
     * (ADR-0196).
     */
    @Test
    void testBlend()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, () -> buffer.blend(BlendMode.ADDITIVE));
        for (final BlendMode mode : MODES)
        {
            buffer.add(TEXTURE, 0, 0, SIZE, SIZE).blend(BlendMode.MULTIPLY).blend(mode);
        }
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).blend(BlendMode.ADDITIVE);

        assertThrows(IllegalArgumentException.class, () -> buffer.blend(null));
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(MODES.length, drawn);
        assertEquals(BlendMode.ADDITIVE, drawn.getBlend());
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < MODES.length; entry++)
        {
            buffer.readEntry(entry, drawn);
            assertEquals(MODES[entry], drawn.getBlend());
            buffer.read(entry, command);
            assertEquals(MODES[entry], command.getBlend());
        }
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(MODES.length + 1, command));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(-1, command));
    }

    /**
     * The setters can be called in any order, a second call replaces the first value, and a setter never changes an
     * entry added before the last one.
     */
    @Test
    void testSettersOrderAndReplacement()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(2).position(VALUE, VALUE).layer(1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).position(-VALUE, 0.0F);

        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(1, drawn.getLayer());
        assertEquals(VALUE, drawn.getX());
        assertEquals(VALUE, drawn.getY());
        buffer.readEntry(1, drawn);
        assertEquals(0, drawn.getLayer());
        assertEquals(-VALUE, drawn.getX());
    }

    /**
     * Entries are presented by ascending layer, then submission order.
     */
    @Test
    void testPresentationOrder()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 2);
        final int[] layers =
        {
            2, 0, 1, 0, 2, -1, 1
        };
        for (int entry = 0; entry < layers.length; entry++)
        {
            buffer.add(entry, 0, 0, SIZE, SIZE).layer(layers[entry]);
        }

        assertArrayEquals(new int[]
        {
            5, 1, 3, 2, 6, 0, 4
        }, order(buffer));

        buffer.add(layers.length, 0, 0, SIZE, SIZE).layer(-1);
        assertEquals(layers.length, order(buffer)[1]);
    }

    /**
     * Entries of one layer keep the submission order, and large buffers are sorted stably.
     */
    @Test
    void testStableSort()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final int count = 1000;
        for (int i = 0; i < count; i++)
        {
            buffer.add(i, 0, 0, SIZE, SIZE).layer(i % 3 == 0 ? 1 : 0);
        }

        int previousLayer = Integer.MIN_VALUE;
        int previousTexture = -1;
        final RenderCommand drawn = new RenderCommand();
        for (int rank = 0; rank < count; rank++)
        {
            buffer.read(rank, drawn);
            final int layer = drawn.getLayer();
            assertTrue(layer >= previousLayer);
            if (layer == previousLayer)
            {
                assertTrue(drawn.getTexture() > previousTexture);
            }
            previousLayer = layer;
            previousTexture = drawn.getTexture();
        }
    }

    /**
     * A viewport applies to the entries added after it, until the next one or a reset; a clear resets it.
     */
    @Test
    void testViewports()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        for (int i = 0; i < 5; i++)
        {
            buffer.setViewport(new Viewport(i, 10 + i, 100, 50));
        }
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.resetViewport();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);

        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(WIDTH, drawn.getViewportWidth());
        buffer.readEntry(1, drawn);
        assertEquals(4, drawn.getViewportX());
        assertEquals(14, drawn.getViewportY());
        assertEquals(100, drawn.getViewportWidth());
        assertEquals(50, drawn.getViewportHeight());
        buffer.readEntry(2, drawn);
        assertEquals(0, drawn.getViewportX());
        assertEquals(HEIGHT, drawn.getViewportHeight());

        buffer.setViewport(new Viewport(1, 1, 1, 1));
        buffer.clear();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.readEntry(0, drawn);
        assertEquals(WIDTH, drawn.getViewportWidth());
        assertThrows(IllegalArgumentException.class, () -> buffer.setViewport(null));
    }

    /**
     * A resize sets the default viewport and the height the line tables cover, and clears the buffer; a size that is
     * not positive is refused and changes nothing (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testResize()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.setViewport(new Viewport(1, 2, 3, 4));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.lighting(0, 0x102030);

        buffer.resize(WIDTH * 2, HEIGHT * 2);

        assertEquals(0, buffer.size());
        assertEquals(0, buffer.getStageCount());
        assertEquals(WIDTH * 2, buffer.getLogicalWidth());
        assertEquals(HEIGHT * 2, buffer.getLogicalHeight());
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(WIDTH * 2, drawn.getViewportWidth());
        assertEquals(HEIGHT * 2, drawn.getViewportHeight());
        final LineTable table = new LineTable(HEIGHT);
        assertThrows(IllegalArgumentException.class, () -> buffer.lineScroll(0, table));
        assertThrows(IllegalArgumentException.class, () -> buffer.resize(0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> buffer.resize(WIDTH, 0));
        assertEquals(WIDTH * 2, buffer.getLogicalWidth());
        assertEquals(1, buffer.size());
        buffer.readEntry(0, drawn);
        assertEquals(WIDTH * 2, drawn.getViewportWidth());

        buffer.resize(WIDTH, HEIGHT);
        buffer.lineScroll(0, table);
        assertEquals(1, buffer.getStageCount());
    }

    /**
     * The guard band (ADR-0452): none by default, refused when negative or wider than the logical frame, kept by a
     * clear, lowered to the width by a resize, and added to the left edge of the viewport of an entry and of a stage,
     * whichever read gives it.
     */
    @Test
    void testGuard()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertEquals(0, buffer.getGuard());
        assertThrows(IllegalArgumentException.class, () -> buffer.setGuard(-1));
        assertThrows(IllegalArgumentException.class, () -> buffer.setGuard(WIDTH + 1));
        assertEquals(0, buffer.getGuard());

        buffer.setGuard(6);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.setViewport(new Viewport(-6, 2, WIDTH + 12, 4));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.lineScroll(0, new LineTable(HEIGHT));
        buffer.setViewport(new Viewport(Integer.MAX_VALUE - 1, 0, 1, 1));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);

        final RenderCommand command = new RenderCommand();
        buffer.read(0, command);
        assertEquals(6, command.getViewportX());
        assertEquals(WIDTH, command.getViewportWidth());
        buffer.read(1, command);
        assertEquals(0, command.getViewportX());
        assertEquals(WIDTH + 12, command.getViewportWidth());
        assertEquals(2, command.getViewportY());
        buffer.readEntry(1, command);
        assertEquals(-6, command.getViewportX() - buffer.getGuard());
        buffer.read(2, command);
        assertEquals(Integer.MAX_VALUE, command.getViewportX());
        final RenderStage stage = new RenderStage();
        buffer.readStage(0, stage);
        assertEquals(0, stage.getViewportX());
        assertEquals(WIDTH + 12, stage.getViewportWidth());

        buffer.clear();
        assertEquals(6, buffer.getGuard());
        buffer.setGuard(WIDTH);
        buffer.resize(WIDTH / 2, HEIGHT);
        assertEquals(WIDTH / 2, buffer.getGuard());
        buffer.setGuard(0);
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.read(0, command);
        assertEquals(0, command.getViewportX());
    }

    /**
     * The clip of a viewport is its rectangle inside the target drawn on, moved right by the guard: the same for a read
     * entry and a read stage, empty for a viewport outside the target, exact up to the largest coordinate (ADR-0460).
     */
    @Test
    void testClip()
    {
        final int[][] viewports =
        {
            // x, y, width, height, then the clip expected: left, top, right, bottom
            {
                4, 14, 10, 20, 12, 14, 22, 34
            },
            {
                -9, -5, 10, 20, 0, 0, 9, 15
            },
            {
                -8, 0, WIDTH + 16, HEIGHT, 0, 0, WIDTH + 16, HEIGHT
            },
            {
                -40, -40, 20, 20, 0, 0, 0, 0
            },
            {
                WIDTH + 8, HEIGHT, 20, 20, WIDTH + 16, HEIGHT, WIDTH + 16, HEIGHT
            },
            {
                10, 10, Integer.MAX_VALUE - 10, Integer.MAX_VALUE - 10, 18, 10, WIDTH + 16, HEIGHT
            },
            {
                Integer.MAX_VALUE - 1, 0, 1, 1, WIDTH + 16, 0, WIDTH + 16, 1
            }
        };
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.setGuard(8);
        final int width = WIDTH + 16;
        final RenderCommand command = new RenderCommand();
        for (final int[] values : viewports)
        {
            buffer.clear();
            buffer.setViewport(new Viewport(values[0], values[1], values[2], values[3]));
            buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
            buffer.lineScroll(0, new LineTable(HEIGHT));
            buffer.read(0, command);
            final RenderStage stage = new RenderStage();
            buffer.readStage(0, stage);

            final int[] expected = Arrays.copyOfRange(values, 4, 8);
            assertArrayEquals(expected, new int[]
            {
                command.getClipLeft(width), command.getClipTop(HEIGHT), command.getClipRight(width),
                command.getClipBottom(HEIGHT)
            }, () -> "Entry in " + Arrays.toString(values));
            assertArrayEquals(expected, new int[]
            {
                stage.getClipLeft(width), stage.getClipTop(HEIGHT), stage.getClipRight(width),
                stage.getClipBottom(HEIGHT)
            }, () -> "Stage in " + Arrays.toString(values));
        }
    }

    /**
     * A read in drawing order fills the holder with the values of the read of the same entry in submission order, the
     * viewport and the whole frame included (ADR-0156, ADR-0485).
     */
    @Test
    void testRead()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        buffer.add(TEXTURE, 1, 2, SIZE, SIZE + 1).layer(5);
        buffer.setViewport(new Viewport(4, 14, 100, 50));
        buffer.add(TEXTURE + 1, 3, 4, SIZE + 2, SIZE + 3)
              .position(VALUE, -VALUE)
              .scale(2.0F, 3.0F)
              .rotation(90.0F)
              .pivot(4.0F, 5.0F)
              .tint(0x80112233)
              .alpha(0.5F)
              .layer(-1)
              .blend(BlendMode.ADDITIVE)
              .normalMap(TEXTURE + 2)
              .raster(TEXTURE + 3, TEXTURE + 4);
        final RenderCommand command = new RenderCommand();

        for (int rank = 0; rank < buffer.size(); rank++)
        {
            buffer.read(rank, command);
            // The entry added last has the lowest layer: it is drawn first.
            assertRead(buffer, buffer.size() - 1 - rank, command);
        }
        buffer.read(0, command);
        assertEquals(TEXTURE + 1, command.getTexture());
        assertEquals(BlendMode.ADDITIVE, command.getBlend());
        assertEquals(4, command.getViewportX());
        assertEquals(100, command.getViewportWidth());
        buffer.read(1, command);
        assertEquals(TEXTURE, command.getTexture());
        assertEquals(BlendMode.NORMAL, command.getBlend());
        assertEquals(0, command.getViewportX());
        assertEquals(0, command.getViewportY());
        assertEquals(WIDTH, command.getViewportWidth());
        assertEquals(HEIGHT, command.getViewportHeight());

        assertThrows(IllegalArgumentException.class, () -> buffer.read(0, null));
        assertThrows(IllegalArgumentException.class, () -> buffer.readEntry(0, null));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.read(2, command));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.read(-1, command));
    }

    /**
     * Checks a holder against the read of an entry in submission order.
     *
     * @param buffer The buffer.
     * @param entry The entry index.
     * @param command The holder read at the rank of the entry.
     */
    private static void assertRead(CommandBuffer buffer, int entry, RenderCommand command)
    {
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(entry, drawn);
        assertEquals(drawn.getTexture(), command.getTexture());
        assertEquals(drawn.getSourceX(), command.getSourceX());
        assertEquals(drawn.getSourceY(), command.getSourceY());
        assertEquals(drawn.getSourceWidth(), command.getSourceWidth());
        assertEquals(drawn.getSourceHeight(), command.getSourceHeight());
        assertEquals(drawn.getX(), command.getX());
        assertEquals(drawn.getY(), command.getY());
        assertEquals(drawn.getScaleX(), command.getScaleX());
        assertEquals(drawn.getScaleY(), command.getScaleY());
        assertEquals(drawn.getRotation(), command.getRotation());
        assertEquals(drawn.getPivotX(), command.getPivotX());
        assertEquals(drawn.getPivotY(), command.getPivotY());
        assertEquals(drawn.getTint(), command.getTint());
        assertEquals(drawn.getAlpha(), command.getAlpha());
        assertEquals(drawn.getLayer(), command.getLayer());
        assertEquals(drawn.getBlend(), command.getBlend());
        assertEquals(drawn.getNormalMap(), command.getNormalMap());
        assertEquals(drawn.getViewportX(), command.getViewportX());
        assertEquals(drawn.getViewportY(), command.getViewportY());
        assertEquals(drawn.getViewportWidth(), command.getViewportWidth());
        assertEquals(drawn.getViewportHeight(), command.getViewportHeight());
    }

    /**
     * The capacity doubles when full and is kept by a clear; entries survive the growth, their blend modes, normal maps
     * and rasters included.
     */
    @Test
    void testGrowth()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 2);
        for (int i = 0; i < 5; i++)
        {
            buffer.add(i, 0, 0, SIZE, SIZE)
                  .layer(-i)
                  .blend(MODES[i % MODES.length])
                  .normalMap(i + 1)
                  .raster(i + 2, i + 3);
        }

        final RenderCommand command = new RenderCommand();
        assertEquals(8, buffer.getCapacity());
        assertEquals(5, buffer.size());
        buffer.read(0, command);
        assertEquals(4, command.getTexture());
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(3, drawn);
        assertEquals(3, drawn.getTexture());
        for (int i = 0; i < 5; i++)
        {
            buffer.readEntry(i, drawn);
            assertEquals(MODES[i % MODES.length], drawn.getBlend());
            assertEquals(i + 1, drawn.getNormalMap());
            buffer.read(i, command);
            final int entry = command.getTexture();
            assertEquals(entry + 2, command.getIndexMap());
            assertEquals(entry + 3, command.getLinePalette());
        }

        buffer.clear();
        assertEquals(0, buffer.size());
        assertEquals(8, buffer.getCapacity());
    }

    /**
     * Invalid arguments and accesses are rejected.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new CommandBuffer(0, HEIGHT, 1));
        assertThrows(IllegalArgumentException.class, () -> new CommandBuffer(WIDTH, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new CommandBuffer(WIDTH, HEIGHT, 0));

        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, () -> buffer.position(0.0F, 0.0F));
        assertThrows(IllegalStateException.class, () -> buffer.layer(1));
        final RenderCommand command = new RenderCommand();
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.read(0, command));
        assertThrows(IllegalArgumentException.class, () -> buffer.add(TEXTURE, 0, 0, 0, SIZE));
        assertThrows(IllegalArgumentException.class, () -> buffer.add(TEXTURE, 0, 0, SIZE, 0));

        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        assertThrows(IllegalArgumentException.class, () -> buffer.alpha(-0.1F));
        assertThrows(IllegalArgumentException.class, () -> buffer.alpha(1.1F));
        assertThrows(IllegalArgumentException.class, () -> buffer.alpha(Float.NaN));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(1, command));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readEntry(-1, command));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.read(1, command));
    }

    /**
     * Effect stages run by ascending layer, then in the order added, each with the viewport current when it was added;
     * they are not entries, and {@link CommandBuffer#clear()} removes them (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffects()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        assertEquals(0, buffer.getStageCount());

        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(1);
        buffer.effect(2, EFFECT);
        buffer.setViewport(new Viewport(10, 20, 30, 40));
        buffer.effect(-1, OTHER);
        buffer.effect(2, OTHER);
        buffer.resetViewport();
        buffer.effect(0, EFFECT);
        buffer.alpha(0.5F);

        assertEquals(1, buffer.size());
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(0, drawn);
        assertEquals(0.5F, drawn.getAlpha());
        assertEquals(4, buffer.getStageCount());
        assertStage(buffer, stage, 0, -1, OTHER, new Viewport(10, 20, 30, 40));
        assertStage(buffer, stage, 1, 0, EFFECT, new Viewport(0, 0, WIDTH, HEIGHT));
        assertStage(buffer, stage, 2, 2, EFFECT, new Viewport(0, 0, WIDTH, HEIGHT));
        assertStage(buffer, stage, 3, 2, OTHER, new Viewport(10, 20, 30, 40));

        buffer.clear();

        assertEquals(0, buffer.getStageCount());
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readStage(0, stage));
    }

    /**
     * An effect refuses a {@code null}, standard or scaling filter, and the read of a stage a {@code null} holder or a
     * rank outside the stages; nothing is added then (ADR-0209).
     */
    @Test
    void testEffectsInvalid()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final OutputFilter scaling = new OutputFilter("game:scaling", FilterKind.SCALING);
        final RenderStage stage = new RenderStage();

        assertThrows(IllegalArgumentException.class, () -> buffer.effect(0, null));
        assertThrows(IllegalArgumentException.class, () -> buffer.effect(0, OutputFilter.CRT));
        assertThrows(IllegalArgumentException.class, () -> buffer.effect(0, OutputFilter.NONE));
        assertThrows(IllegalArgumentException.class, () -> buffer.effect(0, scaling));
        assertEquals(0, buffer.getStageCount());

        buffer.effect(0, EFFECT);

        assertThrows(IllegalArgumentException.class, () -> buffer.readStage(0, null));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readStage(-1, stage));
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.readStage(1, stage));
    }

    /**
     * The stages grow past their first capacity, keeping their values and their order.
     */
    @Test
    void testEffectsGrowth()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        for (int i = 0; i < 20; i++)
        {
            buffer.effect(20 - i, i % 2 == 0 ? EFFECT : OTHER);
        }

        assertEquals(20, buffer.getStageCount());
        for (int rank = 0; rank < 20; rank++)
        {
            buffer.readStage(rank, stage);
            assertEquals(rank + 1, stage.getLayer());
            assertSame(rank % 2 == 0 ? OTHER : EFFECT, stage.getFilter());
        }
    }

    /**
     * Lighting stages run with the effects by ascending layer, then in the order added, each with the viewport current
     * when it was added, its ambient color and the lights added after it until the next lighting, the alpha bytes
     * dropped, each light with its height, half its radius unless set; {@link CommandBuffer#clear()} removes them with
     * their lights (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
     */
    @Test
    void testLightings()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        buffer.setViewport(new Viewport(10, 20, 30, 40));
        buffer.lighting(2, 0xFF102030);
        buffer.light(1.5F, -2.5F, 8.0F, 0x80FFC080, 0.0F);
        buffer.light(3.0F, 4.0F, 0.25F, 0x00FF00, 2.5F).lightHeight(12.5F);
        buffer.resetViewport();
        buffer.effect(2, EFFECT);
        buffer.lighting(1, 0xFFFFFF);
        buffer.lighting(2, 0x000000);
        buffer.light(5.0F, 6.0F, 7.0F, 0x0000FF, 1.0F);

        assertEquals(0, buffer.size());
        assertEquals(4, buffer.getStageCount());
        assertStage(buffer, stage, 0, 1, null, new Viewport(0, 0, WIDTH, HEIGHT));
        assertEquals(StageKind.LIGHTING, stage.getKind());
        assertEquals(0xFFFFFF, stage.getAmbient());
        assertEquals(0, stage.getLightCount());
        assertStage(buffer, stage, 1, 2, null, new Viewport(10, 20, 30, 40));
        assertEquals(StageKind.LIGHTING, stage.getKind());
        assertEquals(0x102030, stage.getAmbient());
        assertEquals(2, stage.getLightCount());
        assertLight(stage, 0, new float[]
        {
            1.5F, -2.5F, 8.0F, 0.0F
        }, 0xFFC080);
        assertLight(stage, 1, new float[]
        {
            3.0F, 4.0F, 0.25F, 2.5F
        }, 0x00FF00);
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getLightX(2));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getLightY(-1));
        assertStage(buffer, stage, 2, 2, EFFECT, new Viewport(0, 0, WIDTH, HEIGHT));
        assertEquals(StageKind.EFFECT, stage.getKind());
        assertEquals(0, stage.getAmbient());
        assertEquals(0, stage.getLightCount());
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getLightRadius(0));
        assertStage(buffer, stage, 3, 2, null, new Viewport(0, 0, WIDTH, HEIGHT));
        assertEquals(0, stage.getAmbient());
        assertLight(stage, 0, new float[]
        {
            5.0F, 6.0F, 7.0F, 1.0F
        }, 0x0000FF);

        buffer.clear();

        assertEquals(0, buffer.getStageCount());
        assertThrows(IllegalStateException.class, () -> buffer.light(0.0F, 0.0F, 1.0F, 0, 1.0F));
    }

    /**
     * Each light is half its radius high until {@link CommandBuffer#lightHeight(float)} sets the height of the last
     * light, chained after {@link CommandBuffer#light(float, float, float, int, float)}, the last call winning; a height
     * without a light since the last clear is refused (ADR-0223, REQ-SPRITE-017).
     */
    @Test
    void testLightHeights()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        buffer.lighting(0, 0);
        buffer.light(1.5F, -2.5F, 8.0F, 0xFFC080, 1.0F);
        assertSame(buffer, buffer.light(3.0F, 4.0F, 0.25F, 0x00FF00, 2.5F).lightHeight(1.0F).lightHeight(12.5F));
        buffer.lighting(1, 0);
        buffer.light(5.0F, 6.0F, 7.0F, 0x0000FF, 1.0F);

        buffer.readStage(0, stage);
        assertEquals(4.0F, stage.getLightHeight(0));
        assertEquals(12.5F, stage.getLightHeight(1));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getLightHeight(2));
        buffer.readStage(1, stage);
        assertEquals(3.5F, stage.getLightHeight(0));

        buffer.clear();

        assertThrows(IllegalStateException.class, () -> buffer.lightHeight(1.0F));
    }

    /**
     * A light refuses a radius that is not finite and positive and an intensity that is not finite and not negative,
     * and a light without a lighting stage since the last clear; nothing is added then. A height that is not finite
     * and not negative, or without a light, is refused and leaves the light unchanged (ADR-0209, REQ-SPRITE-016,
     * REQ-SPRITE-017).
     */
    @Test
    void testLightsInvalid()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        buffer.effect(0, EFFECT);

        assertThrows(IllegalStateException.class, () -> buffer.light(0.0F, 0.0F, 1.0F, 0, 1.0F));

        buffer.lighting(0, 0);
        for (final float radius : new float[]
        {
            0.0F, -1.0F, Float.NaN, Float.POSITIVE_INFINITY
        })
        {
            assertThrows(IllegalArgumentException.class, () -> buffer.light(0.0F, 0.0F, radius, 0, 1.0F));
        }
        for (final float intensity : new float[]
        {
            -0.5F, Float.NaN, Float.POSITIVE_INFINITY
        })
        {
            assertThrows(IllegalArgumentException.class, () -> buffer.light(0.0F, 0.0F, 1.0F, 0, intensity));
        }
        assertThrows(IllegalStateException.class, () -> buffer.lightHeight(1.0F));
        buffer.readStage(1, stage);
        assertEquals(StageKind.LIGHTING, stage.getKind());
        assertNull(stage.getFilter());
        assertEquals(0, stage.getLightCount());

        buffer.light(0.0F, 0.0F, 3.0F, 0, 1.0F).lightHeight(0.0F);
        for (final float height : new float[]
        {
            -0.5F, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY
        })
        {
            assertThrows(IllegalArgumentException.class, () -> buffer.lightHeight(height));
        }
        buffer.readStage(1, stage);
        assertEquals(0.0F, stage.getLightHeight(0));
    }

    /**
     * The lights grow past their first capacity, keeping their values and their stages.
     */
    @Test
    void testLightsGrowth()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        for (int i = 0; i < 6; i++)
        {
            buffer.lighting(i, i);
            for (int light = 0; light <= i; light++)
            {
                buffer.light((float) i, (float) light, 1.0F + light, i << 8 | light, 0.5F).lightHeight(light * 3.0F);
            }
        }

        for (int rank = 0; rank < 6; rank++)
        {
            buffer.readStage(rank, stage);
            assertEquals(rank, stage.getAmbient());
            assertEquals(rank + 1, stage.getLightCount());
            for (int light = 0; light <= rank; light++)
            {
                assertLight(stage, light, new float[]
                {
                    rank, light, 1.0F + light, 0.5F
                }, rank << 8 | light);
                assertEquals(light * 3.0F, stage.getLightHeight(light));
            }
        }
    }

    /**
     * Checks a light of the stage read.
     *
     * @param stage The stage.
     * @param light The light.
     * @param values The expected position, radius and intensity.
     * @param color The expected color.
     */
    private static void assertLight(RenderStage stage, int light, float[] values, int color)
    {
        assertArrayEquals(values, new float[]
        {
            stage.getLightX(light), stage.getLightY(light), stage.getLightRadius(light), stage.getLightIntensity(light)
        });
        assertEquals(color, stage.getLightColor(light));
    }

    /**
     * Checks a stage.
     *
     * @param buffer The buffer.
     * @param stage The holder.
     * @param rank The rank of the stage in running order.
     * @param layer The expected layer.
     * @param filter The expected filter.
     * @param viewport The expected viewport.
     */
    private static void assertStage(CommandBuffer buffer,
                                    RenderStage stage,
                                    int rank,
                                    int layer,
                                    OutputFilter filter,
                                    Viewport viewport)
    {
        buffer.readStage(rank, stage);
        assertEquals(layer, stage.getLayer());
        assertSame(filter, stage.getFilter());
        assertEquals(viewport,
                     new Viewport(stage.getViewportX(),
                                  stage.getViewportY(),
                                  stage.getViewportWidth(),
                                  stage.getViewportHeight()));
    }

    /**
     * Frames that fit the capacity allocate nothing, sorting, zoomed viewports, mixed blend modes, stages, lights and
     * reads included (ADR-0019, ADR-0196, ADR-0209, ADR-0351), measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Viewport viewport = new Viewport(0, 0, 160, 120, 2.0F);
        final RenderCommand command = new RenderCommand();
        final RenderStage stage = new RenderStage();
        final long[] checksum = new long[1];
        frames(buffer, viewport, command, stage);

        final long allocated = AllocationMeasure.steadyState(() -> checksum[0] = frames(buffer, viewport, command, stage),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(checksum[0] > 0L);
    }

    /**
     * Writes and reads many frames.
     *
     * @param buffer The buffer.
     * @param viewport The viewport set in the middle of each frame.
     * @param command The holder each entry is read into.
     * @param stage The holder each stage is read into.
     * @return A checksum of what was read.
     */
    private static long frames(CommandBuffer buffer, Viewport viewport, RenderCommand command, RenderStage stage)
    {
        long checksum = 0L;
        final RenderCommand drawn = new RenderCommand();
        for (int frame = 0; frame < 1000; frame++)
        {
            buffer.clear();
            for (int i = 0; i < 64; i++)
            {
                if (i == 32)
                {
                    buffer.setViewport(viewport);
                }
                buffer.add(i, 0, 0, SIZE, SIZE)
                      .position((float) i, (float) frame)
                      .layer(63 - i)
                      .blend(MODES[i % MODES.length])
                      .normalMap(i)
                      .raster(i + 1, i + 2);
                if (i % 8 == 0)
                {
                    buffer.effect(63 - i, EFFECT);
                    buffer.lighting(63 - i, i);
                    buffer.light((float) i, 1.0F, 2.0F, i, 1.0F).lightHeight(3.0F);
                }
            }
            for (int rank = 0; rank < buffer.getStageCount(); rank++)
            {
                buffer.readStage(rank, stage);
                checksum += stage.getLayer() + stage.getViewportWidth() + stage.getLightCount()
                            + (long) stage.getViewportZoom();
                for (int light = 0; light < stage.getLightCount(); light++)
                {
                    checksum += stage.getLightColor(light) + (long) stage.getLightRadius(light)
                                + (long) stage.getLightHeight(light);
                }
            }
            for (int rank = 0; rank < buffer.size(); rank++)
            {
                buffer.read(rank, drawn);
                checksum += drawn.getTexture() + drawn.getViewportWidth() + drawn.getBlend().ordinal();
                buffer.read(rank, command);
                checksum += command.getTexture() + command.getViewportWidth() + command.getBlend().ordinal()
                            + command.getNormalMap() + command.getIndexMap() + command.getLinePalette()
                            + (long) command.getViewportZoom();
            }
        }
        return checksum;
    }

    /**
     * An entry is drawn as a quad by default; given a line table, it keeps the table, the width and the wrap mode,
     * read through a {@link RenderCommand}, when the buffer grows too, and the next entries and the entries added
     * after a clear have none. A setter without entry, a missing table or wrap mode and a width that is not positive
     * are refused.
     */
    @Test
    void testLines()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand read = new RenderCommand();
        final LineTable table = new LineTable(4);
        assertThrows(IllegalStateException.class, () -> buffer.lines(table, 8, WrapMode.REPEAT));

        buffer.add(1, 0, 0, 8, 4).position(3.0F, 5.0F).layer(2).lines(table, 40, WrapMode.CLAMP);
        buffer.add(2, 0, 0, 8, 4);
        buffer.add(3, 0, 0, 8, 4).lines(table, 7, WrapMode.REPEAT);

        buffer.read(buffer.size() - 1, read);
        assertSame(table, read.getLineTable());
        assertEquals(40, read.getLineWidth());
        assertEquals(WrapMode.CLAMP, read.getLineWrap());
        assertEquals(1, read.getTexture());
        buffer.read(0, read);
        assertNull(read.getLineTable());
        assertEquals(0, read.getLineWidth());
        assertEquals(WrapMode.REPEAT, read.getLineWrap());
        buffer.read(1, read);
        assertSame(table, read.getLineTable());
        assertEquals(7, read.getLineWidth());
        assertThrows(IllegalArgumentException.class, () -> buffer.lines(null, 8, WrapMode.REPEAT));
        assertThrows(IllegalArgumentException.class, () -> buffer.lines(table, 8, null));
        assertThrows(IllegalArgumentException.class, () -> buffer.lines(table, 0, WrapMode.REPEAT));
        buffer.read(1, read);
        assertEquals(7, read.getLineWidth());

        final CommandBuffer empty = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalArgumentException.class, () -> empty.lines(null, 8, null));

        buffer.clear();
        buffer.add(4, 0, 0, 8, 4);
        buffer.add(5, 0, 0, 8, 4);
        buffer.add(6, 0, 0, 8, 4).lines(table, 9, WrapMode.CLAMP).lines(table, 11, WrapMode.REPEAT);
        buffer.read(0, read);
        assertNull(read.getLineTable());
        assertEquals(0, read.getLineWidth());
        assertEquals(WrapMode.REPEAT, read.getLineWrap());
        buffer.read(2, read);
        assertEquals(11, read.getLineWidth());
        assertEquals(WrapMode.REPEAT, read.getLineWrap());
        buffer.read(1, read);
        assertNull(read.getLineTable());
        assertEquals(0, read.getLineWidth());
    }

    /**
     * A line scroll is a stage of its kind, run after its layer in the order of the stages, with its table and the
     * viewport of the next entries; the other stages have no table, and a missing table or one of fewer lines than
     * the logical frame is refused.
     */
    @Test
    void testLineScroll()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        final LineTable table = new LineTable(HEIGHT);
        final LineTable other = new LineTable(HEIGHT + 3);
        final LineTable shorter = new LineTable(HEIGHT - 1);

        buffer.lighting(5, 0x102030);
        buffer.setViewport(new Viewport(4, 6, 20, 10));
        buffer.lineScroll(3, table);
        buffer.resetViewport();
        buffer.lineScroll(1, other);
        for (int i = 0; i < 6; i++)
        {
            buffer.lineScroll(7 + i, other);
        }

        assertEquals(9, buffer.getStageCount());
        buffer.readStage(0, stage);
        assertEquals(StageKind.LINE_SCROLL, stage.getKind());
        assertEquals(1, stage.getLayer());
        assertSame(other, stage.getLineTable());
        assertEquals(WIDTH, stage.getViewportWidth());
        buffer.readStage(1, stage);
        assertEquals(StageKind.LINE_SCROLL, stage.getKind());
        assertEquals(3, stage.getLayer());
        assertSame(table, stage.getLineTable());
        assertEquals(4, stage.getViewportX());
        assertEquals(6, stage.getViewportY());
        assertEquals(20, stage.getViewportWidth());
        assertEquals(10, stage.getViewportHeight());
        assertNull(stage.getFilter());
        buffer.readStage(2, stage);
        assertEquals(StageKind.LIGHTING, stage.getKind());
        assertNull(stage.getLineTable());
        assertThrows(IllegalArgumentException.class, () -> buffer.lineScroll(0, null));
        assertThrows(IllegalArgumentException.class, () -> buffer.lineScroll(0, shorter));
        assertEquals(9, buffer.getStageCount());

        buffer.clear();
        assertEquals(0, buffer.getStageCount());
        buffer.lighting(0, 0x102030);
        buffer.readStage(0, stage);
        assertNull(stage.getLineTable(), "A stage added where a line scroll was has no table");
    }

    /**
     * Giving a line table to the entries and adding a line scroll at each frame allocate nothing in steady state.
     */
    @Test
    void testLinesAllocation()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 4);
        final LineTable table = new LineTable(HEIGHT);
        final RenderCommand read = new RenderCommand();
        final RenderStage stage = new RenderStage();

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                buffer.clear();
                buffer.add(1, 0, 0, 8, 4).lines(table, 64, WrapMode.REPEAT);
                buffer.add(2, 0, 0, 8, 4);
                buffer.lineScroll(0, table);
                buffer.read(0, read);
                buffer.readStage(0, stage);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
