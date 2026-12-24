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
package com.b3dgs.lionengine.showcase.fell;

/**
 * What a soldier is asked to do in a step: by a player through the application, or by a {@link Cpu}. One instance per
 * side is filled again at each step.
 *
 * <p>
 * An attack or a hop is asked for in the step its key goes down; it is kept for {@value Tuning#BUFFER_TIME} s while the
 * soldier is busy, so a key pressed a little early is not lost. The guard and the walk are asked for as long as their
 * keys are held.
 * </p>
 *
 * @since 11.0.0
 */
public final class Intent
{
    /** Walk asked for. */
    private double walk;
    /** Zone aimed at. */
    private Zone aim = Zone.MID;
    /** {@code true} if an attack is asked for. */
    private boolean attack;
    /** {@code true} if a guard is asked for. */
    private boolean block;
    /** {@code true} if a hop is asked for. */
    private boolean jump;

    /**
     * Creates an intent that asks for nothing.
     */
    public Intent()
    {
        super();
    }

    /**
     * Asks for nothing: no walk, no attack, no guard, no hop, the aim at {@link Zone#MID}.
     */
    public void clear()
    {
        walk = 0.0;
        aim = Zone.MID;
        attack = false;
        block = false;
        jump = false;
    }

    /**
     * Sets the walk asked for.
     *
     * @param value The walk, from {@code -1} to the left to {@code 1} to the right, cut to that range; an analog stick
     *            walks slower halfway.
     */
    public void setWalk(double value)
    {
        walk = Math.clamp(value, -1.0, 1.0);
    }

    /**
     * Sets the zone aimed at, of the attack as of the guard.
     *
     * @param value {@link Zone#HIGH} with up held, {@link Zone#LOW} with down held, {@link Zone#MID} otherwise.
     */
    public void setAim(Zone value)
    {
        aim = value;
    }

    /**
     * Sets whether an attack is asked for.
     *
     * @param value {@code true} in the step the attack key goes down.
     */
    public void setAttack(boolean value)
    {
        attack = value;
    }

    /**
     * Sets whether a guard is asked for.
     *
     * @param value {@code true} while the block key is held.
     */
    public void setBlock(boolean value)
    {
        block = value;
    }

    /**
     * Sets whether a hop is asked for.
     *
     * @param value {@code true} in the step the jump key goes down.
     */
    public void setJump(boolean value)
    {
        jump = value;
    }

    /**
     * Returns the walk asked for.
     *
     * @return The walk, in {@code [-1, 1]}, negative to the left.
     */
    public double getWalk()
    {
        return walk;
    }

    /**
     * Returns the zone aimed at.
     *
     * @return The zone.
     */
    public Zone getAim()
    {
        return aim;
    }

    /**
     * Tells whether an attack is asked for.
     *
     * @return {@code true} for an attack.
     */
    public boolean isAttack()
    {
        return attack;
    }

    /**
     * Tells whether a guard is asked for.
     *
     * @return {@code true} for a guard.
     */
    public boolean isBlock()
    {
        return block;
    }

    /**
     * Tells whether a hop is asked for.
     *
     * @return {@code true} for a hop.
     */
    public boolean isJump()
    {
        return jump;
    }
}
