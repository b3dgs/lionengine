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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * A frame sheet whose frames are trimmed draws the same picture as the grid sheet of the untrimmed frames: each frame
 * at its offset under the pivot of the full frame, scaled, rotated and flipped about it, packed or not (ADR-0237,
 * REQ-ATLAS-003).
 *
 * <p>
 * The pictures are composed from the recorded entries as a backend draws them: each pixel center of the logical frame
 * is mapped back into the source rectangle of each entry, in presentation order, and takes its texel unless the texel
 * is transparent.
 * </p>
 */
final class FrameSheetDrawingTest
{
    /** Key of a tall image packed first, so the frames are away from the corner of the page. */
    private static final ResourceKey FILLER = new ResourceKey("sprites/filler.png");
    /** Key of the untrimmed image: 4 frames of 8 by 6 pixels in a row. */
    static final ResourceKey FULL = new ResourceKey("sprites/full.png");
    /** Key of the trimmed image: the visible part of each frame, elsewhere opaque magenta. */
    static final ResourceKey TRIMMED = new ResourceKey("sprites/trimmed.png");
    /** Id of the grid sheet. */
    private static final ResourceKey GRID = new ResourceKey("sheets/grid");
    /** Id of the frame sheet. */
    private static final ResourceKey FRAMES = new ResourceKey("sheets/frames");
    /** Width of a frame. */
    static final int FRAME_WIDTH = 8;
    /** Height of a frame. */
    static final int FRAME_HEIGHT = 6;
    /** Width of the trimmed image. */
    static final int TRIMMED_WIDTH = 10;
    /** Height of the trimmed image. */
    static final int TRIMMED_HEIGHT = 12;
    /** Index of the empty frame. */
    static final int EMPTY = 3;
    /** Pixels outside the frames of the trimmed image, that a drawing must never read. */
    private static final int OUTSIDE = 0xFFFF00FF;
    /**
     * Visible part of each frame: left, top, width, height in the frame, then left and top in the trimmed image; the
     * last frame is empty.
     */
    static final int[][] VISIBLE =
    {
        {
            1, 2, 5, 3, 1, 7
        },
        {
            0, 0, 8, 6, 0, 0
        },
        {
            3, 1, 2, 4, 7, 7
        },
        {
            0, 0, 0, 0, 0, 0
        }
    };
    /** Width of the picture. */
    static final int WIDTH = 96;
    /** Height of the picture. */
    static final int HEIGHT = 64;
    /** Horizontal position of the drawings, away from the pixel edges. */
    static final double X = 47.37;
    /** Vertical position of the drawings, away from the pixel edges. */
    static final double Y = 31.61;
    /** Transforms drawn: scale x, scale y, rotation in degrees. */
    static final double[][] TRANSFORMS =
    {
        {
            1.0, 1.0, 0.0
        },
        {
            3.0, 2.0, 0.0
        },
        {
            -2.5, 2.5, 0.0
        },
        {
            1.5, -2.0, 30.0
        },
        {
            -3.0, -3.0, 117.0
        }
    };
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Frames of the allocation measurement. */
    private static final int ROUNDS = 1000;

    /**
     * Returns the color of a visible pixel of a frame, different for each pixel of each frame.
     *
     * @param frame The frame.
     * @param x The horizontal position in the frame.
     * @param y The vertical position in the frame.
     * @return The color, opaque.
     */
    private static int color(int frame, int x, int y)
    {
        return 0xFF000000 | (frame + 1) << 16 | x << 8 | y;
    }

    /**
     * Returns the untrimmed image: each frame in its cell, transparent around its visible part.
     *
     * @return The pixels.
     */
    private static int[] fullPixels()
    {
        final int width = FRAME_WIDTH * VISIBLE.length;
        final int[] pixels = new int[width * FRAME_HEIGHT];
        for (int frame = 0; frame < VISIBLE.length; frame++)
        {
            final int[] visible = VISIBLE[frame];
            for (int y = visible[1]; y < visible[1] + visible[3]; y++)
            {
                for (int x = visible[0]; x < visible[0] + visible[2]; x++)
                {
                    pixels[y * width + frame * FRAME_WIDTH + x] = color(frame, x, y);
                }
            }
        }
        return pixels;
    }

    /**
     * Returns the trimmed image: the visible part of each frame at its place, opaque magenta elsewhere.
     *
     * @return The pixels.
     */
    static int[] trimmedPixels()
    {
        final int[] pixels = new int[TRIMMED_WIDTH * TRIMMED_HEIGHT];
        Arrays.fill(pixels, OUTSIDE);
        for (int frame = 0; frame < VISIBLE.length; frame++)
        {
            final int[] visible = VISIBLE[frame];
            for (int y = 0; y < visible[3]; y++)
            {
                for (int x = 0; x < visible[2]; x++)
                {
                    pixels[(visible[5] + y) * TRIMMED_WIDTH + visible[4] + x] = color(frame,
                                                                                    visible[0] + x,
                                                                                    visible[1] + y);
                }
            }
        }
        return pixels;
    }

    /**
     * Returns the frames of the trimmed image.
     *
     * @return The frames.
     */
    private static SheetFrames frames()
    {
        final SheetFrame[] frames = new SheetFrame[VISIBLE.length];
        for (int i = 0; i < frames.length; i++)
        {
            final int[] visible = VISIBLE[i];
            frames[i] = new SheetFrame(visible[4], visible[5], visible[2], visible[3], visible[0], visible[1]);
        }
        return new SheetFrames(FRAME_WIDTH, FRAME_HEIGHT, List.of(frames));
    }

    /**
     * Returns a provider of the test images.
     *
     * @return The provider.
     */
    static FakeResourceProvider provider()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int[] filler = new int[3 * 20];
        Arrays.fill(filler, OUTSIDE);
        provider.put(FILLER, PngWriter.rgba(3, 20, filler).write());
        provider.put(FULL, PngWriter.rgba(FRAME_WIDTH * VISIBLE.length, FRAME_HEIGHT, fullPixels()).write());
        provider.put(TRIMMED, PngWriter.rgba(TRIMMED_WIDTH, TRIMMED_HEIGHT, trimmedPixels()).write());
        return provider;
    }

    /**
     * Composes the picture of the entries of a buffer, in presentation order: each pixel center takes the texel the
     * entry maps on it, unless the texel is transparent. The inverse of the composition of an entry: scale, then
     * rotation counter-clockwise on screen (Y down), then translation, about the pivot.
     *
     * @param backend The texture store.
     * @param commands The commands.
     * @return The picture, row by row, {@code 0} where nothing is drawn.
     */
    static int[] picture(RecordingBackend backend, CommandBuffer commands)
    {
        final int[] picture = new int[WIDTH * HEIGHT];
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            final int texture = command.getTexture();
            final int[] texels = backend.getPixels(texture);
            final int stride = backend.getTextureWidth(texture);
            final double radians = Math.toRadians(command.getRotation());
            final double cos = Math.cos(radians);
            final double sin = Math.sin(radians);
            for (int y = 0; y < HEIGHT; y++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    final double dx = x + 0.5 - command.getX();
                    final double dy = y + 0.5 - command.getY();
                    final double u = command.getPivotX() + (cos * dx - sin * dy) / command.getScaleX();
                    final double v = command.getPivotY() + (sin * dx + cos * dy) / command.getScaleY();
                    final int texel = texel(command, texels, stride, u, v);
                    if (texel >>> 24 != 0)
                    {
                        picture[y * WIDTH + x] = texel;
                    }
                }
            }
        }
        return picture;
    }

    /**
     * Returns the texel of a point of the source rectangle of an entry.
     *
     * @param command The entry.
     * @param texels The pixels of its texture.
     * @param stride The width of its texture.
     * @param u The horizontal position in the source rectangle.
     * @param v The vertical position in the source rectangle.
     * @return The texel, {@code 0} outside the rectangle.
     */
    private static int texel(RenderCommand command, int[] texels, int stride, double u, double v)
    {
        final int texel;
        final boolean inside = u >= 0.0
                               && v >= 0.0
                               && u < command.getSourceWidth()
                               && v < command.getSourceHeight();
        if (inside)
        {
            final int column = command.getSourceX() + (int) Math.floor(u);
            final int row = command.getSourceY() + (int) Math.floor(v);
            texel = texels[row * stride + column];
        }
        else
        {
            texel = 0;
        }
        return texel;
    }

    /**
     * Returns the number of pixels drawn in a picture.
     *
     * @param picture The picture.
     * @return The pixels that are not {@code 0}.
     */
    static int drawn(int[] picture)
    {
        int count = 0;
        for (final int pixel : picture)
        {
            if (pixel != 0)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Draws a frame of a sheet with a sprite, under a transform.
     *
     * @param drawing The drawing.
     * @param sheet The sheet.
     * @param frame The frame.
     * @param transform The scale x, scale y and rotation.
     * @return The picture.
     */
    private static int[] sprite(Drawing drawing, SpriteSheet sheet, int frame, double[] transform)
    {
        drawing.commands.clear();
        final Sprite sprite = new Sprite(sheet);
        sprite.setFrame(frame);
        sprite.setScale(transform[0], transform[1]);
        sprite.setRotation(transform[2]);
        sprite.render(drawing.commands, X, Y);
        return picture(drawing.backend, drawing.commands);
    }

    /**
     * Each trimmed frame of a sprite draws the picture of its untrimmed frame, under every transform, with the pivot
     * at the center of the frame.
     */
    @Test
    void testSprite()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        for (int frame = 0; frame < EMPTY; frame++)
        {
            for (final double[] transform : TRANSFORMS)
            {
                final int[] expected = sprite(drawing, drawing.grid, frame, transform);
                final int[] actual = sprite(drawing, drawing.frames, frame, transform);

                assertTrue(drawn(expected) > 0);
                final String message = "Frame " + frame + " " + Arrays.toString(transform);
                assertArrayEquals(expected, actual, message);
            }
        }
    }

    /**
     * The trimmed frames keep the picture with a pivot outside the center, of the sheet then of the sprite.
     */
    @Test
    void testPivot()
    {
        final Drawing drawing = new Drawing(false, 1.0, 5.5);
        assertEquals(1.0, drawing.frames.getPivotX());
        for (final double[] transform : TRANSFORMS)
        {
            assertArrayEquals(sprite(drawing, drawing.grid, 0, transform),
                              sprite(drawing, drawing.frames, 0, transform));
            assertArrayEquals(sprite(drawing, drawing.grid, 2, transform),
                              sprite(drawing, drawing.frames, 2, transform));
        }

        final int[][] pictures = new int[2][];
        int i = 0;
        for (final SpriteSheet sheet : List.of(drawing.grid, drawing.frames))
        {
            drawing.commands.clear();
            final Sprite sprite = new Sprite(sheet);
            sprite.setFrame(2);
            sprite.setPivot(-3.0, 9.0);
            sprite.setScale(-2.0, 1.5);
            sprite.setRotation(45.0);
            sprite.render(drawing.commands, X, Y);
            pictures[i] = picture(drawing.backend, drawing.commands);
            i++;
        }
        assertTrue(drawn(pictures[0]) > 0);
        assertArrayEquals(pictures[0], pictures[1]);
    }

    /**
     * An entry reads only the rectangle of its frame, and its pivot is the pivot of the frame less the offset.
     */
    @Test
    void testEntry()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final Sprite sprite = new Sprite(drawing.frames);
        sprite.setFrame(2);
        sprite.render(drawing.commands, X, Y);

        assertEquals(1, drawing.commands.size());
        final RenderCommand command = new RenderCommand();
        drawing.commands.readEntry(0, command);
        assertEquals(7, command.getSourceX());
        assertEquals(7, command.getSourceY());
        assertEquals(2, command.getSourceWidth());
        assertEquals(4, command.getSourceHeight());
        assertEquals(1.0f, command.getPivotX());
        assertEquals(2.0f, command.getPivotY());
        assertEquals(FRAME_WIDTH, sprite.getWidth());
        assertEquals(FRAME_HEIGHT, sprite.getHeight());
        assertEquals(VISIBLE.length, sprite.getFrameCount());
    }

    /**
     * An animated sprite plays the trimmed frames as the untrimmed ones.
     */
    @Test
    void testAnimatedSprite()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final AnimatedSprite grid = new AnimatedSprite(drawing.grid);
        final AnimatedSprite trimmed = new AnimatedSprite(drawing.frames);
        final Animation animation = new Animation(new int[]
        {
            2, 0, 1, 0
        }, 0.1, AnimationLoop.LOOP);
        for (final AnimatedSprite animated : List.of(grid, trimmed))
        {
            animated.play(animation);
            animated.getSprite().setScale(-2.0, 2.0);
            animated.getSprite().setRotation(-60.0);
        }
        for (int step = 0; step < 6; step++)
        {
            drawing.commands.clear();
            grid.render(drawing.commands, X, Y);
            final int[] expected = picture(drawing.backend, drawing.commands);
            drawing.commands.clear();
            trimmed.render(drawing.commands, X, Y);

            assertTrue(drawn(expected) > 0);
            assertArrayEquals(expected, picture(drawing.backend, drawing.commands));
            grid.update(0.1);
            trimmed.update(0.1);
        }
    }

    /**
     * The particles of the trimmed frames draw the picture of the untrimmed ones, scaled from the frame size.
     */
    @Test
    void testParticles()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final ParticleDefinition definition = new ParticleDefinitionBuilder().direction(0.0, 360.0)
                                                                             .speed(new ParticleRange(1.0, 3.0))
                                                                             .life(ParticleRange.of(1.0))
                                                                             .size(ParticleRange.of(1.0),
                                                                                   ParticleRange.of(2.0))
                                                                             .rotation(new ParticleRange(0.0, 90.0),
                                                                                       ParticleRange.of(45.0))
                                                                             .frames(0, 2, ParticleFrames.LIFE)
                                                                             .build();
        try (ParticleEmitter grid = new ParticleEmitter(definition, 4, new RandomSource(11L), drawing.grid);
             ParticleEmitter trimmed = new ParticleEmitter(definition, 4, new RandomSource(11L), drawing.frames))
        {
            grid.burst(4);
            trimmed.burst(4);
            for (int step = 0; step < 4; step++)
            {
                drawing.commands.clear();
                grid.render(drawing.commands, 8.0, X, Y, 1.0);
                final int[] expected = picture(drawing.backend, drawing.commands);
                drawing.commands.clear();
                trimmed.render(drawing.commands, 8.0, X, Y, 1.0);

                assertEquals(4, drawing.commands.size());
                assertTrue(drawn(expected) > 0);
                assertArrayEquals(expected, picture(drawing.backend, drawing.commands));
                grid.update(0.3);
                trimmed.update(0.3);
            }
        }
    }

    /**
     * The frames of a packed frame sheet are read from the page, with the same picture.
     */
    @Test
    void testPacked()
    {
        final Drawing plain = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final Drawing packed = new Drawing(true, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        assertNotEquals(0, packed.frames.getImage().getTextureX() + packed.frames.getImage().getTextureY());
        final RenderCommand command = new RenderCommand();
        for (int frame = 0; frame < EMPTY; frame++)
        {
            for (final double[] transform : TRANSFORMS)
            {
                final int[] expected = sprite(plain, plain.grid, frame, transform);
                final int[] actual = sprite(packed, packed.frames, frame, transform);

                packed.commands.readEntry(0, command);
                assertEquals(packed.frames.getImage().getTexture(), command.getTexture());
                assertArrayEquals(expected, actual);
            }
        }
        assertEquals(plain.frames.getCellX(1) + packed.frames.getImage().getTextureX(), packed.frames.getCellX(1));
        assertEquals(plain.frames.getCellY(1) + packed.frames.getImage().getTextureY(), packed.frames.getCellY(1));
    }

    /**
     * An empty frame adds no entry for a sprite, an animated sprite or a particle, but a released image is still
     * refused.
     */
    @Test
    void testEmptyFrame()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final Sprite sprite = new Sprite(drawing.frames);
        sprite.setFrame(EMPTY);
        sprite.render(drawing.commands, X, Y);
        final AnimatedSprite animated = new AnimatedSprite(drawing.frames);
        animated.play(new Animation(new int[]
        {
            EMPTY, 1
        }, 0.1, AnimationLoop.ONCE));
        animated.render(drawing.commands, X, Y);

        assertEquals(0, drawing.commands.size());

        animated.update(0.1);
        animated.render(drawing.commands, X, Y);

        assertEquals(1, drawing.commands.size());

        final ParticleDefinition definition = new ParticleDefinitionBuilder().life(ParticleRange.of(1.0))
                                                                             .frames(EMPTY, EMPTY, ParticleFrames.LIFE)
                                                                             .build();
        drawing.commands.clear();
        try (ParticleEmitter emitter = new ParticleEmitter(definition, 2, new RandomSource(3L), drawing.frames))
        {
            emitter.burst(2);
            emitter.render(drawing.commands, 8.0, X, Y, 1.0);

            assertEquals(2, emitter.getCount());
            assertEquals(0, drawing.commands.size());
        }

        drawing.group.release();
        final CommandBuffer commands = drawing.commands;
        assertThrows(IllegalStateException.class, () -> sprite.render(commands, X, Y));
        assertEquals(0, commands.size());
    }

    /**
     * Drawing the frames of a frame sheet, frame after frame, allocates nothing in the steady state (ADR-0019).
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final Drawing drawing = new Drawing(false, FRAME_WIDTH / 2.0, FRAME_HEIGHT / 2.0);
        final Sprite sprite = new Sprite(drawing.frames);
        final long[] checksum = new long[1];

        final long allocated = AllocationMeasure.steadyState(() -> checksum[0] = rounds(sprite, drawing.commands),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(checksum[0] > 0L);
        assertFalse(drawing.frames.isGrid());
    }

    /**
     * Shows and draws each frame of a sprite, many times.
     *
     * @param sprite The sprite.
     * @param commands The command buffer.
     * @return A checksum of what was drawn.
     */
    private static long rounds(Sprite sprite, CommandBuffer commands)
    {
        long checksum = 0L;
        final RenderCommand command = new RenderCommand();
        for (int round = 0; round < ROUNDS; round++)
        {
            commands.clear();
            sprite.setFrame(round % sprite.getFrameCount());
            sprite.render(commands, X, Y);
            for (int entry = 0; entry < commands.size(); entry++)
            {
                commands.readEntry(entry, command);
                checksum += command.getSourceWidth() + (long) command.getPivotX();
            }
        }
        return checksum;
    }

    /**
     * The images, the grid sheet of the untrimmed frames and the frame sheet of the trimmed ones, and the commands.
     */
    private static final class Drawing
    {
        /** The texture store. */
        private final RecordingBackend backend = new RecordingBackend();
        /** The group of the sheets. */
        private final SheetGroup group;
        /** The grid sheet of the untrimmed frames. */
        private final SpriteSheet grid;
        /** The frame sheet of the trimmed frames. */
        private final SpriteSheet frames;
        /** The commands. */
        private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);

        /**
         * Creates the sheets.
         *
         * @param packed {@code true} to pack the images first.
         * @param pivotX The horizontal pivot of both sheets.
         * @param pivotY The vertical pivot of both sheets.
         */
        Drawing(boolean packed, double pivotX, double pivotY)
        {
            final ImageCache cache = new ImageCache(new Resources(provider()), backend);
            if (packed)
            {
                cache.pack(List.of(FILLER, TRIMMED));
            }
            group = new SheetGroup(cache);
            grid = group.add(GRID, FULL, new SheetGrid(FRAME_WIDTH, FRAME_HEIGHT), pivotX, pivotY);
            frames = group.add(FRAMES, TRIMMED, frames(), pivotX, pivotY);
        }
    }
}
