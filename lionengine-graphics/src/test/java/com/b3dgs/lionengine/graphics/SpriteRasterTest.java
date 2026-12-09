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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the raster of {@link Sprite} and {@link AnimatedSprite}: none by default, written on every entry, the checks of
 * the size, the place and the colors, the released resources and the absence of allocation (ADR-0245, ADR-0249,
 * REQ-RASTER-004).
 */
final class SpriteRasterTest
{
    /** Key of the hero image: 32 by 16 pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Key of the normal map of the hero: 32 by 16 pixels. */
    private static final ResourceKey HERO_NORMAL = new ResourceKey("sprites/hero-normal.png");
    /** Key of an image of another size: 6 by 4 pixels. */
    private static final ResourceKey SIGN = new ResourceKey("sprites/sign.png");
    /** Key of the first image packed with the second: 32 by 16 pixels. */
    private static final ResourceKey PACK_A = new ResourceKey("sprites/pack-a.png");
    /** Key of the second image packed with the first: 32 by 16 pixels. */
    private static final ResourceKey PACK_B = new ResourceKey("sprites/pack-b.png");
    /** Key of the image of the frame sheet with an empty frame: 8 by 4 pixels. */
    private static final ResourceKey TRIMMED = new ResourceKey("sprites/trimmed.png");
    /** Key of an image one pixel wider than the hero: 33 by 16 pixels. */
    private static final ResourceKey WIDER = new ResourceKey("sprites/wider.png");
    /** Key of an image one pixel taller than the hero: 32 by 17 pixels. */
    private static final ResourceKey TALLER = new ResourceKey("sprites/taller.png");
    /** Page size that packs two images of the hero size one above the other. */
    private static final int NARROW_PAGE = 40;
    /** Id of the hero sheet. */
    private static final ResourceKey HERO_SHEET = new ResourceKey("sheets/hero");
    /** Id of the frame sheet with an empty frame. */
    private static final ResourceKey TRIMMED_SHEET = new ResourceKey("sheets/trimmed");
    /** Width of the hero. */
    private static final int WIDTH = 32;
    /** Height of the hero. */
    private static final int HEIGHT = 16;
    /** Size of a cell of the hero sheet. */
    private static final int CELL = 16;
    /** Lines of the line palettes. */
    private static final int LINES = 20;
    /** Source red and green, opaque. */
    private static final int[] SOURCES =
    {
        0xFFFF0000, 0xFF00FF00
    };
    /** Frames of the allocation measurement. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Position far outside the frame, to check that the raster does not depend on it. */
    private static final float FAR = -250.5F;

    /**
     * Creates a palette of the given source colors, with one replacement row.
     *
     * @param sources The source colors.
     * @return The palette.
     */
    private static RasterPalette palette(int... sources)
    {
        final PixelBuffer pixels = new PixelBuffer(sources.length, 2);
        final int[] argb = Arrays.copyOf(sources, sources.length * 2);
        Arrays.fill(argb, sources.length, argb.length, 0xFF808080);
        pixels.setPixels(argb);
        return RasterPalette.of(pixels);
    }

    /** The render backend: texture store and recorder of the presented frames. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The command buffer. */
    private CommandBuffer commands;
    /** The palette of the tests: two source colors. */
    private RasterPalette palette;
    /** The line palette of the tests. */
    private LinePalette lines;
    /** The index map of the hero. */
    private IndexMap map;

    /**
     * Creates the cache, the backend, the buffer, the palette, the line palette and the index map of each test.
     */
    @BeforeEach
    void prepare()
    {
        final int[] hero = new int[WIDTH * HEIGHT];
        Arrays.fill(hero, SOURCES[0]);
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(WIDTH, HEIGHT, hero).write());
        provider.put(HERO_NORMAL, PngWriter.rgba(WIDTH, HEIGHT, new int[WIDTH * HEIGHT]).write());
        provider.put(SIGN, PngWriter.rgba(6, 4, new int[6 * 4]).write());
        provider.put(PACK_A, PngWriter.rgba(WIDTH, HEIGHT, hero.clone()).write());
        provider.put(PACK_B, PngWriter.rgba(WIDTH, HEIGHT, hero.clone()).write());
        provider.put(WIDER, PngWriter.rgba(WIDTH + 1, HEIGHT, new int[(WIDTH + 1) * HEIGHT]).write());
        provider.put(TALLER, PngWriter.rgba(WIDTH, HEIGHT + 1, new int[WIDTH * (HEIGHT + 1)]).write());
        provider.put(TRIMMED, PngWriter.rgba(8, 4, new int[8 * 4]).write());
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
        commands = new CommandBuffer(160, 120, 4);
        palette = palette(SOURCES);
        lines = new LinePalette(backend, palette, LINES);
        map = cache.bakeIndexMap(cache.load(HERO), palette);
    }

    /**
     * Renders a sprite and returns the command presented.
     *
     * @param sprite The sprite.
     * @return The command of the frame.
     */
    private RecordedCommand present(Sprite sprite)
    {
        commands.clear();
        sprite.render(commands);
        backend.present(commands);
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(1, frame.size());
        return frame.get(0);
    }

    /**
     * Checks that the sprite carries the raster of the fixture.
     *
     * @param command The command of the sprite.
     */
    private void assertRaster(RecordedCommand command)
    {
        assertEquals(map.getHandle(), command.getIndexMap());
        assertEquals(lines.getHandle(), command.getLinePalette());
    }

    /**
     * A sprite has no raster by default and its entry carries none, twice.
     */
    @Test
    void testNoneByDefault()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));

        final RecordedCommand command = present(sprite);

        assertNull(sprite.getIndexMap());
        assertNull(sprite.getLinePalette());
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
        commands.clear();
        sprite.render(commands);
        final RenderCommand read = new RenderCommand();
        commands.read(0, read);
        assertEquals(CommandBuffer.NO_RASTER, read.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, read.getLinePalette());
    }

    /**
     * The raster is written on the entry of a whole-image sprite, with its scale, rotation, tint, alpha, layer and
     * normal map kept, at any position.
     */
    @Test
    void testWrittenOnWholeImage()
    {
        final Image normal = cache.load(HERO_NORMAL);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setScale(2.0, -1.5);
        sprite.setRotation(30.0);
        sprite.setTint(0xFF8040C0);
        sprite.setAlpha(0.5);
        sprite.setLayer(3);
        sprite.setNormalMap(normal);
        sprite.setPosition(FAR, 12.25);

        sprite.setRaster(map, lines);
        final RecordedCommand command = present(sprite);

        assertSame(map, sprite.getIndexMap());
        assertSame(lines, sprite.getLinePalette());
        assertRaster(command);
        assertEquals(2.0F, command.getScaleX());
        assertEquals(-1.5F, command.getScaleY());
        assertEquals(30.0F, command.getRotation());
        assertEquals(0xFF8040C0, command.getTint());
        assertEquals(0.5F, command.getAlpha());
        assertEquals(3, command.getLayer());
        assertEquals(normal.getTexture(), command.getNormalMap());
        assertEquals(FAR, command.getX());
        assertEquals(12.25F, command.getY());
        assertEquals(WIDTH, command.getSourceWidth());
    }

    /**
     * The raster is written on every frame of a sheet-cell sprite, with the source rectangle of the cell kept.
     */
    @Test
    void testWrittenOnSheetCells()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(HERO_SHEET, HERO, new SheetGrid(CELL, CELL));
        final Sprite sprite = new Sprite(sheet);
        sprite.setRaster(map, lines);

        sprite.setFrame(1);
        final RecordedCommand second = present(sprite);
        sprite.setFrame(0);
        sprite.setPosition(1000.0, FAR);
        final RecordedCommand first = present(sprite);

        assertRaster(second);
        assertRaster(first);
        assertEquals(CELL, second.getSourceX());
        assertEquals(0, first.getSourceX());
        assertEquals(CELL, first.getSourceWidth());
        group.release();
    }

    /**
     * {@code null} with {@code null} clears the raster, entry included.
     */
    @Test
    void testClear()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);

        sprite.setRaster(null, null);
        final RecordedCommand command = present(sprite);

        assertNull(sprite.getIndexMap());
        assertNull(sprite.getLinePalette());
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
    }

    /**
     * Only one {@code null} is refused, and nothing is changed.
     */
    @Test
    void testOneNull()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);

        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(map, null));
        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(null, lines));

        assertSame(map, sprite.getIndexMap());
        assertSame(lines, sprite.getLinePalette());
        assertRaster(present(sprite));
        final Sprite other = new Sprite(cache.load(HERO));
        assertThrows(IllegalArgumentException.class, () -> other.setRaster(map, null));
        assertNull(other.getIndexMap());
        assertNull(other.getLinePalette());
    }

    /**
     * An index map of another size is refused, a sprite drawn from a variant of its image included, and nothing is
     * changed.
     */
    @Test
    void testSizeMismatch()
    {
        final IndexMap sign = cache.bakeIndexMap(cache.load(SIGN), palette);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);
        final Sprite other = new Sprite(cache.load(HERO));

        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(sign, lines));
        assertThrows(IllegalArgumentException.class, () -> other.setRaster(sign, lines));

        assertSame(map, sprite.getIndexMap());
        assertNull(other.getIndexMap());
        assertNull(other.getLinePalette());
        assertRaster(present(sprite));
        final Image flash = cache.bake(cache.load(HERO), ColorTransform.NONE.withMask(0xFFFFFF, 1.0));
        final Sprite variant = new Sprite(flash);
        variant.setRaster(map, lines);
        assertSame(map, variant.getIndexMap());
    }

    /**
     * An index map at another place of its texture than the image is refused, a packed image against an unpacked
     * index map of the same size or the reverse, and nothing is changed.
     */
    @Test
    void testPlaceMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B));
        final Image first = atlas.get(PACK_A);
        final Image second = atlas.get(PACK_B);
        final Image shifted = first.getTextureX() != 0 || first.getTextureY() != 0 ? first : second;
        assertTrue(shifted.getTextureX() != 0 || shifted.getTextureY() != 0);
        final IndexMap packed = cache.bakeIndexMap(shifted, palette);
        final Sprite plain = new Sprite(cache.load(HERO));
        final Sprite inAtlas = new Sprite(shifted);
        inAtlas.setRaster(packed, lines);

        assertThrows(IllegalArgumentException.class, () -> plain.setRaster(packed, lines));
        assertThrows(IllegalArgumentException.class, () -> inAtlas.setRaster(map, lines));

        assertNull(plain.getIndexMap());
        assertNull(plain.getLinePalette());
        assertSame(packed, inAtlas.getIndexMap());
        assertSame(lines, inAtlas.getLinePalette());
        assertEquals(packed.getHandle(), present(inAtlas).getIndexMap());
    }

    /**
     * An index map of another number of colors than the line palette is refused, and nothing is changed.
     */
    @Test
    void testColorMismatch()
    {
        final RasterPalette three = palette(SOURCES[0], SOURCES[1], 0xFF0000FF);
        final LinePalette wide = new LinePalette(backend, three, LINES);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);

        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(map, wide));

        assertSame(lines, sprite.getLinePalette());
        assertRaster(present(sprite));
    }

    /**
     * A released index map or a closed line palette is refused, and nothing is changed.
     */
    @Test
    void testReleasedWhenSet()
    {
        final IndexMap released = cache.bakeIndexMap(cache.load(HERO), palette);
        final LinePalette closed = new LinePalette(backend, palette, LINES);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);
        released.release();
        closed.close();

        assertTrue(released.isReleased());
        assertThrows(IllegalStateException.class, () -> sprite.setRaster(released, lines));
        assertThrows(IllegalStateException.class, () -> sprite.setRaster(map, closed));

        assertSame(map, sprite.getIndexMap());
        assertSame(lines, sprite.getLinePalette());
        assertRaster(present(sprite));
    }

    /**
     * An index map released after it was set makes the render throw and add no entry.
     */
    @Test
    void testIndexMapReleasedAfterSet()
    {
        final IndexMap own = cache.bakeIndexMap(cache.load(HERO), palette);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(own, lines);
        own.release();

        assertThrows(IllegalStateException.class, () -> sprite.render(commands));

        assertEquals(0, commands.size());
    }

    /**
     * A line palette closed after it was set makes the render throw and add no entry.
     */
    @Test
    void testLinePaletteClosedAfterSet()
    {
        final LinePalette own = new LinePalette(backend, palette, LINES);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, own);
        own.close();

        assertThrows(IllegalStateException.class, () -> sprite.render(commands));

        assertEquals(0, commands.size());
    }

    /**
     * An empty frame of a frame sheet adds no entry, with a raster either; a visible frame carries it.
     */
    @Test
    void testEmptyFrame()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SheetFrames frames = new SheetFrames(4, 4, List.of(new SheetFrame(0, 0, 4, 4, 0, 0),
                                                                 new SheetFrame(0, 0, 0, 0, 0, 0)));
        final SpriteSheet sheet = group.add(TRIMMED_SHEET, TRIMMED, frames);
        final IndexMap own = cache.bakeIndexMap(sheet.getImage(), palette);
        final Sprite sprite = new Sprite(sheet);
        sprite.setRaster(own, lines);

        sprite.setFrame(1);
        sprite.render(commands);

        assertEquals(0, commands.size());
        sprite.setFrame(0);
        sprite.render(commands);
        assertEquals(1, commands.size());
        final RenderCommand read = new RenderCommand();
        commands.read(0, read);
        assertEquals(own.getHandle(), read.getIndexMap());
        assertEquals(lines.getHandle(), read.getLinePalette());
        group.release();
    }

    /**
     * An animated sprite sets and reads the raster of its sprite, which every frame of the animation carries.
     */
    @Test
    void testAnimatedSprite()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(HERO_SHEET, HERO, new SheetGrid(CELL, CELL));
        final Sprite sprite = new Sprite(sheet);
        final AnimatedSprite hero = new AnimatedSprite(sprite);
        hero.play(new Animation(new int[]
        {
            0, 1
        }, 0.25, AnimationLoop.LOOP));

        hero.setRaster(map, lines);
        assertSame(map, hero.getIndexMap());
        assertSame(lines, hero.getLinePalette());
        assertSame(map, sprite.getIndexMap());
        assertSame(lines, sprite.getLinePalette());
        final int[] sources = new int[2];
        for (int step = 0; step < 2; step++)
        {
            commands.clear();
            hero.render(commands);
            backend.present(commands);
            final RecordedCommand command = backend.getLastFrame().get(0);
            assertRaster(command);
            sources[step] = command.getSourceX();
            hero.update(0.25);
        }
        assertNotEquals(sources[0], sources[1]);
        final IndexMap sign = cache.bakeIndexMap(cache.load(SIGN), palette);
        assertThrows(IllegalArgumentException.class, () -> hero.setRaster(sign, lines));
        assertSame(map, hero.getIndexMap());
        hero.setRaster(null, null);
        assertNull(sprite.getIndexMap());
        assertNull(hero.getLinePalette());
        group.release();
    }

    /**
     * The sprite releases nothing: once it is dropped, the index map and the line palette are alive.
     */
    @Test
    void testSpriteReleasesNothing()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);
        present(sprite);

        assertFalse(map.isReleased());
        assertFalse(lines.isClosed());
        assertNotNull(backend.getIndexMap(map.getHandle()));
        assertNotNull(backend.getLinePalette(lines.getHandle()));
    }

    /**
     * Rendering sprites with a raster allocates nothing in steady state (ADR-0019).
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);
        final long[] checksum = new long[1];
        checksum[0] = frames(sprite);

        final long allocated = AllocationMeasure.steadyState(() -> checksum[0] = frames(sprite),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(checksum[0] > 0L);
    }

    /**
     * Renders a sprite during many frames.
     *
     * @param sprite The sprite.
     * @return A checksum of what was rendered.
     */
    private long frames(Sprite sprite)
    {
        final RenderCommand read = new RenderCommand();
        long checksum = 0L;
        for (int frame = 0; frame < FRAMES; frame++)
        {
            commands.clear();
            sprite.setPosition(frame, frame);
            sprite.render(commands);
            commands.read(0, read);
            checksum += read.getIndexMap() + read.getLinePalette();
        }
        return checksum;
    }

    /**
     * An index map that differs from the image by its width only is refused, and nothing is changed.
     */
    @Test
    void testWidthOnlyMismatch()
    {
        final IndexMap wider = cache.bakeIndexMap(cache.load(WIDER), palette);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);

        assertEquals(HEIGHT, wider.getHeight());
        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(wider, lines));

        assertSame(map, sprite.getIndexMap());
        assertRaster(present(sprite));
    }

    /**
     * An index map that differs from the image by its height only is refused, and nothing is changed.
     */
    @Test
    void testHeightOnlyMismatch()
    {
        final IndexMap taller = cache.bakeIndexMap(cache.load(TALLER), palette);
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setRaster(map, lines);

        assertEquals(WIDTH, taller.getWidth());
        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(taller, lines));

        assertSame(map, sprite.getIndexMap());
        assertRaster(present(sprite));
    }

    /**
     * An index map that differs from a packed image by its left edge only is refused, and nothing is changed.
     */
    @Test
    void testTextureXOnlyMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B));
        final Image first = atlas.get(PACK_A);
        final Image second = atlas.get(PACK_B);
        final IndexMap other = cache.bakeIndexMap(second, palette);
        final IndexMap own = cache.bakeIndexMap(first, palette);
        final Sprite sprite = new Sprite(first);
        sprite.setRaster(own, lines);

        assertEquals(first.getWidth(), second.getWidth());
        assertEquals(first.getHeight(), second.getHeight());
        assertNotEquals(first.getTextureX(), second.getTextureX());
        assertEquals(first.getTextureY(), second.getTextureY());
        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(other, lines));

        assertSame(own, sprite.getIndexMap());
    }

    /**
     * An index map that differs from a packed image by its top edge only is refused, and nothing is changed.
     */
    @Test
    void testTextureYOnlyMismatch()
    {
        final ImageAtlas atlas = cache.pack(List.of(PACK_A, PACK_B), NARROW_PAGE);
        final Image first = atlas.get(PACK_A);
        final Image second = atlas.get(PACK_B);
        final IndexMap other = cache.bakeIndexMap(second, palette);
        final IndexMap own = cache.bakeIndexMap(first, palette);
        final Sprite sprite = new Sprite(first);
        sprite.setRaster(own, lines);

        assertEquals(first.getTextureX(), second.getTextureX());
        assertNotEquals(first.getTextureY(), second.getTextureY());
        assertThrows(IllegalArgumentException.class, () -> sprite.setRaster(other, lines));

        assertSame(own, sprite.getIndexMap());
    }
}
