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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the layers drawn by a projection that pulls back with the zoom of a {@link Camera}: the feet of a sprite of
 * a {@link DepthLayer} on the line and on the texel of its point of a {@link DepthFloor}, at both ends of a zoom range,
 * and a {@link ParallaxLayer} moving with a sprite as far as it is (REQ-DEPTH-006, REQ-FLOOR-004, REQ-DEPTH-003,
 * ADR-0507).
 *
 * <p>
 * The frame is 320 by 180 pixels and 20 m wide at the reference depth, 20 m. The camera is 1.5 m high, 20 m before the
 * plane {@code z = 0} at a zoom of 1. The image is 64 by 32 pixels, at 8 texels per meter on the floor.
 * </p>
 */
final class DepthDollyTest
{
    /** Key of the image. */
    private static final ResourceKey IMAGE = new ResourceKey("floor/slabs.png");
    /** Width of the image, in pixels. */
    private static final int W = 64;
    /** Height of the image, in pixels. */
    private static final int H = 32;
    /** Texels of the floor per meter. */
    private static final double DENSITY = 8.0;
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Line of the horizon. */
    private static final int HORIZON = 90;
    /** Height of the camera, in meters. */
    private static final double EYE = 1.5;
    /** Depth of the camera at a zoom of 1. */
    private static final double BACK = -20.0;
    /** Tolerance of a position written as a {@code float}, in pixels. */
    private static final double PIXEL = 1.0E-3;

    /** The 2D camera. */
    private final Camera camera = new Camera(WIDTH, HEIGHT, 20.0);
    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, 20.0);
    /** The sprites. */
    private final DepthLayer scene = new DepthLayer(projection, 2);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** The image. */
    private Image image;

    /**
     * Creates the test.
     */
    DepthDollyTest()
    {
        super();
    }

    /**
     * Loads the image.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(W, H, new int[W * H]).write());
        image = new ImageCache(new Resources(provider), new RecordingBackend()).load(IMAGE);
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
     * Gives the camera to the projection.
     *
     * @param x The position of the camera, in meters.
     * @param zoom Its zoom.
     */
    private void follow(double x, double zoom)
    {
        camera.setPosition(x, EYE);
        camera.getZoom().set(zoom);
        projection.setCameraDolly(camera, 1.0, BACK);
    }

    /**
     * Draws the sprites and reads the feet of the first one drawn, the middle of its bottom edge.
     *
     * @return The horizontal position, the vertical one and the scale.
     */
    private double[] feet()
    {
        commands.clear();
        scene.render(commands);
        commands.readEntry(0, command);
        return new double[]
        {
            command.getX(), command.getY() + H / 2.0 * command.getScaleY(), command.getScaleX()
        };
    }

    /**
     * A sprite on the plane of the 2D camera has the scale of its zoom and its feet on the line of the floor of that
     * plane, {@code 90 + 1.5 * 16 * zoom}, on the column of its point; the floor of that line is, within half a line,
     * the one of the point.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.25, 0.77, 1.0, 1.4, 3.0
    })
    void testFeetOnFloor(double zoom)
    {
        final DepthFloor floor = new DepthFloor(projection, image, DENSITY);
        final double x = 1.3;
        scene.add(new Sprite(image), x, 0.0, 0.0);
        follow(0.5, zoom);

        final double[] feet = feet();
        commands.clear();
        floor.render(commands);
        commands.readEntry(0, command);
        final LineTable table = command.getLineTable();

        assertEquals(zoom, feet[2], 1.0E-6);
        assertEquals(160.0 + (x - 0.5) * 16.0 * zoom, feet[0], PIXEL);
        assertEquals(HORIZON + EYE * 16.0 * zoom, feet[1], PIXEL);

        // The distance of the plane, 20 / zoom, is read back from the line of the feet.
        assertEquals(20.0 / zoom, EYE * 320.0 / (feet[1] - HORIZON), 1.0E-3 / zoom);
        final int line = (int) Math.floor(feet[1]);
        final double lineZ = projection.getCameraZ() + EYE * 320.0 / (line + 0.5 - HORIZON);
        final double half = EYE * 320.0 / Math.pow(feet[1] - HORIZON - 0.5, 2.0);
        assertTrue(Math.abs(lineZ) <= half, "Depth of the line of the feet: " + lineZ);
        assertEquals(H - 1 - (int) wrap(lineZ * DENSITY, H), table.getSourceRow(line));

        // The lines of the world parallel to Z converge: half a line of depth moves the column by less than that.
        final double column = (table.getStart(line) + (feet[0] - 0.5) * table.getStep(line)) / LineTable.ONE;
        final double slant = Math.abs(x - 0.5) / (feet[1] - HORIZON - 0.5) * DENSITY;
        assertEquals(x * DENSITY, wrap(column, W), slant + 0.05);
    }

    /**
     * Wraps a position into a size.
     *
     * @param value The position.
     * @param size The size.
     * @return The position in {@code [0, size)}.
     */
    private static double wrap(double value, double size)
    {
        return value - size * Math.floor(value / size);
    }

    /**
     * A background layer 400 m away moves with the camera as a sprite at that distance, whatever the zoom, which does
     * not move it; drawn at the distance of a world depth, it moves as a sprite at that depth.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.25, 1.0, 4.0
    })
    void testParallax(double zoom)
    {
        final double depth = 380.0;
        final ParallaxLayer mountains = new ParallaxLayer(image);
        mountains.setRepeat(false, false);
        scene.add(new Sprite(image), 0.0, 0.0, depth);

        follow(0.0, zoom);
        final double start = feet()[0];
        follow(30.0, zoom);
        final double moved = feet()[0] - start;

        assertEquals(-30.0 * 16.0 * 20.0 / (380.0 + 20.0 / zoom), moved, PIXEL);
        assertEquals(Math.floor(moved), layerX(mountains, projection.getDistance(depth)));
        // 30 m at 0.05 * 16 pixels per meter.
        assertEquals(-24.0, layerX(mountains, 400.0));
    }

    /**
     * Draws a layer at a distance and reads its place.
     *
     * @param layer The layer.
     * @param distance The distance from the camera, in meters.
     * @return The horizontal position, in pixels.
     */
    private double layerX(ParallaxLayer layer, double distance)
    {
        commands.clear();
        layer.render(commands, projection, distance);
        commands.readEntry(0, command);
        return command.getX();
    }

    /**
     * Zooming out draws a pillar behind the plane nearer in size to a sprite of the plane: the scene flattens as seen
     * from farther away.
     */
    @Test
    void testFlattens()
    {
        scene.add(new Sprite(image), 0.0, 0.0, 20.0);

        follow(0.0, 1.0);
        assertEquals(0.5, feet()[2], 1.0E-6);

        follow(0.0, 0.5);
        // 60 m away, where the plane is 40 m away at 0.5: two thirds of it, half of it before.
        assertEquals(1.0 / 3.0, feet()[2], 1.0E-6);
    }
}
