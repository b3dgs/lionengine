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

import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundDefinition;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A background read from its definition file, drawn through the render commands, then given a deeper floor while it
 * runs, which keeps its place (REQ-EDIT-002, REQ-DEF-002, REQ-SPRITE-012, REQ-FLOOR-001, REQ-DOC-001, ADR-0355).
 *
 * <p>
 * The file {@code graphics/background/valley.json} is of format {@code lionengine.background}, version 1: a ceiling of
 * clouds and a floor in perspective, and mountains standing on the horizon, over the images of the perspective floor
 * example ({@code floor/clouds.png}, {@code floor/floor.png} and {@code floor/mountains.png}):
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.background",
 *   "version": 1,
 *   "horizon": 264,
 *   "parallax": [
 *     { "name": "mountains", "image": "floor/mountains.png", "follow": "floor", "factor": { "y": 0.0 },
 *       "anchor": "HORIZON", "align": "BOTTOM", "layer": 1 }
 *   ],
 *   "perspective": [
 *     { "name": "clouds", "image": "floor/clouds.png", "orientation": "CEILING",
 *       "factor": { "near": 1.0, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "drift": 16.0, "layer": 0 },
 *     { "name": "floor", "image": "floor/floor.png",
 *       "factor": { "near": 1.0, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "anchor": "HORIZON", "layer": 2 }
 *   ]
 * }
 * </pre>
 *
 * <p>
 * The floor starts at the horizon, row {@code 264} of the {@value #WIDTH} by {@value #HEIGHT} frame; the mountains
 * stand on it, their bottom edge on the horizon, and follow the far edge of the floor,
 * {@code factor.near * scale.far / scale.near} of the scroll; the clouds take the top of the frame and drift by
 * themselves. {@link BackgroundLoader#load(Resources, ResourceKey)} reads the file, {@link Background} loads the three
 * images through the image cache of the game and builds the layers. A step is {@link #update(double)}: the view
 * scrolls to the right at {@value #SCROLL_SPEED} pixels per second and the clouds drift. A frame is
 * {@link #render(CommandBuffer)}.
 * </p>
 *
 * <p>
 * {@link #deepen()} reads {@code graphics/background/valley-deeper.json}, the same layers with the near scale of the
 * floor at {@code 3}, and gives it to the background, as the live reloader of a file changed in the editor does: the
 * floor keeps its place at the scroll of the last frame and spreads from there by its new scales, and the mountains
 * follow its new far edge. Headless: the caller owns the resources and the image cache, and gives the command buffer;
 * {@link #close()} releases the images.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundExample implements AutoCloseable
{
    /** Key of the background file. */
    public static final ResourceKey VALLEY = new ResourceKey("graphics/background/valley.json");
    /** Key of the background file with a deeper floor. */
    public static final ResourceKey DEEPER = new ResourceKey("graphics/background/valley-deeper.json");
    /** Width of the logical frame, in pixels: the size of the showcase games. */
    public static final int WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 360;
    /** Speed of the scroll to the right, in pixels per second. */
    public static final double SCROLL_SPEED = 64.0;

    /** The resources of the files. */
    private final Resources resources;
    /** The background. */
    private final Background background;
    /** Horizontal scroll, in pixels. */
    private double scroll;

    /**
     * Creates the example: reads the background file and builds the background.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources, on the thread that owns it (never
     *            {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If the file is invalid.
     */
    public BackgroundExample(Resources resources, ImageCache cache)
    {
        super();

        this.resources = resources;
        // #region background-load
        final BackgroundDefinition valley = BackgroundLoader.load(resources, VALLEY);
        background = new Background(valley, cache);
        // #endregion background-load
    }

    /**
     * Plays a step: the view scrolls and the clouds drift.
     *
     * @param seconds The step, in seconds, finite and at least {@code 0}.
     */
    public void update(double seconds)
    {
        background.advance(seconds);
        scroll += SCROLL_SPEED * seconds;
    }

    /**
     * Draws a frame at the scroll of the last step.
     *
     * @param commands The render commands of the frame (never {@code null}).
     */
    public void render(CommandBuffer commands)
    {
        background.render(commands, scroll, 0.0, WIDTH, HEIGHT);
    }

    /**
     * Gives the background the file with a deeper floor: the floor keeps its place at the scroll of the last frame.
     *
     * @throws com.b3dgs.lionengine.DefinitionException If the file is invalid.
     */
    public void deepen()
    {
        // #region background-definition
        final BackgroundDefinition deeper = BackgroundLoader.load(resources, DEEPER);
        background.setDefinition(deeper);
        // #endregion background-definition
    }

    /**
     * Returns the background.
     *
     * @return The background, for its layers by name.
     */
    public Background getBackground()
    {
        return background;
    }

    /**
     * Returns the horizontal scroll.
     *
     * @return The scroll of the last step, in pixels.
     */
    public double getScroll()
    {
        return scroll;
    }

    /**
     * Releases the images of the background. Idempotent.
     */
    @Override
    public void close()
    {
        background.close();
    }
}
