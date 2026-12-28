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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link AtlasBuilder} and {@link AtlasLoader} together: an atlas built from the images of
 * {@link FrameSheetDrawingTest}, then loaded where these images are absent, draws the same pictures (REQ-ATLAS-005,
 * ADR-0568).
 */
final class AtlasLoaderTest
{
    /** Key of the atlas file. */
    private static final ResourceKey ATLAS = new ResourceKey("atlas/stage.json");
    /** Key of its only page. */
    private static final ResourceKey PAGE = new ResourceKey("atlas/stage-0.png");
    /** Key of the sheet file of the untrimmed image. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/full.json");
    /** Key of a second sheet file of the same image. */
    private static final ResourceKey OTHER = new ResourceKey("sheets/other.json");
    /** Key of the untrimmed image. */
    private static final ResourceKey FULL = FrameSheetDrawingTest.FULL;
    /** Key of an image packed whole. */
    private static final ResourceKey WHOLE = FrameSheetDrawingTest.TRIMMED;
    /** Grid of the sheet. */
    private static final SheetGrid GRID = new SheetGrid(FrameSheetDrawingTest.FRAME_WIDTH,
                                                        FrameSheetDrawingTest.FRAME_HEIGHT);

    /**
     * Returns a sheet file.
     *
     * @param cellWidth The width of a cell.
     * @return The bytes.
     */
    private static byte[] sheet(int cellWidth)
    {
        final String text = "{\"format\": \"lionengine.sheet\", \"version\": 1, \"image\": \"" + FULL.path()
                            + "\", \"cellWidth\": " + cellWidth
                            + ", \"cellHeight\": 6, \"pivotX\": 1, \"pivotY\": 5.5, \"templates\": {\"night\": "
                            + "{\"#010102\": \"#FF0000\"}}, \"animations\": {\"walk\": {\"frames\": [0, 2], "
                            + "\"frameDuration\": 0.5, \"loop\": \"loop\"}}}";
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Returns the images and the sheets before the atlas.
     *
     * @return The provider.
     */
    private static FakeResourceProvider sources()
    {
        final FakeResourceProvider provider = FrameSheetDrawingTest.provider();
        provider.put(SHEET, sheet(8));
        provider.put(OTHER, sheet(8));
        return provider;
    }

    /**
     * Creates a builder.
     *
     * @param provider The sources.
     * @param pageSize The size of a page.
     * @return The builder.
     */
    private static AtlasBuilder builder(FakeResourceProvider provider, int pageSize)
    {
        final Resources resources = new Resources(provider);
        return new AtlasBuilder(resources, new ImageCache(resources, new RecordingBackend()), pageSize);
    }

    /**
     * Packs the sheet trimmed and the other image whole, and returns what a game ships: the atlas and the sheet
     * files, without the images.
     *
     * @return The provider.
     */
    private static FakeResourceProvider shipped()
    {
        final AtlasBuilder builder = builder(sources(), ImageAtlas.DEFAULT_PAGE_SIZE);
        builder.addImage(WHOLE);
        builder.addSheet(SHEET);
        builder.addSheet(OTHER);
        final BuiltAtlas atlas = builder.build(ATLAS);
        assertEquals(List.of(PAGE), atlas.getPageKeys());
        assertTrue(atlas.getLeftAlone().isEmpty());

        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(SHEET, sheet(8));
        provider.put(ATLAS, atlas.toBytes());
        provider.put(PAGE, png(atlas.getPages().get(0)));
        return provider;
    }

    /**
     * Encodes an image.
     *
     * @param pixels The pixels.
     * @return The PNG.
     */
    private static byte[] png(PixelBuffer pixels)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try
        {
            new PngEncoder().encode(pixels, output);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return output.toByteArray();
    }

    /**
     * Bakes the template of the sheet.
     *
     * @param cache The cache.
     * @param sheet The sheet.
     * @return The variant.
     */
    private static Image bakeNight(ImageCache cache, SpriteSheet sheet)
    {
        return cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(sheet.getTemplate("night")));
    }

    /**
     * Draws a frame of a sheet.
     *
     * @param backend The texture store.
     * @param sheet The sheet.
     * @param image The image drawn, that of the sheet or a variant.
     * @param frame The frame.
     * @param transform The scale x, scale y and rotation.
     * @return The picture.
     */
    private static int[] draw(RecordingBackend backend, SpriteSheet sheet, Image image, int frame, double[] transform)
    {
        final CommandBuffer commands = new CommandBuffer(FrameSheetDrawingTest.WIDTH, FrameSheetDrawingTest.HEIGHT, 4);
        final Sprite sprite = new Sprite(sheet, image);
        sprite.setFrame(frame);
        sprite.setScale(transform[0], transform[1]);
        sprite.setRotation(transform[2]);
        sprite.render(commands, FrameSheetDrawingTest.X, FrameSheetDrawingTest.Y);
        return FrameSheetDrawingTest.picture(backend, commands);
    }

    /**
     * The trimmed sheet has the cells, the pivot and the animations of its file and draws each frame, and a color
     * variant of it, as the untrimmed one under each transform; the image is smaller.
     */
    @Test
    void testTrimmedSheet()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources before = new Resources(sources());
        final ImageCache loose = new ImageCache(before, backend);
        final SpriteSheet expected = new SheetLoader(before).load(new SheetGroup(loose), SHEET);
        final Resources after = new Resources(shipped());
        final ImageCache cache = new ImageCache(after, backend);
        final ImageAtlas atlas = new AtlasLoader(after).load(cache, ATLAS);
        final SpriteSheet actual = new SheetLoader(after).load(new SheetGroup(cache), SHEET);
        final Image expectedNight = bakeNight(loose, expected);
        final Image actualNight = bakeNight(cache, actual);

        assertFalse(actual.isGrid());
        assertEquals(expected.getCellCount(), actual.getCellCount());
        assertEquals(expected.getCellWidth(), actual.getCellWidth());
        assertEquals(expected.getPivotY(), actual.getPivotY());
        assertEquals(expected.getAnimationNames(), actual.getAnimationNames());
        assertEquals(0, actual.getCellWidth(FrameSheetDrawingTest.EMPTY));
        assertTrue(actual.getImage().getWidth() * actual.getImage().getHeight() < 32 * 6);
        assertFalse(Arrays.equals(expected.getImage().copyToBuffer().copyPixels(),
                                  expectedNight.copyToBuffer().copyPixels()));
        for (int frame = 0; frame < expected.getCellCount(); frame++)
        {
            for (final double[] transform : FrameSheetDrawingTest.TRANSFORMS)
            {
                assertArrayEquals(draw(backend, expected, expected.getImage(), frame, transform),
                                  draw(backend, actual, actual.getImage(), frame, transform));
                assertArrayEquals(draw(backend, expected, expectedNight, frame, transform),
                                  draw(backend, actual, actualNight, frame, transform));
            }
        }
        assertEquals(2, atlas.size());
        assertFalse(atlas.has(FULL));
    }

    /**
     * The whole image has its pixels, is shared by the later loads, and is on the page of the trimmed sheet; the page
     * leaves with the last handle.
     */
    @Test
    void testWholeImage()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = new Resources(shipped());
        final ImageCache cache = new ImageCache(resources, backend);
        final ImageAtlas atlas = new AtlasLoader(resources).load(cache, ATLAS);
        final Image image = cache.load(WHOLE);
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = new SheetLoader(resources).load(group, SHEET);

        assertArrayEquals(FrameSheetDrawingTest.trimmedPixels(), image.copyToBuffer().copyPixels());
        assertTrue(atlas.isPacked(WHOLE));
        assertEquals(1, atlas.getPageCount());
        assertEquals(image.getTexture(), sheet.getImage().getTexture());
        assertEquals(4L * backend.getTextureWidth(image.getTexture()) * backend.getTextureHeight(image.getTexture()),
                     cache.getUsedBytes());

        atlas.release();
        image.release();
        assertEquals(1, cache.size());
        group.release();
        assertEquals(0L, cache.getUsedBytes());
    }

    /**
     * A sheet of another grid, and the image itself, are not given the trimmed cells: they need the image.
     */
    @Test
    void testOtherGrid()
    {
        final FakeResourceProvider provider = shipped();
        final Resources resources = new Resources(provider);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        new AtlasLoader(resources).load(cache, ATLAS);
        final SheetGroup group = new SheetGroup(cache);
        final SheetGrid other = new SheetGrid(4, 6);

        assertThrows(ResourceException.class, () -> cache.load(FULL));
        assertThrows(ResourceException.class, () -> group.add(OTHER, FULL, other));
        assertEquals(FrameSheetDrawingTest.VISIBLE.length, group.add(OTHER, FULL, GRID).getCellCount());
        assertThrows(IllegalStateException.class, () -> group.add(OTHER, FULL, GRID));
    }

    /**
     * A second load of the atlas shares the images without another page, and an image cached before keeps its texture.
     */
    @Test
    void testAlreadyCached()
    {
        final FakeResourceProvider provider = shipped();
        provider.put(WHOLE, png(new PixelBuffer(2, 2)));
        final Resources resources = new Resources(provider);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final Image before = cache.load(WHOLE);
        final ImageAtlas first = new AtlasLoader(resources).load(cache, ATLAS);
        final long bytes = cache.getUsedBytes();
        final ImageAtlas second = new AtlasLoader(resources).load(cache, ATLAS);

        assertFalse(first.isPacked(WHOLE));
        assertEquals(before.getTexture(), first.get(WHOLE).getTexture());
        assertEquals(1, first.getPageCount());
        assertEquals(0, second.getPageCount());
        assertEquals(bytes, cache.getUsedBytes());
    }

    /**
     * The limit of the cache refuses the pages, and nothing is cached.
     */
    @Test
    void testLimit()
    {
        final Resources resources = new Resources(shipped());
        final ImageCache cache = new ImageCache(resources, new RecordingBackend(), 100L);
        final AtlasLoader loader = new AtlasLoader(resources);

        assertThrows(IllegalStateException.class, () -> loader.load(cache, ATLAS));
        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
    }

    /**
     * An image given whole is not trimmed by its sheet, an image too large is left out, the images fill as many pages
     * as needed, and the same calls give the same file.
     */
    @Test
    void testBuilder()
    {
        final AtlasBuilder whole = builder(sources(), ImageAtlas.DEFAULT_PAGE_SIZE);
        whole.addSheet(SHEET);
        whole.addImage(FULL);
        final byte[] file = whole.build(ATLAS).toBytes();
        assertFalse(new String(file, StandardCharsets.UTF_8).contains("\"trim\""));
        assertArrayEquals(file, whole.build(ATLAS).toBytes());

        final AtlasBuilder small = builder(sources(), 14);
        small.addImage(FULL);
        small.addImage(WHOLE);
        small.addSheet(SHEET);
        final BuiltAtlas atlas = small.build(new ResourceKey("atlas/none"));
        assertEquals(List.of(FULL), atlas.getLeftAlone());
        assertEquals(List.of(new ResourceKey("atlas/none-0.png")), atlas.getPageKeys());

        final AtlasBuilder two = builder(sources(), 22);
        two.addImage(new ResourceKey("sprites/filler.png"));
        two.addImage(WHOLE);
        two.addSheet(SHEET);
        assertEquals(2, two.build(ATLAS).getPages().size());
    }

    /**
     * A sheet that trimming would not make smaller is packed whole.
     */
    @Test
    void testNotSmaller()
    {
        final FakeResourceProvider provider = sources();
        final PixelBuffer full = new PixelBuffer(32, 6);
        final int[] pixels = new int[32 * 6];
        Arrays.fill(pixels, 0xFF102030);
        full.setPixels(pixels);
        provider.put(FULL, png(full));
        final AtlasBuilder builder = builder(provider, ImageAtlas.DEFAULT_PAGE_SIZE);
        builder.addSheet(SHEET);
        final BuiltAtlas atlas = builder.build(ATLAS);
        provider.put(ATLAS, atlas.toBytes());
        provider.put(PAGE, png(atlas.getPages().get(0)));
        final Resources resources = new Resources(provider);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());

        assertTrue(new AtlasLoader(resources).load(cache, ATLAS).isPacked(FULL));
        assertTrue(new SheetLoader(resources).load(new SheetGroup(cache), SHEET).isGrid());
    }

    /**
     * The builder refuses two grids on one image and a page size out of range.
     */
    @Test
    void testBuilderRefusals()
    {
        final FakeResourceProvider provider = sources();
        provider.put(OTHER, sheet(4));
        final AtlasBuilder builder = builder(provider, ImageAtlas.DEFAULT_PAGE_SIZE);
        builder.addSheet(SHEET);

        assertThrows(IllegalArgumentException.class, () -> builder.addSheet(OTHER));
        assertThrows(IllegalArgumentException.class, () -> builder(provider, 0));
        assertThrows(IllegalArgumentException.class, () -> builder(provider, ImageAtlas.MAX_PAGE_SIZE + 1));
        builder.addImage(FULL);
        builder.addSheet(OTHER);
        assertEquals(1, builder.build(ATLAS).getPages().size());
    }

    /**
     * Each mistake of the file is refused at its member, and nothing is cached.
     *
     * @param from The text replaced in a valid file.
     * @param to The mistake.
     * @param message A part of the message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"page\":0|\"page\":1|No such page: 1",
        "\"x\":1|\"x\":4000|Image outside its page",
        "\"frames\":[|\"frames\":[0,|integers for each of the 4 cells",
        "\"frames\":[|\"frames\":[900,1,1,1,0,0,|integers for each of the 4 cells",
        "atlas/stage-0.png|/atlas/stage-0.png|pages",
        "sprites/full.png|sprites/trimmed.png|Image listed twice",
        "\"height\":6,\"cellWidth\":8|\"height\":6,\"cellWidth\":16|integers for each of the 2 cells"
    })
    void testMistakes(String from, String to, String message)
    {
        final FakeResourceProvider provider = shipped();
        final String file = new String(new Resources(provider).readBytes(ATLAS, 100000), StandardCharsets.UTF_8);
        assertTrue(file.contains(from), file);
        provider.put(ATLAS, file.replace(from, to).getBytes(StandardCharsets.UTF_8));
        final Resources resources = new Resources(provider);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final AtlasLoader loader = new AtlasLoader(resources);

        final DefinitionException exception = assertThrows(DefinitionException.class, () -> loader.load(cache, ATLAS));
        assertTrue(exception.toString().contains(message), exception.toString());
        assertEquals(0, cache.size());
    }

    /**
     * A frame outside the trimmed image, or outside its cell, is refused.
     *
     * @param frame The first frame.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "900,1,5,3,1,2", "1,900,5,3,1,2", "1,1,5,3,6,2"
    })
    void testFrameOutside(String frame)
    {
        final FakeResourceProvider provider = shipped();
        final String file = new String(new Resources(provider).readBytes(ATLAS, 100000), StandardCharsets.UTF_8);
        final String changed = file.replaceFirst("\"frames\":\\[\\d+,\\d+,\\d+,\\d+,\\d+,\\d+", "\"frames\":[" + frame);
        provider.put(ATLAS, changed.getBytes(StandardCharsets.UTF_8));
        final Resources resources = new Resources(provider);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final AtlasLoader loader = new AtlasLoader(resources);

        assertThrows(DefinitionException.class, () -> loader.load(cache, ATLAS));
    }

    /**
     * The schema is published.
     */
    @Test
    void testSchema()
    {
        assertSame(AtlasLoader.getSchema(), AtlasLoader.getSchema());
        assertEquals("format", AtlasLoader.getSchema().get(0).getName());
    }
}
