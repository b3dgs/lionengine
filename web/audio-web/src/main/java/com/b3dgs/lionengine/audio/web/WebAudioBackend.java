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
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.mixer.MixedBackend;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Audio backend of a web page: the software mixer of the engine over the Web Audio API (REQ-AUDIO-001,
 * REQ-PLATFORM-009, ADR-0126, ADR-0545).
 *
 * <p>
 * A browser plays no sound before the player pressed a key, a button or the screen in the page: until then the voices
 * run in silence, and the sound is heard from the first action on. The mixer runs on a Java thread of the page, which
 * takes its turn with the game, about a tenth of a second in advance: a sound starts that late, and a frame of the game
 * longer than that cuts it. A hidden page plays nothing, and the voices stop where they are.
 * </p>
 *
 * <p>
 * Threads: the Java threads of the page.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebAudioBackend extends MixedBackend
{
    /** Number of frames of a buffer. */
    public static final int BUFFER_FRAMES = 512;
    /** Default number of voices. */
    public static final int DEFAULT_MAX_VOICES = 32;
    /** Name of the mixing thread. */
    private static final String THREAD_NAME = "lionengine-audio-web";
    /** Message logged when the game plays without sound. */
    private static final String NO_OUTPUT = "No sound output: the game runs without sound";

    /**
     * Told when the page is shown or hidden.
     */
    @JSFunctor
    private interface VisibilityListener extends JSObject
    {
        /**
         * Called at each change.
         *
         * @param hidden {@code true} if hidden.
         */
        void onChange(boolean hidden);
    }

    /**
     * Listens to the page.
     *
     * @param listener Told when it is shown or hidden.
     * @return What ends it.
     */
    @JSBody(params = "listener", script = """
        var end = new AbortController();
        document.addEventListener('visibilitychange', function() { listener(document.hidden); }, {signal: end.signal});
        return end;
        """)
    private static native JSObject listen(VisibilityListener listener);

    /**
     * Stops listening to the page.
     *
     * @param end What {@link #listen(VisibilityListener)} returned.
     */
    @JSBody(params = "end", script = "end.abort();")
    private static native void unlisten(JSObject end);

    /**
     * Opens the backend, or gives a silent one when the browser has no output.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param log The log, told why the game is silent (never {@code null}).
     * @return The backend, which the caller closes.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static AudioBackend openOrSilent(Inbox inbox, Log log)
    {
        Checks.notNull(inbox, "Inbox");
        Checks.notNull(log, "Log");
        AudioBackend backend;
        try
        {
            backend = new WebAudioBackend(inbox);
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_OUTPUT + " (" + exception.getMessage() + ")");
            backend = new SilentAudioBackend();
        }
        return backend;
    }

    /** Output of the browser. */
    private final AudioLine line;
    /** Pace of the buffers. */
    private final WebOutput output;
    /** What ends the listening to the page. */
    private final JSObject visibility;
    /** Whether the game paused the output. */
    private boolean paused;
    /** Whether the page is hidden. */
    private boolean hidden;
    /** Whether the output is held. */
    private boolean held;

    /**
     * Opens the backend.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} is {@code null}.
     * @throws IllegalStateException If the browser has no output.
     */
    public WebAudioBackend(Inbox inbox)
    {
        this(inbox, new BrowserLine());
    }

    /**
     * Opens the backend over an output.
     *
     * @param inbox The inbox of the loop.
     * @param line The output of the browser.
     */
    private WebAudioBackend(Inbox inbox, AudioLine line)
    {
        this(inbox, line, new WebOutput(line));
    }

    /**
     * Opens the backend over an output and its pace.
     *
     * @param inbox The inbox of the loop.
     * @param line The output of the browser.
     * @param output The pace of the buffers.
     */
    private WebAudioBackend(Inbox inbox, AudioLine line, WebOutput output)
    {
        super(new SoftwareMixer(inbox, DEFAULT_MAX_VOICES, line.getSampleRate(), BUFFER_FRAMES), output, THREAD_NAME);
        this.line = line;
        this.output = output;
        // The browser calls outside any Java thread, and the hold may wait for the mixer: a thread applies it.
        visibility = listen(hide -> new Thread(() -> setHidden(hide), THREAD_NAME).start());
        start();
    }

    /**
     * Returns the number of frames played, those dropped before the first action of the player not counted.
     *
     * @return The number of frames.
     */
    public long getPlayedFrames()
    {
        return output.getPlayedFrames();
    }

    /**
     * Follows the page.
     *
     * @param hide {@code true} if hidden.
     */
    private synchronized void setHidden(boolean hide)
    {
        hidden = hide;
        apply();
    }

    /**
     * Holds the output while the page is hidden or the game paused it.
     */
    private void apply()
    {
        final boolean hold = paused || hidden;
        if (hold != held)
        {
            held = hold;
            line.setHeld(hold);
            if (hold)
            {
                super.pauseOutput();
            }
            else
            {
                super.resumeOutput();
            }
        }
    }

    @Override
    public synchronized void pauseOutput()
    {
        paused = true;
        apply();
    }

    @Override
    public synchronized void resumeOutput()
    {
        paused = false;
        apply();
    }

    @Override
    public void close()
    {
        unlisten(visibility);
        super.close();
    }

    @Override
    protected void releaseOutput()
    {
        line.close();
    }
}
