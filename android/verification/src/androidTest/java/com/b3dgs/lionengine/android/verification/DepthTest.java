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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.composition.DepthObjects;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.DepthFloor;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.DepthCaptureSystem;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs the depth feature (2.5D) of {@code camera}, {@code scenery}, {@code traits} and {@code composition} on Android
 * API 26 (ADR-0044, ADR-0250, ADR-0254, ADR-0507): the law of the projection with its limits and its inverse, and the
 * zoom of a camera as its distance; a depth layer drawing its objects from the farthest to the nearest, each at its
 * place and its scale, and leaving out those behind the near limit or outside the frame; a parallax layer placed by its
 * distance, moving with a sprite at that distance; the floor of a projection, line by line; the depth
 * trait with its capture; the feed of a depth layer from the objects of a world, from an object attached
 * before its flush to its removal; and the scenes of two examples, built here from the engine classes (the classes of
 * the examples are not compiled into this application): the corridor of {@code DepthCorridorExample}, whose pillars
 * stand on two screen lines through the vanishing point at each camera depth, and the flight of
 * {@code DepthFlightExample}, whose objects come toward the viewer, go back or leave with their lifetime. The logic
 * alone: the pixels of scaled entries are the subject of the renderer tests. Expected values are computed by hand in
 * the comments, as in the JVM tests (ProjectionTest, ProjectionDollyTest, DepthLayerTest, ParallaxLayerDepthTest,
 * DepthFloorTest, DepthTest, DepthCaptureSystemTest, DepthObjectsTest, DepthCorridorExampleTest,
 * DepthFlightExampleTest).
 */
@RunWith(AndroidJUnit4.class)
public final class DepthTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance on values computed in {@code double}, in meters or pixels. */
    private static final double TOLERANCE = 1.0E-9;
    /** Tolerance on the values of a render command, stored as {@code float}, in pixels. */
    private static final float PIXEL = 1.0E-3F;
    /** Width of the logical frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    private static final int HEIGHT = 180;
    /** Width of the world shown at the reference depth, in meters: 16 pixels per meter. */
    private static final double VIEW_WIDTH = 20.0;
    /** Width of the pillar image, in pixels. */
    private static final int PILLAR_WIDTH = 16;
    /** Height of the pillar image, in pixels. */
    private static final int PILLAR_HEIGHT = 48;
    /** Height of the camera above the floor, in meters. */
    private static final double CAMERA_HEIGHT = 1.5;

    /**
     * Creates the image cache of a test, over no file.
     *
     * @return The cache.
     */
    private static ImageCache createCache()
    {
        return new ImageCache(new Resources(new MemoryProvider()), new Textures());
    }

    /**
     * Adds a blank image to a cache.
     *
     * @param cache The cache.
     * @param name The name of the image.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The image, to release.
     */
    private static Image blank(ImageCache cache, String name, int width, int height)
    {
        return cache.add(new ResourceKey(name), "blank", new PixelBuffer(width, height));
    }

    /**
     * Creates the test.
     */
    public DepthTest()
    {
        super();
    }

    /**
     * The law of the projection: with 16 pixels per meter and a reference depth of 20 m, a point 20 m away has its
     * authored size and one at half that distance twice; the camera at a height of 1.5 m sees the floor under the
     * vanishing point; the near limit hides and the far limit shows; a hidden point is on the vanishing point with
     * no scale; the inverse gives the point back; the zoom multiplies the scale.
     */
    @Test
    public void testProjection()
    {
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);

        assertEquals(16.0, projection.getPixelsPerUnit(), EXACT);
        assertEquals(20.0, projection.getReferenceDepth(), EXACT);
        assertEquals(1.25, projection.getNear(), EXACT);
        assertEquals(1280.0, projection.getFar(), EXACT);
        assertEquals(160.0, projection.getVanishingX(), EXACT);
        assertEquals(90.0, projection.getVanishingY(), EXACT);

        projection.setCamera(0.0, CAMERA_HEIGHT, 0.0);

        assertEquals(1.0, projection.getScale(20.0), EXACT);
        assertEquals(2.0, projection.getScale(10.0), EXACT);
        assertEquals(0.5, projection.getScale(40.0), EXACT);
        // x' = 160 + (-3 * 1) * 16; y' = 90 - ((0 - 1.5) * 1) * 16.
        assertEquals(112.0, projection.toScreenX(-3.0, 20.0), EXACT);
        assertEquals(114.0, projection.toScreenY(0.0, 20.0), EXACT);
        // Twice as near: twice as far from the vanishing point.
        assertEquals(64.0, projection.toScreenX(-3.0, 10.0), EXACT);
        assertEquals(138.0, projection.toScreenY(0.0, 10.0), EXACT);

        assertFalse(projection.isVisible(1.25));
        assertTrue(projection.isVisible(1.5));
        assertTrue(projection.isVisible(1280.0));
        assertFalse(projection.isVisible(1280.5));
        assertEquals(0.0, projection.getScale(1.25), EXACT);
        assertEquals(160.0, projection.toScreenX(5.0, 1.0), EXACT);
        assertEquals(90.0, projection.toScreenY(5.0, -4.0), EXACT);

        assertEquals(7.25, projection.toWorldX(projection.toScreenX(7.25, 33.0), 33.0), TOLERANCE);
        assertEquals(-2.5, projection.toWorldY(projection.toScreenY(-2.5, 33.0), 33.0), TOLERANCE);

        projection.setCamera(2.0, CAMERA_HEIGHT, 4.0);

        assertEquals(20.0, projection.getDistance(24.0), EXACT);
        assertEquals(112.0, projection.toScreenX(-1.0, 24.0), EXACT);

        projection.setZoom(2.0);

        assertEquals(2.0, projection.getScale(24.0), EXACT);
        assertThrows(IllegalArgumentException.class, () -> new Projection(0, HEIGHT, VIEW_WIDTH));
    }

    /**
     * The zoom of a 2D camera as a distance: zoomed out by two, the camera of the projection, 20 m from the plane
     * {@code z = 0} at a zoom of 1, is 40 m from it; the plane is at the scale 0.5, and a point 400 m away before is
     * 420 m away.
     */
    @Test
    public void testProjectionDolly()
    {
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final Camera camera = new Camera(WIDTH, HEIGHT, VIEW_WIDTH);
        camera.setPosition(2.0, CAMERA_HEIGHT);
        camera.getZoom().set(0.5);

        projection.setCameraDolly(camera, 1.0, -20.0);

        assertEquals(-40.0, projection.getCameraZ(), EXACT);
        assertEquals(1.0, projection.getZoom(), EXACT);
        assertEquals(0.5, projection.getScale(0.0), EXACT);
        // x' = 160 + ((-3 - 2) * 0.5) * 16; y' = 90 - ((0 - 1.5) * 0.5) * 16.
        assertEquals(120.0, projection.toScreenX(-3.0, 0.0), EXACT);
        assertEquals(102.0, projection.toScreenY(0.0, 0.0), EXACT);
        assertEquals(20.0 / 420.0, projection.getScale(380.0), EXACT);
        assertThrows(IllegalArgumentException.class, () -> projection.setCameraDolly(camera, 1.0, Double.NaN));
    }

    /**
     * A depth layer draws its objects from the farthest to the nearest whatever the order of addition, each at the
     * place and with the scale its distance gives, standing on its point by the middle of its bottom edge; an object
     * behind the near limit and one outside the frame are left out.
     */
    @Test
    public void testDepthLayer()
    {
        final ImageCache cache = createCache();
        final Image image = blank(cache, "depth/pillar.png", PILLAR_WIDTH, PILLAR_HEIGHT);
        final Sprite pillar = new Sprite(image);
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthLayer scene = new DepthLayer(projection, 4);
        final int near = scene.add(pillar, -3.0, 0.0, 20.0);
        final int far = scene.add(pillar, 3.0, 0.0, 40.0);
        scene.add(pillar, 0.0, 0.0, 1.0);
        scene.add(pillar, -100.0, 0.0, 20.0);
        scene.setLayer(1);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

        projection.setCamera(0.0, CAMERA_HEIGHT, 0.0);
        scene.render(commands);

        assertEquals(4, scene.size());
        assertEquals(2, scene.getDrawn());
        assertEquals(2, commands.size());
        // The farthest first, at half its size: its foot at (160 + 3 * 0.5 * 16, 90 + 1.5 * 0.5 * 16) = (184, 102),
        // the pivot of the sprite, its center, 24 * 0.5 pixels above.
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.5F, command.getScaleX(), 0.0F);
        assertEquals(0.5F, command.getScaleY(), 0.0F);
        assertEquals(184.0F, command.getX(), PIXEL);
        assertEquals(90.0F, command.getY(), PIXEL);
        // The nearest last, at its authored size: its foot at (112, 114), its center 24 pixels above.
        commands.readEntry(1, command);
        assertEquals(1.0F, command.getScaleX(), 0.0F);
        assertEquals(112.0F, command.getX(), PIXEL);
        assertEquals(90.0F, command.getY(), PIXEL);
        assertEquals(1, command.getLayer());
        assertEquals(40.0, scene.getZ(far), EXACT);

        // The camera walks past the first pillar: it is behind the near limit and no longer drawn.
        commands.clear();
        projection.setCamera(0.0, CAMERA_HEIGHT, 19.0);
        scene.render(commands);

        assertEquals(1, scene.getDrawn());
        commands.readEntry(0, command);
        assertEquals((float) (20.0 / 21.0), command.getScaleX(), 1.0E-6F);

        scene.remove(near);

        assertEquals(3, scene.size());
        assertThrows(IllegalArgumentException.class, () -> scene.getZ(near));
        image.release();
    }

    /**
     * A parallax layer with a distance follows the camera by the scale of that distance, as a sprite of a depth layer
     * placed there: 400 m away with a reference depth of 20 m, a camera moved by 5.5 m sideways moves both by 4.4
     * pixels, the layer by whole pixels.
     */
    @Test
    public void testParallaxByDepth()
    {
        final ImageCache cache = createCache();
        final Image ridge = blank(cache, "depth/mountains.png", 160, 60);
        final Image rock = blank(cache, "depth/asteroid.png", 32, 32);
        final ParallaxLayer mountains = new ParallaxLayer(ridge);
        mountains.setOffset(0.0, 30.0);
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthLayer scene = new DepthLayer(projection, 1);
        scene.add(new Sprite(rock), 0.0, 10.0, 400.0);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

        assertThrows(IllegalArgumentException.class, () -> mountains.render(commands, projection, 0.0));

        projection.setCamera(0.0, CAMERA_HEIGHT, 0.0);
        mountains.render(commands, projection, 400.0);
        scene.render(commands);

        // Two copies cover the frame; the top at floor(30 + 1.5 * 0.05 * 16) = 31. The rock at 160.
        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX(), 0.0F);
        assertEquals(31.0F, command.getY(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(160.0F, command.getX(), 0.0F);
        commands.readEntry(2, command);
        assertEquals(160.0F, command.getX(), PIXEL);

        commands.clear();
        projection.setCamera(5.5, CAMERA_HEIGHT, 0.0);
        mountains.render(commands, projection, 400.0);
        scene.render(commands);

        // 5.5 * 0.05 * 16 = 4.4 pixels to the left: the layer at floor(-4.4) = -5 with a third copy, the rock at
        // 155.6. The depth of the camera changes nothing for the layer: its distance is from the camera.
        assertEquals(4, commands.size());
        commands.readEntry(0, command);
        assertEquals(-5.0F, command.getX(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(155.0F, command.getX(), 0.0F);
        commands.readEntry(2, command);
        assertEquals(315.0F, command.getX(), 0.0F);
        commands.readEntry(3, command);
        assertEquals(155.6F, command.getX(), PIXEL);

        commands.clear();
        projection.setCamera(5.5, CAMERA_HEIGHT, 100.0);
        mountains.render(commands, projection, 400.0);

        commands.readEntry(0, command);
        assertEquals(-5.0F, command.getX(), 0.0F);
        ridge.release();
        rock.release();
    }

    /**
     * A floor of 8 texels per meter, 1.5 m under the camera: the line 105, 15.5 lines under the horizon, looks
     * 480 / 15.5 = 30.968 m away, 247.74 texels from the origin, the row 23 from the bottom of an image of 32 rows. A
     * camera pulled back by a meter sees there the row 8 texels lower, from the same column; the line of the horizon
     * is drawn and the one above it is empty.
     */
    @Test
    public void testDepthFloor()
    {
        final ImageCache cache = createCache();
        final Image slabs = blank(cache, "depth/slabs.png", 64, 32);
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthFloor floor = new DepthFloor(projection, slabs, 8.0);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        projection.setCamera(0.0, CAMERA_HEIGHT, 0.0);
        floor.render(commands);

        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final LineTable table = command.getLineTable();
        assertEquals(WIDTH, command.getLineWidth());
        assertEquals(HEIGHT, table.getLineCount());
        assertEquals(-1, table.getSourceRow(89));
        assertTrue(table.getSourceRow(90) >= 0);
        assertEquals(31 - 23, table.getSourceRow(105));
        // A pixel is 1.5 / 15.5 = 0.09677 m wide there: 0.7742 texel, 3171 of 4096 parts.
        assertEquals(3171, table.getStep(105));
        final int start = table.getStart(105);

        commands.clear();
        projection.setCamera(0.0, CAMERA_HEIGHT, -1.0);
        floor.render(commands);

        assertEquals(31 - 15, table.getSourceRow(105));
        assertEquals(start, table.getStart(105));

        commands.clear();
        floor.setHeight(CAMERA_HEIGHT);
        floor.render(commands);

        assertEquals(0, commands.size());
        slabs.release();
    }

    /**
     * A new or reset depth is at zero with the anchor at the center; values that are not finite are refused; the
     * capture copies the depth into the previous depth at the start of each step, before a system of the game moves
     * it.
     */
    @Test
    public void testDepthTraitAndCapture()
    {
        final Depth depth = Depth.TYPE.create();

        assertEquals(0.0, depth.getZ(), EXACT);
        assertEquals(0.0, depth.getPreviousZ(), EXACT);
        assertEquals(Depth.DEFAULT_ANCHOR, depth.getAnchorX(), EXACT);
        assertEquals(Depth.DEFAULT_ANCHOR, depth.getAnchorY(), EXACT);

        depth.setZ(12.0);
        depth.setPreviousZ(11.0);
        depth.setAnchor(0.5, 1.0);

        assertThrows(IllegalArgumentException.class, () -> depth.setZ(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> depth.setAnchor(0.5, Double.POSITIVE_INFINITY));
        assertEquals(12.0, depth.getZ(), EXACT);
        assertEquals(1.0, depth.getAnchorY(), EXACT);

        Depth.TYPE.reset(depth);

        assertEquals(0.0, depth.getZ(), EXACT);
        assertEquals(0.0, depth.getPreviousZ(), EXACT);
        assertEquals(Depth.DEFAULT_ANCHOR, depth.getAnchorY(), EXACT);

        final World world = new World();
        final TraitStorage<Depth> depths = world.register(Depth.TYPE);
        final long rock = world.create();
        final Depth placed = depths.add(rock);
        placed.setZ(300.0);
        placed.setPreviousZ(300.0);
        world.flush();
        world.addSystem(step -> depths.get(rock).setZ(depths.get(rock).getZ() - 60.0 * step), 0);
        world.addSystem(new DepthCaptureSystem(world));

        world.update(0.5);

        assertEquals(270.0, depths.get(rock).getZ(), EXACT);
        assertEquals(300.0, depths.get(rock).getPreviousZ(), EXACT);

        world.update(0.5);

        assertEquals(240.0, depths.get(rock).getZ(), EXACT);
        assertEquals(270.0, depths.get(rock).getPreviousZ(), EXACT);
    }

    /**
     * The feed of a depth layer from a world: an object attached before its flush is hidden, then drawn at the place
     * interpolated between the start and the end of the last step, with the anchor of its depth; removed from the
     * world, it leaves the layer by itself.
     */
    @Test
    public void testDepthObjects()
    {
        final ImageCache cache = createCache();
        final Image image = blank(cache, "depth/asteroid.png", 32, 32);
        final Sprite sprite = new Sprite(image);
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Depth> depths = world.register(Depth.TYPE);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new DepthCaptureSystem(world));
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthLayer scene = new DepthLayer(projection, 4);
        final DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

        final long rock = world.create();
        final Transformable transformable = transformables.add(rock);
        transformable.setPosition(2.0, 1.0);
        transformable.setPreviousPosition(2.0, 1.0);
        final Depth depth = depths.add(rock);
        depth.setZ(40.0);
        depth.setPreviousZ(40.0);
        final int handle = objects.attach(rock, sprite);

        objects.update(1.0);
        scene.render(commands);

        assertTrue(objects.isAttached(rock));
        assertEquals(handle, objects.getHandle(rock));
        assertFalse(scene.isVisible(handle));
        assertEquals(0, commands.size());

        world.flush();
        world.addSystem(step -> depths.get(rock).setZ(depths.get(rock).getZ() - 20.0 * step), 0);
        world.update(0.5);
        objects.update(0.25);
        scene.render(commands);

        // The depth went from 40 to 30 m: a quarter of the way it is 37.5 m, the scale 20 / 37.5; the center of the
        // object at (160 + 2 * 16 * 20 / 37.5, 90 - 1 * 16 * 20 / 37.5) = (177.0667, 81.4667).
        assertTrue(scene.isVisible(handle));
        assertEquals(37.5, scene.getZ(handle), EXACT);
        assertEquals(Depth.DEFAULT_ANCHOR, scene.getAnchorY(handle), EXACT);
        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals((float) (20.0 / 37.5), command.getScaleX(), 1.0E-6F);
        assertEquals(177.0667F, command.getX(), PIXEL);
        assertEquals(81.4667F, command.getY(), PIXEL);

        world.remove(rock);
        world.flush();
        objects.update(1.0);

        assertFalse(objects.isAttached(rock));
        assertEquals(0, objects.size());
        assertEquals(0, scene.size());
        assertThrows(IllegalArgumentException.class, () -> objects.update(1.5));
        assertThrows(IllegalArgumentException.class, () -> objects.attach(World.NO_OBJECT, sprite));
        image.release();
    }

    /**
     * The corridor of {@code DepthCorridorExample}, built as a world: 24 pillars alternately 3 m to the left and to
     * the right of the axis, one every 4 m from 8 m, standing on the floor, seen from 1.5 m above it. At each camera
     * depth, the feet of the pillars of a side are on one screen line through the vanishing point (2 pixels sideways
     * per pixel down), the ratio of the distance under the vanishing point to the drawn height is the same for all
     * (0.5), and each pillar drawn is larger than the one before: no law per object and no clamp.
     */
    @Test
    public void testCorridor()
    {
        final ImageCache cache = createCache();
        final Image image = blank(cache, "depth/pillar.png", PILLAR_WIDTH, PILLAR_HEIGHT);
        final Sprite pillar = new Sprite(image);
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Depth> depths = world.register(Depth.TYPE);
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthLayer scene = new DepthLayer(projection, 32);
        final DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
        for (int i = 0; i < 24; i++)
        {
            final long id = world.create();
            final double x = i % 2 == 0 ? -3.0 : 3.0;
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(x, 0.0);
            transformable.setPreviousPosition(x, 0.0);
            final Depth depth = depths.add(id);
            depth.setZ(8.0 + i * 4.0);
            depth.setPreviousZ(8.0 + i * 4.0);
            depth.setAnchor(0.5, 1.0);
            objects.attach(id, pillar);
        }
        world.flush();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 32);
        final double[] cameras = {0.0, 13.7, 48.0, 77.25, 95.99};
        final int[] drawn = new int[cameras.length];

        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < cameras.length; i++)
        {
            commands.clear();
            projection.setCamera(0.0, CAMERA_HEIGHT, cameras[i]);
            objects.update(1.0);
            scene.render(commands);
            drawn[i] = commands.size();

            float last = 0.0F;
            for (int entry = 0; entry < commands.size(); entry++)
            {
                commands.readEntry(entry, command);
                final float scale = command.getScaleY();
                final float footX = command.getX();
                final float footY = command.getY() + PILLAR_HEIGHT / 2.0F * scale;
                final float side = footX < 160.0F ? -2.0F : 2.0F;

                assertTrue(scale > last);
                assertEquals(side * (footY - 90.0F), footX - 160.0F, PIXEL * 4.0F);
                assertEquals(0.5F, (footY - 90.0F) / (PILLAR_HEIGHT * scale), PIXEL);
                last = scale;
            }
        }

        // From the entrance every pillar is drawn; walking forward leaves those behind the camera or beside the
        // frame out, down to none at the door.
        assertEquals(24, drawn[0]);
        assertTrue(drawn[1] < drawn[0]);
        assertTrue(drawn[2] < drawn[1]);
        assertTrue(drawn[3] < drawn[2]);
        assertTrue(drawn[4] < drawn[3]);
        assertEquals(24, objects.size());
        image.release();
    }

    /**
     * The flight of {@code DepthFlightExample}, built as a world: objects coming at 40 m per second toward a viewer
     * at {@code z = 0}, moved by a system of the game after the capture of their previous depth, steps of a quarter
     * of a second. A star that passes the viewer (1 m) goes back by the length of the field (240 m) at once, its
     * previous depth with it; an asteroid created at the far end is attached before its flush, grows as it comes,
     * fades in through the depth cue of the far half of the field, and leaves the layer by itself when the world
     * removes it at the end of its lifetime of 6 s.
     */
    @Test
    public void testFlight()
    {
        final ImageCache cache = createCache();
        final Image image = blank(cache, "depth/asteroid.png", 32, 32);
        final Sprite sprite = new Sprite(image);
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Depth> depths = world.register(Depth.TYPE);
        final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
        final Query flying = world.createQuery(depths);
        final TraitReader<Depth> moved = depths.createReader(flying);
        world.addSystem(new DepthCaptureSystem(world));
        world.addSystem(step ->
        {
            for (int i = 0; i < flying.getCount(); i++)
            {
                final Depth depth = moved.get(i);
                depth.setZ(depth.getZ() - 40.0 * step);
                if (depth.getZ() < 1.0 && !lifetimes.has(flying.getId(i)))
                {
                    depth.setZ(depth.getZ() + 240.0);
                    depth.setPreviousZ(depth.getZ());
                }
            }
        }, 0);
        world.addSystem(new LifetimeSystem(world));
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
        final DepthLayer scene = new DepthLayer(projection, 4);
        scene.setDepthCue(120.0, 241.0, CommandBuffer.NO_TINT, 0.0);
        final DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

        final long star = world.create();
        transformables.add(star);
        final Depth starDepth = depths.add(star);
        starDepth.setZ(21.0);
        starDepth.setPreviousZ(21.0);
        final int starHandle = objects.attach(star, sprite);
        final long asteroid = world.create();
        transformables.add(asteroid);
        final Depth asteroidDepth = depths.add(asteroid);
        asteroidDepth.setZ(241.0);
        asteroidDepth.setPreviousZ(241.0);
        lifetimes.add(asteroid).setDuration(6.0);
        final int asteroidHandle = objects.attach(asteroid, sprite);
        world.flush();

        world.update(0.25);
        objects.update(0.5);

        // Half the way of the first step: the star from 21 to 11 m, the asteroid from 241 to 231 m.
        assertEquals(16.0, scene.getZ(starHandle), EXACT);
        assertEquals(236.0, scene.getZ(asteroidHandle), EXACT);

        objects.update(1.0);
        scene.render(commands);

        // The farthest first: the asteroid 231 m away, at the scale 20 / 231 and, through the depth cue, at the alpha
        // 1 - (231 - 120) / (241 - 120) = 10 / 121; then the star 11 m away, plain.
        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals((float) (20.0 / 231.0), command.getScaleX(), 1.0E-6F);
        assertEquals((float) (10.0 / 121.0), command.getAlpha(), 1.0E-6F);
        commands.readEntry(1, command);
        assertEquals((float) (20.0 / 11.0), command.getScaleX(), 1.0E-6F);
        assertEquals(1.0F, command.getAlpha(), 0.0F);

        world.update(0.25);
        world.update(0.25);
        objects.update(0.5);

        // Third step: the star passed the viewer (1 - 10 = -9 m) and went back by 240 m at once, so the frame drawn
        // half the way of that step shows it there; the asteroid is half the way from 221 to 211 m.
        assertEquals(231.0, scene.getZ(starHandle), EXACT);
        assertEquals(216.0, scene.getZ(asteroidHandle), EXACT);

        for (int i = 3; i < 13; i++)
        {
            world.update(0.25);
        }
        commands.clear();
        objects.update(1.0);
        scene.render(commands);

        // After 13 steps the star is 131 m away, faded by the depth cue; the asteroid 111 m away, nearer than the
        // start of the cue, is plain and drawn over it.
        assertEquals(2, commands.size());
        commands.readEntry(0, command);
        assertTrue(command.getAlpha() < 1.0F);
        commands.readEntry(1, command);
        assertEquals((float) (20.0 / 111.0), command.getScaleX(), 1.0E-6F);
        assertEquals(1.0F, command.getAlpha(), 0.0F);

        for (int i = 13; i < 23; i++)
        {
            world.update(0.25);
        }
        objects.update(1.0);

        // One step before the end of its lifetime the asteroid is 11 m away, still drawn.
        assertTrue(objects.isAttached(asteroid));
        assertEquals(11.0, scene.getZ(asteroidHandle), EXACT);

        world.update(0.25);
        objects.update(1.0);

        assertFalse(world.isAlive(asteroid));
        assertFalse(objects.isAttached(asteroid));
        assertTrue(objects.isAttached(star));
        assertEquals(1, objects.size());
        assertEquals(1, scene.size());
        image.release();
    }

    /**
     * A texture store that keeps nothing.
     */
    private static final class Textures implements TextureStore
    {
        /** Next texture handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            final int texture = next;
            next++;
            return texture;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing kept.
        }
    }
}
