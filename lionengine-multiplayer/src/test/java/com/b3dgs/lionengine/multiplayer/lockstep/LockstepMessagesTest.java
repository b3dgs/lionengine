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
package com.b3dgs.lionengine.multiplayer.lockstep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test the messages of the lockstep, the invalid ones above all: they come from the network (REQ-MP-016, ADR-0562).
 */
final class LockstepMessagesTest
{
    /** Size of the frame of the test: a byte of states, two of a value. */
    private static final int FRAME = 3;

    /**
     * Writes integers as the messages do.
     *
     * @param values The values, each on one byte.
     * @return The reader of the bytes.
     */
    private static NetReader bytes(int... values)
    {
        final NetWriter writer = new NetWriter(values.length);
        for (final int value : values)
        {
            writer.writeByte((byte) value);
        }
        return reader(writer);
    }

    /**
     * Reads what was written.
     *
     * @param writer The writer.
     * @return The reader.
     */
    private static NetReader reader(NetWriter writer)
    {
        final NetReader reader = new NetReader(Math.max(1, writer.getSize()));
        reader.load(writer);
        return reader;
    }

    /**
     * Checks that a message is refused.
     *
     * @param codec The codec.
     * @param reader The message.
     */
    private static void assertRefused(MessageCodec<?> codec, NetReader reader)
    {
        codec.read(reader);
        assertTrue(reader.hasFailed());
    }

    /**
     * The steps of a player come back from the message of a client, those it has already apart.
     */
    @Test
    void testClient()
    {
        final StepRing ring = new StepRing(FRAME + LockstepConfig.STEP_COMMAND_BYTES);
        final StepRing[] slot =
        {
            ring
        };
        ring.setIdle(4, FRAME);
        ring.set(5, new byte[]
        {
            1, 0, 9, 2, 7, 8
        }, 0, 6);
        final ClientMessage message = new ClientMessage(LockstepRig.ACTIONS);
        message.set(3, 4, 2, -5L);
        message.getSteps().clear(4);
        assertTrue(message.getSteps().add(slot));
        assertTrue(message.getSteps().add(slot));
        final ClientCodec codec = new ClientCodec(LockstepRig.ACTIONS);
        final NetWriter writer = new NetWriter(100);
        codec.write(writer, message);
        final NetReader reader = reader(writer);
        final ClientMessage read = codec.read(reader);

        assertFalse(reader.hasFailed());
        assertEquals(3, read.getMatch());
        assertEquals(4, read.getWanted());
        assertEquals(2, read.getHashStep());
        assertEquals(-5L, read.getHash());
        assertEquals(6, read.getSteps().getEnd());
        final StepRing target = new StepRing(FRAME + LockstepConfig.STEP_COMMAND_BYTES);
        final StepRing[] slots =
        {
            target
        };
        assertEquals(6, read.getSteps().copyTo(5, slots));
        assertEquals(StepRing.GONE, target.getSize(4));
        assertEquals(6, target.getSize(5));
        assertEquals(3, read.getSteps().copyTo(3, slots));
    }

    /**
     * The messages of a client that are cut, too long or inconsistent are refused.
     */
    @Test
    void testClientRefused()
    {
        final ClientCodec codec = new ClientCodec(LockstepRig.ACTIONS);
        // Match, step wanted, step of the hash, hash, then first step, steps, players, sizes, bytes.
        assertFalse(isRefused(codec, 1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 1, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0));
        assertRefused(codec, bytes(1, 4, 5, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 1, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 34, 1, FRAME + 1, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 0, FRAME + 1, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 65, FRAME + 1, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 2, FRAME + 1, 0, 1, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME, 1, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 1, 1, 0, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 1, 0xFF, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 2, 1, 0, 0, 0));
        assertRefused(codec, bytes(1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, FRAME + 2, 1, 0, 0, 4));
    }

    /**
     * Tells whether a message is refused.
     *
     * @param codec The codec.
     * @param values The bytes.
     * @return {@code true} if refused.
     */
    private static boolean isRefused(MessageCodec<?> codec, int... values)
    {
        final NetReader reader = bytes(values);
        codec.read(reader);
        return reader.hasFailed();
    }

    /**
     * The start of a match comes back, and invalid ones are refused.
     */
    @Test
    void testMatch()
    {
        final MatchCodec codec = new MatchCodec();
        final LockstepMatch match = new LockstepMatch(2, -9L, "map", List.of(Integer.valueOf(1), Integer.valueOf(300)));
        final NetWriter writer = new NetWriter(100);
        codec.write(writer, match);
        assertEquals(match, codec.read(reader(writer)));
        assertRefused(codec, bytes(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1));
        assertRefused(codec, bytes(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        assertRefused(codec, bytes(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 65, 1));
        assertRefused(codec, bytes(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 1));
    }

    /**
     * The codecs of the same actions are equal, so that the two sides of a program find their types.
     */
    @Test
    void testEquality()
    {
        final LockstepConfig config = new LockstepConfig(LockstepRig.ACTIONS);
        final LockstepConfig same = new LockstepConfig(LockstepRig.ACTIONS);
        final LockstepConfig other = new LockstepConfig(List.of());
        assertEquals(config.getMatchType(), same.getMatchType());
        assertEquals(config.getClientType(), same.getClientType());
        assertEquals(config.getClientType().hashCode(), same.getClientType().hashCode());
        assertEquals(config.getServerType(), same.getServerType());
        assertEquals(config.getServerType().hashCode(), same.getServerType().hashCode());
        assertNotEquals(config.getClientType(), other.getClientType());
        assertNotEquals(config.getServerType(), other.getServerType());
        assertEquals(new MatchCodec().hashCode(), new MatchCodec().hashCode());
    }
}
