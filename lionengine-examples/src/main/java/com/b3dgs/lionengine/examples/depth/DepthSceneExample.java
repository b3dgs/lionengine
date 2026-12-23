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

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A scene with depth made of ordinary 2D images: pillars standing on a floor on both sides of the way, drawn smaller
 * with the distance, and far mountains whose parallax comes from their distance (REQ-DEPTH-002, REQ-DEPTH-003,
 * ADR-0250, ADR-0252).
 *
 * <p>
 * The whole scene is the constructor: a {@link Projection}, a {@link DepthLayer} and one
 * {@link DepthLayer#add(Sprite, double, double, double)} per pillar, with its world position in meters (X to the right,
 * Y up, Z away from the viewer), and a {@link ParallaxLayer} for the mountains. A frame is
 * {@link #render(CommandBuffer, double, double, double)}: the camera is set, the mountains, at their distance, then the
 * pillars are drawn. The game computes no screen position, no scale and no draw order: the depth layer places each
 * pillar with its bottom center on its world point, scales it, hides those behind the camera or outside the frame and
 * draws the farthest first.
 * </p>
 *
 * <p>
 * The frame is {@value #WIDTH} by {@value #HEIGHT} pixels and the view {@link #VIEW_WIDTH} meters wide: 16 pixels per
 * meter at the reference depth, 20 m, where a sprite has its authored size. The pillar image, 16 by 48 pixels, is
 * 1 m wide and 3 m tall there. {@link #PILLARS} pillars stand on the floor ({@code y = 0}), alternately
 * {@link #HALF_WIDTH} m to the left and to the right, the first at {@code z = 20} and one every {@link #SPACING} m.
 * With the camera at {@code (0, 1.5, 0)}, the first pillar is drawn at its authored size, its foot at
 * {@code (112, 114)}; with the camera 10 m forward it is twice as large, its foot at {@code (64, 138)}; half a meter
 * before it, it is nearer than the near limit and no longer drawn. The mountains, {@link #MOUNTAINS_DEPTH} m away,
 * follow the camera by a twentieth of what an object at the reference depth does: 0.8 pixel per meter, where the
 * first pillar moves by 16 or more.
 * </p>
 *
 * <p>
 * Headless: the commands are those of the frame, given by the caller, who owns the image cache. The images are
 * loaded at creation and released by {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthSceneExample
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Width of the view at the reference depth, in meters: 16 pixels per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** Pillar, 16 by 48 pixels: 1 m by 3 m at the reference depth. */
    public static final ResourceKey PILLAR = new ResourceKey("depth/pillar.png");
    /** Mountains, 160 by 60 pixels, repeated side by side. */
    public static final ResourceKey MOUNTAINS = new ResourceKey("depth/mountains.png");
    /** Number of pillars. */
    public static final int PILLARS = 8;
    /** Distance of the pillars from the axis of the way, in meters. */
    public static final double HALF_WIDTH = 3.0;
    /** Depth of the first pillar, in meters: the reference depth of a camera at the origin. */
    public static final double FIRST_Z = 20.0;
    /** Depth between two pillars, in meters. */
    public static final double SPACING = 6.0;
    /** Distance of the mountains from the camera, in meters. */
    public static final double MOUNTAINS_DEPTH = 400.0;
    /** Top of the mountains with the camera on the floor, in pixels: their foot is then on the horizon. */
    public static final double MOUNTAINS_TOP = 30.0;
    /** Render layer of the mountains. */
    public static final int BACKGROUND_LAYER = 0;
    /** Render layer of the pillars. */
    public static final int SCENE_LAYER = 1;

    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
    /** The pillars. */
    private final DepthLayer scene = new DepthLayer(projection, PILLARS);
    /** The pillar image. */
    private final Image pillarImage;
    /** The mountains image. */
    private final Image mountainsImage;
    /** The mountains, a background at its distance. */
    private final ParallaxLayer background;

    /**
     * Creates the scene.
     *
     * @param cache The image cache of the game, holding the two images (never {@code null}).
     */
    public DepthSceneExample(ImageCache cache)
    {
        super();

        pillarImage = cache.load(PILLAR);
        mountainsImage = cache.load(MOUNTAINS);
        final Sprite pillar = new Sprite(pillarImage);
        for (int i = 0; i < PILLARS; i++)
        {
            final double side = i % 2 == 0 ? -HALF_WIDTH : HALF_WIDTH;
            scene.add(pillar, side, 0.0, FIRST_Z + i * SPACING);
        }
        scene.setLayer(SCENE_LAYER);
        background = new ParallaxLayer(mountainsImage);
        background.setOffset(0.0, MOUNTAINS_TOP);
        background.setLayer(BACKGROUND_LAYER);
    }

    /**
     * Draws a frame seen from a camera position.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param cameraX The horizontal position of the camera in meters (finite).
     * @param cameraY The height of the camera in meters, Y up (finite).
     * @param cameraZ The depth of the camera in meters (finite).
     * @throws IllegalArgumentException If the buffer is {@code null} or a coordinate is not finite.
     */
    public void render(CommandBuffer commands, double cameraX, double cameraY, double cameraZ)
    {
        projection.setCamera(cameraX, cameraY, cameraZ);
        draw(commands);
    }

    /**
     * Draws a frame seen from the 2D camera of a game, with its shake and its zoom, as {@link DepthCameraExample} does.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param camera The 2D camera, of a frame of {@value #WIDTH} by {@value #HEIGHT} pixels (never {@code null}).
     * @param alpha The presentation factor of the frame, in [0, 1].
     * @param cameraZ The depth of the camera in meters (finite), which a 2D camera does not have.
     * @throws IllegalArgumentException If the buffer or the camera is {@code null}, the camera is of another frame, the
     *             factor is outside [0, 1], or the depth is not finite.
     */
    public void render(CommandBuffer commands, Camera camera, double alpha, double cameraZ)
    {
        projection.setCamera(camera, alpha, cameraZ);
        draw(commands);
    }

    /**
     * Draws the mountains, then the pillars, the camera of the projection being set.
     *
     * @param commands The command buffer of the frame.
     */
    private void draw(CommandBuffer commands)
    {
        background.render(commands, projection, MOUNTAINS_DEPTH);
        scene.render(commands);
    }

    /**
     * Returns the projection of the scene.
     *
     * @return The projection.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the depth layer of the pillars.
     *
     * @return The depth layer.
     */
    public DepthLayer getScene()
    {
        return scene;
    }

    /**
     * Releases the images.
     */
    public void close()
    {
        scene.clear();
        pillarImage.release();
        mountainsImage.release();
    }
}
