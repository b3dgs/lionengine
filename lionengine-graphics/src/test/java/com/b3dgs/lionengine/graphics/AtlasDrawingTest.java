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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The drawers of {@code graphics} draw a packed image as they draw it with its own texture: the same entries, each
 * reading the same pixels at its place in the page (ADR-0228, REQ-ATLAS-002).
 */
final class AtlasDrawingTest
{
    /** Key of a tall image packed first, so the others are away from the corner of the page. */
    private static final ResourceKey FILLER = new ResourceKey("sprites/filler.png");
    /** Key of the sheet image: 4 by 2 cells of 4 by 4 pixels. */
    private static final ResourceKey CELLS = new ResourceKey("sprites/cells.png");
    /** Key of a color variant of the sheet image, of its size. */
    private static final ResourceKey VARIANT = new ResourceKey("sprites/cells-variant.png");
    /** Key of an image drawn whole. */
    private static final ResourceKey PROP = new ResourceKey("sprites/prop.png");
    /** Id of the sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/cells");
    /** Characters of the cells, for the grid font. */
    private static final String CHARACTERS = "ABCDEFGH";
    /** Characters of the proportional font. */
    private static final String PROPORTIONAL = " AB";
    /** Metrics of the proportional font: x, y, width, height, offset x, offset y, advance. */
    private static final int[] METRICS =
    {
        0, 0, 0, 0, 0, 0, 3,
        1, 0, 3, 4, 0, 1, 4,
        6, 3, 5, 5, 1, 0, 6
    };
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;

    /**
     * Returns pixels that differ from each other and from those of the other images.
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
            pixels[i] = 0xFF000000 | base + i;
        }
        return pixels;
    }

    /**
     * Returns a provider of the test images.
     *
     * @return The provider.
     */
    private static FakeResourceProvider provider()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FILLER, PngWriter.rgba(3, 12, pixels(3, 12, 0x1000)).write());
        provider.put(CELLS, PngWriter.rgba(16, 8, pixels(16, 8, 0x2000)).write());
        provider.put(VARIANT, PngWriter.rgba(16, 8, pixels(16, 8, 0x3000)).write());
        provider.put(PROP, PngWriter.rgba(5, 3, pixels(5, 3, 0x4000)).write());
        return provider;
    }

    /**
     * Returns the pixels of the source rectangle of an entry.
     *
     * @param backend The texture store.
     * @param commands The commands.
     * @param entry The entry.
     * @return The pixels, row by row.
     */
    private static int[] source(RecordingBackend backend, CommandBuffer commands, int entry)
    {
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        final int texture = command.getTexture();
        final int textureWidth = backend.getTextureWidth(texture);
        final int[] texels = backend.getPixels(texture);
        final int width = command.getSourceWidth();
        final int height = command.getSourceHeight();
        final int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            commands.readEntry(entry, command);
            System.arraycopy(texels,
                             (command.getSourceY() + y) * textureWidth + command.getSourceX(),
                             pixels,
                             y * width,
                             width);
        }
        return pixels;
    }

    /**
     * Checks that two drawings have the same entries, reading the same pixels, the packed one from its page.
     *
     * @param plain The drawing of the images with their own textures.
     * @param packed The drawing of the packed images.
     */
    private static void assertSameDrawing(Drawing plain, Drawing packed)
    {
        final CommandBuffer expected = plain.commands;
        final CommandBuffer actual = packed.commands;
        assertTrue(expected.size() > 0);
        assertEquals(expected.size(), actual.size());
        final RenderCommand command = new RenderCommand();
        final RenderCommand other = new RenderCommand();
        for (int i = 0; i < expected.size(); i++)
        {
            expected.readEntry(i, command);
            actual.readEntry(i, other);
            assertEquals(command.getX(), other.getX());
            assertEquals(command.getY(), other.getY());
            assertEquals(command.getScaleX(), other.getScaleX());
            assertEquals(command.getScaleY(), other.getScaleY());
            assertEquals(command.getPivotX(), other.getPivotX());
            assertEquals(command.getPivotY(), other.getPivotY());
            assertEquals(command.getSourceWidth(), other.getSourceWidth());
            assertEquals(command.getSourceHeight(), other.getSourceHeight());
            assertNotEquals(command.getSourceX(), other.getSourceX());
            assertArrayEquals(source(plain.backend, expected, i), source(packed.backend, actual, i));
        }
    }

    /**
     * A sprite of an image, a sprite of a sheet cell and an animated sprite read their pixels in the page.
     */
    @Test
    void testSprite()
    {
        final Drawing plain = new Drawing(false);
        final Drawing packed = new Drawing(true);
        for (final Drawing drawing : List.of(plain, packed))
        {
            new Sprite(drawing.cache.load(PROP)).render(drawing.commands, 10.0, 20.0);
            final Sprite cell = new Sprite(drawing.sheet);
            cell.setFrame(6);
            cell.render(drawing.commands, 30.0, 40.0);
            final AnimatedSprite animated = new AnimatedSprite(drawing.sheet);
            animated.play(new Animation(new int[]
            {
                1, 3, 2
            }, 0.1, AnimationLoop.ONCE));
            animated.update(0.15);
            animated.render(drawing.commands, 50.0, 60.0);
        }

        assertSameDrawing(plain, packed);
        final RenderCommand command = new RenderCommand();
        packed.commands.readEntry(1, command);
        assertEquals(packed.page, command.getTexture());
    }

    /**
     * A sprite drawing the cells of a sheet from a color variant reads the variant at its own place: packed in the
     * same page, or in a texture of its own.
     */
    @Test
    void testVariant()
    {
        final Drawing plain = new Drawing(false);
        final Drawing packed = new Drawing(true);
        for (final Drawing drawing : List.of(plain, packed))
        {
            final Sprite variant = new Sprite(drawing.sheet, drawing.cache.load(VARIANT));
            variant.setFrame(5);
            variant.render(drawing.commands, 0.0, 0.0);
            final Image flash = drawing.cache.bake(drawing.sheet.getImage(), ColorTransform.NONE.withMask(0xFF, 0.5));
            final Sprite baked = new Sprite(drawing.sheet, flash);
            baked.setFrame(5);
            baked.render(drawing.commands, 0.0, 0.0);
        }

        final RenderCommand command = new RenderCommand();
        packed.commands.readEntry(0, command);
        assertEquals(packed.page, command.getTexture());
        plain.commands.readEntry(1, command);
        final RenderCommand other = new RenderCommand();
        packed.commands.readEntry(1, other);
        assertEquals(command.getSourceX(), other.getSourceX());
        assertArrayEquals(source(plain.backend, plain.commands, 0), source(packed.backend, packed.commands, 0));
        assertArrayEquals(source(plain.backend, plain.commands, 1), source(packed.backend, packed.commands, 1));
        plain.commands.readEntry(0, command);
        packed.commands.readEntry(0, other);
        assertNotEquals(command.getSourceX(), other.getSourceX());
    }

    /**
     * A grid font and a proportional font read their glyphs in the page.
     */
    @Test
    void testFont()
    {
        final Drawing plain = new Drawing(false);
        final Drawing packed = new Drawing(true);
        for (final Drawing drawing : List.of(plain, packed))
        {
            final BitmapFont grid = new BitmapFont(drawing.sheet, CHARACTERS, 4);
            grid.draw(drawing.commands, "HAD", 0.0, 0.0, new TextStyle());
            final BitmapFont proportional = new BitmapFont(drawing.sheet, 6, PROPORTIONAL, METRICS, new int[0]);
            proportional.draw(drawing.commands, "BA B", 0.0, 10.0, new TextStyle().scale(2));
        }

        assertSameDrawing(plain, packed);
    }

    /**
     * The particles of a sheet read their frames in the page.
     */
    @Test
    void testParticles()
    {
        final Drawing plain = new Drawing(false);
        final Drawing packed = new Drawing(true);
        final ParticleDefinition definition = new ParticleDefinitionBuilder().direction(0.0, 0.0)
                                                                             .speed(ParticleRange.of(2.0))
                                                                             .life(ParticleRange.of(1.0))
                                                                             .frames(1, 7, ParticleFrames.LIFE)
                                                                             .build();
        for (final Drawing drawing : List.of(plain, packed))
        {
            try (ParticleEmitter emitter = new ParticleEmitter(definition, 1, new RandomSource(7L), drawing.sheet))
            {
                emitter.burst(1);
                emitter.render(drawing.commands, 8.0, 0.0, 0.0, 1.0);
                emitter.update(0.6);
                emitter.render(drawing.commands, 8.0, 0.0, 0.0, 1.0);
            }
        }

        assertSameDrawing(plain, packed);
    }

    /**
     * A proportional font refuses a glyph outside its image, packed or not.
     */
    @Test
    void testFontOutside()
    {
        final Drawing packed = new Drawing(true);
        final int[] metrics = METRICS.clone();
        metrics[2 * 7 + 2] = 11;
        final int[] kerning = new int[0];

        assertThrows(IllegalArgumentException.class,
                     () -> new BitmapFont(packed.sheet, 6, PROPORTIONAL, metrics, kerning));
    }

    /**
     * Images, a sheet and commands, the images packed or each with its own texture.
     */
    private static final class Drawing
    {
        /** The texture store. */
        private final RecordingBackend backend = new RecordingBackend();
        /** The cache. */
        private final ImageCache cache;
        /** The sheet of the cells. */
        private final SpriteSheet sheet;
        /** The commands. */
        private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        /** The texture of the sheet image. */
        private final int page;

        /**
         * Creates the images.
         *
         * @param packed {@code true} to pack the images first, {@code false} to give each its own texture.
         */
        Drawing(boolean packed)
        {
            cache = new ImageCache(new Resources(provider()), backend);
            if (packed)
            {
                final ImageAtlas atlas = cache.pack(List.of(FILLER, CELLS, VARIANT, PROP));
                assertEquals(1, atlas.getPageCount());
            }
            sheet = new SheetGroup(cache).add(SHEET, CELLS, new SheetGrid(4, 4));
            page = sheet.getImage().getTexture();
        }
    }
}
