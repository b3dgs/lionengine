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

/**
 * A scene of every joint kind, for the allocation and determinism tests: a bridge of planks on revolute joints between
 * two posts with a box on it, a pendulum on a distance joint, a ball on a spring, two welded boxes and a wheel driven
 * by a limited motor.
 */
final class JointRig
{
    /** Planks of the bridge. */
    static final int PLANKS = 6;

    /**
     * Adds the bodies and joints of the rig to a scene, and flushes.
     *
     * @param scene The scene.
     * @return The body IDs: the planks first.
     */
    static long[] create(Scene scene)
    {
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 20.0, 0.5);
        final long left = scene.addBox(BodyType.STATIC, -3.5, 2.0, 0.25, 0.25);
        final long right = scene.addBox(BodyType.STATIC, 3.5, 2.0, 0.25, 0.25);
        final long[] ids = new long[PLANKS + 7];
        for (int i = 0; i < PLANKS; i++)
        {
            ids[i] = scene.addBox(BodyType.DYNAMIC, -2.5 + i, 2.0, 0.5, 0.1);
        }
        ids[PLANKS] = scene.addBox(BodyType.DYNAMIC, 0.0, 3.0, 0.3, 0.3);
        final long pivot = scene.addBox(BodyType.STATIC, 8.0, 5.0, 0.1, 0.1);
        ids[PLANKS + 1] = scene.addCircle(BodyType.DYNAMIC, 9.0, 4.0, 0.2);
        ids[PLANKS + 2] = scene.addCircle(BodyType.DYNAMIC, 12.0, 5.0, 0.2);
        ids[PLANKS + 3] = scene.addBox(BodyType.DYNAMIC, -8.0, 3.0, 0.5, 0.2);
        ids[PLANKS + 4] = scene.addBox(BodyType.DYNAMIC, -8.0, 3.7, 0.2, 0.5);
        final long axle = scene.addBox(BodyType.STATIC, 14.0, 2.0, 0.1, 0.1);
        ids[PLANKS + 5] = scene.addBox(BodyType.DYNAMIC, 14.5, 2.0, 0.5, 0.1);
        ids[PLANKS + 6] = pivot;
        scene.world.flush();
        final DynamicsSystem system = scene.system;
        system.createRevoluteJoint(left, ids[0], -3.0, 2.0);
        for (int i = 1; i < PLANKS; i++)
        {
            system.createRevoluteJoint(ids[i - 1], ids[i], -3.0 + i, 2.0);
        }
        system.createRevoluteJoint(ids[PLANKS - 1], right, 3.0, 2.0);
        system.createDistanceJoint(pivot, ids[PLANKS + 1], 8.0, 5.0, 9.0, 4.0);
        final DistanceJoint spring = system.createDistanceJoint(pivot, ids[PLANKS + 2], 8.0, 5.0, 12.0, 5.0);
        spring.setSpring(2.0, 0.1);
        spring.setLength(3.0);
        system.createWeldJoint(ids[PLANKS + 3], ids[PLANKS + 4], -8.0, 3.2);
        final RevoluteJoint wheel = system.createRevoluteJoint(axle, ids[PLANKS + 5], 14.0, 2.0);
        wheel.setMotor(120.0, 0.5);
        wheel.setLimits(-60.0, 60.0);
        return ids;
    }

    /**
     * No instance.
     */
    private JointRig()
    {
        throw new UnsupportedOperationException();
    }
}
