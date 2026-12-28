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
package com.b3dgs.lionengine.platform.ios;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.robovm.apple.foundation.Foundation;
import org.robovm.apple.foundation.NSString;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Log sink writing to the log of the system, read in Xcode or in the Console application, each message led by
 * {@link #TAG} and its level, with the stack trace of its error (REQ-CORE-006, ADR-0543). Thread-safe.
 *
 * @since 11.0.0
 */
public final class IosLogSink implements LogSink
{
    /** Start of the messages. */
    public static final String TAG = "lionengine";

    /**
     * Returns the text of a message.
     *
     * @param level The level.
     * @param message The message.
     * @param error The error, {@code null} if none.
     * @return The text, with the stack trace of the error.
     */
    static String format(LogLevel level, CharSequence message, Throwable error)
    {
        final StringWriter text = new StringWriter();
        text.append(TAG).append(' ').append(level.name()).append(": ").append(message);
        if (error != null)
        {
            text.append('\n');
            error.printStackTrace(new PrintWriter(text, true));
        }
        return text.toString();
    }

    /**
     * Creates the sink.
     */
    public IosLogSink()
    {
        super();
    }

    @Override
    public void write(LogLevel level, CharSequence message, Throwable error)
    {
        // The message is an argument: its own percent signs are not directives.
        Foundation.log("%@", new NSString(format(level, message, error)));
    }
}
