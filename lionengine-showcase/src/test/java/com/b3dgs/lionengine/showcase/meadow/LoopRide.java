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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What the fox did in the loop, step by step, for the tests of the loop: its entries on the loop, its falls off it, its
 * exits forward and backward on the floor, whether it was upside down, slipped back while riding or turned, the
 * fastest move of its box in a step, its speed when it left the loop forward and its contact at the next step.
 */
public final class LoopRide
{
    /** Tolerance of a bottom on the floor, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** Smallest angle of the fox upside down, in degrees. */
    private static final double UPSIDE_DOWN_MIN = 170.0;
    /** Largest angle of the fox upside down, in degrees. */
    private static final double UPSIDE_DOWN_MAX = 190.0;
    /** Time of a run through the loop, in seconds. */
    private static final double RUN = 4.0;

    /** The stage. */
    private final Stage stage;
    /** The objects of the stage. */
    private final Actors actors;
    /** The height of the floor of the loop, in meters. */
    private final double floor;
    /** The time of a step, in seconds. */
    private final double step;
    /** Entries on the loop, a landing back included. */
    private int entries;
    /** Falls off the loop. */
    private int falls;
    /** Exits forward on the floor. */
    private int forward;
    /** Exits backward on the floor. */
    private int backward;
    /** The fox was upside down. */
    private boolean upsideDown;
    /** The fox slipped back in a step it rode from start to end. */
    private boolean slipped;
    /** The fox faced left while riding. */
    private boolean turned;
    /** The fastest move of the box in a step, in meters per second. */
    private double fastest;
    /** Horizontal speed at the first exit forward, in meters per second. */
    private double exitSpeed = Double.NaN;
    /** The steps after the first exit forward. */
    private int afterExit;
    /** The fox was on the ground at the step after the first exit forward. */
    private boolean exitGrounded;

    /**
     * Creates the record.
     *
     * @param stage The stage, playing.
     * @param floor The height of the floor of the loop, in meters.
     * @param step The time of a step, in seconds.
     */
    public LoopRide(Stage stage, double floor, double step)
    {
        super();
        this.stage = stage;
        actors = stage.getActors();
        this.floor = floor;
        this.step = step;
    }

    /**
     * Runs the fox at the loop: holds right until it rides the loop, then the move given until it leaves the loop,
     * then nothing.
     *
     * @param held The move held while riding: {@code 1} right, {@code 0} none.
     */
    void run(int held)
    {
        run(held, () ->
        {
            // Nothing else follows the stage
        });
    }

    /**
     * Runs the fox at the loop: holds right until it rides the loop, then the move given until it leaves the loop,
     * then nothing.
     *
     * @param held The move held while riding: {@code 1} right, {@code 0} none.
     * @param after What follows the stage, run after each of its steps.
     */
    public void run(int held, Runnable after)
    {
        int move = 1;
        for (int i = 0; i * step < RUN; i++)
        {
            final boolean before = actors.getRider().isRiding();
            final double distance = actors.getRider().getDistance();
            stage.update(move, false, step);
            after.run();
            record(before, distance);
            if (entries > 0)
            {
                move = actors.getRider().isRiding() ? held : 0;
            }
        }
    }

    /**
     * Records a step.
     *
     * @param before {@code true} if the fox rode the loop before the step.
     * @param distance The distance along the loop before the step, in meters.
     */
    private void record(boolean before, double distance)
    {
        final long fox = actors.getHero();
        final TrackRider rider = actors.getRider();
        final Transformable position = actors.getTransformables().get(fox);
        final double moveX = position.getX() - position.getPreviousX();
        final double moveY = position.getY() - position.getPreviousY();
        fastest = Math.max(fastest, Math.sqrt(moveX * moveX + moveY * moveY) / step);
        if (forward > 0)
        {
            afterExit++;
            exitGrounded = exitGrounded || afterExit == 1 && actors.getJumpables().get(fox).isGrounded();
        }
        if (rider.isRiding())
        {
            entries += before ? 0 : 1;
            slipped = slipped || before && rider.getDistance() < distance;
            upsideDown = upsideDown || rider.getAngle() > UPSIDE_DOWN_MIN && rider.getAngle() < UPSIDE_DOWN_MAX;
            turned = turned || actors.getHeroes().get(fox).getFacing() < 0;
        }
        else if (before)
        {
            final double velocityX = actors.getMovables().get(fox).getVelocityX();
            if (position.getY() - position.getHeight() / 2.0 > floor + EPSILON)
            {
                falls++;
            }
            else if (velocityX > 0.0)
            {
                exit(velocityX);
            }
            else
            {
                backward++;
            }
        }
    }

    /**
     * Records an exit forward.
     *
     * @param velocityX The horizontal speed, in meters per second.
     */
    private void exit(double velocityX)
    {
        if (forward == 0)
        {
            exitSpeed = velocityX;
        }
        forward++;
    }

    /**
     * Returns the entries.
     *
     * @return The number of entries on the loop, a landing back included.
     */
    int getEntries()
    {
        return entries;
    }

    /**
     * Returns the falls.
     *
     * @return The number of falls off the loop.
     */
    public int getFalls()
    {
        return falls;
    }

    /**
     * Returns the exits forward.
     *
     * @return The number of exits forward on the floor.
     */
    public int getForward()
    {
        return forward;
    }

    /**
     * Returns the exits backward.
     *
     * @return The number of exits backward on the floor.
     */
    int getBackward()
    {
        return backward;
    }

    /**
     * Tells whether the fox was upside down.
     *
     * @return {@code true} if it was.
     */
    boolean isUpsideDown()
    {
        return upsideDown;
    }

    /**
     * Tells whether the fox slipped back in a step it rode from start to end.
     *
     * @return {@code true} if it did.
     */
    boolean hasSlipped()
    {
        return slipped;
    }

    /**
     * Tells whether the fox faced left while riding.
     *
     * @return {@code true} if it did.
     */
    boolean hasTurned()
    {
        return turned;
    }

    /**
     * Returns the fastest move of the box.
     *
     * @return The longest move of the box in a step divided by the step, in meters per second.
     */
    double getFastest()
    {
        return fastest;
    }

    /**
     * Returns the speed at the first exit forward.
     *
     * @return The horizontal speed, in meters per second, {@link Double#NaN} without an exit forward.
     */
    double getExitSpeed()
    {
        return exitSpeed;
    }

    /**
     * Tells whether the fox was on the ground at the step after the first exit forward.
     *
     * @return {@code true} if it was.
     */
    boolean isExitGrounded()
    {
        return exitGrounded;
    }
}
