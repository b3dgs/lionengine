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
import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Frames of an MP3 stream, one at a time, without the tags around them. The stream is read by blocks and never closed.
 */
final class FrameReader
{
    /** Start of the message of a truncated stream. */
    static final String ERROR_TRUNCATED = "Truncated MP3 data: ";
    /** Start of the message of a corrupted stream. */
    static final String ERROR_CORRUPT = "Corrupted MP3 data: ";
    /** Start of the message of a stream the decoder does not play. */
    static final String ERROR_UNSUPPORTED = "Unsupported MP3 stream: ";

    /** Size of the buffer, in bytes. */
    private static final int BUFFER = 8_192;
    /** Bytes skipped at most before the first frame, besides the tags. */
    private static final int MAX_SKIPPED = 65_536;
    /** Tag before the sound. */
    private static final byte[] ID3 = "ID3".getBytes(StandardCharsets.US_ASCII);
    /** Bytes of the head of an ID3 tag. */
    private static final int ID3_HEAD = 10;
    /** Index of the flags in the head of an ID3 tag. */
    private static final int ID3_FLAGS = 5;
    /** Flag of an ID3 tag repeating its head at its end. */
    private static final int ID3_FOOTER = 0x10;
    /** Bits of the size in each byte of the head of an ID3 tag. */
    private static final int ID3_BITS = 7;
    /** Mask of the size in each byte of the head of an ID3 tag. */
    private static final int ID3_MASK = 0x7F;
    /** Starts of what may follow the last frame: ID3 of both versions, APE, Lyrics3, padding. */
    private static final byte[][] TRAILERS =
    {
        ID3, "TAG".getBytes(StandardCharsets.US_ASCII), "APETAGEX".getBytes(StandardCharsets.US_ASCII),
        "LYRICSBEGIN".getBytes(StandardCharsets.US_ASCII), new byte[FrameHeader.SIZE]
    };

    /** The stream. */
    private final InputStream input;
    /** The buffer, with the slack of the bits read from it. */
    private final byte[] content = new byte[BUFFER + BitReader.SLACK];
    /** The header of the current frame. */
    private final FrameHeader header = new FrameHeader();
    /** The format of the first frame. */
    private final PcmFormat format;
    /** The index of the current frame. */
    private int start;
    /** The index after the last byte read. */
    private int end;
    /** The size of the current frame, {@code 0} before the first one. */
    private int length;

    /**
     * Opens a stream: finds its first frame.
     *
     * @param input The stream, positioned at its first byte.
     * @throws AudioDecodingException If no frame is found, or the first one is not supported.
     * @throws IOException If reading fails.
     */
    FrameReader(InputStream input) throws IOException
    {
        super();

        this.input = input;
        skipTags();
        int skipped = 0;
        while (!isFrame(skipped == 0))
        {
            if (skipped == MAX_SKIPPED || !ensure(FrameHeader.SIZE + 1))
            {
                throw new AudioDecodingException("Not an MP3 stream: no Layer III frame");
            }
            start++;
            skipped++;
        }
        format = new PcmFormat(header.getSampleRate(), header.getChannels());
    }

    /**
     * Returns the format of the frames.
     *
     * @return The format.
     */
    PcmFormat getFormat()
    {
        return format;
    }

    /**
     * Returns the header of the current frame.
     *
     * @return The header, read again at each frame.
     */
    FrameHeader getHeader()
    {
        return header;
    }

    /**
     * Returns the data holding the current frame.
     *
     * @return The array, valid until the next frame.
     */
    byte[] getData()
    {
        return content;
    }

    /**
     * Returns the start of the current frame.
     *
     * @return The index of its header in the data.
     */
    int getStart()
    {
        return start;
    }

    /**
     * Goes to the next frame, the first one for the first call.
     *
     * @return {@code false} once the last frame was given.
     * @throws AudioDecodingException If the frame is not whole, has another format, or is not a frame.
     * @throws IOException If reading fails.
     */
    boolean next() throws IOException
    {
        start += length;
        length = 0;
        final boolean more = ensure(1) && !isTrailer();
        if (more)
        {
            if (!ensure(FrameHeader.SIZE))
            {
                throw new AudioDecodingException(ERROR_TRUNCATED + "last frame header not whole");
            }
            if (!header.read(content, start))
            {
                throw new AudioDecodingException(ERROR_CORRUPT + "no frame after a frame");
            }
            checkHeader();
            length = header.getLength();
            if (!ensure(length))
            {
                throw new AudioDecodingException(ERROR_TRUNCATED + "last frame not whole");
            }
        }
        return more;
    }

    /**
     * Checks the header of the current frame.
     *
     * @throws AudioDecodingException If it is not supported.
     */
    private void checkHeader()
    {
        if (header.isFree())
        {
            throw new AudioDecodingException(ERROR_UNSUPPORTED + "free bitrate");
        }
        if (header.getSampleRate() != format.sampleRate() || header.getChannels() != format.channels())
        {
            throw new AudioDecodingException(ERROR_UNSUPPORTED + "frame of " + header.getSampleRate() + " Hz and "
                                             + header.getChannels() + " channels after " + format);
        }
    }

    /**
     * Tells whether the first frame is at the current position: a header, and after its frame another header, a tag or
     * the end of the stream. A frame of a free bitrate, whose size is not known, is one only where the sound starts.
     *
     * @param first {@code true} if nothing was skipped.
     * @return {@code true} if so, its header then read.
     * @throws IOException If reading fails.
     */
    private boolean isFrame(boolean first) throws IOException
    {
        boolean frame = ensure(FrameHeader.SIZE) && header.read(content, start);
        if (frame && header.isFree())
        {
            frame = first;
        }
        else if (frame)
        {
            final int size = header.getLength();
            frame = ensure(size);
            if (frame && ensure(size + FrameHeader.SIZE))
            {
                start += size;
                frame = isTrailer() || header.read(content, start);
                start -= size;
                header.read(content, start);
            }
        }
        return frame;
    }

    /**
     * Tells whether the bytes at the current position are those of a tag or of a padding after the last frame.
     *
     * @return {@code true} if so.
     * @throws IOException If reading fails.
     */
    private boolean isTrailer() throws IOException
    {
        boolean trailer = false;
        for (final byte[] tag : TRAILERS)
        {
            trailer |= startsWith(tag);
        }
        return trailer;
    }

    /**
     * Tells whether the bytes at the current position start with others.
     *
     * @param bytes The bytes.
     * @return {@code true} if so.
     * @throws IOException If reading fails.
     */
    private boolean startsWith(byte[] bytes) throws IOException
    {
        boolean equal = ensure(bytes.length);
        for (int i = 0; equal && i < bytes.length; i++)
        {
            equal = content[start + i] == bytes[i];
        }
        return equal;
    }

    /**
     * Goes past the ID3 tags at the current position.
     *
     * @throws IOException If reading fails.
     */
    private void skipTags() throws IOException
    {
        while (startsWith(ID3) && ensure(ID3_HEAD))
        {
            int size = 0;
            for (int i = ID3_FLAGS + 1; i < ID3_HEAD; i++)
            {
                size = size << ID3_BITS | content[start + i] & ID3_MASK;
            }
            size += (content[start + ID3_FLAGS] & ID3_FOOTER) == 0 ? ID3_HEAD : 2 * ID3_HEAD;
            skip(size);
        }
    }

    /**
     * Goes past bytes, fewer if the stream ends.
     *
     * @param count The number of bytes.
     * @throws IOException If reading fails.
     */
    private void skip(int count) throws IOException
    {
        int left = count;
        while (left > 0 && ensure(1))
        {
            final int step = Math.min(left, end - start);
            start += step;
            left -= step;
        }
    }

    /**
     * Reads the stream until bytes are in the buffer from the current position.
     *
     * @param count The number of bytes, at most the size of the buffer.
     * @return {@code false} if the stream ends before.
     * @throws IOException If reading fails.
     */
    private boolean ensure(int count) throws IOException
    {
        if (start + count > BUFFER)
        {
            System.arraycopy(content, start, content, 0, end - start);
            end -= start;
            start = 0;
        }
        int read = 0;
        while (end - start < count && read >= 0)
        {
            read = input.read(content, end, BUFFER - end);
            end += Math.max(0, read);
        }
        return end - start >= count;
    }
}
