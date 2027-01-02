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
package com.b3dgs.lionengine.showcase.demos.world;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.composition.view.SplitLayout;
import com.b3dgs.lionengine.composition.view.View;
import com.b3dgs.lionengine.composition.view.ViewFrame;
import com.b3dgs.lionengine.composition.view.ViewRenderer;
import com.b3dgs.lionengine.composition.view.Views;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.tilemap.TileMapOverview;

/**
 * One map, one camera per car and one part of the screen per camera, with an overview of the map in the middle.
 *
 * @since 11.0.0
 */
public final class SplitDemo implements Demo
{
    /** The ways to cut the screen. */
    private static final SplitLayout[] LAYOUTS =
    {
        SplitLayout.QUARTERS, SplitLayout.SIDE_BY_SIDE, SplitLayout.STACKED
    };
    /** Height of the views, in pixels. */
    private static final int HEIGHT = DemoKit.BOTTOM - DemoKit.TOP;
    /** Seconds behind the cars. */
    private static final double DELAY = 0.1;
    /** Color of the limits. */
    private static final int LIMIT = 0xFF101420;
    /** Half of the width of a limit, in pixels. */
    private static final double HALF_LIMIT = 1.5;
    /** Layer of the limits. */
    private static final int LAYER_LIMIT = 3;
    /** Colors of the cars on the overview. */
    private static final int[] COLORS =
    {
        0xFFE0503C, 0xFF3C78E0, 0xFFF4C23C, 0xFF9050D0
    };
    /** Size of a car on the overview, in pixels. */
    private static final double DOT = 4.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The land and the cars. */
    private final Circuit circuit;
    /** The views of each way to cut the screen. */
    private final List<Views> ways = new ArrayList<>();
    /** The map, one pixel for a tile. */
    private final TileMapOverview overview;
    /** What draws a view, kept: a method reference written in the frame makes a new one each time. */
    private final ViewRenderer drawing = this::renderView;
    /** The way. */
    private int way;
    /** Whether the overview is hidden. */
    private boolean hidden;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public SplitDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        circuit = new Circuit(kit);
        for (final SplitLayout layout : LAYOUTS)
        {
            ways.add(createViews(layout));
        }
        overview = TileMapOverview.create(List.of(circuit.getMap()), kit.getTextures());
        kit.own(overview::close);
    }

    /**
     * Creates the views of a way to cut the screen, under the title.
     *
     * @param layout The way.
     * @return The views.
     */
    private Views createViews(SplitLayout layout)
    {
        final List<View> views = new ArrayList<>();
        for (int i = 0; i < layout.getViewCount(); i++)
        {
            final Viewport part = layout.getViewport(i, DemoKit.WIDTH, HEIGHT);
            final Viewport place = new Viewport(part.x(), part.y() + DemoKit.TOP, part.width(), part.height());
            final Camera camera = new Camera(part.width(), part.height(), (double) part.width() / Circuit.TILE);
            camera.getFollow().setTimeConstant(DELAY);
            camera.getFollow().setTarget(circuit.getX(i), circuit.getY(i));
            camera.snap();
            views.add(new View(camera, place));
        }
        return new Views(views);
    }

    /**
     * Returns the views drawn.
     *
     * @return The views.
     */
    Views getViews()
    {
        return ways.get(way);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        final Views before = getViews();
        for (int i = 0; i < before.getCount(); i++)
        {
            before.get(i).getCamera().capture();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            hidden = !hidden;
        }
        circuit.update(seconds, 1.0 + controls.getSteerX());
        final boolean changed = controls.wasPressed(DemoControls.FIRST);
        if (changed)
        {
            way = (way + 1) % LAYOUTS.length;
        }
        final Views views = getViews();
        for (int i = 0; i < views.getCount(); i++)
        {
            final Camera camera = views.get(i).getCamera();
            camera.getFollow().setTarget(circuit.getX(i), circuit.getY(i));
            camera.update(seconds);
            if (changed)
            {
                camera.snap();
            }
        }
        kit.getReport().set(0, "views", views.getCount());
    }

    /**
     * Draws a view.
     *
     * @param commands The commands of the frame.
     * @param frame The view.
     */
    private void renderView(CommandBuffer commands, ViewFrame frame)
    {
        final int left = frame.getPixelX();
        final int bottom = frame.getPixelY();
        circuit.getMap().render(commands, left, bottom, frame.getWidth(), frame.getHeight());
        circuit.renderCars(commands, left, (double) bottom + frame.getHeight(), frame.getAlpha());
    }

    /**
     * Draws the limits between the views.
     *
     * @param commands The commands of the frame.
     */
    private void renderLimits(CommandBuffer commands)
    {
        final Views views = getViews();
        for (int i = 1; i < views.getCount(); i++)
        {
            final Viewport part = views.get(i).getViewport();
            final double width = 2.0 * HALF_LIMIT;
            if (part.x() > 0)
            {
                kit.fill(commands, LAYER_LIMIT, LIMIT, part.x() - HALF_LIMIT, part.y(), width, part.height());
            }
            if (part.y() > DemoKit.TOP)
            {
                kit.fill(commands, LAYER_LIMIT, LIMIT, part.x(), part.y() - HALF_LIMIT, part.width(), width);
            }
        }
    }

    /**
     * Draws the overview and its cars.
     *
     * @param commands The commands of the frame.
     */
    private void renderOverview(CommandBuffer commands)
    {
        final int width = circuit.getMap().getWidth();
        final int height = circuit.getMap().getHeight();
        final int left = (DemoKit.WIDTH - width) / 2;
        final int top = DemoKit.TOP + (HEIGHT - height) / 2;
        kit.fill(commands, LAYER_LIMIT, LIMIT, left - 2.0, top - 2.0, width + 2.0 * 2.0, height + 2.0 * 2.0);
        overview.render(commands, left, top, 1);
        commands.layer(LAYER_LIMIT + 1);
        for (int i = 0; i < Circuit.CARS; i++)
        {
            kit.fill(commands,
                     LAYER_LIMIT + 2,
                     COLORS[i],
                     left + circuit.getX(i) - DOT / 2.0,
                     top + height - circuit.getY(i) - DOT / 2.0,
                     DOT,
                     DOT);
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        getViews().render(commands, alpha, drawing);
        renderLimits(commands);
        if (!hidden)
        {
            renderOverview(commands);
        }
    }
}
