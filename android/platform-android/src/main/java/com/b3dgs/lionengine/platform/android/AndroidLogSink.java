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
package com.b3dgs.lionengine.platform.android;

import android.util.Log;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Log sink writing to the Android log ({@code logcat}) under the tag {@link #TAG} (ADR-0031, ADR-0114, REQ-CORE-006).
 *
 * <p>
 * {@link LogLevel#ERROR}, {@link LogLevel#WARNING}, {@link LogLevel#INFO} and {@link LogLevel#DEBUG} are written with
 * the Android priorities of the same names, with the stack trace of the error when there is one. Thread-safe: the
 * Android log accepts every thread, and the message is copied before the call returns.
 * </p>
 *
 * @since 11.0.0
 */
public final class AndroidLogSink implements LogSink
{
    /** Tag of the messages. */
    public static final String TAG = "lionengine";

    /**
     * Creates the sink.
     */
    public AndroidLogSink()
    {
        super();
    }

    @Override
    public void write(LogLevel level, CharSequence message, Throwable error)
    {
        final String text = message.toString();
        switch (level)
        {
            case ERROR -> Log.e(TAG, text, error);
            case WARNING -> Log.w(TAG, text, error);
            case INFO -> Log.i(TAG, text, error);
            default -> Log.d(TAG, text, error);
        }
    }
}
