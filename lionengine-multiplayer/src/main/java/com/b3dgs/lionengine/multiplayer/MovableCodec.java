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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Movable;

/**
 * The standard codec of {@link Movable}: the velocity and the maximum speed, three exact {@code double} values (24
 * bytes), not interpolated (REQ-MP-013, ADR-0130). A velocity that is not finite, or a maximum speed negative or not a
 * number, is refused; an infinite maximum speed (no limit) is carried.
 */
final class MovableCodec implements TraitCodec<Movable>
{
    /**
     * Creates the codec.
     */
    MovableCodec()
    {
        super();
    }

    @Override
    public void write(Movable trait, NetWriter writer)
    {
        writer.writeDouble(trait.getVelocityX());
        writer.writeDouble(trait.getVelocityY());
        writer.writeDouble(trait.getMaxSpeed());
    }

    @Override
    public void read(NetReader reader, Movable trait)
    {
        final double velocityX = reader.readDouble();
        final double velocityY = reader.readDouble();
        final double maxSpeed = reader.readDouble();
        if (Double.isFinite(velocityX + velocityY) && StandardCodecs.isNotNegative(maxSpeed))
        {
            trait.setVelocity(velocityX, velocityY);
            trait.setMaxSpeed(maxSpeed);
        }
        else
        {
            reader.fail();
        }
    }
}
