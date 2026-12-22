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

import com.b3dgs.lionengine.audio.AudioDecodingException;

/**
 * A Sonic Arranger module: its location in a file, its subsongs and their length (ADR-0358).
 *
 * <p>
 * A module starts with eight offsets, 4 bytes big endian from its start, of its parts in order: subsongs, positions,
 * notes, instruments, waves, envelopes, modulations, samples; the first is {@code 0x28}, after the table. A subsong is
 * six 2-byte values: speed (ticks per row), rows per position, first position, last position, restart position and
 * tempo (the ticks per second). A position gives, for each of the four voices, the index of its first note (2 bytes),
 * then a note and a sound transpose. A note is four bytes: note, instrument, effect (low 4 bits), effect argument.
 * </p>
 *
 * <p>
 * Length of a subsong: its positions are followed from the first one, row by row, adding the speed of each row, until
 * the song passes its last position or comes back to a position it has played (a loop). The effects that move in the
 * song are followed: {@code F} sets the speed (argument above 0) from its own row, {@code D} ends the position after
 * its row, {@code B} jumps to the position of its argument after its row, {@code 9} sets the rows of the next positions
 * (argument from 1 to 64).
 * </p>
 *
 * <p>
 * Each subsong is read on its own, so that a broken one refuses itself only. A file is hostile until read: a subsong
 * without speed or rows is refused before it is followed, and following one stops at the limit of its length or of its
 * rows ({@link #MAX_FOLLOWED_ROWS}), so that no file holds the caller (ADR-0464).
 * </p>
 */
final class SonicArrangerModule
{
    /** Offset of the first part: the size of the offset table. */
    static final int TABLE_SIZE = 0x28;
    /** Default tempo, for a subsong of tempo 0: 50 ticks per second. */
    static final int DEFAULT_TEMPO = 50;
    /** Longest subsong: one hour. */
    static final int MAX_SECONDS = 3600;
    /** Most rows followed: one hour of rows of one tick at 200 ticks per second, the highest replay rate. */
    static final int MAX_FOLLOWED_ROWS = MAX_SECONDS * 200;

    /** Start of the messages about a subsong. */
    private static final String SUBSONG_TEXT = "Sonic Arranger subsong ";
    /** Middle of the messages about a range. */
    static final String OUTSIDE = " outside the ";
    /** Part of the table: subsongs. */
    private static final int PART_SUBSONGS = 0;
    /** Part of the table: positions. */
    private static final int PART_POSITIONS = 1;
    /** Part of the table: notes. */
    private static final int PART_NOTES = 2;
    /** Part of the table: instruments, the end of the notes. */
    private static final int PART_INSTRUMENTS = 3;
    /** Offsets in the table. */
    private static final int OFFSETS = 8;
    /** Bytes of a subsong. */
    private static final int SUBSONG_SIZE = 12;
    /** Bytes of a position. */
    static final int POSITION_SIZE = 16;
    /** Bytes of a note. */
    static final int NOTE_SIZE = 4;
    /** Mask of a byte. */
    static final int BYTE = 0xFF;
    /** Bits of a byte. */
    private static final int BITS = 8;
    /** Index of the speed in a subsong. */
    private static final int SPEED = 0;
    /** Index of the rows in a subsong. */
    private static final int ROWS = 1;
    /** Index of the first position in a subsong. */
    private static final int FIRST = 2;
    /** Index of the last position in a subsong. */
    private static final int LAST = 3;
    /** Index of the tempo in a subsong. */
    private static final int TEMPO = 5;

    /**
     * Finds the first module of a file at an even offset from a start.
     *
     * @param data The file.
     * @param from The first offset tried.
     * @return The offset of the module, {@code -1} if none.
     */
    static int find(byte[] data, int from)
    {
        for (int offset = from; offset <= data.length - TABLE_SIZE; offset += 2)
        {
            if (isModule(data, offset))
            {
                return offset;
            }
        }
        return -1;
    }

    /**
     * Tells if a valid offset table starts at an offset: the first offset is {@code 0x28}, the offsets do not decrease
     * and stay within the file, there is at least one subsong, one position and one note, and the sizes of these parts
     * are multiples of their entries.
     *
     * @param data The file.
     * @param offset The offset.
     * @return {@code true} if a module starts there.
     */
    static boolean isModule(byte[] data, int offset)
    {
        boolean valid = data.length - offset >= TABLE_SIZE && readBig(data, offset) == TABLE_SIZE;
        long previous = TABLE_SIZE;
        for (int i = 1; valid && i < OFFSETS; i++)
        {
            final long current = readBig(data, offset + i * Integer.BYTES);
            valid = current >= previous && current <= data.length - offset;
            previous = current;
        }
        return valid
               && hasEntries(data, offset, PART_SUBSONGS, SUBSONG_SIZE)
               && hasEntries(data, offset, PART_POSITIONS, POSITION_SIZE)
               && hasEntries(data, offset, PART_NOTES, NOTE_SIZE);
    }

    /**
     * Reads the parts of a module; its subsongs are read by {@link #readSubsong(int)}.
     *
     * @param data The file.
     * @param offset The offset of the module, checked by {@link #isModule(byte[], int)}.
     * @return The module.
     */
    static SonicArrangerModule read(byte[] data, int offset)
    {
        return new SonicArrangerModule(data, offset);
    }

    /**
     * Tells if a part of the table holds a positive whole number of entries.
     *
     * @param data The file.
     * @param offset The offset of the module.
     * @param part The part.
     * @param entry The size of an entry.
     * @return {@code true} if it does.
     */
    private static boolean hasEntries(byte[] data, int offset, int part, int entry)
    {
        final long end = readBig(data, offset + (part + 1) * Integer.BYTES);
        final long size = end - readBig(data, offset + part * Integer.BYTES);
        return size > 0 && size % entry == 0;
    }

    /**
     * Reads the offset of a part, checked by {@link #isModule(byte[], int)}.
     *
     * @param data The file.
     * @param offset The offset of the module.
     * @param part The part.
     * @return The offset from the module start.
     */
    private static int part(byte[] data, int offset, int part)
    {
        return (int) readBig(data, offset + part * Integer.BYTES);
    }

    /**
     * Reads 4 bytes big endian, unsigned.
     *
     * @param data The data.
     * @param offset The first byte.
     * @return The value.
     */
    private static long readBig(byte[] data, int offset)
    {
        long value = 0L;
        for (int i = 0; i < Integer.BYTES; i++)
        {
            value = value << BITS | data[offset + i] & BYTE;
        }
        return value;
    }

    /**
     * Reads 2 bytes big endian, unsigned.
     *
     * @param data The data.
     * @param offset The first byte.
     * @return The value.
     */
    static int readShort(byte[] data, int offset)
    {
        return (data[offset] & BYTE) << BITS | data[offset + 1] & BYTE;
    }

    /** The file. */
    private final byte[] data;
    /** The offset of the module in the file. */
    private final int offset;
    /** The offset of the subsongs in the file. */
    private final int subsongs;
    /** The number of subsongs. */
    private final int subsongCount;
    /** The offset of the positions in the file. */
    private final int positions;
    /** The number of positions. */
    private final int positionCount;
    /** The offset of the notes in the file. */
    private final int notes;
    /** The number of notes. */
    private final int noteCount;

    /**
     * Creates a module.
     *
     * @param data The file.
     * @param offset The offset of the module.
     */
    private SonicArrangerModule(byte[] data, int offset)
    {
        super();

        this.data = data;
        this.offset = offset;
        subsongs = offset + part(data, offset, PART_SUBSONGS);
        subsongCount = (part(data, offset, PART_POSITIONS) - part(data, offset, PART_SUBSONGS)) / SUBSONG_SIZE;
        positions = offset + part(data, offset, PART_POSITIONS);
        positionCount = (part(data, offset, PART_NOTES) - part(data, offset, PART_POSITIONS)) / POSITION_SIZE;
        notes = offset + part(data, offset, PART_NOTES);
        noteCount = (part(data, offset, PART_INSTRUMENTS) - part(data, offset, PART_NOTES)) / NOTE_SIZE;
    }

    /**
     * Returns the offset of the module in its file.
     *
     * @return The offset.
     */
    int getOffset()
    {
        return offset;
    }

    /**
     * Returns the number of subsongs.
     *
     * @return The subsongs of the table (positive).
     */
    int getSubsongCount()
    {
        return subsongCount;
    }

    /**
     * Reads a subsong and computes its length.
     *
     * @param number The number of the subsong, from 1 to {@link #getSubsongCount()}.
     * @return The subsong.
     * @throws AudioDecodingException If it has no speed or no rows, it is outside the positions, a position it plays is
     *             outside the notes, or it is longer than {@link #MAX_SECONDS} or {@link #MAX_FOLLOWED_ROWS}.
     */
    Subsong readSubsong(int number)
    {
        final int[] values = new int[SUBSONG_SIZE / 2];
        for (int v = 0; v < values.length; v++)
        {
            values[v] = readShort(data, subsongs + (number - 1) * SUBSONG_SIZE + v * 2);
        }
        return subsong(number, values);
    }

    /**
     * Returns the offset of the note of a voice at a row of a position.
     *
     * @param position The position.
     * @param voice The voice, from 0 to 3.
     * @param row The row in the position.
     * @return The offset of the note in the file.
     * @throws AudioDecodingException If the note is outside the notes.
     */
    int note(int position, int voice, int row)
    {
        final int index = readShort(data, positions + position * POSITION_SIZE + voice * SonicArrangerSong.VOICE_SIZE)
                          + row;
        if (index >= noteCount)
        {
            throw new AudioDecodingException("Sonic Arranger position " + position + OUTSIDE + noteCount + " notes");
        }
        return notes + index * NOTE_SIZE;
    }

    /**
     * Returns a byte of the file.
     *
     * @param at The offset in the file.
     * @return The byte, unsigned.
     */
    int byteAt(int at)
    {
        return data[at] & BYTE;
    }

    /**
     * Computes the length of a subsong.
     *
     * @param number The number of the subsong, from 1.
     * @param values Its six values.
     * @return The subsong.
     * @throws AudioDecodingException As {@link #readSubsong(int)}.
     */
    private Subsong subsong(int number, int[] values)
    {
        final int first = values[FIRST];
        final int last = values[LAST];
        if (first > last || last >= positionCount)
        {
            throw new AudioDecodingException(SUBSONG_TEXT + number + OUTSIDE + positionCount
                                             + " positions: " + first + " to " + last);
        }
        if (values[SPEED] == 0 || values[ROWS] == 0)
        {
            throw new AudioDecodingException(SUBSONG_TEXT + number + " without length (speed or rows 0)");
        }
        final int tempo = values[TEMPO] == 0 ? DEFAULT_TEMPO : values[TEMPO];
        final SonicArrangerSong song = new SonicArrangerSong(this, values[SPEED], values[ROWS]);
        final long maxTicks = (long) MAX_SECONDS * tempo;
        follow(song, first, last, maxTicks);
        if (song.getTicks() > maxTicks || song.getFollowedRows() > MAX_FOLLOWED_ROWS)
        {
            throw new AudioDecodingException(SUBSONG_TEXT + number + " longer than " + MAX_SECONDS + " s");
        }
        return new Subsong(number, tempo, (int) song.getTicks());
    }

    /**
     * Follows the positions of a song until it passes its last one, comes back to a position played, or goes past a
     * limit.
     *
     * @param song The song, not started.
     * @param first The first position.
     * @param last The last position.
     * @param maxTicks The ticks after which it stops, at the end of the position.
     * @throws AudioDecodingException If a position is outside the notes.
     */
    private void follow(SonicArrangerSong song, int first, int last, long maxTicks)
    {
        final boolean[] played = new boolean[positionCount];
        int position = first;
        boolean within = true;
        while (within && position >= 0 && position <= last && !played[position])
        {
            played[position] = true;
            position = song.play(position);
            within = song.getTicks() <= maxTicks && song.getFollowedRows() <= MAX_FOLLOWED_ROWS;
        }
    }

    /**
     * A subsong.
     *
     * @param number The number, from 1.
     * @param tempo The ticks per second, the replay rate (positive).
     * @param ticks The length of one play, in ticks (positive).
     */
    record Subsong(int number, int tempo, int ticks)
    {
        // Value type.
    }
}
