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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ParallaxLayer;

/**
 * A background in parallax: far mountains at a tenth of the scroll, drifting clouds and near hills at half of it
 * (REQ-SPRITE-012, ADR-0136).
 *
 * <p>
 * The frame is {@value #WIDTH} by {@value #HEIGHT} pixels. Each image is 160 pixels wide and repeats side by side to
 * cover the frame. At a scroll of {@value #SCROLL} pixels, after {@value #SECONDS} seconds of drift, the mountains
 * moved by 30 pixels, the hills by 150 and the clouds by 150 to the left plus their drift of 40 pixels to the right.
 * The layers draw into the render commands of the frame, each on its layer; the caller keeps the images loaded and
 * releases them. Headless; the commands are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParallaxExample
{
    /** Width of the frame. */
    public static final int WIDTH = 320;
    /** Height of the frame. */
    public static final int HEIGHT = 180;
    /** Mountains, 160 by 80 pixels. */
    public static final ResourceKey MOUNTAINS = new ResourceKey("images/mountains.png");
    /** Clouds, 160 by 40 pixels. */
    public static final ResourceKey CLOUDS = new ResourceKey("images/clouds.png");
    /** Hills, 160 by 60 pixels. */
    public static final ResourceKey HILLS = new ResourceKey("images/hills.png");
    /** Scroll of the view, in pixels. */
    public static final int SCROLL = 300;
    /** Drift time, in seconds. */
    public static final int SECONDS = 4;
    /** Rows of a band of the hills. */
    public static final int BAND = 16;

    /** Capacity of the commands. */
    private static final int CAPACITY = 16;
    /** Part of the scroll followed by the mountains. */
    private static final double FAR = 0.1;
    /** Part of the scroll followed by the clouds and the hills. */
    private static final double NEAR = 0.5;
    /** Part of the scroll followed by the middle band of the hills. */
    private static final double MIDDLE = 0.25;
    /** Top of the mountains. */
    private static final double MOUNTAINS_TOP = 60.0;
    /** Top of the clouds. */
    private static final double CLOUDS_TOP = 10.0;
    /** Drift of the clouds, in pixels per second. */
    private static final double DRIFT = 10.0;
    /** Top of the hills. */
    private static final double HILLS_TOP = 120.0;

    /**
     * Private constructor.
     */
    private ParallaxExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding the three images.
     * @param textures The textures of the render backend.
     * @return The commands of the frame.
     */
    public static CommandBuffer run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final Image mountainImage = cache.load(MOUNTAINS);
        final Image cloudImage = cache.load(CLOUDS);
        final Image hillImage = cache.load(HILLS);
        final ParallaxLayer mountains = new ParallaxLayer(mountainImage);
        mountains.setFactor(FAR, 0.0);
        mountains.setOffset(0.0, MOUNTAINS_TOP);
        mountains.setLayer(0);
        final ParallaxLayer clouds = new ParallaxLayer(cloudImage);
        clouds.setFactor(NEAR, 0.0);
        clouds.setOffset(0.0, CLOUDS_TOP);
        clouds.setDrift(DRIFT, 0.0);
        clouds.setLayer(1);
        final ParallaxLayer hills = new ParallaxLayer(hillImage);
        // The hills follow the scroll as the clouds do, on the layer above them.
        hills.setFactor(clouds.getFactorX(), clouds.getFactorY());
        hills.setOffset(0.0, HILLS_TOP);
        hills.setLayer(clouds.getLayer() + 1);

        clouds.update(SECONDS);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        mountains.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);
        clouds.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);
        hills.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);

        mountainImage.release();
        cloudImage.release();
        hillImage.release();
        return commands;
    }

    /**
     * Draws the hills alone, cut into bands: the far rows at the top of the image follow less of the scroll than the
     * near ones under them, so that one image gives a slope in depth ({@link ParallaxLayer#setBands(int[], double[])},
     * ADR-0461).
     *
     * @param resources The resources, holding the image of the hills.
     * @param textures The textures of the render backend.
     * @return The commands of the frame: the {@value #BAND} first rows, the {@value #BAND} next ones, then the rest.
     */
    public static CommandBuffer runBands(Resources resources, TextureStore textures)
    {
        final Image image = new ImageCache(resources, textures).load(HILLS);
        final ParallaxLayer hills = new ParallaxLayer(image);
        hills.setFactor(NEAR, 0.0);
        hills.setOffset(0.0, HILLS_TOP);
        hills.setBands(new int[]
        {
            BAND, BAND
        }, new double[]
        {
            FAR, MIDDLE
        });
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        hills.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);
        image.release();
        return commands;
    }
}
