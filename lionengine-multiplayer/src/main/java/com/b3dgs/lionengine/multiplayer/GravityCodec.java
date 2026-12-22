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
import com.b3dgs.lionengine.traits.Gravity;

/**
 * The standard codec of {@link Gravity}: the acceleration and the terminal velocity, two exact {@code double} values
 * (16 bytes), not interpolated (REQ-MP-013, ADR-0130). An acceleration that is not finite, or a terminal velocity
 * negative or not a number, is refused; an infinite terminal velocity (no limit) is carried.
 */
final class GravityCodec implements TraitCodec<Gravity>
{
    /**
     * Creates the codec.
     */
    GravityCodec()
    {
        super();
    }

    @Override
    public void write(Gravity trait, NetWriter writer)
    {
        writer.writeDouble(trait.getAcceleration());
        writer.writeDouble(trait.getTerminalVelocity());
    }

    @Override
    public void read(NetReader reader, Gravity trait)
    {
        final double acceleration = reader.readDouble();
        final double terminal = reader.readDouble();
        if (Double.isFinite(acceleration) && StandardCodecs.isNotNegative(terminal))
        {
            trait.setAcceleration(acceleration);
            trait.setTerminalVelocity(terminal);
        }
        else
        {
            reader.fail();
        }
    }
}
