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
package com.b3dgs.lionengine.audio;

/**
 * Settings shared by the decoders that emulate a sound chip, whose music has no sample rate of its own (ADR-0358,
 * ADR-0368, ADR-0369, ADR-0473, REQ-AUDIO-006). Immutable and thread-safe.
 *
 * <pre>
 * new DecoderSettings(48_000, DecoderSettings.DEFAULT.maxFrames()); // the rate of the output </pre>
 *
 * @param sampleRate The sample rate of the decoded frames in Hz, from {@link #MIN_SAMPLE_RATE} to {@link
 *            #MAX_SAMPLE_RATE}; the mixer resamples to its own rate.
 * @param maxFrames The frame limit of a sound decoded entirely ({@link AudioDecoder#decode(java.io.InputStream)}),
 *            positive; a streamed sound has none.
 * @since 11.0.0
 */
public record DecoderSettings(int sampleRate, int maxFrames)
{
    /** Lowest sample rate: 8,000 Hz. */
    public static final int MIN_SAMPLE_RATE = 8_000;
    /** Highest sample rate: 96,000 Hz. */
    public static final int MAX_SAMPLE_RATE = 96_000;
    /** Default sample rate: 44,100 Hz. */
    public static final int DEFAULT_SAMPLE_RATE = 44_100;
    /**
     * Default settings: {@link #DEFAULT_SAMPLE_RATE} and {@link PcmDecoding#DEFAULT_MAX_FRAMES}, 43.5 s, the limit of
     * the WAV and OGG Vorbis decoders.
     */
    public static final DecoderSettings DEFAULT = new DecoderSettings(DEFAULT_SAMPLE_RATE,
                                                                      PcmDecoding.DEFAULT_MAX_FRAMES);

    /**
     * Creates settings.
     *
     * @param sampleRate The sample rate of the decoded frames in Hz, from {@link #MIN_SAMPLE_RATE} to {@link
     *            #MAX_SAMPLE_RATE}.
     * @param maxFrames The frame limit of a sound decoded entirely (positive).
     * @throws IllegalArgumentException If the rate is out of range or the limit not positive.
     */
    public DecoderSettings
    {
        if (sampleRate < MIN_SAMPLE_RATE || sampleRate > MAX_SAMPLE_RATE)
        {
            throw new IllegalArgumentException("Sample rate out of [" + MIN_SAMPLE_RATE + ", " + MAX_SAMPLE_RATE + "]: "
                                               + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }
}
