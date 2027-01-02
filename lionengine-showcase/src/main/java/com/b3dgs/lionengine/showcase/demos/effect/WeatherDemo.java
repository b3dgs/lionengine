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
package com.b3dgs.lionengine.showcase.demos.effect;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.Precipitation;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * Rain and snow that fill the view at one density wherever it goes, lean with the wind and splash on the ground.
 *
 * @since 11.0.0
 */
public final class WeatherDemo implements Demo
{
    /** Names of the weathers, also those of their files. */
    private static final String[] NAMES =
    {
        "rain", "snow"
    };
    /** Drops of each weather, by square meter. */
    private static final double[] DENSITIES =
    {
        3.0, 2.0
    };
    /** Winds, in meters per second. */
    private static final int[] WINDS =
    {
        0, 6, -14
    };
    /** Images of the landscape. */
    private static final String[] IMAGE_NAMES =
    {
        "far", "near", "town"
    };
    /** Top of each image, in pixels. */
    private static final int[] TOPS =
    {
        150, 190, 220
    };
    /** Part of the scroll each image follows. */
    private static final double[] FACTORS =
    {
        0.1, 0.3, 1.0
    };
    /** Color of each image, for the rain then the snow. */
    private static final int[][] TINTS =
    {
        {0xFF4C5C78, 0xFF38485C, 0xFF2C3444}, {0xFF9CB0CC, 0xFF8098B4, 0xFFD8E4F4}
    };
    /** Color of the sky, for the rain then the snow. */
    private static final int[] SKIES =
    {
        0xFF5C6C84, 0xFFB4C4D8
    };
    /** Most drops. */
    private static final int CAPACITY = 2048;
    /** Drops of a splash. */
    private static final int SPLASH = 2;
    /** First value of the random numbers. */
    private static final long SEED = 7L;
    /** Pixels for a meter. */
    private static final double SCALE = 32.0;
    /** Line of the ground, in pixels. */
    private static final double GROUND = 308.0;
    /** How unequal the falls are. */
    private static final double SPREAD = 0.2;
    /** Speed of the camera, in meters per second. */
    private static final double SPEED = 10.0;
    /** Layer of the drops. */
    private static final int LAYER_DROPS = 5;
    /** Width of the picture of a drop, in pixels. */
    private static final int DROP_WIDTH = 16;
    /** Height of the picture of a drop, in pixels. */
    private static final int DROP_HEIGHT = 16;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The images of the landscape. */
    private final Image[] images = new Image[IMAGE_NAMES.length];
    /** The drops. */
    private final ParticleEmitter[] drops = new ParticleEmitter[NAMES.length];
    /** What keeps the drops over the view. */
    private final Precipitation[] falls = new Precipitation[NAMES.length];
    /** The splashes. */
    private final ParticleEmitter splashes;
    /** The weather. */
    private int weather;
    /** The wind. */
    private int wind;
    /** Left edge of the view, in meters. */
    private double left;
    /** Left edge of the view at the step before, in meters. */
    private double lastLeft;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public WeatherDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < IMAGE_NAMES.length; i++)
        {
            images[i] = kit.loadImage("daytime-" + IMAGE_NAMES[i]);
        }
        final ParticleLoader loader = new ParticleLoader(kit.getResources());
        final RandomSource random = new RandomSource(SEED);
        for (int i = 0; i < NAMES.length; i++)
        {
            drops[i] = create(loader, NAMES[i], random);
            falls[i] = new Precipitation(drops[i]);
            falls[i].setDensity(DENSITIES[i]);
            falls[i].setFallSpread(SPREAD);
        }
        splashes = create(loader, "splash", random);
    }

    /**
     * Creates an emitter.
     *
     * @param loader The loader of the files.
     * @param name The name of the file.
     * @param random The random numbers.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleLoader loader, String name, RandomSource random)
    {
        final ParticleEmitter emitter = new ParticleEmitter(loader.load(new ResourceKey("particles/" + name + ".json")),
                                                            CAPACITY,
                                                            random,
                                                            kit.loadSheet("weather-drops", DROP_WIDTH, DROP_HEIGHT));
        emitter.setLayer(LAYER_DROPS);
        emitter.setGround(0.0);
        kit.own(emitter::close);
        return emitter;
    }

    /**
     * Returns the number of drops in the air.
     *
     * @return The number.
     */
    int getCount()
    {
        return drops[weather].getCount();
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            weather = (weather + 1) % NAMES.length;
            falls[weather].clear();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            wind = (wind + 1) % WINDS.length;
        }
        lastLeft = left;
        left += controls.getSteerX() * SPEED * seconds;
        drops[weather].setWind(WINDS[wind], 0.0);
        falls[weather].update(seconds,
                              left,
                              (GROUND - DemoKit.HEIGHT) / SCALE,
                              DemoKit.WIDTH / SCALE,
                              DemoKit.HEIGHT / SCALE);
        if (weather == 0)
        {
            for (int i = 0; i < drops[0].getLandingCount(); i++)
            {
                splashes.setPosition(drops[0].getLandingX(i), drops[0].getLandingY(i));
                splashes.burst(SPLASH);
            }
        }
        splashes.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "weather", NAMES[weather]);
        report.set(1, "particles", getCount());
        report.set(2, "wind", WINDS[wind]);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        final double view = lastLeft + (left - lastLeft) * alpha;
        kit.fill(commands, 0, SKIES[weather], 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        for (int i = 0; i < images.length; i++)
        {
            final Image image = images[i];
            final long away = Math.round(view * SCALE * FACTORS[i]);
            final double shift = -(double) Math.floorMod(away, (long) image.getWidth());
            for (int copy = 0; copy < 2; copy++)
            {
                image.draw(commands)
                     .position((float) (shift + (double) copy * image.getWidth()), (float) TOPS[i])
                     .tint(TINTS[weather][i])
                     .layer(i + 1);
            }
        }
        drops[weather].render(commands, SCALE, -view * SCALE, GROUND, alpha);
        splashes.render(commands, SCALE, -view * SCALE, GROUND, alpha);
    }
}
