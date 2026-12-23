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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the drawing of an image, of a part of it and of a cell of a sheet without a {@link Sprite}: the entry reads the
 * same pixels whether the image is packed or not (ADR-0228, ADR-0461).
 */
final class ImageDrawTest
{
    /** Key of a tall image packed first, so the others are away from the corner of the page. */
    private static final ResourceKey FILLER = new ResourceKey("filler.png");
    /** Key of the sheet image: 4 by 2 cells of 4 by 4 pixels. */
    private static final ResourceKey CELLS = new ResourceKey("cells.png");
    /** Key of a variant of the sheet image, of its size. */
    private static final ResourceKey VARIANT = new ResourceKey("variant.png");
    /** Id of the grid sheet. */
    private static final ResourceKey GRID = new ResourceKey("sheets/grid");
    /** Id of the frame sheet. */
    private static final ResourceKey FRAMES = new ResourceKey("sheets/frames");
    /** Width of the sheet image. */
    private static final int WIDTH = 16;
    /** Height of the sheet image. */
    private static final int HEIGHT = 8;
    /** Size of a cell. */
    private static final int CELL = 4;
    /** First color of the sheet image. */
    private static final int BASE = 0xFF002000;
    /** First color of the variant. */
    private static final int VARIANT_BASE = 0xFF003000;
    /** Entries of the allocation measure. */
    private static final int ENTRIES = 1000;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns pixels that differ from each other.
     *
     * @param width The width.
     * @param height The height.
     * @param base The value of the first pixel.
     * @return The pixels.
     */
    private static int[] pixels(int width, int height, int base)
    {
        final int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = base + i;
        }
        return pixels;
    }

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The image cache. */
    private final ImageCache cache;
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, ENTRIES);

    /**
     * Creates the test.
     */
    ImageDrawTest()
    {
        super();

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FILLER, PngWriter.rgba(3, 12, pixels(3, 12, 0xFF001000)).write());
        provider.put(CELLS, PngWriter.rgba(WIDTH, HEIGHT, pixels(WIDTH, HEIGHT, BASE)).write());
        provider.put(VARIANT, PngWriter.rgba(WIDTH, HEIGHT, pixels(WIDTH, HEIGHT, VARIANT_BASE)).write());
        cache = new ImageCache(new Resources(provider), backend);
    }

    /**
     * Checks the last entry: the pixels it reads and the default values of its other fields.
     *
     * @param texture The texture expected.
     * @param base The first color of the image expected.
     * @param x The left edge expected, in the image.
     * @param y The top edge expected, in the image.
     * @param width The width expected.
     * @param height The height expected.
     */
    private void assertEntry(int texture, int base, int x, int y, int width, int height)
    {
        final int entry = commands.size() - 1;
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        assertEquals(texture, command.getTexture());
        assertEquals(width, command.getSourceWidth());
        assertEquals(height, command.getSourceHeight());
        final int[] texels = backend.getPixels(texture);
        final int stride = backend.getTextureWidth(texture);
        final int[] expected = new int[width * height];
        final int[] read = new int[width * height];
        for (int i = 0; i < read.length; i++)
        {
            final int column = i % width;
            final int row = i / width;
            expected[i] = base + (y + row) * WIDTH + x + column;
            commands.readEntry(entry, command);
            read[i] = texels[(command.getSourceY() + row) * stride + command.getSourceX() + column];
        }
        assertArrayEquals(expected, read);
        commands.readEntry(entry, command);
        assertEquals(0.0F, command.getX());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(0, command.getLayer());
    }

    /**
     * An image with its own texture is drawn whole and in part, and the entry is returned to be completed.
     */
    @Test
    void testImage()
    {
        final Image image = cache.load(CELLS);

        assertSame(commands, image.draw(commands));
        assertEntry(image.getTexture(), BASE, 0, 0, WIDTH, HEIGHT);
        assertSame(commands, image.draw(commands, 5, 1, 3, 6));
        assertEntry(image.getTexture(), BASE, 5, 1, 3, 6);
        commands.layer(2);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertEquals(2, command.getLayer());
        image.release();
    }

    /**
     * A packed image is read at its place in its page.
     */
    @Test
    void testPackedImage()
    {
        final ImageAtlas atlas = cache.pack(List.of(FILLER, CELLS));
        final Image image = cache.load(CELLS);
        assertNotEquals(0, image.getTextureX() + image.getTextureY());

        image.draw(commands);
        assertEntry(image.getTexture(), BASE, 0, 0, WIDTH, HEIGHT);
        image.draw(commands, 5, 1, 3, 6);
        assertEntry(image.getTexture(), BASE, 5, 1, 3, 6);
        image.draw(commands, WIDTH - 1, HEIGHT - 1, 1, 1);
        assertEntry(image.getTexture(), BASE, WIDTH - 1, HEIGHT - 1, 1, 1);

        image.release();
        atlas.release();
    }

    /**
     * A cell is drawn from the image of its sheet, or from a variant packed elsewhere or not at all.
     */
    @Test
    void testCell()
    {
        final Image loose = cache.load(VARIANT);
        final ImageAtlas atlas = cache.pack(List.of(FILLER, CELLS));
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(GRID, CELLS, new SheetGrid(CELL, CELL));

        assertSame(commands, sheet.draw(commands, 6));
        assertEntry(sheet.getImage().getTexture(), BASE, 2 * CELL, CELL, CELL, CELL);
        assertSame(commands, sheet.draw(commands, 6, loose));
        assertEntry(loose.getTexture(), VARIANT_BASE, 2 * CELL, CELL, CELL, CELL);

        loose.release();
        final ImageAtlas other = cache.pack(List.of(FILLER, VARIANT));
        final Image packed = cache.load(VARIANT);
        sheet.draw(commands, 7, packed);
        assertEntry(packed.getTexture(), VARIANT_BASE, 3 * CELL, CELL, CELL, CELL);

        packed.release();
        other.release();
        group.release();
        atlas.release();
        assertEquals(0, cache.size());
    }

    /**
     * A trimmed cell of a frame sheet is drawn by its own rectangle; a cell without pixel is refused.
     */
    @Test
    void testTrimmedCell()
    {
        final ImageAtlas atlas = cache.pack(List.of(FILLER, CELLS));
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(FRAMES,
                                            CELLS,
                                            new SheetFrames(8,
                                                            8,
                                                            List.of(new SheetFrame(2, 3, 5, 4, 1, 2),
                                                                    new SheetFrame(0, 0, 0, 0, 0, 0))));

        sheet.draw(commands, 0);
        assertEntry(sheet.getImage().getTexture(), BASE, 2, 3, 5, 4);
        assertThrows(IllegalArgumentException.class, () -> sheet.draw(commands, 1));
        assertEquals(1, commands.size());

        group.release();
        atlas.release();
    }

    /**
     * A rectangle outside the image is refused, so that a packed image never shows its neighbor.
     */
    @Test
    void testOutside()
    {
        final Image image = cache.load(CELLS);

        assertThrows(IllegalArgumentException.class, () -> image.draw(null));
        assertThrows(IllegalArgumentException.class, () -> image.draw(null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, -1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, 0, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, 1, 0, WIDTH, 1));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, 0, 1, 1, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> image.draw(commands, Integer.MAX_VALUE, 0, 2, 1));
        image.release();
        assertThrows(IllegalStateException.class, () -> image.draw(commands));
        assertThrows(IllegalStateException.class, () -> image.draw(commands, 0, 0, 1, 1));
        assertEquals(0, commands.size());
    }

    /**
     * The arguments of the drawing of a cell are checked.
     */
    @Test
    void testCellArguments()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(GRID, CELLS, new SheetGrid(CELL, CELL));
        final Image image = cache.load(VARIANT);

        assertThrows(IllegalArgumentException.class, () -> sheet.draw(null, 0));
        assertThrows(IllegalArgumentException.class, () -> sheet.draw(null, 0, image));
        assertThrows(IllegalArgumentException.class, () -> sheet.draw(commands, 0, null));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.draw(commands, 8));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.draw(commands, -1, image));
        final Image small = cache.load(FILLER);
        assertThrows(IllegalArgumentException.class, () -> sheet.draw(commands, 7, small));
        small.release();
        image.release();
        group.release();
        assertThrows(IllegalStateException.class, () -> sheet.draw(commands, 0));
        assertEquals(0, commands.size());
    }

    /**
     * Drawing allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(GRID, CELLS, new SheetGrid(CELL, CELL));
        final Image image = cache.load(VARIANT);

        final long allocated = AllocationMeasure.steadyState(() -> drawAll(sheet, image), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);

        image.release();
        group.release();
    }

    /**
     * Fills the commands with images and cells.
     *
     * @param sheet The sheet.
     * @param image The variant.
     */
    private void drawAll(SpriteSheet sheet, Image image)
    {
        commands.clear();
        for (int i = 0; i < ENTRIES / 4; i++)
        {
            image.draw(commands);
            image.draw(commands, 1, 1, 2, 2);
            sheet.draw(commands, i % 8);
            sheet.draw(commands, i % 8, image);
        }
    }
}
