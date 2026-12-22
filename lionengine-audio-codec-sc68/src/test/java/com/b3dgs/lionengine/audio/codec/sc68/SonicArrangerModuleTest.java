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
package com.b3dgs.lionengine.audio.codec.sc68;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.AudioDecodingException;

/**
 * Tests of {@link SonicArrangerModule}: the location of a module, its subsongs and their length (ADR-0358). Pure Java,
 * no native library.
 */
final class SonicArrangerModuleTest
{
    /** A position whose four voices start at note 0. */
    private static final int[] AT_0 =
    {
        0, 0, 0, 0
    };
    /** A position whose four voices start at note 4. */
    private static final int[] AT_4 =
    {
        4, 4, 4, 4
    };

    /**
     * Reads the length in ticks of subsong 1 of a module.
     *
     * @param module The module.
     * @return The ticks.
     */
    private static int ticks(byte[] module)
    {
        return SonicArrangerModule.read(module, 0).readSubsong(1).ticks();
    }

    /**
     * Returns a subsong table of one subsong.
     *
     * @param values The six values.
     * @return The table.
     */
    private static int[][] subsong(int... values)
    {
        return new int[][]
        {
            values
        };
    }

    /**
     * The length of a subsong is its positions times its rows times its speed; each subsong keeps its tempo, 50 for a
     * tempo of 0.
     */
    @Test
    void testLength()
    {
        final byte[] module = Sc68TestMusic.module(new int[][]
        {
            {
                6, 4, 0, 1, 0, 50
            },
            {
                3, 2, 1, 1, 1, 0
            }
        }, new int[][]
        {
            AT_0, AT_0
        }, new int[4][2]);

        final SonicArrangerModule read = SonicArrangerModule.read(module, 0);

        assertEquals(2, read.getSubsongCount());
        assertEquals(new SonicArrangerModule.Subsong(1, 50, 48), read.readSubsong(1));
        assertEquals(new SonicArrangerModule.Subsong(2, 50, 6), read.readSubsong(2));
    }

    /**
     * Effect {@code F} sets the speed from its own row; an argument of 0 is ignored.
     */
    @Test
    void testSpeed()
    {
        final int[][] notes = new int[4][2];
        notes[1] = new int[]
        {
            0xF, 2
        };
        notes[3] = new int[]
        {
            0xF, 0
        };

        assertEquals(6 + 2 + 2 + 2, ticks(Sc68TestMusic.module(subsong(6, 4, 0, 0, 0, 50), new int[][]
        {
            AT_0
        }, notes)));
    }

    /**
     * Effect {@code D} ends the position after its row.
     */
    @Test
    void testBreak()
    {
        final int[][] notes = new int[8][2];
        notes[1] = new int[]
        {
            0xD, 0
        };

        assertEquals(2 * 3 + 4 * 3, ticks(Sc68TestMusic.module(subsong(3, 4, 0, 1, 0, 50), new int[][]
        {
            AT_0, AT_4
        }, notes)));
    }

    /**
     * Effect {@code B} jumps to a position after its row; coming back to a played position ends the song (a loop),
     * and a jump past the last position ends it too.
     */
    @Test
    void testJump()
    {
        final int[][] back = new int[8][2];
        back[4 + 1] = new int[]
        {
            0xB, 0
        };
        final int[][] past = new int[8][2];
        past[0] = new int[]
        {
            0xB, 9
        };

        assertEquals(4 + 2, ticks(Sc68TestMusic.module(subsong(1, 4, 0, 2, 0, 50), new int[][]
        {
            AT_0, AT_4, AT_0
        }, back)));
        assertEquals(1, ticks(Sc68TestMusic.module(subsong(1, 4, 0, 2, 0, 50), new int[][]
        {
            AT_0, AT_4, AT_0
        }, past)));
    }

    /**
     * Effect {@code 9} sets the rows of the next positions, from 1 to 64; other arguments are ignored.
     */
    @Test
    void testRows()
    {
        final int[][] notes = new int[8][2];
        notes[0] = new int[]
        {
            0x9, 2
        };
        notes[4] = new int[]
        {
            0x9, 65
        };

        assertEquals(4 + 2 + 2, ticks(Sc68TestMusic.module(subsong(1, 4, 0, 2, 0, 50), new int[][]
        {
            AT_0, AT_4, AT_0
        }, notes)));
    }

    /**
     * A subsong without speed or rows has no length: it is refused.
     */
    @Test
    void testEmpty()
    {
        final byte[] speed = Sc68TestMusic.module(subsong(0, 4, 0, 0, 0, 50), new int[][]
        {
            AT_0
        }, new int[4][2]);
        final byte[] rows = Sc68TestMusic.module(subsong(6, 0, 0, 0, 0, 50), new int[][]
        {
            AT_0
        }, new int[4][2]);

        assertThrows(AudioDecodingException.class, () -> ticks(speed));
        assertThrows(AudioDecodingException.class, () -> ticks(rows));
    }

    /**
     * A subsong outside its positions, a position outside the notes, and a subsong longer than an hour are refused.
     */
    @Test
    void testRefused()
    {
        final byte[] outside = Sc68TestMusic.module(subsong(1, 4, 0, 1, 0, 50), new int[][]
        {
            AT_0
        }, new int[4][2]);
        final byte[] reversed = Sc68TestMusic.module(subsong(1, 4, 1, 0, 0, 50), new int[][]
        {
            AT_0, AT_0
        }, new int[4][2]);
        final byte[] notes = Sc68TestMusic.module(subsong(1, 4, 0, 0, 0, 50), new int[][]
        {
            AT_4
        }, new int[6][2]);
        final int[][] positions = new int[12][];
        for (int i = 0; i < positions.length; i++)
        {
            positions[i] = AT_0;
        }
        final byte[] tooLong = Sc68TestMusic.module(subsong(255, 64, 0, 11, 0, 50), positions, new int[64][2]);

        assertThrows(AudioDecodingException.class, () -> ticks(outside));
        assertThrows(AudioDecodingException.class, () -> ticks(reversed));
        assertThrows(AudioDecodingException.class, () -> ticks(notes));
        assertThrows(AudioDecodingException.class, () -> ticks(tooLong));
    }

    /**
     * A module is found after a player at an even offset; bytes that are not a module are not found.
     */
    @Test
    void testFind()
    {
        final byte[] module = Sc68TestMusic.module(10, 50);
        final byte[] player = Sc68TestMusic.player();
        final byte[] file = Sc68TestMusic.withPlayer(player, module);

        assertEquals(0, SonicArrangerModule.find(module, 0));
        assertEquals(player.length, SonicArrangerModule.find(file, 28));
        assertEquals(-1, SonicArrangerModule.find(player, 0));
        assertEquals(-1, SonicArrangerModule.find(new byte[10], 0));
        assertEquals(player.length, SonicArrangerModule.read(file, player.length).getOffset());
    }

    /**
     * An offset table is refused when its first offset is not {@code 0x28}, an offset decreases or passes the end, or
     * the subsongs, positions or notes are missing or not whole entries.
     */
    @Test
    void testIsModule()
    {
        final byte[] module = Sc68TestMusic.module(10, 50);
        assertTrue(SonicArrangerModule.isModule(module, 0));

        assertFalse(SonicArrangerModule.isModule(set(module, 3, 0x2C), 0));
        assertFalse(SonicArrangerModule.isModule(set(module, 7, 0x10), 0));
        assertFalse(SonicArrangerModule.isModule(set(module, 31, 0xFF), 0));
        assertFalse(SonicArrangerModule.isModule(set(module, 7, 0x28), 0));
        assertFalse(SonicArrangerModule.isModule(set(module, 7, 0x2E), 0));
        assertFalse(SonicArrangerModule.isModule(set(module, 11, 0x35), 0));
        assertFalse(SonicArrangerModule.isModule(java.util.Arrays.copyOf(module, module.length - 1), 0));
    }

    /**
     * Returns a copy of bytes with one byte changed.
     *
     * @param bytes The bytes.
     * @param index The index.
     * @param value The value.
     * @return The copy.
     */
    private static byte[] set(byte[] bytes, int index, int value)
    {
        final byte[] copy = bytes.clone();
        copy[index] = (byte) value;
        return copy;
    }
}
