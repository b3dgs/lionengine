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
package com.b3dgs.lionengine.resources.file;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Write stream of {@link FileStorageProvider}: writes a temporary file beside its target, then at its first close
 * flushes it, forces it to the device, closes it and moves it onto the target in one atomic rename (ADR-0189,
 * REQ-SAVE-003).
 *
 * <p>
 * Any failure (write, flush, sync, move) closes and deletes the temporary file, leaves the target unchanged and throws
 * {@link ResourceException} with reason {@link ResourceException.Reason#INACCESSIBLE} from the call that failed; the
 * stream is then closed. A second close has no effect; a write or a flush after the close throws
 * {@link IOException}. Runtime thread only.
 * </p>
 */
final class StorageOutput extends OutputStream
{
    /** Key written. */
    private final ResourceKey key;
    /** Temporary file, beside the target. */
    private final File temporary;
    /** Target file, replaced at the close. */
    private final File target;
    /** Stream of the temporary file. */
    private final FileOutputStream output;
    /** {@code true} once closed or failed. */
    private boolean closed;

    /**
     * Creates the stream over its temporary file.
     *
     * @param key The key written.
     * @param temporary The temporary file, beside the target.
     * @param target The target file.
     * @param output The stream of the temporary file, opened on it, closed by this stream.
     */
    StorageOutput(ResourceKey key, File temporary, File target, FileOutputStream output)
    {
        super();

        this.key = key;
        this.temporary = temporary;
        this.target = target;
        this.output = output;
    }

    /**
     * Checks that the stream is still open.
     *
     * @throws IOException If the stream is closed.
     */
    private void checkOpen() throws IOException
    {
        if (closed)
        {
            throw new IOException("Stream closed: " + key);
        }
    }

    /**
     * Closes the stream after a failure: closes and deletes the temporary file, the target unchanged.
     *
     * @param exception The failure.
     * @return The error to throw, with reason {@link ResourceException.Reason#INACCESSIBLE}; a failure to close or
     *         delete the temporary file is added to it as suppressed.
     */
    private ResourceException abort(IOException exception)
    {
        closed = true;
        final ResourceException failure = new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        try
        {
            output.close();
        }
        catch (final IOException closing)
        {
            failure.addSuppressed(closing);
        }
        try
        {
            Files.deleteIfExists(temporary.toPath());
        }
        catch (final IOException deleting)
        {
            failure.addSuppressed(deleting);
        }
        return failure;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IOException If the stream is closed.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the temporary file cannot
     *             be written; the stream is then closed and the temporary file deleted.
     */
    @Override
    public void write(int value) throws IOException
    {
        checkOpen();
        try
        {
            output.write(value);
        }
        catch (final IOException exception)
        {
            throw abort(exception);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IOException If the stream is closed.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the temporary file cannot
     *             be written; the stream is then closed and the temporary file deleted.
     */
    @Override
    public void write(byte[] data, int offset, int length) throws IOException
    {
        checkOpen();
        try
        {
            output.write(data, offset, length);
        }
        catch (final IOException exception)
        {
            throw abort(exception);
        }
    }

    /**
     * Flushes the temporary file; the target stays unchanged until the close.
     *
     * @throws IOException If the stream is closed.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the temporary file cannot
     *             be flushed; the stream is then closed and the temporary file deleted.
     */
    @Override
    public void flush() throws IOException
    {
        checkOpen();
        try
        {
            output.flush();
        }
        catch (final IOException exception)
        {
            throw abort(exception);
        }
    }

    /**
     * Replaces the target with the content written, at the first close; a second close has no effect.
     *
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the temporary file cannot
     *             be flushed, forced to the device, closed or moved onto the target; the temporary file is then deleted
     *             and the target unchanged.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            try
            {
                output.flush();
                output.getFD().sync();
                output.close();
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
            }
            catch (final IOException exception)
            {
                throw abort(exception);
            }
        }
    }
}
