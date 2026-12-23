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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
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
 * Tests of {@link ParallaxLayer} placed at a distance and drawn for a {@link Projection}: the distance and its
 * refusals, the position from the camera, the zoom, the reference depth, the vanishing point, the offset and the drift,
 * the repeat over the frame of the projection, the layer, the agreement with the sprites of a {@link DepthLayer} at
 * the same distance, the other rendering left unchanged and no allocation (REQ-DEPTH-003, ADR-0250, ADR-0252).
 *
 * <p>
 * The image is 100 by 40 pixels, the layer is drawn once unless a test says otherwise. The projection is 320 by 180
 * pixels over 20 meters: 16 pixels per meter, reference depth 20 m, vanishing point {@code (160, 90)} at the center of
 * the frame, camera at the origin. With {@code f = zoom * referenceDepth / depth} and {@code follow = 16 * f}, the
 * layer is at {@code floor(-cameraX * follow)} and {@code floor(cameraY * follow)}: at a depth of 400 m,
 * {@code f = 0.05} and {@code follow = 0.8} pixel per meter; at 20 m {@code f = 1} and {@code follow = 16}.
 * </p>
 */
final class ParallaxLayerDepthTest
{
    /** Key of the image: 100 by 40 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/hills.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Depth of a far layer, in meters. */
    private static final double FAR = 400.0;
    /** Tolerance of a position written as a {@code float}. */
    private static final double FLOAT = 1.0E-3;

    /** The image. */
    private Image image;
    /** The commands. */
    private CommandBuffer commands;
    /** The projection. */
    private Projection projection;
    /** The layer. */
    private ParallaxLayer layer;
    /** The distance the layer is drawn at, in meters. */
    private double distance = FAR;

    /**
     * Creates the test.
     */
    ParallaxLayerDepthTest()
    {
        super();
    }

    /**
     * Loads the image and creates the projection, the commands and a layer over the image, drawn once.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(100, 40, new int[100 * 40]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        layer = new ParallaxLayer(image);
        layer.setRepeat(false, false);
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        image.release();
    }

    /**
     * Draws the layer for the projection into cleared commands.
     */
    private void render()
    {
        commands.clear();
        layer.render(commands, projection, distance);
    }

    /**
     * Returns the X positions of the commands, in order.
     *
     * @return The positions, as text.
     */
    private String xs()
    {
        final StringBuilder text = new StringBuilder();
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            text.append((int) command.getX()).append(' ');
        }
        return text.toString().trim();
    }

    /**
     * Checks the position of the only command.
     *
     * @param x The expected horizontal position.
     * @param y The expected vertical position.
     */
    private void assertPlace(float x, float y)
    {
        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(x, command.getX());
        assertEquals(y, command.getY());
    }

    /**
     * A {@code null} buffer or projection, and a distance that is zero, negative, not a number or infinite are refused;
     * no command is added.
     *
     * @param refused The refused distance.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -0.0, -1.0, Double.NEGATIVE_INFINITY, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRenderRefused(double refused)
    {
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, projection, refused));
        assertThrows(IllegalArgumentException.class, () -> layer.render(null, projection, FAR));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, null, FAR));
        assertEquals(0, commands.size());
    }

    /**
     * With the camera at the origin and the vanishing point at the center, the layer is where its offset puts it,
     * whatever its depth.
     */
    @Test
    void testCameraAtOrigin()
    {
        distance = FAR;
        render();

        assertPlace(0.0F, 0.0F);

        layer.setOffset(10.0, 20.0);
        distance = 20.0;
        render();

        assertPlace(10.0F, 20.0F);
    }

    /**
     * The layer moves opposite to the camera in X and with it in Y, by {@code follow} pixels per meter, rounded down:
     * <ul>
     * <li>depth 400, {@code follow = 0.8}: camera 10 gives {@code -8}, 10 up gives {@code 8}; {@code (-5, -10)} gives
     * {@code (4, -8)}; {@code (1, 1)} gives {@code (floor(-0.8), floor(0.8)) = (-1, 0)}; {@code (-1, -1)} gives
     * {@code (floor(0.8), floor(-0.8)) = (0, -1)};</li>
     * <li>depth 20, {@code follow = 16}: {@code (2, 3)} gives {@code (-32, 48)};</li>
     * <li>depth 40, {@code follow = 8}: {@code (1.5, -2)} gives {@code (-12, -16)};</li>
     * <li>depth 10, {@code f = 2}, {@code follow = 32}: {@code (1, 1)} gives {@code (-32, 32)}.</li>
     * </ul>
     *
     * @param depth The depth of the layer.
     * @param cameraX The horizontal position of the camera.
     * @param cameraY The vertical position of the camera.
     * @param x The expected horizontal position of the layer.
     * @param y The expected vertical position of the layer.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "400.0, 10.0, 0.0, -8.0, 0.0", "400.0, 0.0, 10.0, 0.0, 8.0", "400.0, -5.0, -10.0, 4.0, -8.0",
        "400.0, 1.0, 1.0, -1.0, 0.0", "400.0, -1.0, -1.0, 0.0, -1.0", "20.0, 2.0, 3.0, -32.0, 48.0",
        "40.0, 1.5, -2.0, -12.0, -16.0", "10.0, 1.0, 1.0, -32.0, 32.0"
    })
    void testCameraMoves(double depth, double cameraX, double cameraY, float x, float y)
    {
        distance = depth;
        projection.setCamera(cameraX, cameraY, 0.0);
        render();

        assertPlace(x, y);
    }

    /**
     * The depth of the camera has no effect: the layer is at a distance, not at a world depth.
     *
     * @param cameraZ The depth of the camera.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -50.0, 0.0, 50.0, 1000.0
    })
    void testCameraZNoEffect(double cameraZ)
    {
        distance = FAR;
        projection.setCamera(10.0, 10.0, cameraZ);
        render();

        assertPlace(-8.0F, 8.0F);
    }

    /**
     * The zoom doubles the factor, {@code f = 2 * 20 / 400 = 0.1}, {@code follow = 1.6}: camera {@code (10, 10)} gives
     * {@code (-16, 16)}, where the factor of {@code 0.05} gave {@code (-8, 8)}.
     */
    @Test
    void testZoom()
    {
        distance = FAR;
        projection.setCamera(10.0, 10.0, 0.0);
        projection.setZoom(2.0);
        render();

        assertPlace(-16.0F, 16.0F);
    }

    /**
     * The reference depth changes the factor: 40 m gives {@code f = 40 / 400 = 0.1}, {@code follow = 1.6}, camera
     * {@code (10, 10)} at {@code (-16, 16)}; 10 m gives {@code f = 0.025}, {@code follow = 0.4}, at {@code (-4, 4)}.
     */
    @Test
    void testReferenceDepth()
    {
        distance = FAR;
        projection.setCamera(10.0, 10.0, 0.0);
        projection.setReferenceDepth(40.0);
        render();

        assertPlace(-16.0F, 16.0F);

        projection.setReferenceDepth(10.0);
        render();

        assertPlace(-4.0F, 4.0F);
    }

    /**
     * The vanishing point moved to {@code (200, 50)} moves the layer by {@code (200 - 160, 50 - 90) = (40, -40)}
     * pixels, at any camera: {@code (40, -40)} at the origin and {@code (40 - 8, -40 + 8) = (32, -32)} with the camera
     * at {@code (10, 10)} at 400 m.
     */
    @Test
    void testVanishingPoint()
    {
        distance = FAR;
        projection.setVanishingPoint(200.0, 50.0);
        render();

        assertPlace(40.0F, -40.0F);

        projection.setCamera(10.0, 10.0, 0.0);
        render();

        assertPlace(32.0F, -32.0F);
    }

    /**
     * The offset and the drift still apply: the offset {@code (7, 9)} and the drift of 2.5 seconds at {@code (10, 4)}
     * pixels per second, {@code (25, 10)}, with the camera at {@code (10, 10)} at 400 m give
     * {@code x = floor(7 - 8 + 25) = 24} and {@code y = floor(9 + 8 - 10) = 7}.
     */
    @Test
    void testOffsetAndDrift()
    {
        distance = FAR;
        layer.setOffset(7.0, 9.0);
        layer.setDrift(10.0, 4.0);
        layer.update(2.5);
        projection.setCamera(10.0, 10.0, 0.0);
        render();

        assertPlace(24.0F, 7.0F);
    }

    /**
     * The factors of {@link ParallaxLayer#setFactor(double, double)} are ignored: the camera {@code (10, 10)} at 400 m
     * gives {@code (-8, 8)} with a factor of {@code 0}, of {@code 1} and of {@code 5}.
     */
    @Test
    void testFactorsIgnored()
    {
        distance = FAR;
        projection.setCamera(10.0, 10.0, 0.0);
        layer.setFactor(0.0, 0.0);
        render();

        assertPlace(-8.0F, 8.0F);

        layer.setFactor(1.0, 1.0);
        render();

        assertPlace(-8.0F, 8.0F);

        layer.setFactor(5.0, 5.0);
        render();

        assertPlace(-8.0F, 8.0F);
    }

    /**
     * On X, repeated by default, the copies cover the frame of the projection, here 250 pixels wide over 10 meters,
     * not the 320 of another frame: at the origin the copies of 100 pixels are at {@code 0}, {@code 100} and
     * {@code 200}, the next one at 300 being beyond the frame. With the camera at 4 m at 20 m, with a reference depth
     * of 10 m, {@code f = 0.5} and {@code follow = 25 * 0.5 = 12.5}, the layer is at {@code -50}: the copies are at
     * {@code -50}, {@code 50} and {@code 150}; Y is drawn once.
     */
    @Test
    void testRepeatOverTheFrameOfTheProjection()
    {
        final Projection narrow = new Projection(250, 90, 10.0);
        layer.setRepeat(true, false);
        distance = 20.0;
        commands.clear();
        layer.render(commands, narrow, distance);

        assertEquals("0 100 200", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getY());
        commands.readEntry(2, command);
        assertEquals(0.0F, command.getY());

        narrow.setCamera(4.0, 0.0, 0.0);
        commands.clear();
        layer.render(commands, narrow, distance);

        assertEquals("-50 50 150", xs());
    }

    /**
     * Repeated on Y over the 90 pixels of the frame of the projection, the image of 40 pixels is drawn at {@code 0},
     * {@code 40} and {@code 80}; repeated on both axes, the three rows of three columns give nine commands.
     */
    @Test
    void testRepeatY()
    {
        final Projection narrow = new Projection(250, 90, 10.0);
        layer.setRepeat(false, true);
        distance = 20.0;
        commands.clear();
        layer.render(commands, narrow, distance);

        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getY());
        commands.readEntry(1, command);
        assertEquals(40.0F, command.getY());
        commands.readEntry(2, command);
        assertEquals(80.0F, command.getY());
        assertEquals("0 0 0", xs());

        layer.setRepeat(true, true);
        commands.clear();
        layer.render(commands, narrow, distance);

        assertEquals(9, commands.size());
    }

    /**
     * Without repeat the image is drawn once, with its source and texture, at its place.
     */
    @Test
    void testNoRepeat()
    {
        distance = FAR;
        layer.setOffset(15.0, 5.0);
        render();

        assertPlace(15.0F, 5.0F);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(100, command.getSourceWidth());
        assertEquals(40, command.getSourceHeight());
        assertEquals(image.getTexture(), command.getTexture());
    }

    /**
     * The commands are on the layer given by {@link ParallaxLayer#setLayer(int)}, every copy of them.
     */
    @Test
    void testLayer()
    {
        layer.setRepeat(true, false);
        distance = FAR;
        layer.setLayer(5);
        render();

        assertEquals(4, commands.size());
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertEquals(5, command.getLayer());
        }
        assertEquals(5, layer.getLayer());
    }

    /**
     * A layer and a sprite at the same distance move together: the image, 100 by 40 pixels with its pivot at
     * {@code (50, 20)}, is drawn by a depth layer at the world point {@code (0, 0, depth)} with the anchor
     * {@code (0, 0)}, with the camera at {@code z = 0}. With {@code S = 20 / depth} the sprite is at
     * {@code x = 160 - S * cameraX * 16 + S * 50} and {@code y = 90 + S * cameraY * 16 + S * 20}, the layer at the
     * floor of {@code -S * cameraX * 16} and of {@code S * cameraY * 16}: the differences are
     * {@code (160 + 50 * S, 90 + 20 * S)}, plus the part of a pixel the floor removes, from {@code 0} to under one
     * pixel, never less: the layer is rounded down, not to the nearest. At the origin:
     * {@code (185, 100)} at 40 m and {@code (162.5, 91)} at 400 m.
     *
     * @param depth The distance of the layer and the depth of the sprite.
     * @param cameraX The horizontal position of the camera.
     * @param cameraY The vertical position of the camera.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "40.0, 0.0, 0.0", "40.0, 3.0, 2.0", "40.0, -7.5, 4.25", "40.0, 12.3, -9.1", "400.0, 0.0, 0.0",
        "400.0, 3.0, 2.0", "400.0, -7.5, 4.25", "400.0, 120.3, -90.1"
    })
    void testMovesWithSpriteAtSameDistance(double depth, double cameraX, double cameraY)
    {
        final Sprite sprite = new Sprite(image);
        final DepthLayer scene = new DepthLayer(projection, 4);
        final int handle = scene.add(sprite, 0.0, 0.0, depth);
        scene.setAnchor(handle, 0.0, 0.0);
        distance = depth;
        final double scale = 20.0 / depth;
        final double baseX = 160.0 + 50.0 * scale;
        final double baseY = 90.0 + 20.0 * scale;

        projection.setCamera(0.0, 0.0, 0.0);
        render();
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final float originX = command.getX();
        final float originY = command.getY();
        commands.clear();
        scene.render(commands);

        assertEquals(1, commands.size());
        commands.readEntry(0, command);
        assertEquals(baseX, command.getX() - originX, 1.0E-4);
        assertEquals(baseY, command.getY() - originY, 1.0E-4);

        projection.setCamera(cameraX, cameraY, 0.0);
        render();
        commands.readEntry(0, command);
        final float layerX = command.getX();
        final float layerY = command.getY();
        commands.clear();
        scene.render(commands);

        assertEquals(1, commands.size());
        commands.readEntry(0, command);
        final double aheadX = command.getX() - layerX - baseX;
        final double aheadY = command.getY() - layerY - baseY;
        assertTrue(aheadX > -FLOAT && aheadX < 1.0 + FLOAT, () -> "Part of a pixel rounded down on X: " + aheadX);
        assertTrue(aheadY > -FLOAT && aheadY < 1.0 + FLOAT, () -> "Part of a pixel rounded down on Y: " + aheadY);
    }

    /**
     * The rendering without a projection is unchanged by a rendering with one: at a scroll of {@code (30, 10)} on a frame of 320
     * pixels, the copies are at {@code -30}, {@code 70}, {@code 170} and {@code 270} and the first row at
     * {@code 10}, before and after it.
     */
    @Test
    void testExistingRenderingUnchanged()
    {
        final String expected = "-30 70 170 270";
        layer.setRepeat(true, false);
        layer.render(commands, 30.0, 10.0, WIDTH, HEIGHT);

        assertEquals(expected, xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(10.0F, command.getY());

        render();
        commands.clear();
        layer.render(commands, 30.0, 10.0, WIDTH, HEIGHT);

        assertEquals(expected, xs());
        commands.readEntry(0, command);
        assertEquals(10.0F, command.getY());
        assertEquals(4, commands.size());
    }

    /**
     * Rendering for a projection, with the camera moving and the drift advancing, allocates nothing once the buffer
     * fits the frame.
     */
    @Test
    void testNoAllocation()
    {
        layer.setRepeat(true, false);
        distance = FAR;
        layer.setDrift(13.0, 0.0);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                layer.update(0.016);
                projection.setCamera(i * 0.01, 0.0, 0.0);
                layer.render(commands, projection, distance);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
