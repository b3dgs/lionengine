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
package com.b3dgs.lionengine.classlib.web.java.util.zip;

import java.util.Arrays;
import java.util.Objects;
import java.util.zip.DataFormatException;

import com.jcraft.jzlib.GZIPException;
import com.jcraft.jzlib.Inflater;
import com.jcraft.jzlib.JZlib;

/**
 * {@code java.util.zip.Inflater} in the browser, over the JZlib of TeaVM. As in the JDK, and unlike the class it
 * replaces, a call without input to read returns {@code 0} instead of failing.
 *
 * @since 11.0.0
 */
public class TInflater implements AutoCloseable
{
    /**
     * Refuses a range outside an array.
     *
     * @param data The array.
     * @param offset The first index.
     * @param length The length.
     */
    private static void checkRange(byte[] data, int offset, int length)
    {
        if (offset < 0 || length < 0 || offset > data.length - length)
        {
            throw new ArrayIndexOutOfBoundsException();
        }
    }

    /** Whether the data has no zlib header. */
    private final boolean raw;
    /** Decompressor, {@code null} once ended. */
    private Inflater inflater;
    /** Length of the last input. */
    private int inputLength;
    /** Number of bytes read from the last input. */
    private int inputRead;
    /** Whether the end of the data was reached. */
    private boolean finished;
    /** Whether a dictionary is asked for. */
    private boolean dictionaryNeeded;

    /**
     * Creates the decompressor of data with a zlib header.
     */
    public TInflater()
    {
        this(false);
    }

    /**
     * Creates the decompressor.
     *
     * @param raw {@code true} for data without zlib header, as in a ZIP or GZIP file.
     */
    public TInflater(boolean raw)
    {
        super();
        this.raw = raw;
        try
        {
            inflater = new Inflater(raw);
        }
        catch (final GZIPException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Returns the decompressor.
     *
     * @return The decompressor.
     */
    private Inflater open()
    {
        if (inflater == null)
        {
            throw new IllegalStateException("Inflater ended");
        }
        return inflater;
    }

    /**
     * Gives the next bytes to read.
     *
     * @param data The bytes.
     */
    public void setInput(byte[] data)
    {
        setInput(data, 0, data.length);
    }

    /**
     * Gives the next bytes to read.
     *
     * @param data The bytes.
     * @param offset The first index.
     * @param length The number of bytes.
     */
    public void setInput(byte[] data, int offset, int length)
    {
        checkRange(data, offset, length);
        open().setInput(data, offset, length, false);
        inputLength = length;
        inputRead = 0;
    }

    /**
     * Gives the dictionary asked for.
     *
     * @param data The dictionary.
     */
    public void setDictionary(byte[] data)
    {
        setDictionary(data, 0, data.length);
    }

    /**
     * Gives the dictionary asked for.
     *
     * @param data The array of the dictionary.
     * @param offset The first index.
     * @param length The number of bytes.
     */
    public void setDictionary(byte[] data, int offset, int length)
    {
        checkRange(data, offset, length);
        open().setDictionary(Arrays.copyOfRange(data, offset, offset + length), length);
        dictionaryNeeded = false;
    }

    /**
     * Decompresses into an array.
     *
     * @param target The array.
     * @return The number of bytes written.
     * @throws DataFormatException If the data is not valid.
     */
    public int inflate(byte[] target) throws DataFormatException
    {
        return inflate(target, 0, target.length);
    }

    /**
     * Decompresses into an array.
     *
     * @param target The array.
     * @param offset The first index.
     * @param length The largest number of bytes to write.
     * @return The number of bytes written, {@code 0} when the input is read to its end, when a dictionary is asked for
     *         or when the data is finished.
     * @throws DataFormatException If the data is not valid.
     */
    public int inflate(byte[] target, int offset, int length) throws DataFormatException
    {
        checkRange(Objects.requireNonNull(target), offset, length);
        final Inflater current = open();
        int written = 0;
        if (!finished && !dictionaryNeeded && length > 0)
        {
            final long readBefore = current.total_in;
            final long writtenBefore = current.total_out;
            current.setOutput(target, offset, length);
            // The decompressor may hold output already read: it is called without input too.
            final int code = current.next_in == null ? JZlib.Z_BUF_ERROR : current.inflate(JZlib.Z_NO_FLUSH);
            check(code, current.msg);
            inputRead += (int) (current.total_in - readBefore);
            written = (int) (current.total_out - writtenBefore);
        }
        return written;
    }

    /**
     * Keeps the state a call left.
     *
     * @param code The result of the call.
     * @param message The message of an error.
     * @throws DataFormatException If the data is not valid.
     */
    private void check(int code, String message) throws DataFormatException
    {
        switch (code)
        {
            case JZlib.Z_OK, JZlib.Z_BUF_ERROR ->
            {
                // More to read or to write.
            }
            case JZlib.Z_STREAM_END -> finished = true;
            case JZlib.Z_NEED_DICT -> dictionaryNeeded = true;
            default -> throw new DataFormatException(message);
        }
    }

    /**
     * Tells whether the end of the data was reached.
     *
     * @return {@code true} if it was.
     */
    public boolean finished()
    {
        return finished;
    }

    /**
     * Tells whether the data asks for a dictionary.
     *
     * @return {@code true} if it does.
     */
    public boolean needsDictionary()
    {
        return dictionaryNeeded;
    }

    /**
     * Tells whether the input is read to its end.
     *
     * @return {@code true} if it is.
     */
    public boolean needsInput()
    {
        return inputRead == inputLength;
    }

    /**
     * Returns the number of bytes not read yet of the last input.
     *
     * @return The number of bytes.
     */
    public int getRemaining()
    {
        return inputLength - inputRead;
    }

    /**
     * Returns the Adler-32 value of the decompressed data.
     *
     * @return The value.
     */
    public int getAdler()
    {
        return (int) open().getAdler();
    }

    /**
     * Returns the number of bytes read.
     *
     * @return The number of bytes.
     */
    public long getBytesRead()
    {
        return open().total_in;
    }

    /**
     * Returns the number of bytes read.
     *
     * @return The number of bytes.
     */
    public int getTotalIn()
    {
        return (int) getBytesRead();
    }

    /**
     * Returns the number of bytes written.
     *
     * @return The number of bytes.
     */
    public long getBytesWritten()
    {
        return open().total_out;
    }

    /**
     * Returns the number of bytes written.
     *
     * @return The number of bytes.
     */
    public int getTotalOut()
    {
        return (int) getBytesWritten();
    }

    /**
     * Starts again for other data.
     */
    public void reset()
    {
        open().init(raw);
        inflater.setInput(new byte[0], 0, 0, false);
        inputLength = 0;
        inputRead = 0;
        finished = false;
        dictionaryNeeded = false;
    }

    /**
     * Ends the decompressor.
     */
    public void end()
    {
        inflater = null;
        inputLength = 0;
        inputRead = 0;
    }

    @Override
    public void close()
    {
        end();
    }
}
