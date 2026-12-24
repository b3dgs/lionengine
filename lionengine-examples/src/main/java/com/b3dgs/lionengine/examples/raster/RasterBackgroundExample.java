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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * A landscape whose every color changes with the hour, line by line: the layers of a background read from a file and
 * the props of a depth layer drawn with the line palette of a theme cycle (REQ-RASTER-010, REQ-DOC-001, ADR-0505).
 *
 * <p>
 * A tint multiplies a whole image by one color; a raster replaces each of its colors by another, which may change with
 * the line of the frame: by day the rock of the mountains is lost in the haze at their foot, by night the snow stays
 * bright on dark rock. {@link RasterHours} holds the hours. Once, each layer of the background and the sprite of the
 * props take the index map of their image and the line palette of the cycle ({@link ParallaxLayer#setRaster},
 * {@link Sprite#setRaster}); each frame, the palette is resolved once, and everything is drawn as before. The images
 * are drawn once, in their colors of the day, and nothing is allocated per frame.
 * </p>
 *
 * <p>
 * Headless: the caller owns the resources, the image cache and the texture store; {@link #close()} releases the rest.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterBackgroundExample implements AutoCloseable
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Line of the horizon, the one of the background file. */
    public static final int HORIZON = 120;
    /** Render layer of the ground, over the background. */
    public static final int GROUND_LAYER = 2;
    /** Render layer of the pillars. */
    public static final int PROPS_LAYER = 3;
    /** Number of pillars. */
    public static final int PILLARS = 6;

    /** Top of the ground, in pixels: the horizon. */
    private static final float GROUND_TOP = 120.0F;
    /** Width of the ground, in pixels: that of the frame. */
    private static final float GROUND_WIDTH = 320.0F;
    /** Height of the ground, in pixels: to the bottom of the frame. */
    private static final float GROUND_HEIGHT = 60.0F;
    /** Width of the view at the reference depth, in meters: 16 pixels per meter. */
    private static final double VIEW_WIDTH = 20.0;
    /** Height of the camera, in meters. */
    private static final double EYE = 1.6;
    /** Distance of the pillars from the axis of the way, in meters. */
    private static final double SIDE = 4.0;
    /** Depth of the first pillar, in meters. */
    private static final double FIRST_Z = 12.0;
    /** Depth between two pillars, in meters. */
    private static final double SPACING = 5.0;

    /** The hours. */
    private final RasterHours hours;
    /** The projection of the pillars. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
    /** The pillars. */
    private final DepthLayer props = new DepthLayer(projection, PILLARS);
    /** What draws the ground. */
    private final Shapes shapes;
    /** The image of the pillars. */
    private final Image pillarImage;

    /**
     * Creates the example at the start of the day.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources, on the thread that owns it (never
     *            {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     */
    public RasterBackgroundExample(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        hours = new RasterHours(resources, cache, textures, HEIGHT);
        shapes = new Shapes(textures);
        pillarImage = cache.load(new ResourceKey("depth/pillar.png"));

        // #region raster-background
        final LinePalette palette = hours.getCycle().getLinePalette();
        final Background background = hours.getCycle().getBackground();
        final ParallaxLayer clouds = background.getParallax("clouds");
        clouds.setRaster(hours.bake(cache, clouds.getImage()), palette);
        final ParallaxLayer mountains = background.getParallax("mountains");
        mountains.setRaster(hours.bake(cache, mountains.getImage()), palette);
        final Sprite pillar = new Sprite(pillarImage);
        pillar.setRaster(hours.bake(cache, pillarImage), palette);
        // #endregion raster-background

        for (int i = 0; i < PILLARS; i++)
        {
            props.add(pillar, i % 2 == 0 ? -SIDE : SIDE, 0.0, FIRST_Z + i * SPACING);
        }
        props.setLayer(PROPS_LAYER);
        projection.setVanishingPoint(WIDTH / 2.0, HORIZON);
    }

    /**
     * Advances the hours, and the clouds.
     *
     * @param seconds The elapsed time, in seconds.
     */
    public void update(double seconds)
    {
        hours.getCycle().update(seconds);
    }

    /**
     * Draws a frame in the colors of the hour.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param cameraX The horizontal position of the camera, in meters.
     */
    public void render(CommandBuffer commands, double cameraX)
    {
        final ThemeCycle cycle = hours.getCycle();
        hours.resolve();
        cycle.render(commands, cameraX * projection.getPixelsPerUnit(), 0.0, WIDTH, HEIGHT);
        shapes.layer(GROUND_LAYER)
              .color(cycle.getTintColor("ground"))
              .fillRectangle(commands, 0.0F, GROUND_TOP, GROUND_WIDTH, GROUND_HEIGHT);
        projection.setCamera(cameraX, EYE, 0.0);
        props.render(commands);
    }

    /**
     * Returns the hours.
     *
     * @return The hours, whose cycle tells and sets the time.
     */
    public RasterHours getHours()
    {
        return hours;
    }

    /**
     * Releases the hours, the shapes and the image of the pillars. Idempotent.
     */
    @Override
    public void close()
    {
        if (!pillarImage.isReleased())
        {
            hours.close();
            shapes.close();
            pillarImage.release();
        }
    }
}
