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

import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of the fox: what the player asks this step, where it faces, and the times of its hit, written by the
 * stage and read by the {@link HeroSystem}.
 *
 * @since 11.0.0
 */
public final class Hero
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
            trait.knock.stop();
            trait.safe.stop();
            trait.chain = 0;
            trait.looping = false;
        }
    };

    /** Direction asked: {@code -1} left, {@code 1} right, {@code 0} none. */
    private int move;
    /** {@code true} while the jump key is held. */
    private boolean jump;
    /** Direction faced: {@code -1} left, {@code 1} right. */
    private int facing = 1;
    /** Time left without control, after a hit. */
    private final Timer knock = new Timer();
    /** Time left without damage, after a hit. */
    private final Timer safe = new Timer();
    /** Monsters stomped since the fox last stood on the ground. */
    private int chain;
    /** {@code true} if the fox rode a loop when the step started. */
    private boolean looping;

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
    public int getFacing()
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
    public double getKnock()
    {
        return knock.getRemaining();
    }

    /**
     * Returns the time left without damage.
     *
     * @return The time, in seconds.
     */
    public double getSafe()
    {
        return safe.getRemaining();
    }

    /**
     * Starts the times of a hit.
     *
     * @param knockTime The time without control, in seconds.
     * @param safeTime The time without damage, in seconds.
     */
    void hit(double knockTime, double safeTime)
    {
        knock.start(knockTime, false);
        safe.start(safeTime, false);
    }

    /**
     * Counts the times down.
     *
     * @param seconds The time of the step, in seconds.
     */
    void tick(double seconds)
    {
        knock.update(seconds);
        safe.update(seconds);
    }

    /**
     * Returns the monsters stomped since the fox last stood on the ground.
     *
     * @return The count.
     */
    public int getChain()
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

    /**
     * Tells whether the fox rode a loop when the step started, so that the step it leaves the loop is still one of the
     * loop.
     *
     * @return {@code true} if it rode a loop.
     */
    boolean isLooping()
    {
        return looping;
    }

    /**
     * Sets whether the fox rode a loop when the step started.
     *
     * @param looping {@code true} if it rode a loop.
     */
    void setLooping(boolean looping)
    {
        this.looping = looping;
    }
}
