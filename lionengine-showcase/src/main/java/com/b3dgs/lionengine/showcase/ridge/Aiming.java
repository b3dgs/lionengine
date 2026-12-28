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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * Applies the commands to the cart that plays: its barrel, its crop, and the charge of its shot. A charge held since
 * before the turn does not count until it is released once.
 */
final class Aiming
{
    /** The crop chosen by each crew, kept from a turn to the next. */
    private final Crop[] chosen = new Crop[Tuning.CREWS];
    /** The power being charged. */
    private double power;
    /** Tells whether a shot is being charged. */
    private boolean charging;
    /** Tells whether the charge was released since the start of the turn. */
    private boolean ready;

    /**
     * Creates the aiming.
     */
    Aiming()
    {
        super();

        reset();
    }

    /**
     * Forgets the crops chosen.
     */
    void reset()
    {
        for (int i = 0; i < chosen.length; i++)
        {
            chosen[i] = Crop.APPLE;
        }
        stop();
    }

    /**
     * Forgets the charge.
     */
    void stop()
    {
        power = 0.0;
        charging = false;
        ready = false;
    }

    /**
     * Prepares a turn: the crop chosen the last time is kept if one is left.
     *
     * @param crew The crew that plays.
     * @param pouch Its crops.
     */
    void start(int crew, Pouch pouch)
    {
        stop();
        if (!pouch.has(chosen[crew]))
        {
            chosen[crew] = Crop.APPLE;
        }
    }

    /**
     * Waits for the release of a charge held before the turn.
     *
     * @param command The command.
     */
    void watch(Command command)
    {
        ready = !command.isCharge();
    }

    /**
     * Applies a command.
     *
     * @param command The command.
     * @param cart The cart that plays.
     * @param pouch The crops of its crew.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if the shot leaves in this step, at the power of {@link #getPower()}.
     */
    boolean update(Command command, Cart cart, Pouch pouch, double stepSeconds)
    {
        final Crop asked = command.getCrop();
        if (asked != null && !charging && pouch.has(asked))
        {
            chosen[cart.getCrew()] = asked;
        }
        if (command.isAimed())
        {
            cart.setAngle(command.getAngle());
        }
        else if (command.getTurn() != 0)
        {
            cart.setAngle(cart.getAngle() + command.getTurn() * Tuning.TURN_SPEED * stepSeconds);
        }
        final boolean leaves;
        if (command.isShot())
        {
            power = Math.clamp(command.getPower(), Tuning.POWER_LEAST, 1.0);
            leaves = true;
        }
        else
        {
            leaves = charge(command.isCharge(), stepSeconds);
        }
        return leaves;
    }

    /**
     * Charges the shot while the charge is held.
     *
     * @param held {@code true} while it is held.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} once released, or at the full power.
     */
    private boolean charge(boolean held, double stepSeconds)
    {
        boolean leaves = false;
        if (charging)
        {
            if (held)
            {
                final double rise = (1.0 - Tuning.POWER_LEAST) / Tuning.CHARGE_TIME * stepSeconds;
                power = Math.min(1.0, power + rise);
            }
            leaves = !held || power >= 1.0;
        }
        else if (held && ready)
        {
            charging = true;
            power = Tuning.POWER_LEAST;
        }
        ready |= !held;
        return leaves;
    }

    /**
     * Returns the crop chosen by a crew.
     *
     * @param crew The crew.
     * @return The crop.
     */
    Crop getCrop(int crew)
    {
        return chosen[crew];
    }

    /**
     * Returns the power of the shot.
     *
     * @return The power charged, {@code 0} without charge.
     */
    double getPower()
    {
        return power;
    }

    /**
     * Tells whether a shot is being charged.
     *
     * @return {@code true} while the charge is held.
     */
    boolean isCharging()
    {
        return charging;
    }
}
