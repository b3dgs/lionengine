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
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The standard codec of {@link Transformable}: the position, the previous position and the size, six exact
 * {@code double} values (48 bytes); the position and the previous position are interpolated linearly, the size keeps
 * the older value (REQ-MP-013, ADR-0130). A value that is not finite, or a negative size, is refused.
 */
final class TransformableCodec implements TraitCodec<Transformable>
{
    /**
     * Creates the codec.
     */
    TransformableCodec()
    {
        super();
    }

    @Override
    public void write(Transformable trait, NetWriter writer)
    {
        writer.writeDouble(trait.getX());
        writer.writeDouble(trait.getY());
        writer.writeDouble(trait.getPreviousX());
        writer.writeDouble(trait.getPreviousY());
        writer.writeDouble(trait.getWidth());
        writer.writeDouble(trait.getHeight());
    }

    @Override
    public void read(NetReader reader, Transformable trait)
    {
        final double x = reader.readDouble();
        final double y = reader.readDouble();
        final double previousX = reader.readDouble();
        final double previousY = reader.readDouble();
        final double width = reader.readDouble();
        final double height = reader.readDouble();
        final boolean positions = Double.isFinite(x + y + previousX + previousY);
        final boolean size = StandardCodecs.isFiniteNotNegative(width) && StandardCodecs.isFiniteNotNegative(height);
        if (positions && size)
        {
            trait.setPosition(x, y);
            trait.setPreviousPosition(previousX, previousY);
            trait.setSize(width, height);
        }
        else
        {
            reader.fail();
        }
    }

    @Override
    public boolean interpolate(Transformable from, Transformable to, double ratio, Transformable out)
    {
        out.setPosition(StandardCodecs.lerp(from.getX(), to.getX(), ratio),
                        StandardCodecs.lerp(from.getY(), to.getY(), ratio));
        out.setPreviousPosition(StandardCodecs.lerp(from.getPreviousX(), to.getPreviousX(), ratio),
                                StandardCodecs.lerp(from.getPreviousY(), to.getPreviousY(), ratio));
        return true;
    }
}
