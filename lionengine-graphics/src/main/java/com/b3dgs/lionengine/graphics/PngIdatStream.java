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
package com.b3dgs.lionengine.graphics;

import java.io.IOException;
import java.io.OutputStream;

/**
 * Writes the bytes it receives as {@code IDAT} chunks of at most {@link #CHUNK_BYTES} bytes of data, and
 * nothing else: closing it writes the last chunk and leaves the stream under it open.
 */
final class PngIdatStream extends OutputStream
{
    /** Maximum number of data bytes of an {@code IDAT} chunk. */
    private static final int CHUNK_BYTES = 32 * 1024;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;

    /** The stream, not closed here. */
    private final OutputStream output;
    /** The data of the chunk being filled. */
    private final byte[] block = new byte[CHUNK_BYTES];
    /** Number of bytes in the block. */
    private int filled;

    /**
     * Creates the stream.
     *
     * @param output The stream.
     */
    PngIdatStream(OutputStream output)
    {
        super();

        this.output = output;
    }

    @Override
    public void write(int value) throws IOException
    {
        write(new byte[]
        {
            (byte) (value & BYTE_MASK)
        }, 0, 1);
    }

    @Override
    public void write(byte[] data, int offset, int length) throws IOException
    {
        int done = 0;
        while (done < length)
        {
            final int count = Math.min(length - done, CHUNK_BYTES - filled);
            System.arraycopy(data, offset + done, block, filled, count);
            filled += count;
            done += count;
            if (filled == CHUNK_BYTES)
            {
                flushBlock();
            }
        }
    }

    @Override
    public void close() throws IOException
    {
        flushBlock();
    }

    /**
     * Writes the block as one chunk, if it holds data.
     *
     * @throws IOException If writing fails.
     */
    private void flushBlock() throws IOException
    {
        if (filled > 0)
        {
            PngEncoder.writeChunk(output, PngChunks.IDAT, block, 0, filled);
            filled = 0;
        }
    }
}
