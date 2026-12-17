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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ProjectileAim}: the velocity of a shot fired along a direction, and of a shot aimed without gravity,
 * with a gravity in reach (the lower arc), out of reach (45 degrees), at a point straight above and under, and under a
 * gravity pulling up (REQ-STD-025, ADR-0428 decision 2).
 */
final class ProjectileAimTest
{
    /** Tolerance of the checks. */
    private static final double EPSILON = 1.0E-9;
    /** The gravity of the tests, pulling down. */
    private static final double GRAVITY = -9.81;
    /** The speed of the tests. */
    private static final double SPEED = 20.0;
    /** The part of a direction of 45 degrees. */
    private static final double DIAGONAL = Math.sqrt(0.5);

    /**
     * Returns the height of a constant-acceleration path at a horizontal distance.
     *
     * @param movable The velocity at the start.
     * @param dx The horizontal distance.
     * @param acceleration The vertical acceleration.
     * @return The height reached at that distance.
     */
    private static double heightAt(Movable movable, double dx, double acceleration)
    {
        final double time = dx / movable.getVelocityX();
        return movable.getVelocityY() * time + acceleration * time * time / 2.0;
    }

    /**
     * A fire takes the speed along the direction, normalized; a zero or not finite direction is refused.
     */
    @Test
    void testFire()
    {
        final Movable movable = new Movable();
        ProjectileAim.fire(movable, 10.0, 3.0, 4.0);
        assertEquals(6.0, movable.getVelocityX(), EPSILON);
        assertEquals(8.0, movable.getVelocityY(), EPSILON);

        assertThrows(IllegalArgumentException.class, () -> ProjectileAim.fire(movable, 10.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> ProjectileAim.fire(movable, 10.0, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> ProjectileAim.aim(movable, 10.0, 0.0, 0.0, GRAVITY));
        assertThrows(IllegalArgumentException.class,
                     () -> ProjectileAim.aim(movable, 10.0, Double.POSITIVE_INFINITY, 0.0, GRAVITY));
    }

    /**
     * Without gravity an aim is straight at the point.
     */
    @Test
    void testNoGravity()
    {
        final Movable movable = new Movable();
        ProjectileAim.aim(movable, 10.0, -3.0, 4.0, 0.0);
        assertEquals(-6.0, movable.getVelocityX(), EPSILON);
        assertEquals(8.0, movable.getVelocityY(), EPSILON);
    }

    /**
     * In reach, the velocity has the speed, its path passes through the point, and it is the lower of the two arcs:
     * under the angle of the higher one; mirrored to the left.
     */
    @Test
    void testInReach()
    {
        final Movable movable = new Movable();
        ProjectileAim.aim(movable, SPEED, 15.0, 3.0, GRAVITY);

        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        assertEquals(SPEED, Math.sqrt(vx * vx + vy * vy), EPSILON);
        assertEquals(3.0, heightAt(movable, 15.0, GRAVITY), EPSILON);
        final double v2 = SPEED * SPEED;
        final double g = -GRAVITY;
        final double higher = (v2 + Math.sqrt(v2 * v2 - g * (g * 15.0 * 15.0 + 2.0 * 3.0 * v2))) / (g * 15.0);
        final double lower = (v2 - Math.sqrt(v2 * v2 - g * (g * 15.0 * 15.0 + 2.0 * 3.0 * v2))) / (g * 15.0);
        assertEquals(lower, vy / vx, EPSILON);
        assertTrue(vy / vx < higher);

        ProjectileAim.aim(movable, SPEED, -15.0, 3.0, GRAVITY);
        assertEquals(-vx, movable.getVelocityX(), EPSILON);
        assertEquals(vy, movable.getVelocityY(), EPSILON);
    }

    /**
     * A point below in reach is reached too, by a shot that may point down.
     */
    @Test
    void testBelow()
    {
        final Movable movable = new Movable();
        ProjectileAim.aim(movable, SPEED, 10.0, -5.0, GRAVITY);

        assertEquals(-5.0, heightAt(movable, 10.0, GRAVITY), EPSILON);
        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        assertEquals(SPEED, Math.sqrt(vx * vx + vy * vy), EPSILON);
    }

    /**
     * Out of reach, the arc of 45 degrees toward the point, against the gravity.
     */
    @Test
    void testOutOfReach()
    {
        final Movable movable = new Movable();
        ProjectileAim.aim(movable, 5.0, 100.0, 0.0, GRAVITY);
        assertEquals(5.0 * DIAGONAL, movable.getVelocityX(), EPSILON);
        assertEquals(5.0 * DIAGONAL, movable.getVelocityY(), EPSILON);

        ProjectileAim.aim(movable, 5.0, -100.0, 50.0, GRAVITY);
        assertEquals(-5.0 * DIAGONAL, movable.getVelocityX(), EPSILON);
        assertEquals(5.0 * DIAGONAL, movable.getVelocityY(), EPSILON);
    }

    /**
     * A point straight above in reach is shot straight up, out of reach straight up too; straight under, straight
     * down.
     */
    @Test
    void testStraightAboveAndBelow()
    {
        final Movable movable = new Movable();
        ProjectileAim.aim(movable, SPEED, 0.0, 2.0, GRAVITY);
        assertEquals(0.0, movable.getVelocityX(), EPSILON);
        assertEquals(SPEED, movable.getVelocityY(), EPSILON);

        ProjectileAim.aim(movable, SPEED, 0.0, 1000.0, GRAVITY);
        assertEquals(0.0, movable.getVelocityX(), EPSILON);
        assertEquals(SPEED, movable.getVelocityY(), EPSILON);

        ProjectileAim.aim(movable, SPEED, 0.0, -2.0, GRAVITY);
        assertEquals(0.0, movable.getVelocityX(), EPSILON);
        assertEquals(-SPEED, movable.getVelocityY(), EPSILON);
    }

    /**
     * A gravity pulling up is the same aim mirrored on Y.
     */
    @Test
    void testGravityUp()
    {
        final Movable down = new Movable();
        ProjectileAim.aim(down, SPEED, 15.0, 3.0, GRAVITY);
        final Movable up = new Movable();
        ProjectileAim.aim(up, SPEED, 15.0, -3.0, -GRAVITY);

        assertEquals(down.getVelocityX(), up.getVelocityX(), EPSILON);
        assertEquals(-down.getVelocityY(), up.getVelocityY(), EPSILON);
        assertEquals(-3.0, heightAt(up, 15.0, -GRAVITY), EPSILON);

        ProjectileAim.aim(up, 5.0, 100.0, 0.0, -GRAVITY);
        assertEquals(-5.0 * DIAGONAL, up.getVelocityY(), EPSILON);
        ProjectileAim.aim(up, SPEED, 0.0, -1000.0, -GRAVITY);
        assertEquals(-SPEED, up.getVelocityY(), EPSILON);
    }
}
