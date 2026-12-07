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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;

/**
 * Tests that two runs of the same scene give identical positions, angles and velocities (REQ-DYN-002, ADR-0221).
 */
final class DynamicsDeterminismTest
{
    /** Steps of each run. */
    private static final int STEPS = 240;

    /**
     * Two runs of a pile of boxes, circles and polygons falling on tiles give the same bits.
     */
    @Test
    void testIdenticalRuns()
    {
        final double[] first = run();
        final double[] second = run();

        for (int i = 0; i < first.length; i++)
        {
            assertEquals(Double.doubleToRawLongBits(first[i]), Double.doubleToRawLongBits(second[i]), "Value " + i);
        }
    }

    /**
     * Runs the pile and returns its state.
     *
     * @return The position, the angle and the velocities of each body.
     */
    private static double[] run()
    {
        final Scene scene = new Scene();
        scene.system.setShapeQuery(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0),
                                                    new Box(-6.0, 2.0, 1.0, 4.0),
                                                    new Box(6.0, 2.0, 1.0, 4.0)));
        final long[] ids = Pile.create(scene);
        scene.world.flush();
        scene.body(ids[0]).applyImpulse(3.0, 0.0);

        scene.run(STEPS, 1.0 / 60.0);

        final double[] state = new double[ids.length * 5];
        for (int i = 0; i < ids.length; i++)
        {
            final RigidBody body = scene.body(ids[i]);
            state[i * 5] = scene.at(ids[i]).getX();
            state[i * 5 + 1] = scene.at(ids[i]).getY();
            state[i * 5 + 2] = body.getAngle();
            state[i * 5 + 3] = body.getVelocityX();
            state[i * 5 + 4] = body.getAngularVelocity();
        }
        return state;
    }
}
