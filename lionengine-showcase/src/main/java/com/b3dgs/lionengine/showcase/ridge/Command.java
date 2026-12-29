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

import java.nio.ByteBuffer;

/**
 * What the seat that plays asks in a step, filled again before each one. The charge is the state of a button, held or
 * not; the shot leaves when it is released. {@link #shoot(double, double)} shoots at once instead.
 *
 * <p>
 * A command travels as bytes, in the file of a replay and between the machines of a match over the network:
 * {@link #write(byte[])} gives them and {@link #join(byte[])} adds them to what is already asked.
 * </p>
 *
 * @since 11.0.0
 */
public final class Command
{
    /** The most bytes a command takes. */
    public static final int MAX_BYTES = 2 + 2 * Double.BYTES;
    /** The bits of the drive, plus one, and of the turn, plus one, above it. */
    private static final int WAY_BITS = 2;
    /** The mask of a way. */
    private static final int WAY_MASK = (1 << WAY_BITS) - 1;
    /** The flag of the charge. */
    private static final int CHARGE_FLAG = 1 << 2 * WAY_BITS;
    /** The flag of an angle, which follows. */
    private static final int AIMED_FLAG = CHARGE_FLAG << 1;
    /** The flag of a crop, which follows. */
    private static final int CHOSEN_FLAG = AIMED_FLAG << 1;
    /** The flag of a shot, whose power follows. */
    private static final int SHOT_FLAG = CHOSEN_FLAG << 1;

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
     * Tells whether the command asks nothing, as after {@link #clear()}: such a command needs not travel.
     *
     * @return {@code true} if it asks nothing.
     */
    public boolean isIdle()
    {
        final boolean held = drive != 0 || turn != 0 || charge;
        return !held && !aimed && !isMomentary();
    }

    /**
     * Tells whether the command asks what is said once, a crop or a shot, and not what is held: lost, it would not be
     * said again.
     *
     * @return {@code true} if it does.
     */
    public boolean isMomentary()
    {
        return shot || crop != null;
    }

    /**
     * Writes the command.
     *
     * @param target Where to write it, {@link #MAX_BYTES} long at least.
     * @return The number of bytes written, from the first one.
     */
    public int write(byte[] target)
    {
        final ByteBuffer buffer = ByteBuffer.wrap(target);
        int flags = drive + 1 | turn + 1 << WAY_BITS;
        flags |= charge ? CHARGE_FLAG : 0;
        flags |= aimed ? AIMED_FLAG : 0;
        flags |= crop == null ? 0 : CHOSEN_FLAG;
        flags |= shot ? SHOT_FLAG : 0;
        buffer.put((byte) flags);
        if (aimed)
        {
            buffer.putDouble(angle);
        }
        if (crop != null)
        {
            buffer.put((byte) crop.ordinal());
        }
        if (shot)
        {
            buffer.putDouble(power);
        }
        return buffer.position();
    }

    /**
     * Adds a command written: what is held is replaced, a crop and a shot stay asked until {@link #clear()}. Bytes that
     * are not the ones of a command, which another machine may send, change nothing, the same way everywhere.
     *
     * @param source The bytes {@link #write(byte[])} gave.
     * @return {@code true} if they were added, {@code false} if they are not the ones of a command.
     */
    public boolean join(byte[] source)
    {
        if (source.length == 0 || source.length != getLength(source[0]))
        {
            return false;
        }
        final ByteBuffer buffer = ByteBuffer.wrap(source);
        final int flags = buffer.get();
        final double newAngle = (flags & AIMED_FLAG) == 0 ? angle : buffer.getDouble();
        final int rank = (flags & CHOSEN_FLAG) == 0 ? 0 : buffer.get();
        final double newPower = (flags & SHOT_FLAG) == 0 ? power : buffer.getDouble();
        final boolean valid = isValid(flags, rank) && Double.isFinite(newAngle) && Double.isFinite(newPower);
        if (valid)
        {
            drive = (flags & WAY_MASK) - 1;
            turn = (flags >> WAY_BITS & WAY_MASK) - 1;
            charge = (flags & CHARGE_FLAG) != 0;
            aimed |= (flags & AIMED_FLAG) != 0;
            angle = newAngle;
            crop = (flags & CHOSEN_FLAG) == 0 ? crop : Crop.get(rank);
            shot |= (flags & SHOT_FLAG) != 0;
            power = newPower;
        }
        return valid;
    }

    /**
     * Returns the length of a command written.
     *
     * @param flags Its flags.
     * @return The number of bytes, the flags included.
     */
    private static int getLength(int flags)
    {
        int length = 1;
        length += (flags & AIMED_FLAG) == 0 ? 0 : Double.BYTES;
        length += (flags & CHOSEN_FLAG) == 0 ? 0 : 1;
        length += (flags & SHOT_FLAG) == 0 ? 0 : Double.BYTES;
        return length;
    }

    /**
     * Tells whether the ways and the crop of a command written exist.
     *
     * @param flags The flags.
     * @param rank The rank of the crop.
     * @return {@code true} if they do.
     */
    private static boolean isValid(int flags, int rank)
    {
        final boolean ways = (flags & WAY_MASK) != WAY_MASK && (flags >> WAY_BITS & WAY_MASK) != WAY_MASK;
        return ways && rank >= 0 && rank < Crop.COUNT;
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
