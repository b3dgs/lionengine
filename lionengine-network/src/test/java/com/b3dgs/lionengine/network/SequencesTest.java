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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link Sequences}: comparison with wrap-around and the next sequence number (REQ-NET-003, ADR-0039 section 2,
 * ADR-0100).
 */
final class SequencesTest
{
    /**
     * {@code a} is newer than {@code b} when {@code (a - b) & 0xFFFF} is in {@code [1, 32767]}.
     *
     * @param sequence The sequence number.
     * @param other The other one.
     * @param newer The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 0, true", "0, 1, false", "0, 0, false", "65535, 65535, false", "0, 65535, true", "65535, 0, false",
        "5, 65530, true", "65530, 5, false", "32767, 0, true", "0, 32767, false", "32768, 0, false",
        "0, 32768, false", "32769, 1, false", "1, 32769, false", "40000, 7233, true", "40000, 7232, false",
        "65536, 65535, true", "131071, 0, false", "-1, 65534, true"
    })
    void testIsNewer(int sequence, int other, boolean newer)
    {
        assertEquals(Boolean.valueOf(newer), Boolean.valueOf(Sequences.isNewer(sequence, other)));
    }

    /**
     * The next sequence number wraps from {@code 65535} to {@code 0} and is always newer.
     *
     * @param sequence The sequence number.
     * @param next The expected next one.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1", "1, 2", "32767, 32768", "65534, 65535", "65535, 0"
    })
    void testNext(int sequence, int next)
    {
        assertEquals(next, Sequences.next(sequence));
        assertEquals(Boolean.TRUE, Boolean.valueOf(Sequences.isNewer(Sequences.next(sequence), sequence)));
    }

    /**
     * The utility class has no instance.
     *
     * @throws ReflectiveOperationException If the constructor cannot be reached.
     */
    @Test
    void testNoInstance() throws ReflectiveOperationException
    {
        final Constructor<Sequences> constructor = Sequences.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException error = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, error.getCause());
    }
}
