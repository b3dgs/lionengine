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
package com.b3dgs.lionengine.showcase.demos.background;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * A landscape of six layers, each following its own part of the scroll, the clouds cut into three bands.
 *
 * @since 11.0.0
 */
public final class ParallaxDemo implements Demo
{
    /** Number of layers. */
    static final int LAYER_COUNT = 6;

    /** Images of the layers, from the farthest. */
    private static final String[] NAMES =
    {
        "sky", "clouds", "mountains", "hills", "trees", "meadow"
    };
    /** Part of the horizontal scroll each layer follows. */
    private static final double[] FACTORS_X =
    {
        0.0, 0.1, 0.14, 0.3, 0.6, 1.0
    };
    /** Part of the vertical scroll each layer follows. */
    private static final double[] FACTORS_Y =
    {
        0.0, 0.1, 0.2, 0.4, 0.8, 1.0
    };
    /** Top of each layer without scroll, in pixels. */
    private static final int[] TOPS =
    {
        0, 22, 90, 135, 170, 250
    };
    /** Rows of each band of clouds, in pixels. */
    private static final int[] BANDS =
    {
        40, 35, 45
    };
    /** Part of the scroll each band of clouds follows. */
    private static final double[] BAND_FACTORS =
    {
        0.22, 0.15, 0.1
    };
    /** Layer of the clouds. */
    private static final int CLOUDS = 1;
    /** Speed of the wind, in pixels per second. */
    private static final double WIND = -6.0;
    /** Speed of the camera alone, in pixels per second. */
    private static final double CRUISE = 70.0;
    /** Speed the player adds, in pixels per second. */
    private static final double BOOST = 420.0;
    /** Speed of the camera up and down, in pixels per second. */
    private static final double RISE = 60.0;
    /** How far the camera goes up, in pixels. */
    private static final double HIGHEST = 40.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The layers, from the farthest. */
    private final ParallaxLayer[] layers = new ParallaxLayer[LAYER_COUNT];
    /** Horizontal scroll, in pixels. */
    private double x;
    /** Horizontal scroll at the step before, in pixels. */
    private double lastX;
    /** Vertical scroll, in pixels, up. */
    private double y;
    /** Vertical scroll at the step before, in pixels, up. */
    private double lastY;
    /** Number of layers drawn. */
    private int shown = LAYER_COUNT;
    /** Whether the camera waits for the player. */
    private boolean stopped;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ParallaxDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < LAYER_COUNT; i++)
        {
            final Image image = kit.loadImage("parallax-" + NAMES[i]);
            layers[i] = new ParallaxLayer(image);
            layers[i].setFactor(FACTORS_X[i], FACTORS_Y[i]);
            layers[i].setOffset(0.0, TOPS[i]);
            layers[i].setRepeat(true, false);
            layers[i].setLayer(i);
        }
        layers[CLOUDS].setBands(BANDS, BAND_FACTORS);
        layers[CLOUDS].setDrift(WIND, 0.0);
    }

    /**
     * Returns the number of layers drawn.
     *
     * @return The number.
     */
    int getShown()
    {
        return shown;
    }

    /**
     * Returns the horizontal scroll.
     *
     * @return The scroll, in pixels.
     */
    double getScroll()
    {
        return x;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            shown = shown % LAYER_COUNT + 1;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            stopped = !stopped;
        }
        final double speed = (stopped ? 0.0 : CRUISE) + controls.getSteerX() * BOOST;
        lastX = x;
        lastY = y;
        x += speed * seconds;
        y = Math.clamp(y + controls.getSteerY() * RISE * seconds, 0.0, HIGHEST);
        for (final ParallaxLayer layer : layers)
        {
            layer.update(seconds);
        }
        final Report report = kit.getReport();
        report.set(0, "layers", shown);
        report.set(1, "speed", Math.round(speed));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        final double scrollX = lastX + (x - lastX) * alpha;
        final double scrollY = lastY + (y - lastY) * alpha;
        for (int i = 0; i < shown; i++)
        {
            layers[i].render(commands, scrollX, scrollY, DemoKit.WIDTH, DemoKit.HEIGHT);
        }
    }
}
