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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of the fox: what the player asks this step, where it faces, and the times of its hit, written by the
 * stage and read by the {@link HeroSystem}.
 */
final class Hero
{
    /** Type of the trait. */
    static final TraitType<Hero> TYPE = new TraitType<>()
    {
        @Override
        public Hero create()
        {
            return new Hero();
        }

        @Override
        public void reset(Hero trait)
        {
            trait.move = 0;
            trait.jump = false;
            trait.facing = 1;
            trait.knock = 0.0;
            trait.safe = 0.0;
            trait.rising = false;
            trait.chain = 0;
        }
    };

    /** Direction asked: {@code -1} left, {@code 1} right, {@code 0} none. */
    private int move;
    /** {@code true} while the jump key is held. */
    private boolean jump;
    /** Direction faced: {@code -1} left, {@code 1} right. */
    private int facing = 1;
    /** Time left without control, after a hit. */
    private double knock;
    /** Time left without damage, after a hit. */
    private double safe;
    /** {@code true} if the fox was rising before the collision of this step. */
    private boolean rising;
    /** Monsters stomped since the fox last stood on the ground. */
    private int chain;

    /**
     * Creates the trait.
     */
    Hero()
    {
        super();
    }

    /**
     * Sets what the player asks this step.
     *
     * @param move {@code -1} left, {@code 1} right, {@code 0} none.
     * @param jump {@code true} while the jump key is held.
     */
    void setIntent(int move, boolean jump)
    {
        this.move = move;
        this.jump = jump;
    }

    /**
     * Returns the direction asked.
     *
     * @return {@code -1} left, {@code 1} right, {@code 0} none.
     */
    int getMove()
    {
        return move;
    }

    /**
     * Tells whether the jump key is held.
     *
     * @return {@code true} while held.
     */
    boolean isJump()
    {
        return jump;
    }

    /**
     * Returns the direction faced.
     *
     * @return {@code -1} left, {@code 1} right.
     */
    int getFacing()
    {
        return facing;
    }

    /**
     * Sets the direction faced.
     *
     * @param facing {@code -1} left, {@code 1} right.
     */
    void setFacing(int facing)
    {
        this.facing = facing;
    }

    /**
     * Returns the time left without control.
     *
     * @return The time, in seconds.
     */
    double getKnock()
    {
        return knock;
    }

    /**
     * Returns the time left without damage.
     *
     * @return The time, in seconds.
     */
    double getSafe()
    {
        return safe;
    }

    /**
     * Starts the times of a hit.
     *
     * @param knockTime The time without control, in seconds.
     * @param safeTime The time without damage, in seconds.
     */
    void hit(double knockTime, double safeTime)
    {
        knock = knockTime;
        safe = safeTime;
    }

    /**
     * Counts the times down.
     *
     * @param seconds The time of the step, in seconds.
     */
    void tick(double seconds)
    {
        knock = Math.max(0.0, knock - seconds);
        safe = Math.max(0.0, safe - seconds);
    }

    /**
     * Tells whether the fox was rising before the collision of this step.
     *
     * @return {@code true} if rising.
     */
    boolean isRising()
    {
        return rising;
    }

    /**
     * Sets whether the fox is rising before the collision of this step.
     *
     * @param rising {@code true} if rising.
     */
    void setRising(boolean rising)
    {
        this.rising = rising;
    }

    /**
     * Returns the monsters stomped since the fox last stood on the ground.
     *
     * @return The count.
     */
    int getChain()
    {
        return chain;
    }

    /**
     * Sets the monsters stomped since the fox last stood on the ground.
     *
     * @param chain The count.
     */
    void setChain(int chain)
    {
        this.chain = chain;
    }
}
