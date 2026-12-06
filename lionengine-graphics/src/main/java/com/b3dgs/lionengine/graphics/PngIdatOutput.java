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
 * Output of the compressor that cuts its bytes into IDAT chunks. Closing it writes nothing and leaves the target
 * stream open.
 */
final class PngIdatOutput extends OutputStream
{
    /** The target stream. */
    private final OutputStream target;
    /** The data of the chunk being filled. */
    private final byte[] buffer = new byte[PngEncoder.CHUNK_BYTES];
    /** Number of bytes in the buffer. */
    private int count;

    /**
     * Creates the output.
     *
     * @param target The target stream.
     */
    PngIdatOutput(OutputStream target)
    {
        super();

        this.target = target;
    }

    /**
     * Writes the pending bytes as one chunk, if any.
     *
     * @throws IOException If writing fails.
     */
    void flushChunk() throws IOException
    {
        if (count > 0)
        {
            PngEncoder.writeChunk(target, PngEncoder.IDAT, buffer, count);
            count = 0;
        }
    }

    @Override
    public void write(int value) throws IOException
    {
        if (count == buffer.length)
        {
            flushChunk();
        }
        buffer[count] = (byte) value;
        count++;
    }

    @Override
    public void write(byte[] data, int offset, int length) throws IOException
    {
        int done = 0;
        while (done < length)
        {
            if (count == buffer.length)
            {
                flushChunk();
            }
            final int size = Math.min(length - done, buffer.length - count);
            System.arraycopy(data, offset + done, buffer, count, size);
            count += size;
            done += size;
        }
    }
}
