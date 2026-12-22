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
package com.b3dgs.lionengine.showcase.coast;

/**
 * The roadster on the road: where it is, how fast it goes, its steering and its turbo (ADR-0455).
 *
 * <p>
 * It accelerates toward its top speed, less and less as it nears it, brakes, and moves across the road with the
 * steering; a bend pushes it outward with the square of its speed, and the verge slows it down. A turbo charge raises
 * the top speed for a moment. {@link Race} tells it what the road, the traffic and the clock do to it. Meters and
 * seconds; {@code z} along the road, {@code x} from its axis, negative to the left.
 * </p>
 */
final class Roadster
{
    /** Distance along the road. */
    private double z;
    /** Distance along the road before the last step. */
    private double previousZ;
    /** Distance from the axis. */
    private double x;
    /** Distance from the axis before the last step. */
    private double previousX;
    /** Speed. */
    private double speed;
    /** Steering, in {@code [-1, 1]}, following the input. */
    private double steer;
    /** Turbo charges left. */
    private int charges;
    /** Time left of the turbo. */
    private double turbo;
    /** Time left without engine after a crash. */
    private double stun;
    /** {@code true} while the brakes slow the roadster. */
    private boolean braking;
    /** {@code true} while the roadster is off the road. */
    private boolean offRoad;

    /**
     * Creates the roadster, at rest on the axis.
     */
    Roadster()
    {
        super();
    }

    /**
     * Puts the roadster at rest on the axis, its charges full.
     *
     * @param start The distance along the road.
     */
    void reset(double start)
    {
        z = start;
        previousZ = start;
        x = 0.0;
        previousX = 0.0;
        speed = 0.0;
        steer = 0.0;
        charges = Tuning.START_CHARGES;
        turbo = 0.0;
        stun = 0.0;
        braking = false;
        offRoad = false;
    }

    /**
     * Gives the roadster a place across the road and a speed, with no move to show between two steps.
     *
     * @param side The distance from the axis.
     * @param pace The speed.
     */
    void carry(double side, double pace)
    {
        x = side;
        previousX = side;
        speed = pace;
    }

    /**
     * Starts a step: the place of the roadster becomes its previous one.
     */
    void keep()
    {
        previousZ = z;
        previousX = x;
    }

    /**
     * Fires a turbo charge, if one is left, none burns and the engine runs.
     *
     * @return {@code true} if a charge was fired.
     */
    boolean fire()
    {
        final boolean fired = charges > 0 && turbo <= 0.0 && stun <= 0.0;
        if (fired)
        {
            charges--;
            turbo = Tuning.TURBO_TIME;
        }
        return fired;
    }

    /**
     * Moves the roadster by one step.
     *
     * @param steering The steering asked for, in {@code [-1, 1]}, negative to the left.
     * @param gas {@code true} while the throttle is held; the engine does not push right after a crash.
     * @param brake {@code true} while the brake is held.
     * @param bend The bend of the road under the roadster.
     * @param stepSeconds The step, in seconds.
     */
    void move(double steering, boolean gas, boolean brake, double bend, double stepSeconds)
    {
        final boolean push = gas && stun <= 0.0;
        steer += (Math.clamp(steering, -1.0, 1.0) - steer) * Math.min(1.0, Tuning.STEER_RATE * stepSeconds);
        stun = Math.max(0.0, stun - stepSeconds);
        speed = accelerate(push, brake, stepSeconds);
        turbo = Math.max(0.0, turbo - stepSeconds);
        offRoad = Math.abs(x) > Tuning.OFF_ROAD;
        if (offRoad && speed > Tuning.OFF_ROAD_SPEED)
        {
            speed = Math.max(Tuning.OFF_ROAD_SPEED, speed - Tuning.OFF_ROAD_DRAG * stepSeconds);
        }
        braking = brake && speed > 0.0;
        final double ratio = speed / Tuning.MAX_SPEED;
        final double grip = Math.min(1.0, speed / Tuning.STEER_FULL);
        final double drift = bend * Tuning.CENTRIFUGAL * ratio * ratio;
        x = Math.clamp(x + (steer * Tuning.STEER_SPEED * grip - drift) * stepSeconds, -Tuning.LIMIT, Tuning.LIMIT);
        z += speed * stepSeconds;
    }

    /**
     * Returns the speed of the roadster after a step of its pedals.
     *
     * @param gas {@code true} while the engine pushes.
     * @param brake {@code true} while the brake is held.
     * @param stepSeconds The step, in seconds.
     * @return The speed, in meters per second.
     */
    private double accelerate(boolean gas, boolean brake, double stepSeconds)
    {
        final boolean boosted = turbo > 0.0;
        final double limit = boosted ? Tuning.TURBO_SPEED : Tuning.MAX_SPEED;
        double value = speed;
        if (brake)
        {
            value -= Tuning.BRAKING * stepSeconds;
        }
        else if (!gas)
        {
            value -= Tuning.COASTING * stepSeconds;
        }
        else if (value < limit)
        {
            final double push = Tuning.ACCELERATION * (boosted ? Tuning.TURBO_BOOST : 1.0);
            value = Math.min(limit, value + push * (1.0 - value / (limit * Tuning.SPEED_MARGIN)) * stepSeconds);
        }
        if (value > limit)
        {
            value = Math.max(limit, value - Tuning.OVERSPEED_DRAG * stepSeconds);
        }
        return Math.max(0.0, value);
    }

    /**
     * Slows the roadster down, to a stop at most.
     *
     * @param deceleration The deceleration, in meters per second squared.
     * @param stepSeconds The step, in seconds.
     */
    void slow(double deceleration, double stepSeconds)
    {
        speed = Math.max(0.0, speed - deceleration * stepSeconds);
    }

    /**
     * Takes a part of the speed of the roadster.
     *
     * @param kept The part of its speed the roadster keeps, in {@code [0, 1]}.
     */
    void lose(double kept)
    {
        speed *= kept;
    }

    /**
     * Crashes the roadster into a roadside object: it loses nearly all its speed, its engine for a moment and its
     * turbo, and is pushed back toward the road.
     */
    void crash()
    {
        speed *= Tuning.CRASH_KEEP;
        stun = Tuning.STUN_TIME;
        x -= Math.copySign(Tuning.CRASH_PUSH, x);
        turbo = 0.0;
    }

    /**
     * Holds the roadster behind a vehicle it ran into; its turbo ends.
     *
     * @param place The distance along the road the roadster is put at.
     */
    void holdBehind(double place)
    {
        z = place;
        turbo = 0.0;
    }

    /**
     * Holds the roadster beside a vehicle it scrapes.
     *
     * @param place The distance from the axis the roadster is put at.
     */
    void holdBeside(double place)
    {
        x = place;
    }

    /**
     * Ends the turbo.
     */
    void cutTurbo()
    {
        turbo = 0.0;
    }

    /**
     * Gives a turbo charge back, up to the most the roadster holds.
     */
    void charge()
    {
        charges = Math.min(Tuning.MAX_CHARGES, charges + 1);
    }

    /**
     * Returns the distance of the roadster along the road.
     *
     * @return The distance from the first meter of the road, in meters.
     */
    double getZ()
    {
        return z;
    }

    /**
     * Returns the distance of the roadster along the road before the last step.
     *
     * @return The distance from the first meter of the road, a step ago.
     */
    double getPreviousZ()
    {
        return previousZ;
    }

    /**
     * Returns the distance of the roadster from the axis of the road.
     *
     * @return The distance, in meters, negative to the left.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the distance of the roadster from the axis of the road before the last step.
     *
     * @return The distance, a step ago.
     */
    double getPreviousX()
    {
        return previousX;
    }

    /**
     * Returns the speed of the roadster.
     *
     * @return The speed, in meters per second.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the steering of the roadster.
     *
     * @return The steering, in {@code [-1, 1]}, negative to the left.
     */
    double getSteer()
    {
        return steer;
    }

    /**
     * Tells whether the brakes slow the roadster.
     *
     * @return {@code true} while the brake is held and the roadster moves.
     */
    boolean isBraking()
    {
        return braking;
    }

    /**
     * Tells whether the roadster is off the road.
     *
     * @return {@code true} on the verge.
     */
    boolean isOffRoad()
    {
        return offRoad;
    }

    /**
     * Tells whether a turbo burns.
     *
     * @return {@code true} during a turbo.
     */
    boolean isTurbo()
    {
        return turbo > 0.0;
    }

    /**
     * Returns the turbo charges left.
     *
     * @return The number of charges.
     */
    int getCharges()
    {
        return charges;
    }
}
