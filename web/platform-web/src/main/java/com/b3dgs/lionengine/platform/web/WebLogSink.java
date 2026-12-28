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
package com.b3dgs.lionengine.platform.web;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Log sink writing to the console of the browser, at the level of the message, with the stack trace of its error
 * (REQ-CORE-006, ADR-0545).
 *
 * @since 11.0.0
 */
public final class WebLogSink implements LogSink
{
    /** Start of the messages. */
    public static final String TAG = "lionengine";

    /**
     * Writes a line in the console.
     *
     * @param method The method of the console.
     * @param text The line.
     */
    @JSBody(params =
    {
        "method", "text"
    }, script = "console[method](text);")
    private static native void print(String method, String text);

    /**
     * Returns the method of the console for a level.
     *
     * @param level The level.
     * @return The name of the method.
     */
    static String method(LogLevel level)
    {
        return switch (level)
        {
            case ERROR -> "error";
            case WARNING -> "warn";
            case INFO -> "info";
            case DEBUG -> "debug";
        };
    }

    /**
     * Returns the text of a message.
     *
     * @param message The message.
     * @param error The error, {@code null} if none.
     * @return The text, with the stack trace of the error.
     */
    static String format(CharSequence message, Throwable error)
    {
        final StringWriter text = new StringWriter();
        text.append(TAG).append(": ").append(message);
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
    public WebLogSink()
    {
        super();
    }

    @Override
    public void write(LogLevel level, CharSequence message, Throwable error)
    {
        print(method(level), format(message, error));
    }
}
