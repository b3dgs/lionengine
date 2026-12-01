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
import com.b3dgs.lionengine.traits.Collidable;

/**
 * The standard codec of {@link Collidable}: the size and the offset, four exact {@code double} values, the layer and
 * the mask, two {@code int} values, then the trigger flag, 41 bytes, not interpolated (REQ-MP-013, ADR-0130). A size
 * negative or not finite, or an offset not finite, is refused.
 */
final class CollidableCodec implements TraitCodec<Collidable>
{
    /**
     * Creates the codec.
     */
    CollidableCodec()
    {
        super();
    }

    @Override
    public void write(Collidable trait, NetWriter writer)
    {
        writer.writeDouble(trait.getWidth());
        writer.writeDouble(trait.getHeight());
        writer.writeDouble(trait.getOffsetX());
        writer.writeDouble(trait.getOffsetY());
        writer.writeInt(trait.getLayer());
        writer.writeInt(trait.getMask());
        writer.writeBoolean(trait.isTrigger());
    }

    @Override
    public void read(NetReader reader, Collidable trait)
    {
        final double width = reader.readDouble();
        final double height = reader.readDouble();
        final double offsetX = reader.readDouble();
        final double offsetY = reader.readDouble();
        final int layer = reader.readInt();
        final int mask = reader.readInt();
        final boolean trigger = reader.readBoolean();
        final boolean size = StandardCodecs.isFinitePositive(width) && StandardCodecs.isFinitePositive(height);
        if (size && Double.isFinite(offsetX + offsetY))
        {
            trait.setSize(width, height);
            trait.setOffset(offsetX, offsetY);
            trait.setLayer(layer);
            trait.setMask(mask);
            trait.setTrigger(trigger);
        }
        else
        {
            reader.fail();
        }
    }
}
