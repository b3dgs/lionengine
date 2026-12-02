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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Contract suite of {@link TraitCodec} (REQ-MP-005, REQ-MP-013, ADR-0045, ADR-0130).
 *
 * <p>
 * Published in the {@code multiplayer} test JAR: a codec binds it by extending this class, giving its replicated trait,
 * samples of its trait and invalid encodings. The suite checks the rules of {@link TraitCodec}: the same values give
 * the same bytes; reading back reads exactly the bytes written, into an instance holding other values, and writing it
 * again gives the same bytes; an invalid encoding fails the reader, never throws; and interpolation, when the codec
 * interpolates, gives {@code from} at a ratio of {@code 0} and {@code to} at {@code 1}, byte for byte.
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
public abstract class TraitCodecContract<T>
{
    /** Capacity of the buffers, larger than any trait of the suite. */
    private static final int CAPACITY = 1024;

    /**
     * Returns the bytes a writer holds.
     *
     * @param writer The writer.
     * @return A copy of its bytes.
     */
    private static byte[] bytes(NetWriter writer)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        final byte[] bytes = new byte[writer.getSize()];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = reader.readByte();
        }
        return bytes;
    }

    /**
     * Returns the replicated trait under test.
     *
     * @return The trait, its codec under test.
     */
    protected abstract ReplicatedTrait<T> getTrait();

    /**
     * Returns the number of samples, at least {@code 2}, each with different values for every field the codec writes.
     *
     * @return The count.
     */
    protected abstract int getSampleCount();

    /**
     * Sets a trait to a sample.
     *
     * @param trait The trait, in its reset state.
     * @param index The sample, in {@code [0, getSampleCount())}.
     */
    protected abstract void setSample(T trait, int index);

    /**
     * Sets a trait to the end of a move from a sample: the values of {@code from}, with every field the codec
     * interpolates changed (nothing changed for a codec that does not interpolate).
     *
     * @param from The start of the move, only read.
     * @param to The trait to set, in its reset state.
     */
    protected abstract void setMoved(T from, T to);

    /**
     * Returns the number of invalid encodings.
     *
     * @return The count, {@code 0} for a codec that accepts every value.
     */
    protected abstract int getInvalidCount();

    /**
     * Writes an invalid encoding: the bytes of the right length holding a value the codec refuses.
     *
     * @param writer The writer.
     * @param index The encoding, in {@code [0, getInvalidCount())}.
     */
    protected abstract void writeInvalid(NetWriter writer, int index);

    /**
     * Creates a trait in its reset state.
     *
     * @return The trait.
     */
    private T create()
    {
        return getTrait().type().create();
    }

    /**
     * Writes a trait.
     *
     * @param trait The trait.
     * @return Its bytes.
     */
    private byte[] write(T trait)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        getTrait().codec().write(trait, writer);
        return bytes(writer);
    }

    /**
     * Reads bytes into a trait and checks that every byte was read and accepted.
     *
     * @param bytes The bytes.
     * @param trait The trait.
     */
    private void read(byte[] bytes, T trait)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(bytes, 0, bytes.length);
        getTrait().codec().read(reader, trait);
        assertFalse(reader.hasFailed());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * Returns a sample.
     *
     * @param index The sample.
     * @return A new trait set to it.
     */
    private T sample(int index)
    {
        final T trait = create();
        setSample(trait, index);
        return trait;
    }

    /**
     * The same values give the same bytes, and the samples give different bytes.
     */
    @Test
    void testSameBytes()
    {
        assertTrue(getSampleCount() >= 2);
        for (int i = 0; i < getSampleCount(); i++)
        {
            assertArrayEquals(write(sample(i)), write(sample(i)));
            for (int j = 0; j < i; j++)
            {
                assertFalse(Arrays.equals(write(sample(i)), write(sample(j))));
            }
        }
    }

    /**
     * Writing then reading gives equal bytes, the reset state included, into an instance holding another sample.
     */
    @Test
    void testRoundTrip()
    {
        final int count = getSampleCount();
        final byte[] reset = write(create());
        final T target = sample(0);
        read(reset, target);
        assertArrayEquals(reset, write(target));
        for (int i = 0; i < count; i++)
        {
            final byte[] written = write(sample(i));
            final T other = sample((i + 1) % count);
            read(written, other);
            assertArrayEquals(written, write(other));
        }
    }

    /**
     * An invalid encoding fails the reader instead of throwing.
     */
    @Test
    void testInvalid()
    {
        for (int i = 0; i < getInvalidCount(); i++)
        {
            final NetWriter writer = new NetWriter(CAPACITY);
            writeInvalid(writer, i);
            final NetReader reader = new NetReader(CAPACITY);
            reader.load(writer);
            getTrait().codec().read(reader, sample(0));
            assertTrue(reader.hasFailed(), "Invalid encoding " + i + " accepted");
        }
    }

    /**
     * Interpolation at {@code 0} gives {@code from} and at {@code 1} gives {@code to}, byte for byte, the client
     * having read {@code from} into the instance first; a codec that does not interpolate leaves that instance as is.
     */
    @Test
    void testInterpolationEndpoints()
    {
        for (int i = 0; i < getSampleCount(); i++)
        {
            final T from = sample(i);
            final T to = create();
            setMoved(from, to);
            final byte[] fromBytes = write(from);

            final T out = create();
            read(fromBytes, out);
            final boolean interpolates = getTrait().codec().interpolate(from, to, 0.0, out);
            assertArrayEquals(fromBytes, write(out));

            read(fromBytes, out);
            assertEquals(interpolates, getTrait().codec().interpolate(from, to, 1.0, out));
            if (interpolates)
            {
                assertArrayEquals(write(to), write(out));
                assertFalse(Arrays.equals(fromBytes, write(to)), "The move changes nothing");
            }
            else
            {
                assertArrayEquals(fromBytes, write(out));
            }
        }
    }
}
