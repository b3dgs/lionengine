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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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
 * Tests of {@link DepthLayer}: the command written for an object (its place from the anchor, its scale, its tint, its
 * alpha, its layer), the draw order and its ties, each case of an object that is not drawn at its boundary, the
 * handles, the growth, the scale step, the depth cue and the refusals (REQ-DEPTH-002, ADR-0250, ADR-0252).
 *
 * <p>
 * The frame is 320 by 180 pixels and the view 20 meters wide: 16 pixels per meter at the reference depth of 20 m,
 * near limit 1.25 m, far limit 1280 m, vanishing point {@code (160, 90)}. The sprite is an image of 16 by 32 pixels
 * with its pivot at its center {@code (8, 16)}: with the default anchor, its bottom center, the pivot is drawn
 * {@code 16 * scale} pixels above the projected point.
 * </p>
 */
final class DepthLayerTest
{
    /** Key of the image: 16 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/pillar.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Tolerance of a value written as a {@code float}. */
    private static final float TOLERANCE = 1.0E-4F;

    /** The image. */
    private Image image;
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
    DepthLayerTest()
    {
        super();
    }

    /**
     * Loads the image and creates the projection, the layer and the commands.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        sprite = new Sprite(image);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        layer = new DepthLayer(projection, 4);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        if (!image.isReleased())
        {
            image.release();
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
     * Returns the X positions of the commands, in order.
     *
     * @return The positions, rounded, as text.
     */
    private String xs()
    {
        final StringBuilder text = new StringBuilder();
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            text.append(Math.round(command.getX())).append(' ');
        }
        return text.toString().trim();
    }

    /**
     * The scene of the feature page: a pillar at the reference depth has its authored size and stands on its
     * projected point; one at half that distance is twice as large; the far one is written first.
     */
    @Test
    void testPlaceAndScale()
    {
        projection.setCamera(0.0, 1.5, 0.0);
        layer.add(sprite, 3.0, 0.0, 10.0);
        layer.add(sprite, -3.0, 0.0, 20.0);

        assertEquals(2, render());

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(112.0F, command.getX());
        assertEquals(114.0F - 16.0F, command.getY());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(1.0F, command.getScaleY());
        commands.readEntry(1, command);
        assertEquals(256.0F, command.getX());
        assertEquals(138.0F - 32.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(8.0F, command.getPivotX());
        assertEquals(16.0F, command.getPivotY());
        assertEquals(16, command.getSourceWidth());
        assertEquals(32, command.getSourceHeight());
        assertEquals(image.getTexture(), command.getTexture());
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        assertEquals(1.0F, command.getAlpha());
        assertEquals(0, command.getLayer());
        assertEquals(2, layer.size());
        assertSame(projection, layer.getProjection());
    }

    /**
     * The anchor is the point of the frame drawn at the projected point: the center, a corner, a point outside the
     * frame.
     *
     * @param anchorX The horizontal anchor.
     * @param anchorY The vertical anchor.
     * @param x The expected horizontal position of the pivot.
     * @param y The expected vertical position of the pivot.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.5, 1.0, 160.0, 58.0", "0.5, 0.5, 160.0, 90.0", "0.5, 0.0, 160.0, 122.0", "0.0, 0.0, 176.0, 122.0",
        "1.0, 1.0, 144.0, 58.0", "2.0, -1.0, 112.0, 186.0"
    })
    void testAnchor(double anchorX, double anchorY, float x, float y)
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 10.0);
        layer.setAnchor(handle, anchorX, anchorY);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(x, command.getX());
        assertEquals(y, command.getY());
        assertEquals(anchorX, layer.getAnchorX(handle));
        assertEquals(anchorY, layer.getAnchorY(handle));
    }

    /**
     * The scale of the object and the scale of the sprite multiply the scale of the depth, and the anchor stays on
     * the projected point; a negative scale mirrors about the pivot and keeps the anchored point of the picture there.
     */
    @Test
    void testScales()
    {
        final Sprite other = new Sprite(image);
        other.setScale(0.5, 3.0);
        final int handle = layer.add(other, 0.0, 0.0, 10.0);
        layer.setScale(handle, 4.0, 0.5);
        layer.setAnchor(handle, 0.0, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.5F * 4.0F * 2.0F, command.getScaleX());
        assertEquals(3.0F * 0.5F * 2.0F, command.getScaleY());
        assertEquals(160.0F + 4.0F * 8.0F, command.getX());
        assertEquals(90.0F - 3.0F * 16.0F, command.getY());
        assertEquals(4.0, layer.getScaleX(handle));
        assertEquals(0.5, layer.getScaleY(handle));

        layer.setScale(handle, -4.0, 0.5);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(-4.0F, command.getScaleX());
        assertEquals(160.0F - 4.0F * 8.0F, command.getX());
        assertEquals(90.0F - 3.0F * 16.0F, command.getY());
    }

    /**
     * A rotated sprite is placed as if it were not rotated, and turns about its own pivot: its rotation and its pivot
     * are written as the sprite gives them.
     */
    @Test
    void testRotatedSprite()
    {
        sprite.setRotation(90.0);
        sprite.setPivot(4.0, 30.0);
        layer.add(sprite, 0.0, 0.0, 10.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(90.0F, command.getRotation());
        assertEquals(4.0F, command.getPivotX());
        assertEquals(30.0F, command.getPivotY());
        assertEquals(160.0F - 2.0F * (8.0F - 4.0F), command.getX());
        assertEquals(90.0F - 2.0F * (32.0F - 30.0F), command.getY());
    }

    /**
     * The sprite is read when the layer is drawn: a change of the sprite after the object was added shows, the
     * sprite of an object can be replaced, and two objects sharing a sprite are both drawn from it.
     */
    @Test
    void testSpriteReadAtRendering()
    {
        final int first = layer.add(sprite, -1.0, 0.0, 10.0);
        final int second = layer.add(sprite, 1.0, 0.0, 10.0);
        sprite.setScale(2.0, 2.0);
        sprite.setAlpha(0.5);
        sprite.setLayer(9);

        assertEquals(2, render());
        assertEquals("128 192", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(4.0F, command.getScaleX());
        commands.readEntry(1, command);
        assertEquals(4.0F, command.getScaleX());
        assertEquals(0.5F, command.getAlpha());
        assertEquals(0, command.getLayer());
        assertEquals(2.0, sprite.getScaleX());
        assertEquals(9, sprite.getLayer());

        final Sprite other = new Sprite(image);
        layer.setSprite(second, other);

        assertEquals(2, render());
        commands.readEntry(0, command);
        assertEquals(4.0F, command.getScaleX());
        commands.readEntry(1, command);
        assertEquals(2.0F, command.getScaleX());
        assertSame(sprite, layer.getSprite(first));
        assertSame(other, layer.getSprite(second));
    }

    /**
     * The tint and the alpha of the object multiply those of the sprite, and the commands take the layer of the depth
     * layer.
     */
    @Test
    void testTintAlphaLayer()
    {
        sprite.setTint(0xFF808080);
        sprite.setAlpha(0.5);
        final int handle = layer.add(sprite, 0.0, 0.0, 20.0);
        layer.setTint(handle, 0x80FF8040);
        layer.setAlpha(handle, 0.25);
        layer.setLayer(7);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0x80804020, command.getTint());
        assertEquals(0.125F, command.getAlpha());
        assertEquals(7, command.getLayer());
        assertEquals(0x80FF8040, layer.getTint(handle));
        assertEquals(0.25, layer.getAlpha(handle));
        assertEquals(7, layer.getLayer());

        layer.setTint(handle, CommandBuffer.NO_TINT);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF808080, command.getTint());
    }

    /**
     * The objects are written from the farthest to the nearest, those at the same depth in order of addition; a
     * change of depth moves an object in the order, whatever the camera does.
     */
    @Test
    void testOrder()
    {
        final int a = layer.add(sprite, -4.0, 0.0, 20.0);
        layer.add(sprite, -2.0, 0.0, 40.0);
        layer.add(sprite, 0.0, 0.0, 20.0);
        layer.add(sprite, 2.0, 0.0, 30.0);
        layer.add(sprite, 4.0, 0.0, 20.0);

        assertEquals(5, render());
        assertEquals("144 181 96 160 224", xs());

        projection.setCamera(0.0, 0.0, -20.0);

        assertEquals(5, render());
        assertEquals("149 173 128 160 192", xs());

        projection.setCamera(0.0, 0.0, 0.0);
        layer.setPosition(a, -4.0, 0.0, 50.0);

        assertEquals(5, render());
        assertEquals("134 144 181 160 224", xs());

        layer.setPosition(a, -4.0, 0.0, 20.0);

        assertEquals(5, render());
        assertEquals("144 181 96 160 224", xs());
        assertEquals(-4.0, layer.getX(a));
        assertEquals(0.0, layer.getY(a));
        assertEquals(20.0, layer.getZ(a));
    }

    /**
     * An object is drawn beyond the near limit and up to the far limit included, and not on either side.
     */
    @Test
    void testLimits()
    {
        layer.setMinimumSize(0.0);
        final int handle = layer.add(sprite, 0.0, 0.0, 1.25);

        assertEquals(0, render());

        layer.setPosition(handle, 0.0, 0.0, Math.nextUp(1.25));

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(16.0F, command.getScaleX(), TOLERANCE);

        layer.setPosition(handle, 0.0, 0.0, 1280.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0.015625F, command.getScaleX());

        layer.setPosition(handle, 0.0, 0.0, Math.nextUp(1280.0));

        assertEquals(0, render());

        layer.setPosition(handle, 0.0, 0.0, -5.0);

        assertEquals(0, render());

        projection.setCamera(0.0, 0.0, -30.0);

        assertEquals(1, render());
    }

    /**
     * A hidden object is not drawn and keeps everything else; an object or a sprite of scale zero is not drawn.
     */
    @Test
    void testHiddenAndFlat()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 20.0);
        layer.add(sprite, 1.0, 0.0, 20.0);

        assertTrue(layer.isVisible(handle));

        layer.setVisible(handle, false);

        assertFalse(layer.isVisible(handle));
        assertEquals(1, render());
        assertEquals("176", xs());
        assertEquals(2, layer.size());

        layer.setVisible(handle, true);
        layer.setScale(handle, 0.0, 1.0);

        assertEquals(1, render());

        layer.setScale(handle, 1.0, 0.0);

        assertEquals(1, render());

        layer.setScale(handle, 1.0, 1.0);
        sprite.setScale(0.0, 1.0);

        assertEquals(0, render());
    }

    /**
     * An object whose larger drawn side is under the minimum size is not drawn: at the default of half a pixel, the
     * sprite of 32 pixels is still drawn at the far limit, where it is exactly half a pixel tall; at a minimum of one
     * pixel it is drawn up to 640 m.
     */
    @Test
    void testMinimumSize()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 1280.0);

        assertEquals(DepthLayer.DEFAULT_MINIMUM_SIZE, layer.getMinimumSize());
        assertEquals(1, render());

        layer.setScale(handle, 1.0, 0.99);

        assertEquals(0, render());

        layer.setScale(handle, 1.0, 1.0);
        layer.setMinimumSize(1.0);
        layer.setPosition(handle, 0.0, 0.0, 640.0);

        assertEquals(1.0, layer.getMinimumSize());
        assertEquals(1, render());

        layer.setPosition(handle, 0.0, 0.0, 641.0);

        assertEquals(0, render());

        layer.setScale(handle, 5.0, 0.1);

        assertEquals(1, render());
    }

    /**
     * An object whose scaled frame lies entirely outside the frame of the projection is not drawn, and is drawn as
     * soon as one pixel column or row of it reaches in, on each of the four sides.
     *
     * @param x The horizontal world position.
     * @param y The vertical world position.
     * @param drawn The expected number of commands.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-10.5, 0.0, 0", "-10.4375, 0.0, 1", "10.5, 0.0, 0", "10.4375, 0.0, 1", "0.0, 5.625, 0", "0.0, 5.5625, 1",
        "0.0, -7.625, 0", "0.0, -7.5625, 1", "0.0, 0.0, 1", "-10.5, 5.625, 0", "500.0, 0.0, 0", "0.0, -900.0, 0"
    })
    void testOutsideTheFrame(double x, double y, int drawn)
    {
        layer.add(sprite, x, y, 20.0);

        assertEquals(drawn, render());
    }

    /**
     * A mirrored object is bounded by its mirrored frame: with its anchor on the left edge of its frame, it is drawn
     * to the right of its point, and to the left of it once mirrored.
     */
    @Test
    void testOutsideTheFrameMirrored()
    {
        final int handle = layer.add(sprite, -10.0625, 0.0, 20.0);
        layer.setAnchor(handle, 0.0, 1.0);

        assertEquals(1, render());

        layer.setPosition(handle, -11.0, 0.0, 20.0);

        assertEquals(0, render());

        layer.setPosition(handle, 10.9375, 0.0, 20.0);

        assertEquals(0, render());

        layer.setScale(handle, -1.0, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(335.0F - 8.0F, command.getX());

        layer.setPosition(handle, 11.0, 0.0, 20.0);

        assertEquals(0, render());

        layer.setPosition(handle, -10.0, 0.0, 20.0);

        assertEquals(0, render());

        layer.setPosition(handle, -9.9375, 0.0, 20.0);

        assertEquals(1, render());
    }

    /**
     * A rotated sprite is bounded by the circle about its pivot through its farthest corner, here of radius
     * {@code sqrt(8 * 8 + 16 * 16)}, about 17.9 pixels: it is still drawn where its frame, not rotated, would be
     * outside, and not once the circle is outside.
     */
    @Test
    void testOutsideTheFrameRotated()
    {
        final int handle = layer.add(sprite, -10.75, 0.0, 20.0);
        layer.setAnchor(handle, 0.5, 0.5);

        assertEquals(0, render());

        sprite.setRotation(45.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-12.0F, command.getX());

        layer.setPosition(handle, -11.125, 0.0, 20.0);

        assertEquals(0, render());

        layer.setPosition(handle, 0.0, 6.6875, 20.0);

        assertEquals(1, render());

        layer.setPosition(handle, 0.0, 6.75, 20.0);

        assertEquals(0, render());
    }

    /**
     * Handles are plain numbers from {@code 0}; a removed handle is given again by the next addition, and the object
     * that takes it is new: default values, drawn after the objects already at its depth.
     */
    @Test
    void testHandles()
    {
        assertEquals(0, layer.add(sprite, -2.0, 0.0, 20.0));
        assertEquals(1, layer.add(sprite, 0.0, 0.0, 20.0));
        assertEquals(2, layer.add(sprite, 2.0, 0.0, 20.0));
        layer.setScale(1, 3.0, 3.0);
        layer.setVisible(1, false);
        layer.setAlpha(1, 0.5);
        layer.setTint(1, 0xFF000000);
        layer.setAnchor(1, 0.0, 0.0);

        layer.remove(1);

        assertEquals(2, layer.size());
        assertEquals(2, render());
        assertEquals("128 192", xs());

        assertEquals(1, layer.add(sprite, 0.0, 0.0, 20.0));
        assertEquals(1.0, layer.getScaleX(1));
        assertEquals(1.0, layer.getScaleY(1));
        assertTrue(layer.isVisible(1));
        assertEquals(1.0, layer.getAlpha(1));
        assertEquals(CommandBuffer.NO_TINT, layer.getTint(1));
        assertEquals(DepthLayer.DEFAULT_ANCHOR_X, layer.getAnchorX(1));
        assertEquals(DepthLayer.DEFAULT_ANCHOR_Y, layer.getAnchorY(1));
        assertEquals(3, render());
        assertEquals("128 192 160", xs());
        assertEquals(3, layer.add(sprite, 4.0, 0.0, 20.0));
    }

    /**
     * A handle that is not that of an object is refused by every method that takes one: never given, negative,
     * removed, or of a cleared layer.
     *
     * @param handle The refused handle, once the handle {@code 1} is removed.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1, 3, 4, Integer.MAX_VALUE, Integer.MIN_VALUE
    })
    void testHandleRefused(int handle)
    {
        layer.add(sprite, 0.0, 0.0, 20.0);
        layer.add(sprite, 0.0, 0.0, 20.0);
        layer.add(sprite, 0.0, 0.0, 20.0);
        layer.remove(1);

        assertThrows(IllegalArgumentException.class, () -> layer.remove(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setPosition(handle, 0.0, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.getX(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.getY(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.getZ(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setSprite(handle, sprite));
        assertThrows(IllegalArgumentException.class, () -> layer.getSprite(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(handle, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.getScaleX(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.getScaleY(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setAnchor(handle, 0.5, 0.5));
        assertThrows(IllegalArgumentException.class, () -> layer.getAnchorX(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.getAnchorY(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setTint(handle, 0));
        assertThrows(IllegalArgumentException.class, () -> layer.getTint(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setAlpha(handle, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.getAlpha(handle));
        assertThrows(IllegalArgumentException.class, () -> layer.setVisible(handle, false));
        assertThrows(IllegalArgumentException.class, () -> layer.isVisible(handle));
        assertEquals(2, layer.size());
        assertEquals(2, render());
    }

    /**
     * Clearing removes every object: every handle is refused and the next objects take the handles from {@code 0}.
     */
    @Test
    void testClear()
    {
        layer.add(sprite, 0.0, 0.0, 20.0);
        layer.add(sprite, 1.0, 0.0, 20.0);
        layer.remove(0);

        layer.clear();

        assertEquals(0, layer.size());
        assertEquals(0, render());
        assertThrows(IllegalArgumentException.class, () -> layer.getX(0));
        assertThrows(IllegalArgumentException.class, () -> layer.getX(1));
        assertEquals(0, layer.add(sprite, 2.0, 0.0, 20.0));
        assertEquals(1, layer.add(sprite, 3.0, 0.0, 30.0));
        assertEquals(2, render());
        assertEquals("192 192", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(20.0F / 30.0F, command.getScaleX(), TOLERANCE);
    }

    /**
     * A full layer grows at the next addition and keeps its objects, their values and their order.
     */
    @Test
    void testGrowth()
    {
        final DepthLayer small = new DepthLayer(projection, 1);
        for (int i = 0; i < 9; i++)
        {
            assertEquals(i, small.add(sprite, i - 4.0, 0.0, 20.0 + i % 3));
            small.setAlpha(i, 1.0 - i * 0.1);
        }
        small.remove(4);

        commands.clear();
        small.render(commands);

        assertEquals(8, small.size());
        assertEquals(8, small.getDrawn());
        assertEquals("131 175 218 114 206 96 144 192", xs());
        for (int i = 0; i < 9; i++)
        {
            if (i != 4)
            {
                assertEquals(i - 4.0, small.getX(i));
                assertEquals(1.0 - i * 0.1, small.getAlpha(i));
            }
        }
    }

    /**
     * The capacity is the one given at the creation, doubles at the addition that finds the layer full, and is kept by
     * removals and by clearing.
     */
    @Test
    void testCapacity()
    {
        final DepthLayer small = new DepthLayer(projection, 3);

        assertEquals(3, small.getCapacity());

        for (int i = 0; i < 3; i++)
        {
            small.add(sprite, 0.0, 0.0, 20.0);
        }

        assertEquals(3, small.getCapacity());

        final int handle = small.add(sprite, 0.0, 0.0, 20.0);

        assertEquals(3, handle);
        assertEquals(6, small.getCapacity());

        small.remove(handle);

        assertEquals(6, small.getCapacity());

        small.clear();

        assertEquals(6, small.getCapacity());
        assertEquals(4, layer.getCapacity());
    }

    /**
     * With a scale step, the scale of the depth is rounded to the nearest multiple of the step and never under one
     * step, the scale of the sprite and of the object multiply it afterwards, and the anchor stays on the exact
     * projected point.
     */
    @Test
    void testScaleStep()
    {
        final int handle = layer.add(sprite, 1.0, 0.0, 14.0);

        assertEquals(0.0, layer.getScaleStep());

        layer.setScaleStep(0.25);

        assertEquals(0.25, layer.getScaleStep());
        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(1.5F, command.getScaleX());
        assertEquals(1.5F, command.getScaleY());
        assertEquals((float) (160.0 + 20.0 / 14.0 * 16.0), command.getX(), TOLERANCE);
        assertEquals(90.0F - 1.5F * 16.0F, command.getY());

        layer.setPosition(handle, 1.0, 0.0, 18.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(1.0F, command.getScaleX());

        layer.setPosition(handle, 1.0, 0.0, 16.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(1.25F, command.getScaleX());

        layer.setPosition(handle, 0.0, 0.0, 400.0);
        layer.setScale(handle, 2.0, 2.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0.5F, command.getScaleX());
        assertEquals(90.0F - 0.5F * 16.0F, command.getY());

        layer.setScaleStep(0.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0.1F, command.getScaleX());
    }

    /**
     * The depth cue leaves an object unchanged up to its start distance, gives the tint and the alpha from its end
     * distance on, and half of each half-way.
     */
    @Test
    void testDepthCue()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 10.0);
        layer.setDepthCue(10.0, 30.0, 0xFF804020, 0.5);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        assertEquals(1.0F, command.getAlpha());

        layer.setPosition(handle, 0.0, 0.0, 20.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFFC0A090, command.getTint());
        assertEquals(0.75F, command.getAlpha());

        layer.setPosition(handle, 0.0, 0.0, 30.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF804020, command.getTint());
        assertEquals(0.5F, command.getAlpha());

        layer.setPosition(handle, 0.0, 0.0, 300.0);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF804020, command.getTint());
        assertEquals(0.5F, command.getAlpha());
    }

    /**
     * The distance of the depth cue is that from the camera; the cue multiplies the tint and the alpha of the sprite
     * and of the object; clearing removes it.
     */
    @Test
    void testDepthCueMultiplies()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 300.0);
        layer.setDepthCue(10.0, 30.0, 0xFF804020, 0.5);
        projection.setCamera(0.0, 0.0, 280.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFFC0A090, command.getTint());

        projection.setCamera(0.0, 0.0, 270.0);
        layer.setTint(handle, 0xFF808080);
        layer.setAlpha(handle, 0.5);
        sprite.setAlpha(0.5);

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF402010, command.getTint());
        assertEquals(0.125F, command.getAlpha());

        layer.clearDepthCue();

        assertEquals(1, render());
        commands.readEntry(0, command);
        assertEquals(0xFF808080, command.getTint());
        assertEquals(0.25F, command.getAlpha());
    }

    /**
     * A released image is refused when the layer is drawn, as the sprite refuses it.
     */
    @Test
    void testReleasedImage()
    {
        layer.add(sprite, 0.0, 0.0, 20.0);
        image.release();
        commands.clear();

        assertThrows(IllegalStateException.class, () -> layer.render(commands));
        assertEquals(0, commands.size());
    }

    /**
     * The layer needs a projection, a capacity of at least one object and commands to draw into.
     */
    @Test
    void testCreationAndRenderRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new DepthLayer(null, 4));
        assertThrows(IllegalArgumentException.class, () -> new DepthLayer(projection, 0));
        assertThrows(IllegalArgumentException.class, () -> new DepthLayer(projection, -3));
        assertThrows(IllegalArgumentException.class, () -> layer.render(null));
        assertEquals(0, layer.getDrawn());
    }

    /**
     * An object needs a sprite and a finite position; a refused addition adds nothing and takes no handle.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param z The depth.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0.0, 1.0", "0.0, NaN, 1.0", "0.0, 0.0, NaN", "Infinity, 0.0, 1.0", "0.0, -Infinity, 1.0",
        "0.0, 0.0, Infinity"
    })
    void testPositionRefused(double x, double y, double z)
    {
        assertThrows(IllegalArgumentException.class, () -> layer.add(sprite, x, y, z));
        assertThrows(IllegalArgumentException.class, () -> layer.add(null, 0.0, 0.0, 1.0));
        assertEquals(0, layer.size());

        final int handle = layer.add(sprite, 1.0, 2.0, 3.0);

        assertEquals(0, handle);
        assertThrows(IllegalArgumentException.class, () -> layer.setPosition(handle, x, y, z));
        assertEquals(1.0, layer.getX(handle));
        assertEquals(2.0, layer.getY(handle));
        assertEquals(3.0, layer.getZ(handle));
    }

    /**
     * The values of an object are checked and a refusal changes nothing: a sprite, finite scales and anchors, an
     * alpha in [0, 1].
     */
    @Test
    void testObjectValuesRefused()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 20.0);

        assertThrows(IllegalArgumentException.class, () -> layer.setSprite(handle, null));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(handle, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(handle, 1.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setAnchor(handle, Double.NEGATIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setAnchor(handle, 0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setAlpha(handle, -0.01));
        assertThrows(IllegalArgumentException.class, () -> layer.setAlpha(handle, 1.01));
        assertThrows(IllegalArgumentException.class, () -> layer.setAlpha(handle, Double.NaN));
        assertSame(sprite, layer.getSprite(handle));
        assertEquals(1.0, layer.getScaleX(handle));
        assertEquals(1.0, layer.getScaleY(handle));
        assertEquals(0.5, layer.getAnchorX(handle));
        assertEquals(1.0, layer.getAnchorY(handle));
        assertEquals(1.0, layer.getAlpha(handle));
    }

    /**
     * The settings of the layer are checked and a refusal changes nothing: a minimum size and a scale step that are
     * finite and not negative, a depth cue with finite ordered distances and an alpha in [0, 1].
     */
    @Test
    void testSettingsRefused()
    {
        final int handle = layer.add(sprite, 0.0, 0.0, 30.0);
        layer.setDepthCue(0.0, 30.0, 0xFF000000, 0.0);

        assertThrows(IllegalArgumentException.class, () -> layer.setMinimumSize(-1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setMinimumSize(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setMinimumSize(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setScaleStep(-0.25));
        assertThrows(IllegalArgumentException.class, () -> layer.setScaleStep(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setScaleStep(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(-1.0, 5.0, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(5.0, 5.0, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(6.0, 5.0, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(Double.NaN, 5.0, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(1.0, Double.NaN, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(1.0, Double.POSITIVE_INFINITY, 0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(1.0, 5.0, 0, 1.5));
        assertThrows(IllegalArgumentException.class, () -> layer.setDepthCue(1.0, 5.0, 0, Double.NaN));
        assertEquals(DepthLayer.DEFAULT_MINIMUM_SIZE, layer.getMinimumSize());
        assertEquals(0.0, layer.getScaleStep());
        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFF000000, command.getTint());
        assertEquals(0.0F, command.getAlpha());
        assertEquals(30.0, layer.getZ(handle));
    }
}
