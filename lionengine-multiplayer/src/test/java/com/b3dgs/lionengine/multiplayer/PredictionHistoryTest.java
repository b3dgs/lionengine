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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the prediction history: the ticks kept, consecutive and at most {@value PredictionHistory#SIZE}, cleared, their
 * frames, and the byte comparison of their state with the predicted objects of a snapshot (REQ-MP-011, ADR-0128).
 */
final class PredictionHistoryTest
{
    /** The local player. */
    private static final int LOCAL = 2;
    /** Another player. */
    private static final int OTHER = 3;
    /** The rank of the ball type. */
    private static final int BALL = 0;
    /** The rank of the crate type, predicted. */
    private static final int CRATE = 1;
    /** The mask of the position trait alone. */
    private static final long TRANSFORM_MASK = 1L;
    /** The mask of the position and velocity traits. */
    private static final long TRANSFORM_MOVE_MASK = 3L;
    /** The network id of the predicted object. */
    private static final int NETWORK_ID = 4;
    /** The tick of the snapshots. */
    private static final int TICK = SnapshotBytes.TICK;

    /** The side, its world and its schema. */
    private final Side side = new Side();
    /** The input frame recorded. */
    private final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
    /** The predicted objects. */
    private final ProxyMap predicted = new ProxyMap();
    /** The replicated traits. */
    private WorldTraits traits;
    /** The positions. */
    private TraitStorage<Transformable> transforms;
    /** The applier, decoding the snapshots. */
    private SnapshotApplier applier;
    /** The history. */
    private PredictionHistory history;
    /** The predicted object. */
    private long objectId;

    /**
     * Creates the world, its traits and one predicted object at {@code (1, 2)}.
     */
    @BeforeEach
    void before()
    {
        final World world = side.world;
        final TraitStorage<Replicated> replicated = world.register(Replicated.TYPE);
        final TraitStorage<NetProxy> proxies = world.register(NetProxy.TYPE);
        traits = new WorldTraits(world, side.schema);
        transforms = traits.register(TestTraits.TRANSFORM);
        traits.registerAll();
        applier = new SnapshotApplier(world, side.schema, traits, replicated, proxies);
        history = new PredictionHistory(traits, side.schema.getLayout());
        objectId = world.create();
        transforms.add(objectId).setPosition(1.0, 2.0);
        world.flush();
        predicted.append(NETWORK_ID, objectId);
    }

    /**
     * The ticks kept are consecutive, the last {@value PredictionHistory#SIZE} at most, and a clear forgets them.
     */
    @Test
    void testContains()
    {
        assertFalse(history.contains(0));
        for (int tick = 10; tick <= 12; tick++)
        {
            frame.reset(tick);
            history.store(tick, frame, predicted);
        }
        assertFalse(history.contains(9));
        assertTrue(history.contains(10));
        assertTrue(history.contains(12));
        assertFalse(history.contains(13));
        assertEquals(11, history.getFrame(11).getTick());

        frame.reset(20);
        history.store(20, frame, predicted);
        assertFalse(history.contains(12));
        assertTrue(history.contains(20));

        for (int tick = 21; tick < 20 + 2 * PredictionHistory.SIZE; tick++)
        {
            frame.reset(tick);
            history.store(tick, frame, predicted);
        }
        final int last = 19 + 2 * PredictionHistory.SIZE;
        assertTrue(history.contains(last - PredictionHistory.SIZE + 1));
        assertFalse(history.contains(last - PredictionHistory.SIZE));
        assertEquals(last - PredictionHistory.SIZE + 1, history.getFrame(last - PredictionHistory.SIZE + 1).getTick());

        history.clear();
        assertFalse(history.contains(last));
    }

    /**
     * The state recorded equals a snapshot holding the same predicted object with the same bytes, whatever the
     * objects that are not predicted.
     */
    @Test
    void testEqual()
    {
        history.store(TICK, frame, predicted);

        assertTrue(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.0)));
        assertTrue(matches(new Entry(1, BALL, LOCAL, 5.0),
                           new Entry(NETWORK_ID, CRATE, LOCAL, 1.0),
                           new Entry(NETWORK_ID + 1, CRATE, OTHER, 5.0)));
    }

    /**
     * A byte, a mask, a network id or the set of predicted objects that differs makes the state differ.
     */
    @Test
    void testDifferent()
    {
        history.store(TICK, frame, predicted);

        assertFalse(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.5)));
        assertFalse(matches(new Entry(NETWORK_ID + 1, CRATE, LOCAL, 1.0)));
        assertFalse(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.0, TRANSFORM_MOVE_MASK)));
        assertFalse(matches(new Entry(NETWORK_ID, CRATE, OTHER, 1.0)));
        assertFalse(matches(new Entry(NETWORK_ID, BALL, LOCAL, 1.0)));
        assertFalse(matches());
        assertFalse(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.0), new Entry(NETWORK_ID + 1, CRATE, LOCAL, 1.0)));
    }

    /**
     * A state recorded again after a replay replaces the one compared; a tick with no predicted object equals a
     * snapshot without one.
     */
    @Test
    void testRecordState()
    {
        history.store(TICK, frame, predicted);
        transforms.get(objectId).setPosition(1.5, 2.0);
        history.storeState(TICK, predicted);

        assertTrue(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.5)));

        history.storeState(TICK, new ProxyMap());
        assertTrue(matches(new Entry(1, BALL, LOCAL, 1.0)));
        assertFalse(matches(new Entry(NETWORK_ID, CRATE, LOCAL, 1.5)));
    }

    /**
     * A state of more predicted objects than a slot first holds grows the slot and compares equal.
     */
    @Test
    void testManyObjects()
    {
        final int count = 6;
        final ProxyMap many = new ProxyMap();
        final Entry[] entries = new Entry[count];
        for (int i = 0; i < count; i++)
        {
            final long object = side.world.create();
            transforms.add(object).setPosition(i, 2.0);
            many.append(NETWORK_ID + i, object);
            entries[i] = new Entry(NETWORK_ID + i, CRATE, LOCAL, i);
        }
        side.world.flush();
        history.store(TICK, frame, many);

        assertTrue(matches(entries));
        entries[count - 1] = new Entry(NETWORK_ID + count - 1, CRATE, LOCAL, count);
        assertFalse(matches(entries));
    }

    /**
     * Writes a snapshot of tick {@link #TICK} and compares it with the state of that tick.
     *
     * @param entries The objects of the snapshot, by ascending network id.
     * @return The comparison.
     */
    private boolean matches(Entry... entries)
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        SnapshotBytes.header(writer, SnapshotMessage.COMPLETE, entries.length);
        for (final Entry entry : entries)
        {
            SnapshotBytes.object(writer, entry.networkId(), entry.typeRank(), entry.owner(), entry.mask());
            final Transformable transform = new Transformable();
            transform.setPosition(entry.x(), 2.0);
            writeTrait(writer, TestTraits.TRANSFORM.codec(), transform);
            if (entry.mask() == TRANSFORM_MOVE_MASK)
            {
                writeTrait(writer, TestTraits.MOVE.codec(), TestTraits.MOVE.type().create());
            }
        }
        final SnapshotMessage message = SnapshotBytes.message(writer);
        assertTrue(applier.check(message, LOCAL));
        assertEquals(TICK, applier.getDecoder().getTick());
        return history.matches(TICK, applier, message);
    }

    /**
     * Writes a trait: its length, then its bytes.
     *
     * @param <T> The trait class.
     * @param writer The writer of the snapshot.
     * @param codec The codec.
     * @param trait The trait.
     */
    private static <T> void writeTrait(NetWriter writer, TraitCodec<T> codec, T trait)
    {
        final NetWriter bytes = new NetWriter(SnapshotMessage.CAPACITY);
        codec.write(trait, bytes);
        writer.writeVarInt(bytes.getSize());
        final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
        reader.load(bytes);
        while (reader.getRemaining() > 0)
        {
            writer.writeByte(reader.readByte());
        }
    }

    /**
     * An object of a snapshot, with its position trait.
     *
     * @param networkId The network id.
     * @param typeRank The object type rank.
     * @param owner The owner.
     * @param x The horizontal position.
     * @param mask The trait mask: the position alone, or with a velocity at rest.
     */
    private record Entry(int networkId, int typeRank, int owner, double x, long mask)
    {
        /**
         * Creates an object with its position alone.
         *
         * @param networkId The network id.
         * @param typeRank The object type rank.
         * @param owner The owner.
         * @param x The horizontal position.
         */
        Entry(int networkId, int typeRank, int owner, double x)
        {
            this(networkId, typeRank, owner, x, TRANSFORM_MASK);
        }
    }
}
