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
 * A subsong of a {@link SonicArrangerModule} being followed row by row to compute its length (ADR-0358).
 *
 * <p>
 * Each row adds the speed of the song to its ticks. The effects of the notes that move in the song are applied:
 * {@code F} sets the speed (argument above 0) from its own row, {@code D} ends the position after its row, {@code B}
 * jumps to the position of its argument after its row, {@code 9} sets the rows of the next positions (argument from 1
 * to 64).
 * </p>
 */
final class SonicArrangerSong
{
    /** Byte of the effect in a note. */
    private static final int NOTE_EFFECT = 2;
    /** Byte of the effect argument in a note. */
    private static final int NOTE_ARGUMENT = 3;
    /** Voices of a position. */
    private static final int VOICES = 4;
    /** Bytes of a voice in a position. */
    static final int VOICE_SIZE = 4;
    /** Largest rows of a position set by effect 9. */
    private static final int MAX_ROWS = 64;
    /** Effect: set the rows of the next positions. */
    private static final int EFFECT_ROWS = 0x9;
    /** Effect: jump to a position. */
    private static final int EFFECT_JUMP = 0xB;
    /** Effect: end the position. */
    private static final int EFFECT_BREAK = 0xD;
    /** Effect: set the speed. */
    private static final int EFFECT_SPEED = 0xF;
    /** Mask of the effect in its byte. */
    private static final int EFFECT_MASK = 0x0F;

    /** The module. */
    private final SonicArrangerModule module;
    /** The ticks per row. */
    private int speed;
    /** The rows per position. */
    private int rows;
    /** The ticks so far. */
    private long ticks;
    /** The rows played so far. */
    private long followedRows;

    /**
     * Creates a song.
     *
     * @param module The module.
     * @param speed The ticks per row (positive).
     * @param rows The rows per position (positive).
     */
    SonicArrangerSong(SonicArrangerModule module, int speed, int rows)
    {
        super();

        this.module = module;
        this.speed = speed;
        this.rows = rows;
    }

    /**
     * Returns the ticks played so far.
     *
     * @return The ticks.
     */
    long getTicks()
    {
        return ticks;
    }

    /**
     * Returns the rows played so far.
     *
     * @return The rows of every position played.
     */
    long getFollowedRows()
    {
        return followedRows;
    }

    /**
     * Plays a position.
     *
     * @param position The position.
     * @return The next position.
     * @throws AudioDecodingException If a note is outside the notes.
     */
    int play(int position)
    {
        final int length = rows;
        final int next = position + 1;
        for (int row = 0; row < length; row++)
        {
            int jump = -1;
            for (int voice = 0; voice < VOICES; voice++)
            {
                final int jumpVoice = note(position, voice, row);
                if (jumpVoice != -1)
                {
                    jump = jumpVoice;
                }
            }
            ticks += speed;
            followedRows++;
            if (jump != -1)
            {
                return jump == Integer.MAX_VALUE ? next : jump;
            }
        }
        return next;
    }

    /**
     * Applies the effect of a note.
     *
     * @param position The position.
     * @param voice The voice.
     * @param row The row.
     * @return {@code -1} to go on, {@link Integer#MAX_VALUE} to end the position, else the position to jump to.
     * @throws AudioDecodingException If the note is outside the notes.
     */
    private int note(int position, int voice, int row)
    {
        final int note = module.note(position, voice, row);
        final int effect = module.byteAt(note + NOTE_EFFECT) & EFFECT_MASK;
        final int argument = module.byteAt(note + NOTE_ARGUMENT);
        int result = -1;
        if (effect == EFFECT_SPEED && argument > 0)
        {
            speed = argument;
        }
        else if (effect == EFFECT_ROWS && argument > 0 && argument <= MAX_ROWS)
        {
            rows = argument;
        }
        else if (effect == EFFECT_BREAK)
        {
            result = Integer.MAX_VALUE;
        }
        else if (effect == EFFECT_JUMP)
        {
            result = argument;
        }
        return result;
    }
}
