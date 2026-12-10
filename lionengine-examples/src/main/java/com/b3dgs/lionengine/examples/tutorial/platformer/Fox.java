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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The fox, the hero of the game: an object of the world with its traits, and the control that moves it.
 *
 * <p>
 * Units: meters and seconds, X to the right and Y up; one tile of the level is one meter. The position of an object of
 * the world is its center, while the level gives the feet of the fox: {@link #getBottom()} and
 * {@link #respawn(double, double)} convert. The fox runs at {@link #SPEED}, falls with {@link #GRAVITY} and jumps with
 * {@link #JUMP_IMPULSE}; releasing the jump early cuts the rise, for a shorter jump.
 * </p>
 *
 * @since 11.0.0
 */
public final class Fox
{
    /** Width of the collision box, in meters. */
    public static final double WIDTH = 0.7;
    /** Height of the collision box, in meters. */
    public static final double HEIGHT = 0.9;
    /** Run speed, in meters per second. */
    public static final double SPEED = 7.0;
    /** Jump impulse, in meters per second: a jump of about 3.4 meters. */
    public static final double JUMP_IMPULSE = 17.0;
    /** Gravity, in meters per second squared, Y up. */
    public static final double GRAVITY = -42.0;
    /** Fastest fall, in meters per second. */
    public static final double TERMINAL_SPEED = 18.0;
    /** Part of the rise kept when the jump is released early. */
    public static final double JUMP_CUT = 0.4;

    /** The world of the fox. */
    private final LevelWorld world;
    /** The ID of the fox in the world. */
    private final long id;
    /** The control of the fox. */
    private final FoxControl control;
    /** {@code true} if the fox stood on a floor at the previous step. */
    private boolean wasGrounded;
    /** The jumps since the start. */
    private int jumps;

    // #region fox-traits
    /**
     * Creates the fox in the world, its feet at a point of the level, and adds its control to the systems of the world.
     * The fox becomes alive at the next flush of the world.
     *
     * @param world The world.
     * @param input The input state of the player, created with {@link FoxControl#createInput()}.
     * @param x The horizontal center of the fox, in meters.
     * @param bottom The feet of the fox, in meters, Y up.
     */
    public Fox(LevelWorld world, InputState input, double x, double bottom)
    {
        super();

        this.world = world;
        id = world.getWorld().create();
        final Transformable transformable = world.getTransformables().add(id);
        transformable.setSize(WIDTH, HEIGHT);
        place(transformable, x, bottom);
        world.getMovables().add(id);
        final Gravity gravity = world.getGravities().add(id);
        gravity.setAcceleration(GRAVITY);
        gravity.setTerminalVelocity(TERMINAL_SPEED);
        world.getCollidables().add(id).setSize(WIDTH, HEIGHT);
        final Jumpable jumpable = world.getJumpables().add(id);
        jumpable.setImpulse(JUMP_IMPULSE);
        jumpable.setVariableHeight(true);
        jumpable.setCutFactor(JUMP_CUT);
        control = new FoxControl(input, world, id, SPEED);
        world.getWorld().addSystem(control, FoxControl.SLOT);
    }
    // #endregion fox-traits

    /**
     * Places a position at the feet given, the previous position too, so that nothing is drawn between the two.
     *
     * @param transformable The position of the fox.
     * @param x The horizontal center, in meters.
     * @param bottom The feet, in meters, Y up.
     */
    private static void place(Transformable transformable, double x, double bottom)
    {
        transformable.setPosition(x, bottom + HEIGHT / 2.0);
        transformable.setPreviousPosition(x, bottom + HEIGHT / 2.0);
    }

    // #region fox-respawn
    /**
     * Puts the fox back at a point, standing still: after a hedgehog or a pit.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The feet, in meters, Y up.
     */
    public void respawn(double x, double bottom)
    {
        place(world.getTransformables().get(id), x, bottom);
        world.getMovables().get(id).setVelocity(0.0, 0.0);
    }

    /**
     * Stops the fox for good, at the end of the level: its control no longer runs, and it stands still.
     */
    public void stop()
    {
        world.getWorld().setSystemEnabled(control, false);
        final Movable movable = world.getMovables().get(id);
        movable.setVelocity(0.0, movable.getVelocityY());
        world.getJumpables().get(id).setJumpHeld(false);
    }
    // #endregion fox-respawn

    // #region fox-react
    /**
     * Tells whether the fox took off at this step, after the update of the world: it stood on a floor at the previous
     * step, and now rises without one.
     *
     * @return {@code true} at the step of a jump.
     */
    public boolean react()
    {
        final boolean grounded = isGrounded();
        final boolean tookOff = wasGrounded && !grounded && world.getMovables().get(id).getVelocityY() > 0.0;
        if (tookOff)
        {
            jumps++;
        }
        wasGrounded = grounded;
        return tookOff;
    }
    // #endregion fox-react

    /**
     * Returns the ID of the fox in the world.
     *
     * @return The ID.
     */
    public long getId()
    {
        return id;
    }

    /**
     * Returns the position of the fox, read from its storage at each call (the instance is not kept).
     *
     * @return The position, the center of the fox in meters.
     */
    public Transformable getTransformable()
    {
        return world.getTransformables().get(id);
    }

    /**
     * Returns the velocity of the fox, read from its storage at each call.
     *
     * @return The velocity, in meters per second.
     */
    public Movable getMovable()
    {
        return world.getMovables().get(id);
    }

    /**
     * Returns the horizontal center of the fox.
     *
     * @return The center, in meters.
     */
    public double getX()
    {
        return getTransformable().getX();
    }

    /**
     * Returns the left edge of the box of the fox.
     *
     * @return The left edge, in meters.
     */
    public double getLeft()
    {
        return getX() - WIDTH / 2.0;
    }

    /**
     * Returns the feet of the fox, the bottom of its box.
     *
     * @return The bottom, in meters, Y up.
     */
    public double getBottom()
    {
        return getTransformable().getY() - HEIGHT / 2.0;
    }

    /**
     * Tells whether the fox stands on a floor.
     *
     * @return {@code true} if grounded at the last step.
     */
    public boolean isGrounded()
    {
        return world.getJumpables().get(id).isGrounded();
    }

    /**
     * Returns the facing of the fox.
     *
     * @return {@code 1} facing right, {@code -1} facing left.
     */
    public int getFacing()
    {
        return control.getFacing();
    }

    /**
     * Returns the number of jumps.
     *
     * @return The jumps since the start.
     */
    public int getJumps()
    {
        return jumps;
    }
}
