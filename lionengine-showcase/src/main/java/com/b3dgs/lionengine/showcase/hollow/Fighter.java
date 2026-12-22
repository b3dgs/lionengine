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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of what fights, the soldier and the monsters: its health, what it is doing and the side it faces, and
 * what a blow does to it.
 *
 * <p>
 * The pose and its time choose the frame drawn, so the rules never read an animation: a pose restarts from its first
 * frame when it changes ({@link #show(Pose)}) or when asked ({@link #restart(Pose)}). A blow taken throws the fighter
 * back for {@value Tuning#STUN_TIME} s, the throw fading as the time runs out; the soldier is then safe for a while
 * ({@link #protect(double)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Fighter
{
    /** Type of the trait. */
    static final TraitType<Fighter> TYPE = new TraitType<>()
    {
        @Override
        public Fighter create()
        {
            return new Fighter();
        }

        @Override
        public void reset(Fighter trait)
        {
            trait.spawn(1);
        }
    };

    /** Health left. */
    private int health = 1;
    /** Health when whole. */
    private int maxHealth = 1;
    /** What it is doing. */
    private Pose pose = Pose.IDLE;
    /** Time in the pose, in seconds. */
    private double poseTime;
    /** Side faced. */
    private Facing facing = Facing.DOWN;
    /** Time left thrown back, in seconds. */
    private final Timer stun = new Timer();
    /** Time left without damage, in seconds. */
    private final Timer safe = new Timer();
    /** Horizontal speed of the throw at its start, in meters per second. */
    private double knockX;
    /** Vertical speed of the throw at its start, in meters per second. */
    private double knockY;
    /** {@code true} if no blow throws it back while it lives. */
    private boolean steady;
    /** Time left shown struck, in seconds. */
    private final Timer struck = new Timer();

    /**
     * Creates a fighter with a health of one, standing, facing down.
     */
    Fighter()
    {
        super();
    }

    /**
     * Makes the fighter whole, standing and facing down.
     *
     * @param health Its health.
     */
    public void spawn(int health)
    {
        this.health = health;
        maxHealth = health;
        pose = Pose.IDLE;
        poseTime = 0.0;
        facing = Facing.DOWN;
        stun.stop();
        safe.stop();
        knockX = 0.0;
        knockY = 0.0;
        steady = false;
        struck.stop();
    }

    /**
     * Makes the fighter steady, or not: a blow takes the health of a steady fighter but neither stops nor throws it
     * back while it lives.
     *
     * @param firm {@code true} for a fighter no blow throws back.
     */
    void setSteady(boolean firm)
    {
        steady = firm;
    }

    /**
     * Advances the pose and the timers.
     *
     * @param seconds The step, in seconds.
     */
    public void tick(double seconds)
    {
        poseTime += seconds;
        stun.update(seconds);
        safe.update(seconds);
        struck.update(seconds);
    }

    /**
     * Shows a pose, from its first frame if the fighter was in another one.
     *
     * @param shown The pose.
     */
    void show(Pose shown)
    {
        if (pose != shown)
        {
            restart(shown);
        }
    }

    /**
     * Shows a pose from its first frame.
     *
     * @param shown The pose.
     */
    void restart(Pose shown)
    {
        pose = shown;
        poseTime = 0.0;
    }

    /**
     * Turns the fighter.
     *
     * @param side The side faced.
     */
    void face(Facing side)
    {
        facing = side;
    }

    /**
     * Strikes the fighter: it loses health and is thrown back, unless it is dead or safe. A steady fighter is thrown
     * back by the blow that slays it only.
     *
     * @param damage The health lost, at least {@code 1}.
     * @param pushX The horizontal speed of the throw, in meters per second.
     * @param pushY The vertical speed of the throw, in meters per second.
     * @return {@code true} if the blow landed.
     */
    public boolean strike(int damage, double pushX, double pushY)
    {
        final boolean landed = health > 0 && !safe.isRunning();
        if (landed)
        {
            health = Math.max(0, health - damage);
            struck.start(Tuning.STUN_TIME, false);
            if (steady && health > 0)
            {
                stun.stop();
            }
            else
            {
                stun.start(Tuning.STUN_TIME, false);
                knockX = pushX;
                knockY = pushY;
                restart(health > 0 ? Pose.HURT : Pose.DIE);
            }
        }
        return landed;
    }

    /**
     * Burns the fighter: it loses health whatever its armor and its time without damage, and is not thrown back.
     *
     * @param damage The health lost, at least {@code 1}.
     * @return {@code true} if the fighter was alive.
     */
    boolean scorch(int damage)
    {
        final boolean burnt = health > 0;
        if (burnt)
        {
            health = Math.max(0, health - damage);
            struck.start(Tuning.STUN_TIME, false);
            if (health <= 0)
            {
                stun.stop();
                restart(Pose.DIE);
            }
        }
        return burnt;
    }

    /**
     * Slays the fighter at once, whatever protects it.
     */
    public void slay()
    {
        health = 0;
        stun.stop();
        restart(Pose.DIE);
    }

    /**
     * Keeps the fighter from damage for a while.
     *
     * @param seconds The time without damage.
     */
    public void protect(double seconds)
    {
        if (seconds > 0.0)
        {
            safe.start(seconds, false);
        }
        else
        {
            safe.stop();
        }
    }

    /**
     * Gives health back.
     *
     * @param amount The health given, kept under the health when whole.
     */
    public void heal(int amount)
    {
        health = Math.min(maxHealth, health + amount);
    }

    /**
     * Returns the health left.
     *
     * @return The health, {@code 0} when dead.
     */
    public int getHealth()
    {
        return health;
    }

    /**
     * Returns the health when whole.
     *
     * @return The health the fighter appeared with.
     */
    public int getMaxHealth()
    {
        return maxHealth;
    }

    /**
     * Tells whether the fighter is dead.
     *
     * @return {@code true} once its health is {@code 0}.
     */
    public boolean isDead()
    {
        return health <= 0;
    }

    /**
     * Tells whether the fighter is thrown back.
     *
     * @return {@code true} while it cannot act.
     */
    public boolean isStunned()
    {
        return stun.isRunning();
    }

    /**
     * Tells whether the fighter is safe from damage.
     *
     * @return {@code true} while no blow lands.
     */
    public boolean isSafe()
    {
        return safe.isRunning();
    }

    /**
     * Tells whether the fighter was struck or burnt a moment ago: the time it is drawn red.
     *
     * @return {@code true} while it shows the blow.
     */
    public boolean isStruck()
    {
        return struck.isRunning();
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
     * Returns the horizontal speed of the throw now.
     *
     * @return The speed, in meters per second, fading to {@code 0} as the throw ends.
     */
    public double getKnockX()
    {
        return knockX * stun.getRemaining() / Tuning.STUN_TIME;
    }

    /**
     * Returns the vertical speed of the throw now.
     *
     * @return The speed, in meters per second, fading to {@code 0} as the throw ends.
     */
    public double getKnockY()
    {
        return knockY * stun.getRemaining() / Tuning.STUN_TIME;
    }

    /**
     * Returns the pose.
     *
     * @return What the fighter is doing.
     */
    public Pose getPose()
    {
        return pose;
    }

    /**
     * Returns the time in the pose.
     *
     * @return The time, in seconds.
     */
    public double getPoseTime()
    {
        return poseTime;
    }

    /**
     * Returns the side faced.
     *
     * @return The side.
     */
    public Facing getFacing()
    {
        return facing;
    }
}
