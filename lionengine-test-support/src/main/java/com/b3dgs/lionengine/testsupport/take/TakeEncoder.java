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
package com.b3dgs.lionengine.testsupport.take;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;

/**
 * Writes the frames of a take to a video file. A {@link TakeRecorder} starts it at its first frame, gives it each frame
 * as {@link TakeFormat#PIXEL_BYTES} bytes per pixel (blue, green, red, alpha), row-major from the top-left corner,
 * closes the stream, then ends it.
 *
 * @since 11.0.0
 */
public interface TakeEncoder
{
    /**
     * Starts the video.
     *
     * @param format The format of the take (never {@code null}).
     * @param video The file to write (never {@code null}).
     * @return The stream that takes the frames, closed by the caller before {@link #end()}.
     * @throws IOException If the video cannot be started.
     */
    OutputStream start(TakeFormat format, Path video) throws IOException;

    /**
     * Ends the video, once its stream is closed: waits for the file to be complete.
     *
     * @throws IOException If the video could not be written.
     */
    void end() throws IOException;
}
