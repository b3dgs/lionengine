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
import com.b3dgs.lionengine.traits.Lifetime;

/**
 * The standard codec of {@link Lifetime}: the remaining duration, one exact {@code double} (8 bytes), not interpolated
 * (REQ-MP-013, ADR-0130). A duration negative or not a number is refused; an infinite duration (never expires) is
 * carried.
 */
final class LifetimeCodec implements TraitCodec<Lifetime>
{
    /**
     * Creates the codec.
     */
    LifetimeCodec()
    {
        super();
    }

    @Override
    public void write(Lifetime trait, NetWriter writer)
    {
        writer.writeDouble(trait.getDuration());
    }

    @Override
    public void read(NetReader reader, Lifetime trait)
    {
        final double duration = reader.readDouble();
        if (StandardCodecs.isNotNegative(duration))
        {
            trait.setDuration(duration);
        }
        else
        {
            reader.fail();
        }
    }
}
