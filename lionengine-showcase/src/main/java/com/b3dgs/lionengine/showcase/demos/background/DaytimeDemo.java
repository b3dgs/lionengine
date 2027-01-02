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

import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A town drawn once in white, whose sky and tints go through the dawn, the day, the dusk and the night.
 *
 * @since 11.0.0
 */
public final class DaytimeDemo implements Demo
{
    /** Parts of the day, in order. */
    private static final String[] PHASES =
    {
        "dawn", "day", "dusk", "night"
    };
    /** Images of the landscape, also the names of their tints, from the farthest. */
    private static final String[] IMAGE_NAMES =
    {
        "far", "near", "town"
    };
    /** Top of each image, in pixels. */
    private static final int[] TOPS =
    {
        150, 190, 230
    };
    /** Time each part stays, in seconds. */
    private static final double HOLD = 2.0;
    /** Time each part takes to become the next one, in seconds. */
    private static final double FADE = 4.0;
    /** Parts of the day. */
    private static final int NIGHT = 3;
    /** Factors of the time. */
    private static final int[] SPEEDS =
    {
        1, 4, 0
    };
    /** How much faster the player makes the time go. */
    private static final double BOOST = 6.0;
    /** Layer of the sun and the moon. */
    private static final int LAYER_LIGHT = 0;
    /** Layer of the lit windows. */
    private static final int LAYER_WINDOWS = 4;
    /** Color of the sun. */
    private static final int SUN = 0xFFFFE9A0;
    /** Color of the moon. */
    private static final int MOON = 0xFFD8E4FF;
    /** Height of the path of the sun, in pixels. */
    private static final double ARC = 200.0;
    /** Line where the sun rises, in pixels. */
    private static final double HORIZON = 240.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The parts of the day. */
    private final ThemeCycle cycle;
    /** The images of the landscape. */
    private final Image[] images = new Image[IMAGE_NAMES.length];
    /** The lit windows. */
    private final Image windows;
    /** The sun and the moon. */
    private final Image disc;
    /** The factor of the time. */
    private int speed;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public DaytimeDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final ThemeLoader loader = new ThemeLoader(kit.getResources());
        cycle = new ThemeCycle(List.of(PHASES).stream().map(name -> createPhase(loader, name)).toList());
        kit.own(cycle::close);
        for (int i = 0; i < IMAGE_NAMES.length; i++)
        {
            images[i] = kit.loadImage("daytime-" + IMAGE_NAMES[i]);
        }
        windows = kit.loadImage("daytime-lights");
        disc = kit.loadImage("daytime-disc");
    }

    /**
     * Creates a part of the day.
     *
     * @param loader The loader of the themes.
     * @param name The name of the theme.
     * @return The part.
     */
    private ThemeCycle.Phase createPhase(ThemeLoader loader, String name)
    {
        final ResourceKey key = new ResourceKey("themes/" + name + ".json");
        final Theme theme = new Theme(loader.load(key), kit.getImages(), kit.getTextures(), DemoKit.HEIGHT);
        kit.own(theme::close);
        return new ThemeCycle.Phase(theme, HOLD, FADE);
    }

    /**
     * Returns the parts of the day.
     *
     * @return The cycle.
     */
    ThemeCycle getCycle()
    {
        return cycle;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            speed = (speed + 1) % SPEEDS.length;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            cycle.setCycleTime(cycle.getStart((cycle.getIndex() + 1) % PHASES.length));
        }
        cycle.setSpeed(SPEEDS[speed] + Math.max(0.0, controls.getSteerX()) * BOOST);
        cycle.update(seconds);
        final int shown = cycle.getWeight() < 1.0 / 2 ? cycle.getIndex() : cycle.getNextIndex();
        final Report report = kit.getReport();
        report.set(0, "hour", PHASES[shown]);
        report.set(1, "factor", SPEEDS[speed]);
    }

    /**
     * Draws the sun or the moon on its path.
     *
     * @param commands The commands.
     * @param color The color.
     * @param part The part of the path, from {@code 0} to {@code 1}.
     */
    private void renderDisc(CommandBuffer commands, int color, double part)
    {
        disc.draw(commands)
            .position((float) (part * DemoKit.WIDTH - disc.getWidth() / 2.0),
                      (float) (HORIZON - ARC * Turn.sin(Math.PI * part)))
            .tint(color)
            .layer(LAYER_LIGHT);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        cycle.render(commands, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        final double night = cycle.getStart(NIGHT);
        final double time = cycle.getCycleTime();
        if (time < night)
        {
            renderDisc(commands, SUN, time / night);
        }
        else
        {
            renderDisc(commands, MOON, (time - night) / (cycle.getPeriod() - night));
        }
        for (int i = 0; i < images.length; i++)
        {
            images[i].draw(commands)
                     .position(0.0F, (float) TOPS[i])
                     .tint(cycle.getTintColor(IMAGE_NAMES[i]))
                     .layer(i + 1);
        }
        windows.draw(commands)
               .position(0.0F, (float) TOPS[2])
               .alpha((float) cycle.getPresence(NIGHT))
               .layer(LAYER_WINDOWS);
    }
}
