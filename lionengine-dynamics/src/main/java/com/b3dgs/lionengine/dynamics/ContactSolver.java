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
 * Sequential impulses with Coulomb friction, restitution and warm starting, then split position correction
 * (REQ-DYN-002, REQ-DYN-003, ADR-0221, ADR-0227, ADR-0233).
 *
 * <p>
 * {@link #prepare(Bodies, ContactSet, ContactSet, DynamicsSettings, double)} gives each point of a contact the impulses
 * of the previous contact of the same key (by feature key, otherwise by the nearest anchor within the slop: warm
 * starting), its effective masses and its target normal speed: its gap over the step for a point not touching yet
 * (speculative), otherwise the combined restitution times the approaching normal speed when that speed is above the
 * threshold, zero below; then applies the kept impulses. {@link #solveVelocities(Bodies, ContactSet)} runs one
 * iteration over the contacts in ascending key: for each point the tangent impulse, clamped by the friction times the
 * normal impulse, then the normal impulses, their sums kept positive or zero, the two points of a contact solved
 * together (block solver). {@link #solvePositions(Bodies, ContactSet, DynamicsSettings)} runs one iteration of
 * position correction: each point measures its depth again from the surface points moved with their bodies, along the
 * normal of the step, and the bodies move apart by the correction factor times the depth beyond the slop, the two
 * points of a contact together, without changing their velocities. Only the contacts marked solved are prepared and
 * solved (no trigger, an awake dynamic body, ADR-0233); every contact keeps the impulses of its previous step, so that
 * a sleeping contact is warm started when it wakes. Allocates nothing.
 * </p>
 */
final class ContactSolver
{
    /** Half of a value. */
    private static final double HALF = 0.5;
    /** Largest condition number of the block matrix of two points, beyond which only the first point is kept. */
    private static final double MAX_CONDITION = 1000.0;

    /** World horizontal coordinate of the last surface point placed, in meters. */
    private double worldX;
    /** World vertical coordinate of the last surface point placed, in meters. */
    private double worldY;
    /** First impulse of the last block case solved, in newton seconds (velocity) or kilogram meters (position). */
    private double solution1;
    /** Second impulse of the last block case solved, in newton seconds (velocity) or kilogram meters (position). */
    private double solution2;
    /** Correction of the last point measured, in meters. */
    private double correction;
    /** Horizontal coordinate of the middle of the surface points of the last point measured, in meters. */
    private double middleX;
    /** Vertical coordinate of the middle of the surface points of the last point measured, in meters. */
    private double middleY;

    /**
     * Creates the solver.
     */
    ContactSolver()
    {
        super();
    }

    /**
     * Prepares the solved contacts of a step and applies the impulses kept from the previous step.
     *
     * @param bodies The bodies, their velocities integrated.
     * @param current The contacts of the step.
     * @param previous The contacts of the previous step.
     * @param settings The settings.
     * @param step The step, in seconds.
     * @return The number of solved contacts.
     */
    static int prepare(Bodies bodies, ContactSet current, ContactSet previous, DynamicsSettings settings, double step)
    {
        int solved = 0;
        int o = 0;
        for (int c = 0; c < current.count; c++)
        {
            while (o < previous.count && current.compare(c, previous, o) > 0)
            {
                o++;
            }
            if (o < previous.count && current.compare(c, previous, o) == 0)
            {
                keep(current, c, previous, o, settings.getSlop());
            }
            if (current.isSolved(c))
            {
                prepareContact(bodies, current, c, settings.getRestitutionThreshold(), step);
                solved++;
            }
        }
        return solved;
    }

    /**
     * Runs one velocity iteration.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     */
    void solveVelocities(Bodies bodies, ContactSet contacts)
    {
        for (int c = 0; c < contacts.count; c++)
        {
            if (contacts.isSolved(c))
            {
                solveContact(bodies, contacts, c);
            }
        }
    }

    /**
     * Runs one position iteration.
     *
     * @param bodies The bodies, their positions integrated.
     * @param contacts The contacts.
     * @param settings The settings.
     */
    void solvePositions(Bodies bodies, ContactSet contacts, DynamicsSettings settings)
    {
        final double slop = settings.getSlop();
        final double factor = settings.getCorrectionFactor();
        for (int c = 0; c < contacts.count; c++)
        {
            if (contacts.isSolved(c) && contacts.pointCount[c] == ContactSet.POINTS)
            {
                correctBlock(bodies, contacts, c, slop, factor);
            }
            else if (contacts.isSolved(c))
            {
                correct(bodies, contacts, c, c * ContactSet.POINTS, slop, factor);
            }
        }
    }

    /**
     * Computes the block matrix, the effective masses and the target speeds of a contact, then applies its kept
     * impulses.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param threshold The restitution threshold, in meters per second.
     * @param step The step, in seconds.
     */
    private static void prepareContact(Bodies bodies, ContactSet contacts, int c, double threshold, double step)
    {
        if (contacts.pointCount[c] == ContactSet.POINTS)
        {
            prepareBlock(bodies, contacts, c);
        }
        for (int k = 0; k < contacts.pointCount[c]; k++)
        {
            preparePoint(bodies, contacts, c, c * ContactSet.POINTS + k, threshold, step);
        }
    }

    /**
     * Runs one velocity iteration of a contact: the friction of its points, then their normal impulses.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     */
    private void solveContact(Bodies bodies, ContactSet contacts, int c)
    {
        final int first = c * ContactSet.POINTS;
        final int end = first + contacts.pointCount[c];
        for (int p = first; p < end; p++)
        {
            solveTangent(bodies, contacts, c, p);
        }
        if (contacts.pointCount[c] == ContactSet.POINTS)
        {
            solveBlock(bodies, contacts, c, first);
        }
        else
        {
            solveNormal(bodies, contacts, c, first);
        }
    }

    /**
     * Copies the impulses of the previous contact of the same key: each point takes those of the previous point of the
     * same feature key; a point without one takes those of the nearest previous point not taken yet whose anchor on
     * {@code A}, in the frame of {@code A}, is at most the slop away, so that a resting point keeps its impulses when
     * its feature key changes (an incident vertex crossing the side of the reference edge of a box of the same width).
     *
     * @param current The contacts of the step.
     * @param c The contact.
     * @param previous The contacts of the previous step.
     * @param o The previous contact of the same key.
     * @param slop The slop, in meters.
     */
    private static void keep(ContactSet current, int c, ContactSet previous, int o, double slop)
    {
        final int first = c * ContactSet.POINTS;
        final int old = o * ContactSet.POINTS;
        int taken = 0;
        int kept = 0;
        for (int k = 0; k < current.pointCount[c]; k++)
        {
            for (int j = 0; j < previous.pointCount[o]; j++)
            {
                if (current.feature[first + k] == previous.feature[old + j])
                {
                    copy(current, first + k, previous, old + j);
                    taken |= 1 << j;
                    kept |= 1 << k;
                }
            }
        }
        for (int k = 0; k < current.pointCount[c]; k++)
        {
            if ((kept & (1 << k)) == 0)
            {
                final int nearest = nearest(current, first + k, previous, o, taken, slop);
                if (nearest >= 0)
                {
                    copy(current, first + k, previous, old + nearest);
                    taken |= 1 << nearest;
                }
            }
        }
    }

    /**
     * Returns the previous point not taken yet whose anchor on {@code A} is the nearest to that of a point, at most
     * the slop away.
     *
     * @param current The contacts of the step.
     * @param p The point.
     * @param previous The contacts of the previous step.
     * @param o The previous contact.
     * @param taken The bits of the previous points already taken.
     * @param slop The slop, in meters.
     * @return The rank of the nearest previous point in its contact, {@code -1} if none.
     */
    private static int nearest(ContactSet current, int p, ContactSet previous, int o, int taken, double slop)
    {
        int nearest = -1;
        double best = slop * slop;
        for (int j = 0; j < previous.pointCount[o]; j++)
        {
            final int q = o * ContactSet.POINTS + j;
            final double dx = current.surfaceA[2 * p] - previous.surfaceA[2 * q];
            final double dy = current.surfaceA[2 * p + 1] - previous.surfaceA[2 * q + 1];
            final double distance = dx * dx + dy * dy;
            if ((taken & (1 << j)) == 0 && distance <= best)
            {
                best = distance;
                nearest = j;
            }
        }
        return nearest;
    }

    /**
     * Copies the impulses of a previous point.
     *
     * @param current The contacts of the step.
     * @param p The point.
     * @param previous The contacts of the previous step.
     * @param q The previous point.
     */
    private static void copy(ContactSet current, int p, ContactSet previous, int q)
    {
        current.normalImpulse[p] = previous.normalImpulse[q];
        current.tangentImpulse[p] = previous.tangentImpulse[q];
    }

    /**
     * Computes the effective masses and the restitution speed of a point, then applies its kept impulses.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     * @param threshold The restitution threshold, in meters per second.
     * @param step The step, in seconds.
     */
    private static void preparePoint(Bodies bodies, ContactSet contacts, int c, int p, double threshold, double step)
    {
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        final double nx = contacts.normalX[c];
        final double ny = contacts.normalY[c];
        final double normal = effectiveMass(bodies, contacts, c, p, nx, ny);
        contacts.normalMass[p] = normal > 0.0 ? 1.0 / normal : 0.0;
        final double tangent = effectiveMass(bodies, contacts, c, p, ny, -nx);
        contacts.tangentMass[p] = tangent > 0.0 ? 1.0 / tangent : 0.0;
        final double speed = relativeSpeed(bodies, contacts, c, p, nx, ny);
        if (contacts.depth[p] < 0.0)
        {
            contacts.target[p] = contacts.depth[p] / step;
        }
        else
        {
            contacts.target[p] = speed < -threshold ? -contacts.restitution[c] * speed : 0.0;
        }
        final double impulseX = contacts.normalImpulse[p] * nx + contacts.tangentImpulse[p] * ny;
        final double impulseY = contacts.normalImpulse[p] * ny - contacts.tangentImpulse[p] * nx;
        apply(bodies, a, b, contacts, p, impulseX, impulseY);
    }

    /**
     * Solves the friction of a point.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     */
    private static void solveTangent(Bodies bodies, ContactSet contacts, int c, int p)
    {
        final double tx = contacts.normalY[c];
        final double ty = -contacts.normalX[c];
        final double speed = relativeSpeed(bodies, contacts, c, p, tx, ty);
        final double limit = Math.abs(contacts.friction[c] * contacts.normalImpulse[p]);
        final double old = contacts.tangentImpulse[p];
        final double sum = Math.clamp(old - speed * contacts.tangentMass[p], -limit, limit);
        contacts.tangentImpulse[p] = sum;
        final double lambda = sum - old;
        apply(bodies, contacts.indexA[c], contacts.indexB[c], contacts, p, lambda * tx, lambda * ty);
    }

    /**
     * Solves the normal impulse of a point.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     */
    private static void solveNormal(Bodies bodies, ContactSet contacts, int c, int p)
    {
        final double nx = contacts.normalX[c];
        final double ny = contacts.normalY[c];
        final double speed = relativeSpeed(bodies, contacts, c, p, nx, ny);
        final double old = contacts.normalImpulse[p];
        final double sum = Math.max(0.0, old - (speed - contacts.target[p]) * contacts.normalMass[p]);
        contacts.normalImpulse[p] = sum;
        final double lambda = sum - old;
        apply(bodies, contacts.indexA[c], contacts.indexB[c], contacts, p, lambda * nx, lambda * ny);
    }

    /**
     * Computes the block matrix of the normal impulses of the two points of a contact; keeps only the first point when
     * the matrix is ill-conditioned (the two points act as one).
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     */
    private static void prepareBlock(Bodies bodies, ContactSet contacts, int c)
    {
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        final int p = c * ContactSet.POINTS;
        final double nx = contacts.normalX[c];
        final double ny = contacts.normalY[c];
        final double crossA1 = contacts.armA[2 * p] * ny - contacts.armA[2 * p + 1] * nx;
        final double crossA2 = contacts.armA[2 * (p + 1)] * ny - contacts.armA[2 * (p + 1) + 1] * nx;
        double k11 = bodies.invMass[a] + bodies.invInertia[a] * crossA1 * crossA1;
        double k22 = bodies.invMass[a] + bodies.invInertia[a] * crossA2 * crossA2;
        double k12 = bodies.invMass[a] + bodies.invInertia[a] * crossA1 * crossA2;
        if (b != ContactSet.TILE)
        {
            final double crossB1 = contacts.armB[2 * p] * ny - contacts.armB[2 * p + 1] * nx;
            final double crossB2 = contacts.armB[2 * (p + 1)] * ny - contacts.armB[2 * (p + 1) + 1] * nx;
            k11 += bodies.invMass[b] + bodies.invInertia[b] * crossB1 * crossB1;
            k22 += bodies.invMass[b] + bodies.invInertia[b] * crossB2 * crossB2;
            k12 += bodies.invMass[b] + bodies.invInertia[b] * crossB1 * crossB2;
        }
        if (k11 * k11 < MAX_CONDITION * (k11 * k22 - k12 * k12))
        {
            contacts.block[ContactSet.BLOCK_VALUES * c] = k11;
            contacts.block[ContactSet.BLOCK_VALUES * c + 1] = k12;
            contacts.block[ContactSet.BLOCK_VALUES * c + 2] = k22;
        }
        else
        {
            contacts.pointCount[c] = 1;
        }
    }

    /**
     * Solves the normal impulses of the two points of a contact together, as a linear complementarity problem of two
     * unknowns: the first case of both points pushing, the first only, the second only, or none, whose impulses are
     * positive or zero and whose resulting normal speeds are positive or zero; the impulses are kept when no case
     * holds.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The first point.
     */
    private void solveBlock(Bodies bodies, ContactSet contacts, int c, int p)
    {
        final double nx = contacts.normalX[c];
        final double ny = contacts.normalY[c];
        final double old1 = contacts.normalImpulse[p];
        final double old2 = contacts.normalImpulse[p + 1];
        final double k12 = contacts.block[ContactSet.BLOCK_VALUES * c + 1];
        final double b1 = relativeSpeed(bodies, contacts, c, p, nx, ny)
                          - contacts.target[p]
                          - contacts.block[ContactSet.BLOCK_VALUES * c] * old1
                          - k12 * old2;
        final double b2 = relativeSpeed(bodies, contacts, c, p + 1, nx, ny)
                          - contacts.target[p + 1]
                          - k12 * old1
                          - contacts.block[ContactSet.BLOCK_VALUES * c + 2] * old2;
        if (!solveBoth(contacts, c, b1, b2) && !solveOne(contacts.block[ContactSet.BLOCK_VALUES * c], k12, b1, b2))
        {
            final boolean secondOnly = solveOne(contacts.block[ContactSet.BLOCK_VALUES * c + 2], k12, b2, b1);
            final double second = solution1;
            solution1 = secondOnly ? solution2 : old1;
            solution2 = secondOnly ? second : old2;
            if (!secondOnly && b1 >= 0.0 && b2 >= 0.0)
            {
                solution1 = 0.0;
                solution2 = 0.0;
            }
        }
        contacts.normalImpulse[p] = solution1;
        contacts.normalImpulse[p + 1] = solution2;
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        apply(bodies, a, b, contacts, p, (solution1 - old1) * nx, (solution1 - old1) * ny);
        apply(bodies, a, b, contacts, p + 1, (solution2 - old2) * nx, (solution2 - old2) * ny);
    }

    /**
     * Tries the case of both points pushing: the impulses that bring both normal speeds to their targets.
     *
     * @param contacts The contacts.
     * @param c The contact.
     * @param b1 The normal speed of the first point minus its target, without the impulses.
     * @param b2 The normal speed of the second point minus its target, without the impulses.
     * @return {@code true} if both impulses are positive or zero, in {@link #solution1} and {@link #solution2}.
     */
    private boolean solveBoth(ContactSet contacts, int c, double b1, double b2)
    {
        final double k11 = contacts.block[ContactSet.BLOCK_VALUES * c];
        final double k12 = contacts.block[ContactSet.BLOCK_VALUES * c + 1];
        final double k22 = contacts.block[ContactSet.BLOCK_VALUES * c + 2];
        final double determinant = k11 * k22 - k12 * k12;
        solution1 = (k12 * b2 - k22 * b1) / determinant;
        solution2 = (k12 * b1 - k11 * b2) / determinant;
        return solution1 >= 0.0 && solution2 >= 0.0;
    }

    /**
     * Tries the case of one point pushing: its impulse brings its normal speed to its target, the other point's speed
     * stays positive or zero.
     *
     * @param diagonal The diagonal term of the pushing point.
     * @param cross The cross term.
     * @param pushing The normal speed of the pushing point minus its target, without the impulses.
     * @param other The normal speed of the other point minus its target, without the impulses.
     * @return {@code true} if the case holds; the impulse of the pushing point in {@link #solution1}, {@code 0} in
     *         {@link #solution2}.
     */
    private boolean solveOne(double diagonal, double cross, double pushing, double other)
    {
        solution1 = -pushing / diagonal;
        solution2 = 0.0;
        return solution1 >= 0.0 && cross * solution1 + other >= 0.0;
    }

    /**
     * Corrects the depth of the single point of a contact beyond the slop by moving its bodies apart along the normal.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     * @param slop The slop, in meters.
     * @param factor The correction factor.
     */
    private void correct(Bodies bodies, ContactSet contacts, int c, int p, double slop, double factor)
    {
        measure(bodies, contacts, c, p, slop, factor);
        if (correction > 0.0)
        {
            final int a = contacts.indexA[c];
            final int b = contacts.indexB[c];
            final double nx = contacts.normalX[c];
            final double ny = contacts.normalY[c];
            final double crossA = cross(bodies, a, middleX, middleY, nx, ny);
            final double crossB = cross(bodies, b, middleX, middleY, nx, ny);
            final double mass = inverse(bodies, a, crossA, crossA) + inverse(bodies, b, crossB, crossB);
            final double impulse = correction / mass;
            move(bodies, contacts, c, impulse, impulse * crossA, impulse * crossB);
        }
    }

    /**
     * Corrects the depths of the two points of a contact beyond the slop together: the two position impulses that
     * bring both corrections at once when both are positive or zero, otherwise the deeper point alone.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param slop The slop, in meters.
     * @param factor The correction factor.
     */
    private void correctBlock(Bodies bodies, ContactSet contacts, int c, double slop, double factor)
    {
        final int p = c * ContactSet.POINTS;
        measure(bodies, contacts, c, p, slop, factor);
        final double correction1 = correction;
        final double middleX1 = middleX;
        final double middleY1 = middleY;
        measure(bodies, contacts, c, p + 1, slop, factor);
        if (correction1 > 0.0 || correction > 0.0)
        {
            final int a = contacts.indexA[c];
            final int b = contacts.indexB[c];
            final double nx = contacts.normalX[c];
            final double ny = contacts.normalY[c];
            final double crossA1 = cross(bodies, a, middleX1, middleY1, nx, ny);
            final double crossA2 = cross(bodies, a, middleX, middleY, nx, ny);
            final double crossB1 = cross(bodies, b, middleX1, middleY1, nx, ny);
            final double crossB2 = cross(bodies, b, middleX, middleY, nx, ny);
            final double k11 = inverse(bodies, a, crossA1, crossA1) + inverse(bodies, b, crossB1, crossB1);
            final double k12 = inverse(bodies, a, crossA1, crossA2) + inverse(bodies, b, crossB1, crossB2);
            final double k22 = inverse(bodies, a, crossA2, crossA2) + inverse(bodies, b, crossB2, crossB2);
            separate(k11, k12, k22, correction1, correction);
            move(bodies,
                 contacts,
                 c,
                 solution1 + solution2,
                 solution1 * crossA1 + solution2 * crossA2,
                 solution1 * crossB1 + solution2 * crossB2);
        }
    }

    /**
     * Writes into {@link #solution1} and {@link #solution2} the position impulses of two points: those that bring
     * both corrections at once when the matrix is regular and both are positive or zero, otherwise the impulse of the
     * point of the larger correction alone.
     *
     * @param k11 The inverse mass of the first point.
     * @param k12 The cross term.
     * @param k22 The inverse mass of the second point.
     * @param correction1 The correction of the first point, in meters, positive or zero.
     * @param correction2 The correction of the second point, in meters, positive or zero.
     */
    private void separate(double k11, double k12, double k22, double correction1, double correction2)
    {
        final double determinant = k11 * k22 - k12 * k12;
        solution1 = -1.0;
        solution2 = -1.0;
        if (determinant > 0.0)
        {
            solution1 = (k22 * correction1 - k12 * correction2) / determinant;
            solution2 = (k11 * correction2 - k12 * correction1) / determinant;
        }
        if (solution1 < 0.0 || solution2 < 0.0)
        {
            final boolean first = correction1 >= correction2;
            solution1 = first ? correction1 / k11 : 0.0;
            solution2 = first ? 0.0 : correction2 / k22;
        }
    }

    /**
     * Measures a point again from its surface points moved with their bodies: writes into {@link #correction} the
     * correction factor times its depth beyond the slop along the normal of the step, zero if not positive, and into
     * {@link #middleX} and {@link #middleY} the middle of its surface points.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     * @param slop The slop, in meters.
     * @param factor The correction factor.
     */
    private void measure(Bodies bodies, ContactSet contacts, int c, int p, double slop, double factor)
    {
        surface(bodies, contacts.indexA[c], contacts.surfaceA[2 * p], contacts.surfaceA[2 * p + 1]);
        final double ax = worldX;
        final double ay = worldY;
        surface(bodies, contacts.indexB[c], contacts.surfaceB[2 * p], contacts.surfaceB[2 * p + 1]);
        final double depth = (ax - worldX) * contacts.normalX[c] + (ay - worldY) * contacts.normalY[c];
        correction = Math.max(0.0, factor * (depth - slop));
        middleX = (ax + worldX) * HALF;
        middleY = (ay + worldY) * HALF;
    }

    /**
     * Returns the cross product of the arm from the center of a body to a point and a normal.
     *
     * @param bodies The bodies.
     * @param body The body index, {@link ContactSet#TILE} for a tile.
     * @param x The point horizontal coordinate, in meters.
     * @param y The point vertical coordinate, in meters.
     * @param nx The normal horizontal component.
     * @param ny The normal vertical component.
     * @return The cross product, in meters, {@code 0} for a tile.
     */
    private static double cross(Bodies bodies, int body, double x, double y, double nx, double ny)
    {
        if (body == ContactSet.TILE)
        {
            return 0.0;
        }
        return (x - bodies.x[body]) * ny - (y - bodies.y[body]) * nx;
    }

    /**
     * Returns the inverse mass of a body seen along a normal by two points: its inverse mass plus its inverse inertia
     * times the cross products of the two points.
     *
     * @param bodies The bodies.
     * @param body The body index, {@link ContactSet#TILE} for a tile.
     * @param cross1 The cross product of the first point.
     * @param cross2 The cross product of the second point.
     * @return The inverse mass, per kilogram, {@code 0} for a tile.
     */
    private static double inverse(Bodies bodies, int body, double cross1, double cross2)
    {
        if (body == ContactSet.TILE)
        {
            return 0.0;
        }
        return bodies.invMass[body] + bodies.invInertia[body] * cross1 * cross2;
    }

    /**
     * Moves the bodies of a contact by a position impulse along its normal: minus to {@code A}, plus to {@code B}.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param impulse The sum of the position impulses, in kilogram meters.
     * @param momentA The moment of the impulses about the center of {@code A}.
     * @param momentB The moment of the impulses about the center of {@code B}.
     */
    private static void move(Bodies bodies, ContactSet contacts, int c, double impulse, double momentA, double momentB)
    {
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        final double nx = contacts.normalX[c];
        final double ny = contacts.normalY[c];
        bodies.x[a] -= bodies.invMass[a] * impulse * nx;
        bodies.y[a] -= bodies.invMass[a] * impulse * ny;
        bodies.angle[a] -= bodies.invInertia[a] * momentA;
        if (b != ContactSet.TILE)
        {
            bodies.x[b] += bodies.invMass[b] * impulse * nx;
            bodies.y[b] += bodies.invMass[b] * impulse * ny;
            bodies.angle[b] += bodies.invInertia[b] * momentB;
        }
    }

    /**
     * Writes the world position of a surface point of a body at its current pose into {@link #worldX} and
     * {@link #worldY}; a point of a tile is already in the world.
     *
     * @param bodies The bodies.
     * @param body The body index, {@link ContactSet#TILE} for a tile.
     * @param localX The point horizontal coordinate in the frame of the body, in meters.
     * @param localY The point vertical coordinate in the frame of the body, in meters.
     */
    private void surface(Bodies bodies, int body, double localX, double localY)
    {
        if (body == ContactSet.TILE)
        {
            worldX = localX;
            worldY = localY;
        }
        else
        {
            final Rotations rotations = bodies.rotations;
            rotations.turn(body, bodies.angle[body]);
            final double cos = rotations.cos[body];
            final double sin = rotations.sin[body];
            worldX = bodies.x[body] + cos * localX - sin * localY;
            worldY = bodies.y[body] + sin * localX + cos * localY;
        }
    }

    /**
     * Returns the effective mass of a point along a direction, inverted: the velocity change per impulse.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     * @param dx The direction horizontal component, unit.
     * @param dy The direction vertical component.
     * @return The inverse effective mass, per kilogram.
     */
    private static double effectiveMass(Bodies bodies, ContactSet contacts, int c, int p, double dx, double dy)
    {
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        final double crossA = contacts.armA[2 * p] * dy - contacts.armA[2 * p + 1] * dx;
        double inverse = bodies.invMass[a] + bodies.invInertia[a] * crossA * crossA;
        if (b != ContactSet.TILE)
        {
            final double crossB = contacts.armB[2 * p] * dy - contacts.armB[2 * p + 1] * dx;
            inverse += bodies.invMass[b] + bodies.invInertia[b] * crossB * crossB;
        }
        return inverse;
    }

    /**
     * Returns the speed of {@code B} relative to {@code A} at a point along a direction.
     *
     * @param bodies The bodies.
     * @param contacts The contacts.
     * @param c The contact.
     * @param p The point.
     * @param dx The direction horizontal component.
     * @param dy The direction vertical component.
     * @return The relative speed, in meters per second, positive when {@code B} moves along the direction.
     */
    private static double relativeSpeed(Bodies bodies, ContactSet contacts, int c, int p, double dx, double dy)
    {
        final int a = contacts.indexA[c];
        final int b = contacts.indexB[c];
        double vx = -(bodies.velocityX[a] - bodies.spin[a] * contacts.armA[2 * p + 1]);
        double vy = -(bodies.velocityY[a] + bodies.spin[a] * contacts.armA[2 * p]);
        if (b != ContactSet.TILE)
        {
            vx += bodies.velocityX[b] - bodies.spin[b] * contacts.armB[2 * p + 1];
            vy += bodies.velocityY[b] + bodies.spin[b] * contacts.armB[2 * p];
        }
        return vx * dx + vy * dy;
    }

    /**
     * Applies an impulse at a point: minus to {@code A}, plus to {@code B}.
     *
     * @param bodies The bodies.
     * @param a The body index of {@code A}.
     * @param b The body index of {@code B}, {@link ContactSet#TILE} for a tile.
     * @param contacts The contacts.
     * @param p The point.
     * @param impulseX The impulse horizontal component, in newton seconds.
     * @param impulseY The impulse vertical component, in newton seconds.
     */
    private static void apply(Bodies bodies,
                              int a,
                              int b,
                              ContactSet contacts,
                              int p,
                              double impulseX,
                              double impulseY)
    {
        bodies.velocityX[a] -= bodies.invMass[a] * impulseX;
        bodies.velocityY[a] -= bodies.invMass[a] * impulseY;
        final double momentA = contacts.armA[2 * p] * impulseY - contacts.armA[2 * p + 1] * impulseX;
        bodies.spin[a] -= bodies.invInertia[a] * momentA;
        if (b != ContactSet.TILE)
        {
            bodies.velocityX[b] += bodies.invMass[b] * impulseX;
            bodies.velocityY[b] += bodies.invMass[b] * impulseY;
            final double momentB = contacts.armB[2 * p] * impulseY - contacts.armB[2 * p + 1] * impulseX;
            bodies.spin[b] += bodies.invInertia[b] * momentB;
        }
    }
}
