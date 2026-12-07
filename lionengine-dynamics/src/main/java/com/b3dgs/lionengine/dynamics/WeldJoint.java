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
 * A weld joint: two bodies keep their relative position and angle, as one (REQ-DYN-004, ADR-0221, ADR-0236).
 *
 * <p>
 * Created by {@link DynamicsSystem#createWeldJoint(long, long, double, double)} at a world point, usually between the
 * two bodies: the point stays where it is on both, and the angle of {@code B} relative to {@code A} keeps its value at
 * creation. Rigid; the point and the angle are solved together.
 * </p>
 *
 * @since 11.0.0
 */
public final class WeldJoint extends Joint
{
    /** Accumulated impulse, horizontal, in newton seconds. */
    private double impulseX;
    /** Accumulated impulse, vertical, in newton seconds. */
    private double impulseY;
    /** Accumulated angular impulse, in newton meter seconds. */
    private double impulseAngle;
    /** The matrix of the step. */
    private final double[] matrix = new double[WeldMatrix.VALUES];
    /** The solver of the matrix. */
    private final WeldMatrix solver = new WeldMatrix();

    /**
     * Creates a weld joint.
     *
     * @param owner The joints owning it.
     * @param objectA The first object.
     * @param objectB The second object.
     * @param frame The anchors in the frame of each body and the reference angle.
     */
    WeldJoint(Joints owner, long objectA, long objectB, double[] frame)
    {
        super(owner, objectA, objectB, frame);
    }

    @Override
    void prepare(Bodies bodies, double step)
    {
        placeArms(bodies);
        WeldMatrix.fill(this, bodies, matrix);
        applyImpulse(bodies, impulseX, impulseY, impulseAngle);
    }

    @Override
    void solveVelocity(Bodies bodies)
    {
        final double speedAngle = bodies.spin[indexB] - bodies.spin[indexA];
        solver.solve(matrix, relativeSpeedX(bodies), relativeSpeedY(bodies), speedAngle);
        impulseX += solver.x;
        impulseY += solver.y;
        impulseAngle += solver.angle;
        applyImpulse(bodies, solver.x, solver.y, solver.angle);
    }

    @Override
    void solvePosition(Bodies bodies)
    {
        placeArms(bodies);
        WeldMatrix.fill(this, bodies, matrix);
        solver.solve(matrix, gapX(bodies), gapY(bodies), relativeAngle(bodies));
        applyMove(bodies, solver.x, solver.y, solver.angle);
    }
}
