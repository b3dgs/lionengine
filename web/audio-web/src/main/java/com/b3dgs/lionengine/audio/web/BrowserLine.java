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
package com.b3dgs.lionengine.audio.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Sound output of the Web Audio API.
 */
final class BrowserLine implements AudioLine
{
    /** Milliseconds in a second. */
    private static final double MILLIS = 1000.0;

    /**
     * Output of the browser, written in JavaScript by {@link BrowserLine#open()}.
     */
    private interface Context extends JSObject
    {
        /**
         * Returns the rate.
         *
         * @return The number of frames per second.
         */
        double getSampleRate();

        /**
         * Tells whether the output plays.
         *
         * @return {@code true} if it does.
         */
        boolean isRunning();

        /**
         * Returns the time of the output.
         *
         * @return The time in seconds.
         */
        double getTime();

        /**
         * Plays samples.
         *
         * @param data The samples.
         * @param length The number of bytes.
         * @param time The time of the first one.
         */
        void play(Int8Array data, int length, double time);

        /**
         * Holds the output, or lets it play.
         *
         * @param held {@code true} to hold it.
         */
        void setHeld(boolean held);

        /**
         * Closes the output.
         */
        void close();
    }

    /**
     * Opens the output of the page. The browser lets it play after an action of the player in the page: each one asks for
     * it, until the output is closed, since a call or a change of output may stop it again.
     *
     * @return The output, {@code null} if the browser has none.
     */
    @JSBody(script = """
        if (!window.AudioContext) {
            return null;
        }
        var context, held = false, end = new AbortController();
        try {
            context = new AudioContext({latencyHint: 'interactive'});
        } catch (error) {
            return null;
        }
        function update() {
            var change = null;
            if (context.state === 'closed') {
                return;
            }
            if (held && context.state === 'running') {
                change = context.suspend();
            } else if (!held && context.state !== 'running') {
                change = context.resume();
            }
            if (change) {
                change.catch(function() { });
            }
        }
        ['pointerdown', 'pointerup', 'keydown', 'touchend'].forEach(function(type) {
            window.addEventListener(type, update, {capture: true, passive: true, signal: end.signal});
        });
        return {
            getSampleRate: function() {
                return context.sampleRate;
            },
            isRunning: function() {
                return !held && context.state === 'running';
            },
            getTime: function() {
                return context.currentTime;
            },
            play: function(data, length, time) {
                var samples = new Int16Array(data.buffer.slice(data.byteOffset, data.byteOffset + length));
                var frames = samples.length / 2, buffer = context.createBuffer(2, frames, context.sampleRate);
                var left = buffer.getChannelData(0), right = buffer.getChannelData(1);
                for (var i = 0; i < frames; i++) {
                    left[i] = samples[i * 2] / 32768;
                    right[i] = samples[i * 2 + 1] / 32768;
                }
                var source = context.createBufferSource();
                source.buffer = buffer;
                source.connect(context.destination);
                source.start(time);
            },
            setHeld: function(hold) {
                held = hold;
                update();
            },
            close: function() {
                end.abort();
                context.close().catch(function() { });
            }
        };
        """)
    private static native Context open();

    /**
     * Returns the time of the page.
     *
     * @return The time in milliseconds.
     */
    @JSBody(script = "return performance.now();")
    private static native double now();

    /**
     * Returns a promise kept after a time.
     *
     * @param millis The time in milliseconds.
     * @return The promise.
     */
    @JSBody(params = "millis", script = "return new Promise(function(done) { setTimeout(done, millis, null); });")
    private static native JSPromise<JSObject> after(double millis);

    /** Output of the browser. */
    private final Context context;

    /**
     * Opens the output.
     *
     * @throws IllegalStateException If the browser has none.
     */
    BrowserLine()
    {
        super();
        context = open();
        if (context == null)
        {
            throw new IllegalStateException("The browser has no sound output");
        }
    }

    @Override
    public int getSampleRate()
    {
        return (int) context.getSampleRate();
    }

    @Override
    public boolean isRunning()
    {
        return context.isRunning();
    }

    @Override
    public double getTime()
    {
        return context.getTime();
    }

    @Override
    public double getClock()
    {
        return now() / MILLIS;
    }

    @Override
    public void play(byte[] data, int length, double time)
    {
        context.play(Int8Array.copyFromJavaArray(data), length, time);
    }

    @Override
    public void await(double seconds)
    {
        after(Math.ceil(seconds * MILLIS)).await();
    }

    @Override
    public void setHeld(boolean held)
    {
        context.setHeld(held);
    }

    @Override
    public void close()
    {
        context.close();
    }
}
