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
import com.b3dgs.lionengine.traits.Jumpable;

/**
 * The standard codec of {@link Jumpable}: the impulse, the coyote time, the jump buffer and the cut factor, four exact
 * {@code double} values, then one byte of flags (bit 0 variable height, bit 1 grounded, bit 2 jump held), 33 bytes,
 * not interpolated (REQ-MP-013, ADR-0130). The jump state the system counts down is not replicated (no public setter).
 * A value its setter refuses, or a flag byte with another bit set, is refused.
 */
final class JumpableCodec implements TraitCodec<Jumpable>
{
    /** Flag of the variable height. */
    private static final int VARIABLE_HEIGHT = 1;
    /** Flag of the grounded state. */
    private static final int GROUNDED = 1 << 1;
    /** Flag of the jump held. */
    private static final int JUMP_HELD = 1 << 2;
    /** Every flag. */
    private static final int FLAGS = VARIABLE_HEIGHT | GROUNDED | JUMP_HELD;

    /**
     * Returns a flag if a condition holds.
     *
     * @param condition The condition.
     * @param flag The flag.
     * @return The flag, or {@code 0}.
     */
    private static int flag(boolean condition, int flag)
    {
        int value = 0;
        if (condition)
        {
            value = flag;
        }
        return value;
    }

    /**
     * Tells whether the settings read are accepted by the setters.
     *
     * @param impulse The impulse.
     * @param coyote The coyote time.
     * @param buffer The jump buffer.
     * @param cut The cut factor.
     * @return {@code true} if valid.
     */
    private static boolean isValid(double impulse, double coyote, double buffer, double cut)
    {
        final boolean times = StandardCodecs.isFiniteNotNegative(coyote) && StandardCodecs.isFiniteNotNegative(buffer);
        return StandardCodecs.isFiniteNotNegative(impulse) && times && cut >= 0.0 && cut <= 1.0;
    }

    /**
     * Creates the codec.
     */
    JumpableCodec()
    {
        super();
    }

    @Override
    public void write(Jumpable trait, NetWriter writer)
    {
        writer.writeDouble(trait.getImpulse());
        writer.writeDouble(trait.getCoyoteTime());
        writer.writeDouble(trait.getJumpBuffer());
        writer.writeDouble(trait.getCutFactor());
        final int flags = flag(trait.isVariableHeight(), VARIABLE_HEIGHT)
                          | flag(trait.isGrounded(), GROUNDED)
                          | flag(trait.isJumpHeld(), JUMP_HELD);
        writer.writeByte((byte) flags);
    }

    @Override
    public void read(NetReader reader, Jumpable trait)
    {
        final double impulse = reader.readDouble();
        final double coyote = reader.readDouble();
        final double buffer = reader.readDouble();
        final double cut = reader.readDouble();
        final int flags = reader.readByte();
        if (isValid(impulse, coyote, buffer, cut) && (flags & ~FLAGS) == 0)
        {
            trait.setImpulse(impulse);
            trait.setCoyoteTime(coyote);
            trait.setJumpBuffer(buffer);
            trait.setCutFactor(cut);
            trait.setVariableHeight((flags & VARIABLE_HEIGHT) != 0);
            trait.setGrounded((flags & GROUNDED) != 0);
            trait.setJumpHeld((flags & JUMP_HELD) != 0);
        }
        else
        {
            reader.fail();
        }
    }
}
