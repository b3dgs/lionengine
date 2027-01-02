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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A picture with a filter on its left side only, and the screen of an old television over the whole window.
 *
 * @since 11.0.0
 */
public final class FiltersDemo implements Demo
{
    /** Speed of the limit, in pixels per second. */
    private static final double SPEED = 260.0;
    /** Speed of the limit alone, in radians per second. */
    private static final double TURN = 0.5;
    /** How far the limit goes alone, in pixels. */
    private static final double REACH = 150.0;
    /** Images of the picture, from the farthest. */
    private static final String[] NAMES =
    {
        "sky", "clouds", "mountains", "hills", "trees", "meadow"
    };
    /** Top of each image, in pixels. */
    private static final int[] TOPS =
    {
        0, 22, 90, 135, 170, 250
    };
    /** Index of the clouds. */
    private static final int CLOUDS = 1;
    /** Speed of the clouds, in pixels per second. */
    private static final double DRIFT = 20.0;
    /** Layer after which the filter runs. */
    private static final int LAYER_FILTER = NAMES.length;
    /** Layer of the limit. */
    private static final int LAYER_LIMIT = LAYER_FILTER + 1;
    /** Color of the limit. */
    private static final int LIMIT_COLOR = 0xFFFFFFFF;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The filters. */
    private final LayerFilter[] filters = LayerFilter.values();
    /** The images of the picture, from the farthest. */
    private final Image[] images = new Image[NAMES.length];
    /** The filter. */
    private int filter;
    /** The part filtered for each width, made once: the limit moves at each step. */
    private final Viewport[] parts = new Viewport[DemoKit.WIDTH + 1];
    /** The part of the frame with the filter. */
    private Viewport part;
    /** The limit, in pixels. */
    private double limit = DemoKit.WIDTH / 2.0;
    /** The angle of the limit alone, in radians. */
    private double angle;
    /** Whether the player holds the limit. */
    private boolean held;
    /** Left edge of the clouds, in pixels. */
    private double cloudsX;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public FiltersDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < NAMES.length; i++)
        {
            images[i] = kit.loadImage("parallax-" + NAMES[i]);
        }
        LayerFilter.register(kit.getRenderer());
        final DisplayOptions display = kit.getGame().getDisplay();
        final boolean before = display.isCrtOn();
        kit.own(() ->
        {
            if (display.isCrtOn() != before)
            {
                display.toggleCrt();
            }
        });
        for (int width = 1; width < parts.length; width++)
        {
            parts[width] = new Viewport(0, 0, width, DemoKit.HEIGHT);
        }
        cut();
    }

    /**
     * Cuts the frame at the limit.
     */
    private void cut()
    {
        part = parts[(int) Math.round(Math.clamp(limit, 1.0, DemoKit.WIDTH))];
    }

    /**
     * Returns the filter.
     *
     * @return The filter.
     */
    LayerFilter getFilter()
    {
        return filters[filter];
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        final DisplayOptions display = kit.getGame().getDisplay();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            filter = (filter + 1) % filters.length;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            display.toggleCrt();
        }
        held = held || controls.isPointing() || Math.abs(controls.getMoveX()) > 0.0;
        if (controls.isPointing())
        {
            limit = controls.getPointerX();
        }
        else if (!held)
        {
            angle = (angle + TURN * seconds) % Math.TAU;
            limit = DemoKit.WIDTH / 2.0 + REACH * Turn.sin(angle);
        }
        limit = Math.clamp(limit + controls.getMoveX() * SPEED * seconds, 1.0, DemoKit.WIDTH);
        cut();
        cloudsX = (cloudsX + DRIFT * seconds) % DemoKit.WIDTH;
        final Report report = kit.getReport();
        report.set(0, "filter", getFilter().getWord());
        report.set(1, "television", display.isCrtOn() ? "on" : "off");
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        for (int i = 0; i < images.length; i++)
        {
            images[i].draw(commands).position(i == CLOUDS ? (float) cloudsX : 0.0F, (float) TOPS[i]).layer(i);
        }
        images[CLOUDS].draw(commands).position((float) (cloudsX - DemoKit.WIDTH), (float) TOPS[CLOUDS]).layer(CLOUDS);
        commands.setViewport(part);
        commands.effect(LAYER_FILTER, getFilter().getFilter());
        commands.resetViewport();
        kit.fill(commands, LAYER_LIMIT, LIMIT_COLOR, part.width() - 1.0, 0.0, 2.0, DemoKit.HEIGHT);
    }
}
