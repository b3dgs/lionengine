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

import java.util.List;
import java.util.Objects;

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.scenery.ThemeLoader;

/**
 * A landscape whose hours follow each other in a loop of {@value #PERIOD} seconds: the dawn, the day, the dusk, the
 * night, and the dawn again (REQ-RASTER-009, REQ-RASTER-011, REQ-DOC-001, ADR-0503, ADR-0511, features/themes.md).
 *
 * <p>
 * Four theme files give the sky and the tints of the hours, and name the same background file,
 * {@code raster/cycle/hills.json}, which the {@link ThemeCycle} draws once: each frame gives its layers, the ground
 * and the hero the tint of the hour ({@link ThemeCycle#getTintColor(String)}). The sun crosses the sky from the start
 * of the dawn to the start of the night, the moon and the stars take its place, the stars as bright as the night is
 * present. Clouds dim the hour ({@link #setClouds(double)}): one light over the cycle, which its sky and its tints
 * follow, and which the example gives to the lights it draws. Nothing is allocated while the hours pass: the colors of
 * the sky are computed when the hour goes to another of the 64 steps of a fade, or when the light changes. A game with
 * a tile map gives it the line palette of the cycle once, as {@link ThemeFadeExample} does with the one of its fade.
 * Headless: the caller owns the resources, the image cache and the texture store; {@link #close()} releases the rest.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeCycleExample implements AutoCloseable
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels: the lines of the themes. */
    public static final int HEIGHT = 240;
    /** Line of the horizon, the one of the background file. */
    public static final int HORIZON = 200;
    /** Phase of the dawn. */
    public static final int DAWN = 0;
    /** Phase of the day. */
    public static final int DAY = 1;
    /** Phase of the dusk. */
    public static final int DUSK = 2;
    /** Phase of the night. */
    public static final int NIGHT = 3;
    /** Seconds of a whole turn of the hours. */
    public static final double PERIOD = 240.0;
    /** Render layer of the sun, the moon and the stars: between the sky and the clouds. */
    public static final int LIGHTS_LAYER = -1;
    /** Render layer of the ground and the hero, over the hills. */
    public static final int GROUND_LAYER = 3;

    /** Name of the layer of the clouds, and of their tint in the themes. */
    private static final String CLOUDS = "clouds";
    /** Name of the layer of the mountains, and of their tint in the themes. */
    private static final String MOUNTAINS = "mountains";
    /** Name of the layer of the hills, and of their tint in the themes. */
    private static final String HILLS = "hills";
    /** Seconds of the dawn and of the dusk alone. */
    private static final double SHORT_HOLD = 10.0;
    /** Seconds of the day alone. */
    private static final double DAY_HOLD = 70.0;
    /** Seconds of the night alone. */
    private static final double NIGHT_HOLD = 40.0;
    /** Seconds of a fade. */
    private static final double FADE = 30.0;
    /** Seconds of the fade from the night to the dawn. */
    private static final double SUNRISE = 20.0;
    /** Top of the ground, in pixels: the horizon. */
    private static final float GROUND_TOP = 200.0F;
    /** Width of the ground, in pixels: that of the frame. */
    private static final float GROUND_WIDTH = 320.0F;
    /** Height of the ground, in pixels: to the bottom of the frame. */
    private static final float GROUND_HEIGHT = 40.0F;
    /** Part of the light the thickest clouds take. */
    private static final double OVERCAST = 0.6;
    /** The darkest grey over black: a level multiplied by it gives a grey. */
    private static final int GREY = 0x010101;
    /** Color of the sun. */
    private static final int SUN = 0xFFFFE8A0;
    /** Color of the moon. */
    private static final int MOON = 0xFFD8E0F0;
    /** Radius of the sun and of the moon, in pixels. */
    private static final float RADIUS = 9.0F;
    /** Height of the path of the sun and of the moon over the horizon, in pixels. */
    private static final double PATH_HEIGHT = 170.0;
    /** Factor of a parabola that reaches 1 at the middle of [0, 1]. */
    private static final double PARABOLA = 4.0;
    /** Number of stars. */
    private static final int STARS = 24;
    /** Columns between two stars, modulo the width of the frame. */
    private static final int STAR_COLUMNS = 73;
    /** Lines between two stars, modulo {@link #STAR_HEIGHT}. */
    private static final int STAR_LINES = 37;
    /** Height of the part of the sky with stars, in pixels. */
    private static final int STAR_HEIGHT = 120;
    /** The color white, without its opacity. */
    private static final int WHITE = 0xFFFFFF;
    /** Maximum opacity. */
    private static final int OPAQUE = 255;
    /** Shift of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;

    /** The themes, in the order of the phases. */
    private final List<Theme> themes;
    /** The cycle. */
    private final ThemeCycle cycle;
    /** What draws the sun, the moon, the stars and the ground. */
    private final Shapes shapes;
    /** The image of the hero. */
    private final Image image;
    /** The hero. */
    private final Sprite hero;

    /**
     * Creates the example at the start of the dawn.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources, on the thread that owns it (never
     *            {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     */
    public ThemeCycleExample(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        // #region theme-cycle
        final ThemeLoader loader = new ThemeLoader(resources);
        themes = List.of(create(loader, "dawn", cache, textures),
                         create(loader, "day", cache, textures),
                         create(loader, "dusk", cache, textures),
                         create(loader, "night", cache, textures));
        cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(themes.get(DAWN), SHORT_HOLD, FADE),
                                       new ThemeCycle.Phase(themes.get(DAY), DAY_HOLD, FADE),
                                       new ThemeCycle.Phase(themes.get(DUSK), SHORT_HOLD, FADE),
                                       new ThemeCycle.Phase(themes.get(NIGHT), NIGHT_HOLD, SUNRISE)));
        // #endregion theme-cycle

        shapes = new Shapes(textures);
        image = cache.load(RasterArt.HERO_IMAGE);
        hero = new Sprite(image);
        hero.setLayer(GROUND_LAYER);
    }

    /**
     * Creates the theme of an hour.
     *
     * @param loader The loader of the theme files.
     * @param name The name of the file.
     * @param cache The image cache.
     * @param textures The texture store.
     * @return The theme.
     */
    private static Theme create(ThemeLoader loader, String name, ImageCache cache, TextureStore textures)
    {
        return new Theme(loader.load(new ResourceKey("raster/cycle/" + name + ".json")), cache, textures, HEIGHT);
    }

    /**
     * Advances the hours, and the clouds.
     *
     * @param seconds The elapsed time, in seconds.
     */
    public void update(double seconds)
    {
        cycle.update(seconds);
    }

    /**
     * Sets how thick the clouds are: the light of every hour goes from white to a grey.
     *
     * @param amount The amount, in {@code [0, 1]}: {@code 0} for a clear sky, the default.
     */
    public void setClouds(double amount)
    {
        // #region theme-light
        final int level = (int) Math.round(OPAQUE * (1.0 - amount * OVERCAST));
        cycle.setLight(level * GREY);
        // #endregion theme-light
    }

    /**
     * Draws a frame in the light of the hour.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels.
     */
    public void render(CommandBuffer commands, double scrollX)
    {
        // #region theme-tint
        final Background background = Objects.requireNonNull(cycle.getBackground());
        background.getParallax(CLOUDS).setTint(cycle.getTintColor(CLOUDS));
        background.getParallax(MOUNTAINS).setTint(cycle.getTintColor(MOUNTAINS));
        background.getParallax(HILLS).setTint(cycle.getTintColor(HILLS));
        hero.setTint(cycle.getTintColor("hero"));
        cycle.render(commands, scrollX, 0.0, WIDTH, HEIGHT);
        // #endregion theme-tint

        renderStars(commands);
        final double night = cycle.getStart(NIGHT);
        final double time = cycle.getCycleTime();
        if (time < night)
        {
            renderLight(commands, SUN, time / night);
        }
        else
        {
            renderLight(commands, MOON, (time - night) / (PERIOD - night));
        }
        shapes.layer(GROUND_LAYER)
              .color(cycle.getTintColor("ground"))
              .fillRectangle(commands, 0.0F, GROUND_TOP, GROUND_WIDTH, GROUND_HEIGHT);
        hero.render(commands, WIDTH / 2.0, HORIZON + 1.0);
    }

    /**
     * Draws the stars, as bright as the night is present.
     *
     * @param commands The render commands of the frame.
     */
    private void renderStars(CommandBuffer commands)
    {
        final int opacity = (int) Math.round(cycle.getPresence(NIGHT) * OPAQUE);
        if (opacity > 0)
        {
            shapes.layer(LIGHTS_LAYER).color(Argb.multiply(opacity << ALPHA_SHIFT | WHITE, cycle.getLight()));
            for (int i = 0; i < STARS; i++)
            {
                final int x = i * STAR_COLUMNS % WIDTH;
                final int y = i * STAR_LINES % STAR_HEIGHT;
                shapes.fillRectangle(commands, (float) x, (float) y, 1.0F, 1.0F);
            }
        }
    }

    /**
     * Draws the sun or the moon on its path from the left of the horizon to its right.
     *
     * @param commands The render commands of the frame.
     * @param color The color.
     * @param part The part of the path done, in {@code [0, 1]}.
     */
    private void renderLight(CommandBuffer commands, int color, double part)
    {
        final double height = PATH_HEIGHT * PARABOLA * part * (1.0 - part);
        shapes.layer(LIGHTS_LAYER).color(Argb.multiply(color, cycle.getLight()));
        shapes.fillCircle(commands, (float) (part * WIDTH), (float) (HORIZON - height), RADIUS);
    }

    /**
     * Returns the cycle.
     *
     * @return The cycle, to start at an hour, to change its speed and to read where it is.
     */
    public ThemeCycle getCycle()
    {
        return cycle;
    }

    /**
     * Releases the cycle, then the themes, the shapes and the hero. Idempotent.
     */
    @Override
    public void close()
    {
        if (!cycle.isClosed())
        {
            cycle.close();
            for (final Theme theme : themes)
            {
                theme.close();
            }
            shapes.close();
            image.release();
        }
    }
}
