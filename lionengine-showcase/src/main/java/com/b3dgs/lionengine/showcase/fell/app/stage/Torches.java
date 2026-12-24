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
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The fire of the two torches: it catches at dusk and goes out after the dawn; its flames, its light on the ground and
 * on what stands near, stronger in the night, and the embers that climb over it.
 */
final class Torches
{
    /** Place of the torch of the right, in meters; the other one is on the other side. */
    static final double PLACE = 4.2;
    /** Depth of the torches, in meters. */
    static final double DEPTH = 2.0;

    /** Number of torches. */
    private static final int COUNT = 2;
    /** Height of the foot of a flame, in meters. */
    private static final double BASKET = 1.72;
    /** Height of the middle of the light, in meters. */
    private static final double HEART = 2.0;
    /** Distance the flames are drawn for, in meters. */
    private static final double DISTANCE = 12.0;
    /** Presence of the day under which the torches burn. */
    private static final double DARK = 0.5;
    /** Fires that catch in a second. */
    private static final double CATCH = 1.4;
    /** Frames of a flame in a second. */
    private static final double RATE = 12.0;
    /** Frames between the two flames. */
    private static final int SHIFT = 5;
    /** Color of the light on what stands near. */
    private static final int HALO_LIGHT = 0xFFFF8F33;
    /** Color of the light on the ground. */
    private static final int POOL_LIGHT = 0xFFFF8029;
    /** Strength of the light at dusk. */
    private static final double DUSK_LIGHT = 0.24;
    /** Strength the night adds. */
    private static final double NIGHT_LIGHT = 0.26;
    /** Part of the strength that flickers. */
    private static final double FLICKER = 0.08;
    /** Speed of the flicker, in degrees per second. */
    private static final double FLICKER_SPEED = 780.0;
    /** Strength a fog adds to the light around a torch. */
    private static final double FOG_LIGHT = 0.7;
    /** Width it adds. */
    private static final double FOG_WIDTH = 0.35;
    /** Width of the light on the ground, for that of its picture. */
    private static final double POOL_WIDTH = 1.5;
    /** Height of the light on the ground, for that of its picture. */
    private static final double POOL_HEIGHT = 0.24;
    /** Embers over a torch. */
    private static final int EMBERS = 7;
    /** Lives of an ember in a second. */
    private static final double EMBER_RATE = 0.55;
    /** Part of a life between two embers: they never climb together. */
    private static final double EMBER_SHIFT = 0.382;
    /** Height an ember climbs, in meters. */
    private static final double EMBER_CLIMB = 1.5;
    /** Way of an ember with the wind, in meters. */
    private static final double EMBER_WIND = 0.5;
    /** Way the strongest wind adds, in meters. */
    private static final double EMBER_GALE = 2.6;
    /** Degrees the strongest wind bends a flame by. */
    private static final double BEND = 42.0;
    /** Sway of an ember, in meters. */
    private static final double EMBER_SWAY = 0.1;
    /** Degrees of the sway of an ember in its life. */
    private static final double EMBER_TURN = 540.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;

    /** The cycle of the hours. */
    private final ThemeCycle cycle;
    /** The projection. */
    private final Projection projection;
    /** The weather. */
    private final Weather weather;
    /** The flames. */
    private final Sprite flame;
    /** The embers. */
    private final Sprite ember;
    /** The light. */
    private final Sprite glow;
    /** How much the torches burn, from {@code 0} to {@code 1}. */
    private double fire;

    /**
     * Loads the fire.
     *
     * @param pictures The pictures.
     * @param cycle The cycle of the hours.
     * @param projection The projection.
     * @param weather The weather.
     */
    Torches(Pictures pictures, ThemeCycle cycle, Projection projection, Weather weather)
    {
        super();

        this.cycle = cycle;
        this.projection = projection;
        this.weather = weather;
        final SpriteSheet sheet = pictures.sheet("flame");
        flame = new Sprite(sheet);
        flame.setPivot(sheet.getCellWidth() / 2.0, sheet.getCellHeight());
        ember = new Sprite(pictures.sheet("embers"));
        glow = pictures.light("glow");
    }

    /**
     * Lights or puts out the torches at once, for the hour a match starts at.
     */
    void start()
    {
        fire = isDark() ? 1.0 : 0.0;
    }

    /**
     * Tells whether it is dark enough for the torches.
     *
     * @return {@code true} from the middle of the fall of the day to the middle of the end of the dawn, in a
     *         storm and in a fog.
     */
    private boolean isDark()
    {
        return cycle.getPresence(Hours.DAY) < DARK || weather.isDark();
    }

    /**
     * Makes the fire catch or go out with the hour.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        fire = Math.clamp(fire + (isDark() ? CATCH : -CATCH) * step, 0.0, 1.0);
    }

    /**
     * Returns how much the torches burn.
     *
     * @return {@code 0} when they are out, {@code 1} when they burn.
     */
    double getFire()
    {
        return fire;
    }

    /**
     * Draws the fire.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param time The time of what the wind moves, in seconds.
     */
    void render(CommandBuffer commands, int layer, double time)
    {
        if (fire > 0.0)
        {
            for (int i = 0; i < COUNT; i++)
            {
                final double x = i == 0 ? -PLACE : PLACE;
                renderLight(commands, layer, x, time + i);
                flame.setFrame((int) (time * RATE + i * SHIFT) % flame.getFrameCount());
                final double scale = projection.getScale(DEPTH) * DISTANCE / StageCamera.DISTANCE;
                flame.setScale(scale, scale * fire);
                // Counter-clockwise: the wind to the right bends the flame to the right.
                flame.setRotation(-BEND * weather.getWind());
                flame.setLayer(layer + Layers.FLAMES);
                flame.render(commands, projection.toScreenX(x, DEPTH), projection.toScreenY(BASKET, DEPTH));
                renderEmbers(commands, layer + Layers.MOTES, x, time * EMBER_RATE + i * DARK);
            }
        }
    }

    /**
     * Draws the light of a torch, around it and on the ground.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param x The place of the torch, in meters.
     * @param time The time of its flicker, in seconds.
     */
    private void renderLight(CommandBuffer commands, int layer, double x, double time)
    {
        final double flicker = 1.0 - FLICKER * (1.0 + Angles.sin(time * FLICKER_SPEED % TURN));
        final double night = DUSK_LIGHT + NIGHT_LIGHT * cycle.getPresence(Hours.NIGHT);
        final double scale = projection.getScale(DEPTH);
        // In a fog the light hangs in the air around the torch.
        final double fog = weather.getFog();
        final double wide = scale * (1.0 + FOG_WIDTH * fog);
        glow.setAlpha(fire * night * flicker * (1.0 + FOG_LIGHT * fog));
        glow.setTint(HALO_LIGHT);
        glow.setScale(wide, wide);
        glow.setLayer(layer + Layers.HALOS);
        glow.render(commands, projection.toScreenX(x, DEPTH), projection.toScreenY(HEART, DEPTH));
        commands.blend(BlendMode.ADDITIVE);
        glow.setTint(POOL_LIGHT);
        glow.setScale(scale * POOL_WIDTH, scale * POOL_HEIGHT);
        glow.setLayer(layer + Layers.POOLS);
        glow.render(commands, projection.toScreenX(x, DEPTH), projection.toScreenY(0.0, DEPTH));
        commands.blend(BlendMode.ADDITIVE);
    }

    /**
     * Draws the embers over a torch.
     *
     * @param commands The render commands.
     * @param layer Their layer.
     * @param x The place of the torch, in meters.
     * @param lives The lives of an ember since the start.
     */
    private void renderEmbers(CommandBuffer commands, int layer, double x, double lives)
    {
        ember.setLayer(layer);
        final double way = EMBER_WIND + EMBER_GALE * weather.getWind();
        for (int i = 0; i < EMBERS; i++)
        {
            final double age = (lives + i * EMBER_SHIFT) % 1.0;
            final double sway = EMBER_SWAY * Angles.sin((age * EMBER_TURN + i * TURN * EMBER_SHIFT) % TURN);
            ember.setFrame((int) (age * ember.getFrameCount()));
            ember.setAlpha(fire * (1.0 - age * age));
            ember.render(commands,
                         projection.toScreenX(x + sway + age * age * way, DEPTH),
                         projection.toScreenY(BASKET + DARK + age * EMBER_CLIMB, DEPTH));
        }
    }
}
