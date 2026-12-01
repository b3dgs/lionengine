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

import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Jumpable;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link Jumpable} (REQ-MP-013, ADR-0130).
 */
final class JumpableCodecTest extends TraitCodecContract<Jumpable>
{
    /** Invalid encodings: impulse, coyote time, jump buffer, cut factor. */
    private static final double[][] INVALID =
    {
        {-1.0, 0.1, 0.1, 0.5},
        {Double.POSITIVE_INFINITY, 0.1, 0.1, 0.5},
        {5.0, Double.NaN, 0.1, 0.5},
        {5.0, 0.1, -0.1, 0.5},
        {5.0, 0.1, 0.1, 1.5},
        {5.0, 0.1, 0.1, Double.NaN}
    };
    /** Valid settings, for the invalid flag bytes. */
    private static final double[] VALID =
    {
        5.0, 0.1, 0.1, 0.5
    };
    /** Flag bytes: valid ones for the invalid settings, then invalid ones. */
    private static final byte[] FLAGS =
    {
        0, 0, 0, 0, 0, 0, 0x08, (byte) 0x80
    };

    @Override
    protected ReplicatedTrait<Jumpable> getTrait()
    {
        return StandardCodecs.JUMPABLE;
    }

    @Override
    protected int getSampleCount()
    {
        return 3;
    }

    @Override
    protected void setSample(Jumpable trait, int index)
    {
        trait.setImpulse(5.0 + index);
        trait.setCoyoteTime(0.05 * (index + 1));
        trait.setJumpBuffer(0.2 - 0.05 * index);
        trait.setCutFactor(0.25 * index + 0.1);
        trait.setVariableHeight(index != 1);
        trait.setGrounded(index != 2);
        trait.setJumpHeld(index == 1);
    }

    @Override
    protected void setMoved(Jumpable from, Jumpable to)
    {
        to.setImpulse(from.getImpulse());
    }

    @Override
    protected int getInvalidCount()
    {
        return FLAGS.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        final double[] values;
        if (index < INVALID.length)
        {
            values = INVALID[index];
        }
        else
        {
            values = VALID;
        }
        for (final double value : values)
        {
            writer.writeDouble(value);
        }
        writer.writeByte(FLAGS[index]);
    }
}
