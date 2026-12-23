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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthLayer} on its edges: a sprite mirrored by its own scale, alone and rotated; an anchor outside
 * the frame of the sprite at the sides of the frame; the scale step with the minimum size; a depth cue of alpha
 * alone and between its distances; a scale or a place a render command cannot hold; a scale step too small to round;
 * a released image among other objects (REQ-DEPTH-002, ADR-0250, ADR-0252).
 *
 * <p>
 * The frame is 320 by 180 pixels and the view 20 meters wide: 16 pixels per meter at the reference depth of 20 m,
 * vanishing point {@code (160, 90)}. The sprite is an image of 16 by 32 pixels with its pivot at its center
 * {@code (8, 16)}. With {@code P'} the projected point, {@code S} the scale of the command, {@code A} the anchor in
 * pixels of the frame, the position written is {@code P' - S * (A - pivot)}.
 * </p>
 */
final class DepthLayerEdgeTest
{
    /** Key of the image: 16 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/pillar.png");
    /** Key of a second image: 16 by 32 pixels. */
    private static final ResourceKey OTHER = new ResourceKey("images/door.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;

    /** The image. */
    private Image image;
    /** The second image. */
    private Image other;
    /** The sprite. */
    private Sprite sprite;
    /** The projection. */
    private Projection projection;
    /** The layer. */
    private DepthLayer layer;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    DepthLayerEdgeTest()
    {
        super();
    }

    /**
     * Loads the images and creates the projection, the layer and the commands.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        provider.put(OTHER, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        other = cache.load(OTHER);
        sprite = new Sprite(image);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        layer = new DepthLayer(projection, 4);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        image.release();
        if (!other.isReleased())
        {
            other.release();
        }
    }

    /**
     * Draws the layer into cleared commands.
     *
     * @return The number of commands written.
     */
    private int render()
    {
        commands.clear();
        layer.render(commands);
        assertEquals(commands.size(), layer.getDrawn());
        return commands.size();
    }

    /**
     * A sprite mirrored by its own scale is mirrored about its pivot, and the anchored point of its picture stays on
     * the projected point. At {@code z = 10} the scale of the depth is {@code 2}; with the anchor at the bottom left
     * of the picture, {@code A - pivot = (-8, 16)}: mirrored, {@code S = (-2, 2)} and the position is
     * {@code (160 - 16, 90 - 32) = (144, 58)}; mirrored a second time by the scale of the object, {@code S = (2, 2)}
     * and the position is {@code (160 + 16, 58)}.
     */
    @Test
    void testSpriteMirroredByItsOwnScale()
    {
        sprite.setScale(-1.0, 1.0);
        final int handle = layer.add(sprite, 0.0, 0.0, 10.0);
        layer.setAnchor(handle, 0.0, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(144.0F, command.getX());
        assertEquals(58.0F, command.getY());

        layer.setScale(handle, -1.0, 1.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(2.0F, command.getScaleX());
        assertEquals(176.0F, command.getX());
        assertEquals(58.0F, command.getY());
    }

    /**
     * A sprite both rotated and mirrored is placed as if it were not rotated: with the pivot at {@code (4, 30)} and
     * the default anchor {@code (8, 32)}, {@code A - pivot = (4, 2)}; at {@code z = 10}, {@code S = (-2, 2)} and the
     * position is {@code (160 + 8, 90 - 4)}; its rotation is written as the sprite gives it.
     */
    @Test
    void testRotatedAndMirrored()
    {
        sprite.setRotation(45.0);
        sprite.setPivot(4.0, 30.0);
        sprite.setScale(-1.0, 1.0);
        layer.add(sprite, 0.0, 0.0, 10.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(45.0F, command.getRotation());
        assertEquals(-2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(168.0F, command.getX());
        assertEquals(86.0F, command.getY());
    }

    /**
     * An anchor outside the picture, three widths to the right of its left edge, draws the picture to the left of
     * the projected point: at {@code z = 20} the picture spans from 48 to 32 pixels left of the point. It is drawn
     * while one of its pixels is in the frame, whether its point is or not: not when its right edge is at {@code 0}
     * (the point at 32 pixels, {@code x = -8}), drawn one pixel further ({@code x = -7.9375}); drawn with its left
     * edge at 319 while its point is beyond the frame, at 367 ({@code x = 12.9375}), and not one pixel further.
     *
     * @param x The world position.
     * @param drawn The number of commands expected.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-8.0, 0", "-7.9375, 1", "0.0, 1", "12.9375, 1", "13.0, 0"
    })
    void testAnchorOutsideThePicture(double x, int drawn)
    {
        final int handle = layer.add(sprite, x, 0.0, 20.0);
        layer.setAnchor(handle, 3.0, 1.0);

        assertEquals(drawn, render());
    }

    /**
     * The minimum size compares the size drawn, after the scale step: at 400 m the scale is {@code 0.05} and the
     * picture 1.6 pixels tall, under a minimum of 2 pixels; rounded up to a step of {@code 0.25} it is 8 pixels
     * tall and drawn, up to a minimum of 8 pixels and not beyond.
     */
    @Test
    void testScaleStepWithMinimumSize()
    {
        layer.add(sprite, 0.0, 0.0, 400.0);
        layer.setMinimumSize(2.0);

        assertEquals(0, render());

        layer.setScaleStep(0.25);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.25F, command.getScaleY());

        layer.setMinimumSize(8.0);

        assertEquals(1, render());

        layer.setMinimumSize(8.5);

        assertEquals(0, render());
    }

    /**
     * A scale step too small for the scale to be counted in steps rounds nothing: the scale stays that of the depth.
     */
    @Test
    void testTinyScaleStep()
    {
        layer.add(sprite, 0.0, 0.0, 10.0);
        layer.setScaleStep(Double.MIN_VALUE);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(90.0F - 32.0F, command.getY());
    }

    /**
     * A depth cue without tint fades the alpha alone and leaves the tint of the sprite as it is written; between its
     * distances the alpha follows the distance linearly: {@code 0.875} a quarter of the way to an alpha of
     * {@code 0.5}, {@code 0.625} at three quarters.
     */
    @Test
    void testDepthCueOfAlphaAlone()
    {
        sprite.setTint(0xFF804020);
        final int handle = layer.add(sprite, 0.0, 0.0, 15.0);
        layer.setDepthCue(10.0, 30.0, CommandBuffer.NO_TINT, 0.5);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFF804020, command.getTint());
        assertEquals(0.875F, command.getAlpha());

        layer.setPosition(handle, 0.0, 0.0, 25.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF804020, command.getTint());
        assertEquals(0.625F, command.getAlpha());
    }

    /**
     * Between its distances, each channel of the tint of a depth cue goes linearly from 255 to its value, rounded to
     * the nearest. A quarter of the way to {@code 0xFF804020}: {@code 255 - 127 * 0.25 = 223.25}, {@code 207.25} and
     * {@code 199.25}, so {@code 0xFFDFCFC7}; at three quarters: {@code 159.75}, {@code 111.75} and {@code 87.75},
     * so {@code 0xFFA07058}.
     */
    @Test
    void testDepthCueBetweenItsDistances()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 15.0);
        layer.setDepthCue(10.0, 30.0, 0xFF804020, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFFDFCFC7, command.getTint());
        assertEquals(1.0F, command.getAlpha());

        layer.setPosition(handle, 0.0, 0.0, 25.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFFA07058, command.getTint());
    }

    /**
     * A scale a render command would store as zero is not drawn, on either axis, even without a minimum size; the
     * smallest scales a {@code float} holds normally are.
     *
     * @param scaleX The horizontal scale of the object.
     * @param scaleY The vertical scale of the object.
     * @param drawn The number of commands expected.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1.0E-50, 1.0, 0", "1.0, 1.0E-50, 0", "-1.0E-50, 1.0, 0", "1.0E-30, 1.0E-30, 1", "1.0E39, 1.0, 0",
        "1.0, 1.0E39, 0", "1.0, -1.0E39, 0"
    })
    void testScaleOutsideTheFloatRange(double scaleX, double scaleY, int drawn)
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 20.0);
        layer.setAnchor(handle, 0.5, 0.5);
        layer.setMinimumSize(0.0);
        layer.setScale(handle, scaleX, scaleY);

        assertEquals(drawn, render());
    }

    /**
     * A place a render command would store as infinite is not drawn. A picture {@code 1e38} times its size is drawn
     * while its pivot is in the frame, anchored by its center; anchored at three quarters of its width or of its
     * height, it still covers the frame but its pivot is {@code 4e38} or {@code 8e38} pixels away, beyond what a
     * {@code float} holds, and it is not.
     */
    @Test
    void testPlaceOutsideTheFloatRange()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 20.0);
        layer.setAnchor(handle, 0.5, 0.5);
        layer.setScale(handle, 1.0E38, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(1.0E38F, command.getScaleX());
        assertEquals(160.0F, command.getX());

        layer.setAnchor(handle, 0.75, 0.5);

        assertEquals(0, render());

        layer.setAnchor(handle, 0.5, 0.5);
        layer.setScale(handle, 1.0, 1.0E38);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(90.0F, command.getY());

        layer.setAnchor(handle, 0.5, 0.75);

        assertEquals(0, render());
    }

    /**
     * A released image stops the rendering at its object: the objects farther than it are written and counted, the
     * nearer ones are not.
     */
    @Test
    void testReleasedImageAmongObjects()
    {
        layer.add(sprite, -1.0, 0.0, 30.0);
        layer.add(new Sprite(other), 0.0, 0.0, 20.0);
        layer.add(sprite, 1.0, 0.0, 10.0);

        assertEquals(3, render());

        other.release();
        commands.clear();

        assertThrows(IllegalStateException.class, () -> layer.render(commands));
        assertEquals(1, commands.size());
        assertEquals(1, layer.getDrawn());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(20.0F / 30.0F, command.getScaleX());
    }
}
