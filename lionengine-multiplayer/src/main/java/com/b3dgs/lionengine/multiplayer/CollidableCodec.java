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
 * The standard codec of {@link Collidable}: the shape kind, a boolean ({@code true} for a circle), then the radius of a
 * circle or the size of a box, then the offset, all exact {@code double} values, the layer and the mask, two
 * {@code int} values, then the trigger and the swept flags: 43 bytes for a box, 35 for a circle, not interpolated
 * (REQ-MP-013, REQ-STD-014, REQ-STD-015, ADR-0130, ADR-0210). A size or a radius negative or not finite, a radius
 * whose double is not finite, an offset not finite, or a flag byte other than {@code 0} and {@code 1}, is refused.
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
        writer.writeBoolean(trait.isCircle());
        if (trait.isCircle())
        {
            writer.writeDouble(trait.getRadius());
        }
        else
        {
            writer.writeDouble(trait.getWidth());
            writer.writeDouble(trait.getHeight());
        }
        writer.writeDouble(trait.getOffsetX());
        writer.writeDouble(trait.getOffsetY());
        writer.writeInt(trait.getLayer());
        writer.writeInt(trait.getMask());
        writer.writeBoolean(trait.isTrigger());
        writer.writeBoolean(trait.isSwept());
    }

    @Override
    public void read(NetReader reader, Collidable trait)
    {
        final boolean circle = reader.readBoolean();
        final double width = reader.readDouble();
        final double height;
        if (circle)
        {
            height = width * 2.0;
        }
        else
        {
            height = reader.readDouble();
        }
        final double offsetX = reader.readDouble();
        final double offsetY = reader.readDouble();
        final int layer = reader.readInt();
        final int mask = reader.readInt();
        final boolean trigger = reader.readBoolean();
        final boolean swept = reader.readBoolean();
        final boolean size = StandardCodecs.isFinitePositive(width) && StandardCodecs.isFinitePositive(height);
        if (size && Double.isFinite(offsetX + offsetY))
        {
            setShape(trait, circle, width, height);
            trait.setOffset(offsetX, offsetY);
            trait.setLayer(layer);
            trait.setMask(mask);
            trait.setTrigger(trigger);
            trait.setSwept(swept);
        }
        else
        {
            reader.fail();
        }
    }

    /**
     * Sets the shape of a collidable.
     *
     * @param trait The collidable.
     * @param circle {@code true} for a circle.
     * @param first The radius of a circle, or the width of a box.
     * @param height The height of a box.
     */
    private static void setShape(Collidable trait, boolean circle, double first, double height)
    {
        if (circle)
        {
            trait.setRadius(first);
        }
        else
        {
            trait.setSize(first, height);
        }
    }
}
