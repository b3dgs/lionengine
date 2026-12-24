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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The lights of the sky: the sun from the dawn to the dusk and the moon by night, each on an arc from the left to the
 * right, that rises and sets behind the mountains, with its glow; and the glow of the horizon under a low sun.
 *
 * <p>
 * The places are read from the time of the cycle: nothing is kept between two frames.
 * </p>
 */
final class Sky
{
    /** Group of the tint of the sun and of its glow. */
    static final String SUN = "sun";
    /** Group of the tint of the moon. */
    static final String MOON = "moon";

    /** Half a turn, the arc of a light, in degrees. */
    private static final double ARC = 180.0;
    /** Line a light rises from and sets at, hidden by the mountains. */
    private static final double FOOT = 200.0;
    /** Seconds before the dawn the sun rises at. */
    private static final double SUN_RISE = 20.0;
    /** Seconds the sun is up. */
    private static final double SUN_TIME = 168.0;
    /** Column the sun rises at. */
    private static final double SUN_LEFT = 176.0;
    /** Columns the sun crosses. */
    private static final double SUN_WAY = 266.0;
    /** Lines the sun climbs. */
    private static final double SUN_HEIGHT = 142.0;
    /** Second of the cycle the moon rises at. */
    private static final double MOON_RISE = 146.0;
    /** Seconds the moon is up. */
    private static final double MOON_TIME = 102.0;
    /** Column the moon rises at. */
    private static final double MOON_LEFT = 206.0;
    /** Columns the moon crosses. */
    private static final double MOON_WAY = 262.0;
    /** Lines the moon climbs. */
    private static final double MOON_HEIGHT = 136.0;
    /** Line of the middle of the picture of the glow of the horizon, which holds only what the mountains let see. */
    private static final double GLOW_LINE = 121.0;
    /** Strength of the glow of the horizon. */
    private static final double HORIZON_GLOW = 0.6;
    /** Strength of the glow of the sun. */
    private static final double SUN_GLOW = 0.9;
    /** Part of the glows a fog or a dust takes: they leave pale discs. */
    private static final double PALE = 0.75;
    /** Strength of the glow of the moon. */
    private static final double MOON_GLOW = 0.42;
    /** Color of the glow of the moon. */
    private static final int MOON_LIGHT = 0xFF80A8FF;

    /**
     * Returns the part of its arc a light has done.
     *
     * @param cycle The cycle.
     * @param rise The second of the cycle it rises at, below {@code 0} for before the start of the cycle.
     * @param time The seconds it is up.
     * @return The part, in {@code [0, 1]} while it is up, above {@code 1} when it is not.
     */
    private static double getPart(ThemeCycle cycle, double rise, double time)
    {
        final double period = cycle.getPeriod();
        return (cycle.getCycleTime() - rise + period) % period / time;
    }

    /** The sun. */
    private final Sprite sunDisc;
    /** The moon. */
    private final Sprite moonDisc;
    /** The glow around them. */
    private final Sprite glow;
    /** The glow of the horizon. */
    private final Sprite wide;
    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The weather. */
    private final Weather weather;
    /** The low clouds of a bad weather, and the lightnings. */
    private final Overcast overcast;

    /**
     * Loads the lights.
     *
     * @param pictures The pictures.
     * @param hours The hours.
     * @param weather The weather.
     */
    Sky(Pictures pictures, Hours hours, Weather weather)
    {
        super();

        cycle = hours.getCycle();
        overcast = new Overcast(pictures, hours, weather);
        this.weather = weather;
        sunDisc = pictures.light(SUN);
        moonDisc = pictures.light(MOON);
        glow = pictures.light("glow");
        wide = pictures.light("horizon-glow");
    }

    /**
     * Tells whether the sun is up.
     *
     * @return {@code true} while it is on its arc.
     */
    boolean isSunUp()
    {
        return getPart(cycle, -SUN_RISE, SUN_TIME) <= 1.0;
    }

    /**
     * Returns the column of the sun.
     *
     * @return The column of its middle, on its arc.
     */
    double getSunX()
    {
        return SUN_LEFT + SUN_WAY * getPart(cycle, -SUN_RISE, SUN_TIME);
    }

    /**
     * Returns the line of the sun.
     *
     * @return The line of its middle, on its arc.
     */
    double getSunY()
    {
        return FOOT - SUN_HEIGHT * Angles.sin(ARC * getPart(cycle, -SUN_RISE, SUN_TIME));
    }

    /**
     * Tells whether the moon is up.
     *
     * @return {@code true} while it is on its arc.
     */
    boolean isMoonUp()
    {
        return getPart(cycle, MOON_RISE, MOON_TIME) <= 1.0;
    }

    /**
     * Returns the column of the moon.
     *
     * @return The column of its middle, on its arc.
     */
    double getMoonX()
    {
        return MOON_LEFT + MOON_WAY * getPart(cycle, MOON_RISE, MOON_TIME);
    }

    /**
     * Returns the line of the moon.
     *
     * @return The line of its middle, on its arc.
     */
    double getMoonY()
    {
        return FOOT - MOON_HEIGHT * Angles.sin(ARC * getPart(cycle, MOON_RISE, MOON_TIME));
    }

    /**
     * Moves the low clouds.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        overcast.update(step);
    }

    /**
     * Draws the lights that are up, then the low clouds over them.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     */
    void render(CommandBuffer commands, int layer)
    {
        // Under a whole cover, nothing of the sky shows: nothing is drawn.
        final double clear = 1.0 - weather.getVeil();
        if (clear > 0.0 && isSunUp())
        {
            final int light = cycle.getTintColor(SUN);
            final double halo = clear * getHalo();
            final double low = cycle.getPresence(Hours.DAWN) + cycle.getPresence(Hours.DUSK);
            draw(commands, wide, light, HORIZON_GLOW * low * halo, layer + Layers.SKY_GLOWS, getSunX(), GLOW_LINE);
            draw(commands, glow, light, SUN_GLOW * halo, layer + Layers.SKY_GLOWS, getSunX(), getSunY());
            draw(commands, sunDisc, light, 1.0, layer + Layers.SKY_LIGHTS, getSunX(), getSunY());
        }
        if (clear > 0.0 && isMoonUp())
        {
            final double night = cycle.getPresence(Hours.NIGHT);
            final double halo = MOON_GLOW * night * clear * getHalo();
            draw(commands, glow, MOON_LIGHT, halo, layer + Layers.SKY_GLOWS, getMoonX(), getMoonY());
            draw(commands, moonDisc, cycle.getTintColor(MOON), 1.0, layer + Layers.SKY_LIGHTS, getMoonX(), getMoonY());
        }
        overcast.render(commands, layer);
    }

    /**
     * Tells how much of their glows the haze leaves to the lights.
     *
     * @return The part.
     */
    private double getHalo()
    {
        return 1.0 - PALE * Math.min(1.0, weather.getFog() + weather.getDust());
    }

    /**
     * Draws a light.
     *
     * @param commands The render commands.
     * @param sprite The light.
     * @param tint Its color.
     * @param alpha Its strength; nothing is drawn at {@code 0}.
     * @param layer Its layer.
     * @param x The column of its middle.
     * @param y The line of its middle.
     */
    private static void draw(CommandBuffer commands,
                             Sprite sprite,
                             int tint,
                             double alpha,
                             int layer,
                             double x,
                             double y)
    {
        if (alpha > 0.0)
        {
            sprite.setTint(tint);
            sprite.setAlpha(Math.min(alpha, 1.0));
            sprite.setLayer(layer);
            sprite.render(commands, Math.rint(x), Math.rint(y));
        }
    }
}
