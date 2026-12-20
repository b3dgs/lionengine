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
 * The pace of the ticks of a Sonic Arranger subsong on sc68 (issue 1401): the integer replay rate of the SC68 track,
 * the increment of the accumulator of {@link SonicArrangerEntry} and the length of the track in passes.
 *
 * <p>
 * sc68 emulates an Amiga music in passes, one call of the play code each, at the integer replay rate of its track
 * ({@code FQ} chunk): a pass lasts {@code cycles} 68000 cycles of its clock, {@link #CLOCK}, the clock divided by the
 * rate (rounded up to a multiple of 32 cycles; for a rate multiple of 50 Hz, {@link #CYCLES_50_HZ} times 50 divided by
 * the rate), and it mixes {@code sampleRate * cycles / CLOCK} frames, rounded down. A pass of the decoded frames
 * therefore lasts this whole number of frames, which this class computes as sc68 does to space the ticks on the frames.
 * </p>
 *
 * <p>
 * An integer rate of ticks is the replay rate of the track, a tick at each pass. A fractional rate of ticks plays the
 * track at {@link #PASS_RATE}, the accumulator adding {@code THRESHOLD * rate * passFrames / sampleRate} per pass,
 * rounded: the mean tick lasts {@code 1 / rate} seconds of the decoded frames within 10<sup>-7</sup>, each tick late by
 * less than one pass.
 * </p>
 *
 * @param rate The replay rate of the SC68 track in Hz (positive).
 * @param increment The increment of the accumulator per pass, from 1 to {@link SonicArrangerEntry#THRESHOLD}.
 */
record SonicArrangerPace(int rate, int increment)
{
    /** The replay rate of a track with a fractional rate of ticks, in Hz: a pass lasts about 1 ms. */
    static final int PASS_RATE = 1000;
    /** The 68000 clock of sc68 in Hz, for the Amiga musics too: the Atari ST clock rounded down to a multiple of 4. */
    static final long CLOCK = 8_010_612L;
    /** The 68000 cycles of a pass at 50 Hz on sc68 (the frame of a genuine Atari ST). */
    static final long CYCLES_50_HZ = 160_256L;

    /** The rate of a pass of exactly {@link #CYCLES_50_HZ} cycles. */
    private static final int RATE_50_HZ = 50;
    /** The multiple of the cycles of a pass. */
    private static final long CYCLES_MULTIPLE = 32L;

    /**
     * Returns the pace of an integer rate of ticks: a tick at each pass.
     *
     * @param rate The rate of ticks in Hz (positive).
     * @return The pace.
     */
    static SonicArrangerPace of(int rate)
    {
        return new SonicArrangerPace(rate, SonicArrangerEntry.THRESHOLD);
    }

    /**
     * Returns the pace of a rate of ticks, integer or fractional.
     *
     * @param rate The rate of ticks in Hz, below {@link #PASS_RATE}.
     * @param sampleRate The sample rate of the decoded frames in Hz.
     * @return The pace.
     */
    static SonicArrangerPace of(double rate, int sampleRate)
    {
        if (Double.compare(rate, Math.rint(rate)) == 0)
        {
            return of((int) rate);
        }
        final double increment = SonicArrangerEntry.THRESHOLD * rate * passFrames(PASS_RATE, sampleRate) / sampleRate;
        return new SonicArrangerPace(PASS_RATE, (int) Math.round(increment));
    }

    /**
     * Returns the frames sc68 mixes in a pass of an Amiga music.
     *
     * @param rate The replay rate of the track in Hz (positive).
     * @param sampleRate The sample rate in Hz.
     * @return The frames of a pass.
     */
    static int passFrames(int rate, int sampleRate)
    {
        long cycles = rate % RATE_50_HZ == 0 ? CYCLES_50_HZ * RATE_50_HZ / rate : CLOCK / rate;
        cycles = (cycles + CYCLES_MULTIPLE - 1L) / CYCLES_MULTIPLE * CYCLES_MULTIPLE;
        return (int) (sampleRate * cycles / CLOCK);
    }

    /**
     * Returns the passes of a number of ticks: the length of the track.
     *
     * @param ticks The ticks (positive).
     * @return The passes, rounded to the nearest, at most {@link Integer#MAX_VALUE}.
     */
    int passes(int ticks)
    {
        final long passes = (ticks * (long) SonicArrangerEntry.THRESHOLD + increment / 2) / increment;
        return (int) Math.min(passes, Integer.MAX_VALUE);
    }
}
