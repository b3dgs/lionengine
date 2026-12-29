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
package com.b3dgs.lionengine.audio.codec.mp3;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmDecoding;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Decoder of MP3 files on every platform, entirely or by streaming, written in Java without a library (ADR-0596,
 * REQ-AUDIO-002, REQ-AUDIO-003, REQ-AUDIO-006).
 *
 * <p>
 * Registered by the game for the {@code mp3} extension of both audio families, never discovered (ADR-0020):
 * </p>
 *
 * <pre>
 * final AudioDecoders decoders = new AudioDecoders();
 * decoders.set("mp3", new Mp3Decoder()); </pre>
 *
 * <p>
 * Accepted: MPEG-1, MPEG-2 and MPEG-2.5 audio Layer III, mono or stereo (joint stereo included), at a constant or a
 * variable bitrate, from 8,000 to 48,000 Hz. The tags before and after the sound (ID3, APE, Lyrics3) are skipped.
 * Refused with an {@link AudioDecodingException}: data without an MP3 frame, the Layers I and II, a free bitrate, a
 * sample rate or a channel count that changes, data that is not a frame between two frames, a frame that does not
 * decode, a last frame that is not whole, and fewer frames than the header of the encoder announces (truncated). By
 * {@link #decode(InputStream)} only, a sound above the frame limit. The optional checksums are not verified.
 * </p>
 *
 * <p>
 * Length: an MP3 encoder adds silence before and after the sound. When the file tells how much, in the header that
 * LAME and FFmpeg write in the first frame, it is removed: the sound has the length given to the encoder and loops
 * without a gap. Without this header, the silence stays, about 0.05 s.
 * </p>
 *
 * <p>
 * Threads: thread-safe; the decoder holds only its limit, so loading workers may decode several sounds at once
 * (ADR-0019). The stream is read and never closed. Each source it opens is independent and read by one thread at a
 * time; reading a source allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Mp3Decoder implements AudioStreamDecoder
{
    /** Default frame limit: {@link PcmDecoding#DEFAULT_MAX_FRAMES}, 1,920,000 frames, 40 s at 48 kHz. */
    public static final int DEFAULT_MAX_FRAMES = PcmDecoding.DEFAULT_MAX_FRAMES;

    /** Frame limit. */
    private final int maxFrames;

    /**
     * Creates a decoder with the {@link #DEFAULT_MAX_FRAMES} limit.
     */
    public Mp3Decoder()
    {
        this(DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder.
     *
     * @param maxFrames The frame limit (positive): a longer sound is refused, and no samples past the limit are
     *            allocated.
     * @throws IllegalArgumentException If the limit is not positive.
     */
    public Mp3Decoder(int maxFrames)
    {
        super();

        this.maxFrames = Checks.positive(maxFrames, "Frame limit");
    }

    /**
     * Returns the frame limit.
     *
     * @return The largest number of frames decoded (positive).
     */
    public int getMaxFrames()
    {
        return maxFrames;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The sound is decoded in blocks, each allocated only within the frame limit, then copied into the returned buffer:
     * at most twice the samples of the sound are held at once.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input) throws IOException
    {
        return PcmDecoding.readAll(open(input), maxFrames, "MP3 sound");
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The frame limit does not apply: a streamed sound has no length limit. The source refuses a truncated or corrupted
     * stream with an {@link AudioDecodingException} when it reaches the faulty data, after the frames decoded before.
     * </p>
     */
    @Override
    public PcmSource open(InputStream input) throws IOException
    {
        return new Mp3Source(new FrameReader(Checks.notNull(input, "Input")));
    }
}
