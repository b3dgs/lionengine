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

/**
 * The 68000 entry code that sc68 calls, written for this module, the Sonic Arranger player following it (ADR-0358).
 *
 * <p>
 * sc68 calls the code at +0 to start a track ({@code d0} = track, from 1), +4 to stop, +8 once per tick. Each entry
 * saves the registers, calls the player through its jump table and restores them; the start calls the init entry of
 * the player (+{@code 0x00}, which relocates the module following the player) then its start entry
 * (+{@code 0x0C}, {@code d0} = subsong from 0); the stop calls its stop entry (+{@code 0x10}); the tick calls its play
 * entry (+{@code 0x18}). The interrupt entries of the player (+{@code 0x04}, +{@code 0x08}) are never called: sc68
 * gives the ticks.
 * </p>
 */
final class SonicArrangerEntry
{
    /** Size of the entry code: the player starts at this offset. */
    static final int SIZE = 64;

    /** Player entry: init. */
    private static final int PLAYER_INIT = 0x00;
    /** Player entry: start a subsong. */
    private static final int PLAYER_START = 0x0C;
    /** Player entry: stop. */
    private static final int PLAYER_STOP = 0x10;
    /** Player entry: play one tick. */
    private static final int PLAYER_PLAY = 0x18;
    /** {@code movem.l d0-a6,-(sp)}. */
    private static final int[] SAVE = {0x48E7, 0xFFFE};
    /** {@code movem.l (sp)+,d0-a6}, {@code rts}. */
    private static final int[] RESTORE = {0x4CDF, 0x7FFF, 0x4E75};
    /** {@code move.l d0,d7}. */
    private static final int KEEP_D0 = 0x2E00;
    /** {@code move.l d7,d0}. */
    private static final int BACK_D0 = 0x2007;
    /** {@code subq.l #1,d0}. */
    private static final int DECREMENT_D0 = 0x5380;
    /** {@code jsr d16(pc)}. */
    private static final int JSR = 0x4EBA;
    /** {@code bra.w}. */
    private static final int BRA = 0x6000;
    /** Branches at the start: start, stop, tick. */
    private static final int BRANCHES = 3;
    /** Bits of a byte. */
    private static final int BITS = 8;
    /** Bytes of a branch. */
    private static final int BRANCH = 4;

    /**
     * Returns the entry code.
     *
     * @return The {@link #SIZE} bytes of the code, the player to be placed right after.
     */
    static byte[] code()
    {
        final SonicArrangerEntry writer = new SonicArrangerEntry();
        writer.skip(BRANCHES);
        final int init = writer.position();
        writer.words(SAVE);
        writer.word(KEEP_D0);
        writer.call(PLAYER_INIT);
        writer.word(BACK_D0);
        writer.word(DECREMENT_D0);
        writer.call(PLAYER_START);
        writer.words(RESTORE);
        final int stop = writer.position();
        writer.words(SAVE);
        writer.call(PLAYER_STOP);
        writer.words(RESTORE);
        final int play = writer.position();
        writer.words(SAVE);
        writer.call(PLAYER_PLAY);
        writer.words(RESTORE);
        writer.branch(0, init);
        writer.branch(1, stop);
        writer.branch(2, play);
        return writer.bytes;
    }

    /** The code. */
    private final byte[] bytes = new byte[SIZE];
    /** The next byte. */
    private int next;

    /**
     * Creates the writer of the code, at its start.
     */
    private SonicArrangerEntry()
    {
        super();
    }

    /**
     * Returns the position of the next word.
     *
     * @return The position.
     */
    private int position()
    {
        return next;
    }

    /**
     * Leaves room for branches.
     *
     * @param count The branches.
     */
    private void skip(int count)
    {
        next += count * BRANCH;
    }

    /**
     * Writes a word.
     *
     * @param word The word.
     */
    private void word(int word)
    {
        put(next, word);
        next += 2;
    }

    /**
     * Writes words.
     *
     * @param words The words.
     */
    private void words(int[] words)
    {
        for (final int word : words)
        {
            word(word);
        }
    }

    /**
     * Writes a call of a player entry.
     *
     * @param entry The offset of the entry in the player.
     */
    private void call(int entry)
    {
        final int at = next;
        word(JSR);
        word(SIZE + entry - (at + 2));
    }

    /**
     * Writes a branch of the table at the start.
     *
     * @param index The index of the branch.
     * @param target The target.
     */
    private void branch(int index, int target)
    {
        final int at = index * BRANCH;
        put(at, BRA);
        put(at + 2, target - (at + 2));
    }

    /**
     * Puts a word big endian.
     *
     * @param at The position.
     * @param word The word.
     */
    private void put(int at, int word)
    {
        bytes[at] = (byte) (word >> BITS);
        bytes[at + 1] = (byte) word;
    }
}
