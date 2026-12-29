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

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Frames of an MP3 stream, decoded on demand to 16 bits.
 *
 * <p>
 * Everything it needs is allocated when it is created. A failure sets the source as ended, so a later read returns
 * {@code 0}. Not thread-safe.
 * </p>
 */
final class Mp3Source implements PcmSource
{
    /** The frames of the stream. */
    private final FrameReader reader;
    /** The decoder of the frames. */
    private final FrameDecoder decoder;
    /** The format. */
    private final PcmFormat format;
    /** The header of the encoder. */
    private final EncoderHeader encoder;
    /** The frames of data read, the header of the encoder left out. */
    private int count;
    /** {@code true} if the reader is on a frame not decoded yet. */
    private boolean pending;
    /** The frames of sound still to skip. */
    private int skipped;
    /** The frames of sound still to give, not used if the length is not known. */
    private long left;
    /** The next frame of sound of the last frame decoded. */
    private int position;
    /** The frames of sound of the last frame decoded. */
    private int available;
    /** {@code true} once the stream ended or failed. */
    private boolean ended;

    /**
     * Creates a source.
     *
     * @param reader The frames, before the first one.
     * @throws AudioDecodingException If the first frame is not whole or not supported.
     * @throws IOException If reading fails.
     */
    Mp3Source(FrameReader reader) throws IOException
    {
        super();

        this.reader = reader;
        format = reader.getFormat();
        decoder = new FrameDecoder(format);
        reader.next();
        encoder = new EncoderHeader(reader.getHeader(), reader.getData(), reader.getStart());
        pending = !encoder.isPresent();
        skipped = encoder.getSkipped();
        left = encoder.getLength();
    }

    @Override
    public PcmFormat getFormat()
    {
        return format;
    }

    @Override
    public int read(short[] target, int offset, int frames) throws IOException
    {
        final boolean negative = offset < 0 || frames < 0;
        if (target == null || negative || offset > target.length - (long) frames * format.channels())
        {
            throw new IllegalArgumentException("Invalid frame range: " + offset + '+' + frames);
        }
        boolean failed = true;
        try
        {
            final int written = decode(target, offset, frames);
            failed = false;
            return written;
        }
        finally
        {
            ended |= failed;
        }
    }

    /**
     * Decodes frames of sound until the count is reached or the stream ends.
     *
     * @param target The array receiving the interleaved samples.
     * @param offset The index of the first sample written.
     * @param frames The number of frames wanted.
     * @return The number of frames written.
     * @throws AudioDecodingException If the data is truncated, corrupted or unsupported.
     * @throws IOException If reading fails.
     */
    private int decode(short[] target, int offset, int frames) throws IOException
    {
        final int channels = format.channels();
        int written = 0;
        while (written < frames && !ended)
        {
            if (position == available)
            {
                decodeFrame();
            }
            else
            {
                final int size = Math.min(available - position, frames - written);
                System.arraycopy(decoder.getSamples(),
                                 position * channels,
                                 target,
                                 offset + written * channels,
                                 size * channels);
                position += size;
                written += size;
            }
        }
        return written;
    }

    /**
     * Decodes the next frame of data and leaves out the silence of the encoder, or ends the source.
     *
     * @throws AudioDecodingException If the data is truncated, corrupted or unsupported.
     * @throws IOException If reading fails.
     */
    private void decodeFrame() throws IOException
    {
        final boolean limited = encoder.getLength() != EncoderHeader.UNKNOWN;
        if (limited && left == 0L)
        {
            finish();
        }
        else if (nextFrame())
        {
            available = decoder.decode(reader.getHeader(), reader.getData(), reader.getStart());
            position = Math.min(skipped, available);
            skipped -= position;
            if (limited)
            {
                available = (int) Math.min(available, position + left);
                left -= available - position;
            }
        }
        else
        {
            ended = true;
        }
    }

    /**
     * Goes past the frames after the end of the sound, up to the count told by the encoder, then ends the source: a
     * file cut there is truncated too.
     *
     * @throws AudioDecodingException If the data is truncated, corrupted or unsupported.
     * @throws IOException If reading fails.
     */
    private void finish() throws IOException
    {
        while (count < encoder.getFrames())
        {
            nextFrame();
        }
        ended = true;
    }

    /**
     * Goes to the next frame of data.
     *
     * @return {@code false} once the stream ended.
     * @throws AudioDecodingException If the frame is not whole, or fewer frames than told by the encoder were read.
     * @throws IOException If reading fails.
     */
    private boolean nextFrame() throws IOException
    {
        final boolean more = pending || reader.next();
        pending = false;
        if (more)
        {
            count++;
        }
        else if (count < encoder.getFrames())
        {
            throw new AudioDecodingException(FrameReader.ERROR_TRUNCATED + count + " frames of "
                                             + encoder.getFrames());
        }
        return more;
    }
}
