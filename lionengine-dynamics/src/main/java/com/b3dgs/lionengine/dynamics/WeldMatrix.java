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
 * The symmetric matrix of three unknowns of a weld joint, the point and the angle together, and its solution by
 * Cramer's rule (REQ-DYN-004, ADR-0239).
 *
 * <p>
 * {@link #solve(double[], double, double, double)} writes into {@link #x}, {@link #y} and {@link #angle} the impulse
 * that cancels an error (a relative speed, or a gap and an angle); when no body turns, the angle is left free and only
 * the point is solved. Allocates nothing.
 * </p>
 */
final class WeldMatrix
{
    /** Values of the matrix: the six terms of the upper triangle. */
    static final int VALUES = 6;
    /** First diagonal term. */
    private static final int XX = 0;
    /** Cross term of the point. */
    private static final int XY = 1;
    /** Cross term of the horizontal component and the angle. */
    private static final int XA = 2;
    /** Second diagonal term. */
    private static final int YY = 3;
    /** Cross term of the vertical component and the angle. */
    private static final int YA = 4;
    /** Angular term. */
    private static final int AA = 5;

    /** Horizontal impulse of the last solution. */
    double x;
    /** Vertical impulse of the last solution. */
    double y;
    /** Angular impulse of the last solution. */
    double angle;

    /**
     * Creates the solver.
     */
    WeldMatrix()
    {
        super();
    }

    /**
     * Fills the matrix of a joint at the arms of its bodies.
     *
     * @param joint The joint, its arms placed.
     * @param bodies The bodies.
     * @param matrix The matrix filled.
     */
    static void fill(Joint joint, Bodies bodies, double[] matrix)
    {
        final double iA = bodies.invInertia[joint.indexA];
        final double iB = bodies.invInertia[joint.indexB];
        final double mass = joint.inverseMass(bodies);
        matrix[XX] = mass + iA * joint.armAY * joint.armAY + iB * joint.armBY * joint.armBY;
        matrix[XY] = -iA * joint.armAX * joint.armAY - iB * joint.armBX * joint.armBY;
        matrix[XA] = -iA * joint.armAY - iB * joint.armBY;
        matrix[YY] = mass + iA * joint.armAX * joint.armAX + iB * joint.armBX * joint.armBX;
        matrix[YA] = iA * joint.armAX + iB * joint.armBX;
        matrix[AA] = iA + iB;
    }

    /**
     * Solves the impulse that cancels an error: minus the matrix inverse times the error.
     *
     * @param matrix The matrix.
     * @param errorX The horizontal error.
     * @param errorY The vertical error.
     * @param errorAngle The angular error.
     */
    void solve(double[] matrix, double errorX, double errorY, double errorAngle)
    {
        x = 0.0;
        y = 0.0;
        angle = 0.0;
        if (matrix[AA] > 0.0)
        {
            solveFull(matrix, -errorX, -errorY, -errorAngle);
        }
        else
        {
            final double determinant = matrix[XX] * matrix[YY] - matrix[XY] * matrix[XY];
            if (determinant > 0.0)
            {
                x = (matrix[XY] * errorY - matrix[YY] * errorX) / determinant;
                y = (matrix[XY] * errorX - matrix[XX] * errorY) / determinant;
            }
        }
    }

    /**
     * Solves the three unknowns by Cramer's rule, when the determinant is positive.
     *
     * @param matrix The matrix.
     * @param rx The horizontal right-hand side.
     * @param ry The vertical right-hand side.
     * @param ra The angular right-hand side.
     */
    private void solveFull(double[] matrix, double rx, double ry, double ra)
    {
        final double a = matrix[XX];
        final double b = matrix[XY];
        final double c = matrix[XA];
        final double d = matrix[YY];
        final double e = matrix[YA];
        final double f = matrix[AA];
        final double minorFirst = d * f - e * e;
        final double minorSecond = b * f - e * c;
        final double minorThird = b * e - d * c;
        final double determinant = a * minorFirst - b * minorSecond + c * minorThird;
        if (determinant > 0.0)
        {
            final double rightSecond = ry * f - e * ra;
            final double rightThird = ry * e - d * ra;
            x = (rx * minorFirst - b * rightSecond + c * rightThird) / determinant;
            y = (a * rightSecond - rx * minorSecond + c * (b * ra - ry * c)) / determinant;
            angle = (a * (d * ra - ry * e) - b * (b * ra - ry * c) + rx * minorThird) / determinant;
        }
    }
}
