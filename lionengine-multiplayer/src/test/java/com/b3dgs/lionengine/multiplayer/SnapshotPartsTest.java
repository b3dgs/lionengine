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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the parts of the snapshots: the message and its tick peek, the map of the proxies, the decoder with its
 * structural checks, and the sorting of the encoder (REQ-MP-004, REQ-MP-008, ADR-0113).
 */
final class SnapshotPartsTest
{
    /** The first object of a map. */
    private static final int FIRST_ID = 2;
    /** Objects of the growth scenarios, above the initial 64. */
    private static final int MANY = 100;

    /**
     * Creates the header cases of a tick that is not valid, each as the bytes of a message.
     *
     * @return The bytes of the messages.
     */
    static Stream<Arguments> invalidTicks()
    {
        return Stream.of(Arguments.of((Object) new byte[0]),
                         Arguments.of((Object) new byte[]
                         {
                             1, 5
                         }),
                         Arguments.of((Object) new byte[]
                         {
                             0
                         }),
                         Arguments.of((Object) new byte[]
                         {
                             0, (byte) 0x80
                         }),
                         Arguments.of((Object) new byte[]
                         {
                             0, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 1
                         }),
                         Arguments.of((Object) new byte[]
                         {
                             0, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x0F
                         }),
                         Arguments.of((Object) new byte[]
                         {
                             0, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0x08
                         }));
    }

    /**
     * Creates a message holding bytes.
     *
     * @param bytes The bytes.
     * @return The message.
     */
    private static SnapshotMessage message(byte[] bytes)
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        for (final byte data : bytes)
        {
            writer.writeByte(data);
        }
        return SnapshotBytes.message(writer);
    }

    /**
     * Creates a complete snapshot of a tick without object.
     *
     * @param tick The tick.
     * @return The message.
     */
    private static SnapshotMessage tickOnly(int tick)
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        writer.writeByte(SnapshotMessage.COMPLETE);
        writer.writeVarInt(tick);
        writer.writeVarInt(0);
        return SnapshotBytes.message(writer);
    }

    /**
     * Creates a map of {@code count} objects: the network id {@code 2 * (i + 1)} holds the object {@code 1000 + i}.
     *
     * @param count The number of objects.
     * @return The map.
     */
    private static ProxyMap map(int count)
    {
        final ProxyMap map = new ProxyMap();
        for (int i = 0; i < count; i++)
        {
            map.append(FIRST_ID * (i + 1), 1000L + i);
        }
        return map;
    }

    /**
     * The tick of a valid header is read.
     *
     * @param tick The tick.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 127, 128, Integer.MAX_VALUE
    })
    void testPeekTick(int tick)
    {
        assertEquals((long) tick, tickOnly(tick).peekTick());
    }

    /**
     * A header that is empty, of another kind, truncated, too long or too large has no tick.
     *
     * @param bytes The bytes of the message.
     */
    @ParameterizedTest
    @MethodSource("invalidTicks")
    void testPeekTickInvalid(byte[] bytes)
    {
        assertEquals(SnapshotMessage.INVALID, message(bytes).peekTick());
    }

    /**
     * A message copied from another, written into a writer and loaded into a reader holds the same bytes.
     */
    @Test
    void testMessageCopy()
    {
        final SnapshotMessage source = tickOnly(300);
        final SnapshotMessage copy = new SnapshotMessage();
        copy.copyFrom(source);
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        copy.writeTo(writer);
        final NetReader reader = copy.load(new NetReader(SnapshotMessage.CAPACITY));

        assertEquals(source.getLength(), copy.getLength());
        assertEquals(source.getLength(), writer.getSize());
        assertEquals(source.getLength(), reader.getRemaining());
        assertEquals(SnapshotMessage.COMPLETE, reader.readByte());
        assertEquals(300, reader.readVarInt());
        assertEquals(0, reader.readVarInt());
        assertEquals(300L, copy.peekTick());
    }

    /**
     * A message takes the remaining bytes of a reader, which is read to its end.
     */
    @Test
    void testMessageFromReader()
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        writer.writeByte(SnapshotMessage.COMPLETE);
        writer.writeVarInt(5);
        writer.writeVarInt(0);
        final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
        reader.load(writer);
        reader.readByte();
        final SnapshotMessage message = new SnapshotMessage();

        message.copyFrom(reader);

        assertEquals(2, message.getLength());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * An empty map finds nothing.
     */
    @Test
    void testMapEmpty()
    {
        final ProxyMap map = new ProxyMap();

        assertEquals(0, map.size());
        assertEquals(World.NO_OBJECT, map.find(1));
    }

    /**
     * A map grows past its initial capacity and finds each object it holds, in order.
     */
    @Test
    void testMapAppendGrowth()
    {
        final ProxyMap map = map(MANY * 2);

        assertEquals(MANY * 2, map.size());
        for (int i = 0; i < MANY * 2; i++)
        {
            assertEquals(FIRST_ID * (i + 1), map.getNetworkId(i));
            assertEquals(1000L + i, map.getObject(i));
            assertEquals(1000L + i, map.find(FIRST_ID * (i + 1)));
        }
    }

    /**
     * A map finds nothing for an id between two objects, below the first or above the last.
     */
    @Test
    void testMapFindAbsent()
    {
        final ProxyMap map = map(MANY);

        assertEquals(World.NO_OBJECT, map.find(3));
        assertEquals(World.NO_OBJECT, map.find(FIRST_ID - 1));
        assertEquals(World.NO_OBJECT, map.find(0));
        assertEquals(World.NO_OBJECT, map.find(-5));
        assertEquals(World.NO_OBJECT, map.find(FIRST_ID * MANY + 1));
        assertEquals(World.NO_OBJECT, map.find(Integer.MAX_VALUE));
    }

    /**
     * A cleared map is empty and takes new objects.
     */
    @Test
    void testMapClear()
    {
        final ProxyMap map = map(MANY);

        map.clear();

        assertEquals(0, map.size());
        assertEquals(World.NO_OBJECT, map.find(FIRST_ID));
        map.append(7, 77L);
        assertEquals(1, map.size());
        assertEquals(77L, map.find(7));
    }

    /**
     * The decoder refuses each invalid snapshot.
     *
     * @param invalid The invalid snapshot.
     */
    @ParameterizedTest
    @EnumSource(SnapshotBytes.Invalid.class)
    void testDecodeInvalid(SnapshotBytes.Invalid invalid)
    {
        final SnapshotDecoder decoder = new SnapshotDecoder(new Side().schema);

        assertFalse(decoder.decode(SnapshotBytes.message(invalid.write())));
    }

    /**
     * The decoder accepts a snapshot without object, and one after an invalid snapshot.
     */
    @Test
    void testDecodeEmpty()
    {
        final SnapshotDecoder decoder = new SnapshotDecoder(new Side().schema);
        final SnapshotMessage invalid = SnapshotBytes.message(SnapshotBytes.Invalid.TRAILING.write());

        assertFalse(decoder.decode(invalid));
        assertTrue(decoder.decode(tickOnly(SnapshotBytes.TICK)));
        assertEquals(SnapshotBytes.TICK, decoder.getTick());
        assertEquals(0, decoder.getCount());
    }

    /**
     * The decoder accepts a valid snapshot and gives the header of each object.
     */
    @Test
    void testDecodeValid()
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        SnapshotBytes.header(writer, SnapshotMessage.COMPLETE, 2);
        SnapshotBytes.object(writer, 1, 0, 0, 0b101L);
        writer.writeVarInt(2);
        writer.writeByte((byte) 9);
        writer.writeByte((byte) 8);
        writer.writeVarInt(0);
        SnapshotBytes.object(writer, 3, 1, 2, 0L);
        final SnapshotDecoder decoder = new SnapshotDecoder(new Side().schema);

        assertTrue(decoder.decode(SnapshotBytes.message(writer)));

        assertEquals(SnapshotBytes.TICK, decoder.getTick());
        assertEquals(2, decoder.getCount());
        assertEquals(1, decoder.getNetworkId(0));
        assertEquals(0, decoder.getTypeRank(0));
        assertEquals(0, decoder.getOwner(0));
        assertEquals(0b101L, decoder.getMask(0));
        assertEquals(3, decoder.getNetworkId(1));
        assertEquals(1, decoder.getTypeRank(1));
        assertEquals(2, decoder.getOwner(1));
        assertEquals(0L, decoder.getMask(1));
    }

    /**
     * The decoder grows its arrays for a snapshot of more objects than its initial capacity.
     */
    @Test
    void testDecodeMany()
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        SnapshotBytes.header(writer, SnapshotMessage.COMPLETE, MANY);
        for (int i = 1; i <= MANY; i++)
        {
            SnapshotBytes.object(writer, i, i % 2, i, 0L);
        }
        final SnapshotDecoder decoder = new SnapshotDecoder(new Side().schema);

        assertTrue(decoder.decode(SnapshotBytes.message(writer)));

        assertEquals(MANY, decoder.getCount());
        assertEquals(MANY, decoder.getNetworkId(MANY - 1));
        assertEquals(MANY, decoder.getOwner(MANY - 1));
        assertEquals(1, decoder.getTypeRank(0));
        assertEquals(0, decoder.getTypeRank(MANY - 1));
    }

    /**
     * The encoder writes the objects by ascending network id whatever the order of the world, without the removed
     * ones.
     */
    @Test
    void testEncoderSorting()
    {
        final ReplicationSchema schema = new Side().schema;
        final World world = new World();
        final TraitStorage<Replicated> replicated = world.register(Replicated.TYPE);
        final WorldTraits traits = new WorldTraits(world, schema);
        traits.registerAll();
        final Query query = world.createQuery(replicated);
        final SnapshotEncoder encoder = new SnapshotEncoder(traits, replicated.createReader(query));
        final List<Long> objects = new ArrayList<>();
        final TreeSet<Integer> remaining = new TreeSet<>();
        for (int i = 1; i <= MANY; i++)
        {
            final long objectId = world.create();
            final int networkId = i * 37 % 101;
            replicated.add(objectId).set(networkId, 0, TestTraits.BALL, 0);
            objects.add(Long.valueOf(objectId));
            remaining.add(Integer.valueOf(networkId));
        }
        world.flush();
        for (int i = 0; i < MANY; i += 3)
        {
            final long objectId = objects.get(i).longValue();
            remaining.remove(Integer.valueOf(replicated.get(objectId).getNetworkId()));
            world.remove(objectId);
        }
        world.flush();

        boolean scrambled = false;
        for (int i = 1; i < query.getCount(); i++)
        {
            scrambled |= replicated.get(query.getId(i)).getNetworkId() < replicated.get(query.getId(i - 1))
                                                                                   .getNetworkId();
        }
        assertTrue(scrambled);

        final Capture capture = new Capture();
        encoder.capture(capture, 7);
        final SnapshotWriter writer = new SnapshotWriter();
        final long[] all = new long[2];
        Arrays.fill(all, -1L);
        writer.writeComplete(capture, all);

        final SnapshotDecoder decoder = new SnapshotDecoder(schema);
        assertTrue(decoder.decode(writer.getMessage()));
        assertEquals(7L, writer.getMessage().peekTick());
        assertEquals(remaining.size(), decoder.getCount());
        assertEquals(query.getCount(), decoder.getCount());
        int index = 0;
        for (final Integer networkId : remaining)
        {
            assertEquals(networkId.intValue(), decoder.getNetworkId(index));
            index++;
        }
    }

    /**
     * A codec without interpolation keeps the default, which interpolates nothing; one with interpolation writes the
     * value between the two.
     */
    @Test
    void testCodecInterpolation()
    {
        final Movable from = new Movable();
        final Movable out = new Movable();
        out.setVelocity(3.0, 4.0);
        final Transformable start = new Transformable();
        final Transformable end = new Transformable();
        end.setPosition(2.0, -4.0);
        final Transformable middle = new Transformable();

        assertFalse(TestTraits.MOVE.codec().interpolate(from, new Movable(), 0.5, out));
        assertEquals(3.0, out.getVelocityX());
        assertTrue(TestTraits.TRANSFORM.codec().interpolate(start, end, 0.5, middle));
        assertEquals(1.0, middle.getX());
        assertEquals(-2.0, middle.getY());
    }

    /**
     * Every snapshot codec equals every other and has the same hash code, and equals nothing else.
     */
    @Test
    void testCodecEquality()
    {
        final SnapshotCodec codec = new SnapshotCodec();
        final SnapshotCodec other = new SnapshotCodec();

        assertEquals(codec, other);
        assertEquals(codec.hashCode(), other.hashCode());
        assertNotEquals(codec, TestTraits.MOVE.codec());
    }
}
