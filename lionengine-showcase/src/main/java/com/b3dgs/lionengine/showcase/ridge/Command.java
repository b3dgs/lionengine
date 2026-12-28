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
 * What the seat that plays asks in a step, filled again before each one. The charge is the state of a button, held or
 * not; the shot leaves when it is released. {@link #shoot(double, double)} shoots at once instead.
 *
 * @since 11.0.0
 */
public final class Command
{
    /** The drive. */
    private int drive;
    /** The turn of the barrel. */
    private int turn;
    /** The angle asked. */
    private double angle;
    /** Tells whether an angle is asked. */
    private boolean aimed;
    /** The crop asked, {@code null} for none. */
    private Crop crop;
    /** Tells whether the charge is held. */
    private boolean charge;
    /** The power of the shot asked. */
    private double power;
    /** Tells whether a shot is asked. */
    private boolean shot;

    /**
     * Creates the command, asking nothing.
     */
    public Command()
    {
        super();
    }

    /**
     * Asks nothing.
     */
    public void clear()
    {
        drive = 0;
        turn = 0;
        aimed = false;
        crop = null;
        charge = false;
        shot = false;
    }

    /**
     * Asks the cart to drive.
     *
     * @param newDrive {@code -1} to the left, {@code 1} to the right, {@code 0} to stay.
     */
    public void setDrive(int newDrive)
    {
        drive = newDrive;
    }

    /**
     * Asks the barrel to turn.
     *
     * @param newTurn {@code 1} counter-clockwise, {@code -1} clockwise, {@code 0} to stay.
     */
    public void setTurn(int newTurn)
    {
        turn = newTurn;
    }

    /**
     * Asks the barrel for an angle.
     *
     * @param newAngle The angle, in degrees counter-clockwise from the right, brought into the range of a barrel.
     */
    public void setAngle(double newAngle)
    {
        angle = newAngle;
        aimed = true;
    }

    /**
     * Chooses a crop.
     *
     * @param newCrop The crop, {@code null} to keep the one chosen.
     */
    public void setCrop(Crop newCrop)
    {
        crop = newCrop;
    }

    /**
     * Holds the charge or not.
     *
     * @param held {@code true} while it is held.
     */
    public void setCharge(boolean held)
    {
        charge = held;
    }

    /**
     * Shoots at once.
     *
     * @param newAngle The angle, in degrees counter-clockwise from the right, brought into the range of a barrel.
     * @param newPower The power, brought into {@code [0.1, 1]}.
     */
    public void shoot(double newAngle, double newPower)
    {
        setAngle(newAngle);
        power = newPower;
        shot = true;
    }

    /**
     * Returns the drive asked.
     *
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    int getDrive()
    {
        return drive;
    }

    /**
     * Returns the turn asked.
     *
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    int getTurn()
    {
        return turn;
    }

    /**
     * Tells whether an angle is asked.
     *
     * @return {@code true} to read {@link #getAngle()}.
     */
    boolean isAimed()
    {
        return aimed;
    }

    /**
     * Returns the angle asked.
     *
     * @return The angle, in degrees.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Returns the crop asked.
     *
     * @return The crop, {@code null} for none.
     */
    Crop getCrop()
    {
        return crop;
    }

    /**
     * Tells whether the charge is held.
     *
     * @return {@code true} while it is held.
     */
    boolean isCharge()
    {
        return charge;
    }

    /**
     * Tells whether a shot is asked at once.
     *
     * @return {@code true} to read {@link #getPower()}.
     */
    boolean isShot()
    {
        return shot;
    }

    /**
     * Returns the power of the shot asked.
     *
     * @return The power.
     */
    double getPower()
    {
        return power;
    }
}
