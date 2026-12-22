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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Turns what the player asks into the motion of the fox. Slot {@value #SLOT}, before the standard jump (1000), which
 * reads the jump key held: a press jumps, a release while rising cuts the jump, so the longer the key is held, the
 * higher the jump, up to the full jump speed.
 *
 * <p>
 * The fox speeds up toward the running speed in the direction asked, faster on the ground than in the air, and slows
 * down on the ground without a key. After a hit, it has no control for a moment and keeps its knock back. While it
 * runs round a loop, the loop moves it: the keys do not change its speed or the way it faces (ADR-0312). It stays
 * inside the level from left to right.
 * </p>
 *
 * @since 11.0.0
 */
public final class HeroSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 500;

    /** The objects. */
    private final Actors actors;
    /** Width of the level, in meters. */
    private final double width;

    /**
     * Creates the system.
     *
     * @param actors The objects.
     * @param width The width of the level, in meters.
     */
    HeroSystem(Actors actors, double width)
    {
        this.actors = actors;
        this.width = width;
    }

    @Override
    public void update(double stepSeconds)
    {
        final long id = actors.getHero();
        final Hero hero = actors.getHeroes().get(id);
        final Movable movable = actors.getMovables().get(id);
        final Jumpable jumpable = actors.getJumpables().get(id);
        hero.tick(stepSeconds);
        final boolean control = hero.getKnock() <= 0.0;
        final boolean riding = actors.getRider().isRiding();
        hero.setLooping(riding);
        jumpable.setJumpHeld(control && hero.isJump());
        double velocityX = movable.getVelocityX();
        if (control && !riding)
        {
            velocityX = run(hero.getMove(), velocityX, jumpable.isGrounded(), stepSeconds);
            if (hero.getMove() != 0)
            {
                hero.setFacing(hero.getMove());
            }
        }
        if (jumpable.isGrounded() || riding)
        {
            hero.setChain(0);
        }
        movable.setVelocity(keepInside(actors.getTransformables().get(id), velocityX), movable.getVelocityY());
    }

    /**
     * Returns the horizontal velocity that keeps the fox inside the level from left to right.
     *
     * @param transformable The position of the fox.
     * @param velocityX The horizontal velocity, in meters per second.
     * @return The velocity, {@code 0} toward an edge the fox reached.
     */
    private double keepInside(Transformable transformable, double velocityX)
    {
        final double half = Tuning.HERO_WIDTH / 2.0;
        final boolean left = transformable.getX() - half <= 0.0 && velocityX < 0.0;
        final boolean right = transformable.getX() + half >= width && velocityX > 0.0;
        return left || right ? 0.0 : velocityX;
    }

    /**
     * Returns the horizontal velocity after a step of running.
     *
     * @param move The direction asked: {@code -1}, {@code 0} or {@code 1}.
     * @param velocity The horizontal velocity, in meters per second.
     * @param grounded {@code true} on the ground.
     * @param seconds The time of the step, in seconds.
     * @return The new velocity.
     */
    public static double run(int move, double velocity, boolean grounded, double seconds)
    {
        final double target = move * Tuning.RUN_SPEED;
        final double rate;
        if (move == 0)
        {
            rate = grounded ? Tuning.FRICTION : 0.0;
        }
        else
        {
            rate = grounded ? Tuning.GROUND_ACCELERATION : Tuning.AIR_ACCELERATION;
        }
        final double change = rate * seconds;
        if (velocity < target)
        {
            return Math.min(target, velocity + change);
        }
        return Math.max(target, velocity - change);
    }
}
