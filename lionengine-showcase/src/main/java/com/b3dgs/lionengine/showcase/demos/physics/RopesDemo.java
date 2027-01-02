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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * Bodies joined by hinges, a spring and a motor.
 *
 * @since 11.0.0
 */
public final class RopesDemo implements Demo
{
    /** Color of the background. */
    private static final int BACK = 0xFF283450;
    /** Seconds between two weights when the demo plays alone. */
    private static final double DELAY = 2.5;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The machines. */
    private Workshop workshop = new Workshop();
    /** Seconds before the next weight. */
    private double wait = 1.0;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public RopesDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
    }

    /**
     * Returns the machines.
     *
     * @return The machines.
     */
    Workshop getWorkshop()
    {
        return workshop;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        wait -= seconds;
        if (wait <= 0.0 || controls.wasPressed(DemoControls.FIRST))
        {
            wait = DELAY;
            workshop.drop();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            if (workshop.isCut())
            {
                workshop = new Workshop();
            }
            else
            {
                workshop.cut();
            }
        }
        workshop.blow(controls.getSteerX());
        workshop.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "joints", workshop.getJoints());
        report.set(1, "bridge", workshop.isCut() ? "cut" : "whole");
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        workshop.render(commands, kit.getShapes(), alpha);
    }
}
