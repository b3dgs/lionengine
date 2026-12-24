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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.DepthFloor;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;

/**
 * A paved ground that follows the camera of a scene in depth: pillars stand on the joints of its slabs, before far
 * mountains, while the camera moves sideways and pulls back (REQ-FLOOR-004, REQ-DOC-001, ADR-0506).
 *
 * <p>
 * The ground is a {@link DepthFloor} over an image of one slab seen from above, {@value #SLAB} by {@value #SLAB}
 * pixels for {@link #SLAB_SIZE} meters, repeated on both axes: the same {@link Projection} draws it, the pillars of the
 * {@link DepthLayer} and the mountains, so the game writes no scroll, no scale and no line table. The camera is placed
 * by {@link #render(CommandBuffer, double, double)}: {@code 0} meter back, it is {@value #WIDTH} pixels wide and
 * {@link #VIEW_WIDTH} meters wide at {@code z = 0}, where fighters would stand; pulled back, it shows more of the
 * ground, the near slabs shrinking more than the far ones.
 * </p>
 *
 * <p>
 * Headless: the caller owns the image cache; the images are loaded at creation and released by {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthFloorExample implements AutoCloseable
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Width of the view at the reference depth, in meters: 32 pixels per meter. */
    public static final double VIEW_WIDTH = 10.0;
    /** Line of the horizon. */
    public static final int HORIZON = 100;
    /** Height of the camera, in meters. */
    public static final double EYE = 1.6;
    /** Side of the image of a slab, in pixels. */
    public static final int SLAB = 64;
    /** Side of a slab, in meters. */
    public static final double SLAB_SIZE = 2.0;
    /** Number of pillars. */
    public static final int PILLARS = 8;
    /** Render layer of the mountains. */
    public static final int BACKGROUND_LAYER = 0;
    /** Render layer of the ground, over the mountains and under the pillars. */
    public static final int GROUND_LAYER = 1;
    /** Render layer of the pillars. */
    public static final int SCENE_LAYER = 2;

    /** Distance of the mountains, in meters. */
    private static final double MOUNTAINS_DEPTH = 160.0;
    /** Height of the image of the mountains, in pixels. */
    private static final double MOUNTAINS_HEIGHT = 60.0;
    /** Slabs between the axis and a pillar. */
    private static final int SIDE_SLABS = 2;
    /** Size of a pillar: its image is drawn for half the pixels per meter of this scene. */
    private static final double PILLAR_SCALE = 2.0;
    /** Width of the joint of a slab, in pixels. */
    private static final int JOINT = 3;
    /** Color of the stone. */
    private static final int STONE = 0xFF8C8478;
    /** Color of the lit edge of a slab. */
    private static final int EDGE = 0xFFA49C8C;
    /** Color of a joint. */
    private static final int GAP = 0xFF4C4844;

    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
    /** The pillars. */
    private final DepthLayer scene = new DepthLayer(projection, PILLARS);
    /** The image of a slab. */
    private final Image flagstone;
    /** The image of the pillars. */
    private final Image pillar;
    /** The image of the mountains. */
    private final Image ridge;
    /** The ground. */
    private final DepthFloor ground;
    /** The mountains. */
    private final ParallaxLayer mountains;

    /**
     * Creates the scene.
     *
     * @param cache The image cache of the game, serving the files of the examples ({@link DepthArt}), on the thread
     *            that owns it (never {@code null}).
     */
    public DepthFloorExample(ImageCache cache)
    {
        super();

        flagstone = cache.add(new ResourceKey("depth/slab"), "drawn", createSlab());
        pillar = cache.load(DepthArt.PILLAR);
        ridge = cache.load(DepthArt.MOUNTAINS);
        projection.setVanishingPoint(WIDTH / 2.0, HORIZON);

        // #region depth-floor
        ground = new DepthFloor(projection, flagstone, SLAB / SLAB_SIZE);
        ground.setLayer(GROUND_LAYER);
        // #endregion depth-floor

        final Sprite sprite = new Sprite(pillar);
        sprite.setScale(PILLAR_SCALE, PILLAR_SCALE);
        for (int i = 0; i < PILLARS; i++)
        {
            final int side = i % 2 == 0 ? -SIDE_SLABS : SIDE_SLABS;
            final int row = i / 2 + 1;
            scene.add(sprite, side * SLAB_SIZE, 0.0, row * SLAB_SIZE);
        }
        scene.setLayer(SCENE_LAYER);
        mountains = new ParallaxLayer(ridge);
        mountains.setLayer(BACKGROUND_LAYER);
    }

    /**
     * Draws the image of a slab seen from above: a stone with a joint on its left and its bottom edges, which start
     * the slab at a corner of the world, and a lit edge.
     *
     * @return The pixels.
     */
    private static PixelBuffer createSlab()
    {
        final PixelBuffer pixels = new PixelBuffer(SLAB, SLAB);
        for (int y = 0; y < SLAB; y++)
        {
            final int up = SLAB - 1 - y;
            for (int x = 0; x < SLAB; x++)
            {
                final int nearest = Math.min(x, up);
                final int stone = nearest < JOINT * 2 ? EDGE : STONE;
                pixels.setPixel(x, y, nearest < JOINT ? GAP : stone);
            }
        }
        return pixels;
    }

    /**
     * Draws a frame.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param cameraX The horizontal position of the camera, in meters.
     * @param back The distance the camera is pulled back, in meters.
     */
    public void render(CommandBuffer commands, double cameraX, double back)
    {
        projection.setCamera(cameraX, EYE, -projection.getReferenceDepth() - back);
        draw(commands);
    }

    /**
     * Draws a frame for the camera the projection has.
     *
     * @param commands The render commands of the frame (never {@code null}).
     */
    void draw(CommandBuffer commands)
    {
        // The foot of the mountains on the horizon: the layer follows the height of the camera and the vanishing point.
        final double lift = EYE * projection.getScaleAtDistance(MOUNTAINS_DEPTH) * projection.getPixelsPerUnit();
        mountains.setOffset(0.0, HEIGHT / 2.0 - MOUNTAINS_HEIGHT - lift);
        mountains.render(commands, projection, MOUNTAINS_DEPTH);
        ground.render(commands);
        scene.render(commands);
    }

    /**
     * Returns the projection.
     *
     * @return The projection of the last frame.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the ground.
     *
     * @return The ground.
     */
    public DepthFloor getGround()
    {
        return ground;
    }

    /**
     * Releases the images. Idempotent.
     */
    @Override
    public void close()
    {
        if (!flagstone.isReleased())
        {
            flagstone.release();
            pillar.release();
            ridge.release();
        }
    }
}
