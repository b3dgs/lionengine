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
import com.b3dgs.lionengine.scenery.PerspectiveLayer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * A floor and a ceiling drawn from flat images, each row at its own scale and speed.
 *
 * @since 11.0.0
 */
public final class PerspectiveDemo implements Demo
{
    /** Scale of the far edge, by depth. */
    private static final double[] FAR =
    {
        0.5, 0.25, 1.0
    };
    /** Scale of the near edge, by depth. */
    private static final double[] NEAR =
    {
        3.0, 5.0, 1.0
    };
    /** Names of the depths. */
    private static final String[] NAMES =
    {
        "middle", "deep", "flat"
    };
    /** Top of the floor, in pixels. */
    private static final int FLOOR_TOP = 230;
    /** Top of the ceiling, in pixels. */
    private static final int CEILING_TOP = 0;
    /** Layer of the planes. */
    private static final int LAYER_PLANE = 1;
    /** Speed of the camera alone, in pixels per second. */
    private static final double CRUISE = 60.0;
    /** Speed the player adds, in pixels per second. */
    private static final double BOOST = 420.0;
    /** Speed of the vanishing point, in pixels per second. */
    private static final double TURN = 240.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** What is far away. */
    private final Image sky;
    /** The floor. */
    private final PerspectiveLayer floor;
    /** The ceiling. */
    private final PerspectiveLayer ceiling;
    /** The depth. */
    private int depth;
    /** Whether the ceiling is drawn. */
    private boolean covered = true;
    /** The scroll, in pixels. */
    private double x;
    /** The scroll at the step before, in pixels. */
    private double lastX;
    /** The vanishing point, in pixels. */
    private double vanishing = DemoKit.WIDTH / 2.0;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public PerspectiveDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        sky = kit.loadImage("perspective-sky");
        floor = new PerspectiveLayer(kit.loadImage("perspective-floor"));
        ceiling = new PerspectiveLayer(kit.loadImage("perspective-ceiling"));
        ceiling.setOrientation(PerspectiveLayer.Orientation.CEILING);
        floor.setOffset(0.0, FLOOR_TOP);
        ceiling.setOffset(0.0, CEILING_TOP);
        floor.setLayer(LAYER_PLANE);
        ceiling.setLayer(LAYER_PLANE);
        apply();
    }

    /**
     * Returns the floor.
     *
     * @return The floor.
     */
    PerspectiveLayer getFloor()
    {
        return floor;
    }

    /**
     * Gives the planes their depth, where they are.
     */
    private void apply()
    {
        floor.setScale(FAR[depth], NEAR[depth], x);
        ceiling.setScale(FAR[depth], NEAR[depth], x);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        lastX = x;
        if (controls.wasPressed(DemoControls.FIRST))
        {
            depth = (depth + 1) % FAR.length;
            apply();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            covered = !covered;
        }
        final double speed = CRUISE + controls.getSteerX() * BOOST;
        x += speed * seconds;
        vanishing = Math.clamp(vanishing + controls.getSteerY() * TURN * seconds, 0.0, DemoKit.WIDTH);
        floor.setVanishingX(vanishing);
        ceiling.setVanishingX(vanishing);
        final Report report = kit.getReport();
        report.set(0, "depth", NAMES[depth]);
        report.set(1, "speed", Math.round(speed));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        final double scroll = lastX + (x - lastX) * alpha;
        sky.draw(commands);
        floor.render(commands, scroll, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        if (covered)
        {
            ceiling.render(commands, scroll, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        }
    }
}
