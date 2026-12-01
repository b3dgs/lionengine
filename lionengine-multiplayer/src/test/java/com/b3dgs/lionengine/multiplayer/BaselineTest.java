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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test the selection of the baselines: the captures kept by the server, the acknowledgements a player's baseline takes
 * or ignores, the fallback to a complete snapshot, the snapshots a client keeps, the acknowledgement codec and the
 * header of a delta (REQ-MP-006, ADR-0115).
 */
final class BaselineTest
{
    /** The snapshot interval of the tests. */
    private static final int INTERVAL = 3;

    /**
     * Fills a history with captures of the first snapshot ticks.
     *
     * @param history The history.
     * @param snapshots The number of snapshots.
     */
    private static void fill(SnapshotHistory history, int snapshots)
    {
        for (int i = 0; i < snapshots; i++)
        {
            history.start(i * INTERVAL);
        }
    }

    /**
     * The history keeps the captures of the last 64 snapshot ticks, each in the slot of its snapshot number.
     */
    @Test
    void testHistory()
    {
        final SnapshotHistory history = new SnapshotHistory(INTERVAL);
        assertNull(history.find(0));
        fill(history, SnapshotHistory.SIZE);

        assertEquals(0, history.find(0).getTick());
        assertEquals(63 * INTERVAL, history.find(63 * INTERVAL).getTick());
        assertNull(history.find(1));
        assertNull(history.find(-INTERVAL));
        assertNull(history.find(64 * INTERVAL));
        assertEquals(0, history.slotOf(64 * INTERVAL));

        final Capture replaced = history.find(0);
        assertSame(replaced, history.start(64 * INTERVAL));
        assertNull(history.find(0));
        assertSame(replaced, history.find(64 * INTERVAL));
    }

    /**
     * A baseline moves forward only to a tick kept and sent to the player; an older tick, a tick not sent, a tick not
     * kept or not a snapshot tick is ignored; a reset forgets it.
     */
    @Test
    void testAcknowledge()
    {
        final SnapshotHistory history = new SnapshotHistory(INTERVAL);
        fill(history, 10);
        final PlayerBaseline player = new PlayerBaseline(4);
        player.setSent(history.slotOf(3), 3);
        player.setSent(history.slotOf(9), 9);
        player.setSent(history.slotOf(12), PlayerBaseline.NONE);

        assertEquals(PlayerBaseline.NONE, player.getBaseline());
        player.acknowledge(6, history);
        assertEquals(PlayerBaseline.NONE, player.getBaseline());
        player.acknowledge(9, history);
        assertEquals(9, player.getBaseline());
        player.acknowledge(3, history);
        assertEquals(9, player.getBaseline());
        player.acknowledge(12, history);
        assertEquals(9, player.getBaseline());
        player.acknowledge(10, history);
        assertEquals(9, player.getBaseline());
        player.acknowledge(300, history);
        assertEquals(9, player.getBaseline());
        player.acknowledge(PlayerBaseline.NONE, history);
        assertEquals(PlayerBaseline.NONE, player.getBaseline());
        player.acknowledge(3, history);
        assertEquals(3, player.getBaseline());
        assertEquals(4, player.getPlayerId());
    }

    /**
     * The baseline gives its capture while kept and older than the current tick; once replaced in the history, the
     * snapshot is complete and the baseline is forgotten.
     */
    @Test
    void testFallbackToComplete()
    {
        final SnapshotHistory history = new SnapshotHistory(INTERVAL);
        fill(history, 10);
        final PlayerBaseline player = new PlayerBaseline(1);
        player.setSent(history.slotOf(6), 6);
        player.acknowledge(6, history);

        assertSame(history.find(6), player.findBaseline(history, 27));
        assertNull(player.findBaseline(history, 6));
        assertEquals(PlayerBaseline.NONE, player.getBaseline());

        player.acknowledge(6, history);
        history.start((SnapshotHistory.SIZE + 2) * INTERVAL);
        assertNull(player.findBaseline(history, (SnapshotHistory.SIZE + 2) * INTERVAL));
        assertEquals(PlayerBaseline.NONE, player.getBaseline());
        assertNull(new PlayerBaseline(2).findBaseline(history, 27));
    }

    /**
     * A state given to another player forgets the ticks sent and the baseline; its relevance bits grow with the
     * captures and are cleared.
     */
    @Test
    void testResetAndRelevance()
    {
        final SnapshotHistory history = new SnapshotHistory(INTERVAL);
        fill(history, 4);
        final PlayerBaseline player = new PlayerBaseline(1);
        player.setSent(history.slotOf(3), 3);
        player.acknowledge(3, history);
        player.reset(5);

        assertEquals(5, player.getPlayerId());
        assertEquals(PlayerBaseline.NONE, player.getBaseline());
        player.acknowledge(3, history);
        assertEquals(PlayerBaseline.NONE, player.getBaseline());

        final long[] small = player.clearRelevance(0, 10);
        PlayerBaseline.set(small, 9);
        assertTrue(PlayerBaseline.isSet(small, 9));
        assertSame(small, player.clearRelevance(0, 64));
        assertFalse(PlayerBaseline.isSet(small, 9));
        final long[] large = player.clearRelevance(0, 130);
        assertNotSame(small, large);
        assertEquals(3, large.length);
        PlayerBaseline.set(large, 129);
        assertTrue(PlayerBaseline.isSet(player.getRelevance(0), 129));
        assertEquals(1, player.clearRelevance(1, 0).length);
    }

    /**
     * The client keeps the last 64 snapshots applied: by copy or by exchange of the messages, the oldest replaced.
     */
    @Test
    void testAppliedSnapshots()
    {
        final AppliedSnapshots applied = new AppliedSnapshots();
        final SnapshotMessage message = new SnapshotMessage();
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(0);
        message.appendVarInt(0);

        assertNull(applied.find(0));
        assertNull(applied.find(PlayerBaseline.NONE));
        applied.copy(0, message);
        assertNotSame(message, applied.find(0));
        assertEquals(message.getLength(), applied.find(0).getLength());
        final SnapshotMessage given = applied.swap(3, message);
        assertSame(message, applied.find(3));
        assertNotSame(message, given);
        for (int i = 2; i <= AppliedSnapshots.SIZE; i++)
        {
            applied.copy(i * INTERVAL, given);
        }
        assertNull(applied.find(0));
        assertSame(message, applied.find(3));
        final SnapshotMessage oldest = applied.find(6);
        assertSame(message, applied.swap((AppliedSnapshots.SIZE + 1) * INTERVAL, given));
        assertNull(applied.find(3));
        assertSame(oldest, applied.find(6));
    }

    /**
     * The snapshot codec writes the input lead after the acknowledgement of the input frames, {@code 0} for none and
     * its zigzag form plus one otherwise, reads every lead back, and fails a lead beyond the frame buffer (REQ-MP-010,
     * ADR-0125).
     */
    @Test
    void testSnapshotCodecLead()
    {
        final SnapshotCodec codec = new SnapshotCodec();
        final SnapshotMessage message = new SnapshotMessage(4);
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(3);
        message.appendVarInt(0);
        final NetReader reader = new NetReader(32);
        final int[] leads =
        {
            SnapshotMessage.NO_LEAD, 0, 1, -1, 2, SnapshotMessage.MAX_LEAD, -64, -65, -1_000_000, Integer.MIN_VALUE + 1
        };
        for (final int lead : leads)
        {
            message.setLead(lead);
            final NetWriter writer = new NetWriter(32);
            codec.write(writer, message);
            reader.load(writer);
            final SnapshotMessage read = codec.read(reader);
            assertFalse(reader.hasFailed());
            assertEquals(lead, read.getLead());
            assertEquals(3L, read.peekTick());
            assertEquals(1 + 1 + SnapshotMessage.sizeOfVarInt(SnapshotMessage.encodeLead(lead)) + 3, writer.getSize());
        }
        assertEquals(0, SnapshotMessage.encodeLead(SnapshotMessage.NO_LEAD));
        assertEquals(1, SnapshotMessage.encodeLead(0));
        assertEquals(2, SnapshotMessage.encodeLead(-1));
        assertEquals(3, SnapshotMessage.encodeLead(1));

        final NetWriter beyond = new NetWriter(16);
        beyond.writeVarInt(0);
        beyond.writeVarInt(0);
        beyond.writeVarInt(SnapshotMessage.encodeLead(SnapshotMessage.MAX_LEAD + 1));
        beyond.writeByte(SnapshotMessage.COMPLETE);
        reader.load(beyond);
        codec.read(reader);
        assertTrue(reader.hasFailed());

        final SnapshotMessage copy = new SnapshotMessage(1);
        message.setLead(-7);
        copy.copyFrom(message);
        assertEquals(-7, copy.getLead());
    }

    /**
     * The snapshot codec writes the world epoch first, reads it back, fails an epoch beyond an {@code int}, and a copy
     * keeps it (REQ-MP-015, ADR-0130).
     */
    @Test
    void testSnapshotCodecEpoch()
    {
        final SnapshotCodec codec = new SnapshotCodec();
        final SnapshotMessage message = new SnapshotMessage(4);
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(3);
        message.appendVarInt(0);
        final NetReader reader = new NetReader(32);
        final int[] epochs =
        {
            0, 1, 127, 128, Integer.MAX_VALUE
        };
        for (final int epoch : epochs)
        {
            message.setEpoch(epoch);
            final NetWriter writer = new NetWriter(32);
            codec.write(writer, message);
            reader.load(writer);
            assertEquals(epoch, reader.readVarInt());
            reader.load(writer);
            final SnapshotMessage read = codec.read(reader);
            assertFalse(reader.hasFailed());
            assertEquals(epoch, read.getEpoch());
            assertEquals(3L, read.peekTick());
            assertEquals(SnapshotMessage.sizeOfVarInt(epoch) + 1 + 1 + 3, writer.getSize());
        }

        final NetWriter beyond = new NetWriter(16);
        beyond.writeVarInt(-1);
        beyond.writeVarInt(0);
        beyond.writeVarInt(0);
        beyond.writeByte(SnapshotMessage.COMPLETE);
        reader.load(beyond);
        codec.read(reader);
        assertTrue(reader.hasFailed());

        final SnapshotMessage copy = new SnapshotMessage(1);
        message.setEpoch(9);
        copy.copyFrom(message);
        assertEquals(9, copy.getEpoch());
    }

    /**
     * The snapshot codec writes the acknowledgement of the input frames before the snapshot bytes, {@code 0} for none
     * and a tick plus one, reads them back, fails a value beyond an {@code int}, and every instance equals every other.
     */
    @Test
    void testSnapshotCodecFrameAck()
    {
        final SnapshotCodec codec = new SnapshotCodec();
        final SnapshotMessage message = new SnapshotMessage(4);
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(3);
        message.appendVarInt(0);
        final NetWriter writer = new NetWriter(32);
        codec.write(writer, message);
        message.setFrameAck(Integer.MAX_VALUE - 1);
        final NetWriter large = new NetWriter(32);
        codec.write(large, message);
        final NetReader reader = new NetReader(32);

        assertEquals(1 + 1 + 1 + 3, writer.getSize());
        assertEquals(1 + 5 + 1 + 3, large.getSize());
        reader.load(writer);
        final SnapshotMessage none = codec.read(reader);
        assertEquals(PlayerBaseline.NONE, none.getFrameAck());
        assertEquals(3, none.getLength());
        assertEquals(3L, none.peekTick());
        reader.load(large);
        assertEquals(Integer.MAX_VALUE - 1, codec.read(reader).getFrameAck());
        assertFalse(reader.hasFailed());
        assertEquals(1, SnapshotMessage.sizeOfVarInt(0));
        assertEquals(5, SnapshotMessage.sizeOfVarInt(Integer.MAX_VALUE));
        assertEquals(2, SnapshotMessage.sizeOfVarInt(128));

        final NetWriter beyond = new NetWriter(16);
        beyond.writeVarInt(0);
        beyond.writeVarInt(-1);
        reader.load(beyond);
        codec.read(reader);
        assertTrue(reader.hasFailed());

        final SnapshotMessage copy = new SnapshotMessage(1);
        copy.copyFrom(message);
        assertEquals(Integer.MAX_VALUE - 1, copy.getFrameAck());
        assertEquals(codec, new SnapshotCodec());
        assertEquals(codec.hashCode(), new SnapshotCodec().hashCode());
        final Object other = new InputCodec(new InputLayout(List.of()));
        assertNotEquals(codec, other);
    }

    /**
     * The header of a delta gives its tick and the tick of its baseline; a distance of {@code 0}, above the tick or
     * missing makes it invalid; a complete snapshot has no baseline.
     */
    @Test
    void testDeltaHeader()
    {
        final SnapshotMessage delta = DeltaTest.header(new SnapshotMessage(), 30, 3);
        DeltaTest.empty(delta);

        assertTrue(delta.isDelta());
        assertEquals(30L, delta.peekTick());
        assertEquals(27L, delta.peekBaselineTick());
        assertEquals(SnapshotMessage.INVALID, DeltaTest.header(new SnapshotMessage(), 30, 0).peekTick());
        assertEquals(SnapshotMessage.INVALID, DeltaTest.header(new SnapshotMessage(), 30, 31).peekBaselineTick());
        assertEquals(0L, DeltaTest.header(new SnapshotMessage(), 30, 30).peekBaselineTick());
        final SnapshotMessage cut = new SnapshotMessage();
        cut.appendByte(SnapshotMessage.DELTA);
        cut.appendVarInt(30);
        assertEquals(SnapshotMessage.INVALID, cut.peekTick());
        assertEquals(SnapshotMessage.INVALID, cut.peekBaselineTick());
        final SnapshotMessage complete = new SnapshotMessage();
        complete.appendByte(SnapshotMessage.COMPLETE);
        complete.appendVarInt(30);
        assertFalse(complete.isDelta());
        assertEquals(SnapshotMessage.INVALID, complete.peekBaselineTick());
        assertFalse(new SnapshotMessage().isDelta());
    }

    /**
     * A message grows when appended beyond its capacity, and is loaded into a larger reader when it exceeds one.
     */
    @Test
    void testGrowth()
    {
        final SnapshotMessage message = new SnapshotMessage(1);
        message.appendVarLong(-1L);
        message.appendVarInt(-1);
        for (int i = 0; i < 100; i++)
        {
            message.appendByte(i);
        }
        final NetReader small = new NetReader(8);

        final NetReader loaded = message.load(small);

        assertEquals(115, message.getLength());
        assertNotSame(small, loaded);
        assertEquals(-1L, loaded.readVarLong());
        assertEquals(-1, loaded.readVarInt());
        assertEquals(100, loaded.getRemaining());
        assertSame(loaded, message.load(loaded));
        message.clear();
        assertEquals(0, message.getLength());
    }
}
