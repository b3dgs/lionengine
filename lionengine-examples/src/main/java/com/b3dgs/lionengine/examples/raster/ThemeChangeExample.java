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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.graphics.ThemeView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A level whose theme changes once, when the evening falls, in {@value #SECONDS} seconds (REQ-RASTER-006, REQ-DOC-001,
 * ADR-0439, ADR-0461).
 *
 * <p>
 * The scene holds one {@link ThemeView}, which it updates and draws at each frame without asking what it is: the theme
 * of the day, then the {@link ThemeFade} to the dusk while it runs, then the theme of the dusk alone. The fade owns
 * only its own line palette: it is closed when it ends, the two themes stay the ones of the scene, which closes them.
 * The files are those of {@link ThemeFadeExample}, which fades by the position of the camera and draws a tile map in
 * the colors of the fade. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeChangeExample implements AutoCloseable
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = ThemeFadeExample.WIDTH;
    /** Height of the logical frame, in pixels: the lines of the themes. */
    public static final int HEIGHT = ThemeFadeExample.HEIGHT;
    /** Duration of the change, in seconds. */
    public static final double SECONDS = 2.0;

    /** The theme of the day. */
    private final Theme day;
    /** The theme of the dusk. */
    private final Theme dusk;
    /** What the scene draws: a theme, or the fade between the two. */
    private ThemeView view;
    /** The fade that runs, {@code null} for none. */
    private ThemeFade fade;

    /**
     * Creates the scene, in the theme of the day.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources (never {@code null}).
     * @param textures The texture store of the render backend, which holds raster resources (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     */
    public ThemeChangeExample(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        final ThemeLoader loader = new ThemeLoader(resources);
        day = new Theme(loader.load(ThemeFadeExample.DAY), cache, textures, HEIGHT);
        dusk = new Theme(loader.load(ThemeFadeExample.DUSK), cache, textures, HEIGHT);
        view = day;
    }

    /**
     * Lets the evening fall: the view becomes the fade from the day to the dusk. Does nothing after the first call.
     */
    public void startEvening()
    {
        if (view == day)
        {
            fade = new ThemeFade(day, dusk);
            fade.start(SECONDS);
            view = fade;
        }
    }

    /**
     * Plays a step: the view advances, and the dusk takes the place of a fade that ended.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        view.update(stepSeconds);
        if (fade != null && !fade.isRunning())
        {
            fade.close();
            fade = null;
            view = dusk;
        }
    }

    /**
     * Draws a frame, whichever the view is.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels.
     */
    public void render(CommandBuffer commands, double scrollX)
    {
        view.render(commands, scrollX, 0.0, WIDTH, HEIGHT);
    }

    /**
     * Returns what the scene draws, for the tints of its objects and the water.
     *
     * @return The theme or the fade of the moment.
     */
    public ThemeView getView()
    {
        return view;
    }

    /**
     * Closes the fade that runs, then the two themes. Idempotent.
     */
    @Override
    public void close()
    {
        view.close();
        dusk.close();
        day.close();
    }
}
