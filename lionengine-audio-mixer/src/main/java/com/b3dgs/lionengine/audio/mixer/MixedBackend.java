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
package com.b3dgs.lionengine.audio.mixer;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FadeListener;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.VoiceChecks;
import com.b3dgs.lionengine.audio.VoiceListener;

/**
 * Shell shared by the audio backends that mix in software: a {@link SoftwareMixer}, the {@link MixOutput} it is written
 * to, and the thread that runs the {@link MixLoop} between them (ADR-0070, ADR-0126, ADR-0464).
 *
 * <p>
 * A backend extends it with its output only: it opens the output, gives it to the constructor, and calls {@link
 * #start()} at the end of its own constructor. Every play and control goes to the mixer. The backend overrides what its
 * platform needs: {@link #enterThread()} to set the mixing thread up, {@link #prepareVoice()} to get the output ready
 * for a voice, {@link #pauseOutput()} and {@link #resumeOutput()} to hold its device too, {@link #releaseOutput()} for
 * what is freed only once the mixing thread has ended.
 * </p>
 *
 * <p>
 * Threads: the SPI is called on the runtime thread, {@link #enterThread()} on the mixing thread, a daemon. A control
 * never waits for the reading of a sound, but for {@link #stop(int)} and {@link #pause(int)} of the voice being read at
 * that instant, {@link #pauseOutput()} and {@link #close()}, which return once that read, one buffer of one voice, is
 * over (ADR-0160).
 * </p>
 *
 * <p>
 * Lifecycle: the mixing runs from {@link #start()} until {@link #close()}, which closes the mixer and the output, waits
 * for the end of the thread, then calls {@link #releaseOutput()}.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class MixedBackend implements AudioBackend
{
    /** Longest wait for the mixing thread at the close, in milliseconds. */
    private static final long CLOSE_TIMEOUT_MILLIS = 1_000L;

    /** The mixer. */
    private final SoftwareMixer mixer;
    /** The output. */
    private final MixOutput output;
    /** The mixing loop. */
    private final MixLoop loop;
    /** The name of the mixing thread. */
    private final String threadName;
    /** The mixing thread, {@code null} until {@link #start()}. */
    private Thread thread;
    /** {@code true} once closed, runtime thread only. */
    private boolean closed;

    /**
     * Creates a backend on an open output, its mixing thread not started.
     *
     * @param mixer The mixer, owned by the backend from now on (never {@code null}).
     * @param output The output, open, at the sample rate of the mixer, owned by the backend from now on (never {@code
     *            null}).
     * @param threadName The name of the mixing thread (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    protected MixedBackend(SoftwareMixer mixer, MixOutput output, String threadName)
    {
        super();

        Checks.notNull(threadName, "Thread name");
        this.mixer = mixer;
        this.output = output;
        this.threadName = threadName;
        loop = new MixLoop(mixer, output);
    }

    /**
     * Starts the mixing thread; called once, at the end of the constructor of the backend.
     */
    protected final void start()
    {
        thread = new Thread(this::run, threadName);
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Sets the mixing thread up, called on it once before the first buffer, for example to raise its priority. Does
     * nothing by default.
     */
    protected void enterThread()
    {
        // Nothing to set up by default.
    }

    /**
     * Prepares the output for a voice, called on the runtime thread by each play of a sound or of a stream, before the
     * voice is given to the mixer, for example to request the audio focus of the platform. Not called by a play refused
     * for its arguments or after the close; called by one that then finds every voice busy. Does nothing by default.
     *
     * @since 11.0.0
     */
    protected void prepareVoice()
    {
        // Nothing to prepare by default.
    }

    /**
     * Releases what the output holds beyond its close, called once by {@link #close()} after the mixing thread ended.
     * Does nothing by default.
     */
    protected void releaseOutput()
    {
        // Released by the close of the output by default.
    }

    /**
     * Returns the mixer, for the measures of the backend and the hold of its output.
     *
     * @return The mixer, closed by {@link #close()}.
     */
    protected final SoftwareMixer getMixer()
    {
        return mixer;
    }

    /**
     * Tells whether the mixing thread runs.
     *
     * @return {@code true} from {@link #start()} until the close stopped it.
     */
    protected final boolean isThreadAlive()
    {
        return thread != null && thread.isAlive();
    }

    @Override
    public final int getMaxVoices()
    {
        return mixer.getMaxVoices();
    }

    @Override
    public final void setVoiceListener(VoiceListener listener)
    {
        mixer.setVoiceListener(listener);
    }

    @Override
    public final void setFadeListener(FadeListener listener)
    {
        mixer.setFadeListener(listener);
    }

    @Override
    public final int play(PcmBuffer buffer, double gain, double pan, double pitch, double lowPass, boolean looping)
    {
        return play(buffer, gain, pan, pitch, lowPass, Audio.MIN_REVERB_SEND, looping);
    }

    @Override
    public final int play(PcmBuffer buffer,
                          double gain,
                          double pan,
                          double pitch,
                          double lowPass,
                          double reverbSend,
                          boolean looping)
    {
        VoiceChecks.checkPlay(buffer, gain, pan, pitch, lowPass);
        VoiceChecks.checkReverbSend(reverbSend);
        prepareIfOpen();
        return mixer.play(buffer, gain, pan, pitch, lowPass, reverbSend, looping);
    }

    @Override
    public final int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        return play(stream, gain, pan, pitch, lowPass, Audio.MIN_REVERB_SEND);
    }

    @Override
    public final int play(PcmStream stream, double gain, double pan, double pitch, double lowPass, double reverbSend)
    {
        VoiceChecks.checkPlay(stream, gain, pan, pitch, lowPass);
        VoiceChecks.checkReverbSend(reverbSend);
        prepareIfOpen();
        return mixer.play(stream, gain, pan, pitch, lowPass, reverbSend);
    }

    @Override
    public final void setGain(int voice, double gain)
    {
        mixer.setGain(voice, gain);
    }

    @Override
    public final void setPan(int voice, double pan)
    {
        mixer.setPan(voice, pan);
    }

    @Override
    public final void setPitch(int voice, double pitch)
    {
        mixer.setPitch(voice, pitch);
    }

    @Override
    public final void setLowPass(int voice, double cutoff)
    {
        mixer.setLowPass(voice, cutoff);
    }

    @Override
    public final void setReverbSend(int voice, double send)
    {
        mixer.setReverbSend(voice, send);
    }

    @Override
    public final void setReverb(Reverb reverb)
    {
        mixer.setReverb(reverb);
    }

    @Override
    public final void fade(int voice, double gain, double seconds)
    {
        mixer.fade(voice, gain, seconds);
    }

    @Override
    public final void pause(int voice)
    {
        mixer.pause(voice);
    }

    @Override
    public final void resume(int voice)
    {
        mixer.resume(voice);
    }

    /**
     * Pauses the output: the mixer holds every voice and writes silence, so that the output keeps its pace. A backend
     * that holds its device too overrides it.
     */
    @Override
    public void pauseOutput()
    {
        mixer.pauseOutput();
    }

    /**
     * Resumes the output; a backend that holds its device too overrides it.
     */
    @Override
    public void resumeOutput()
    {
        mixer.resumeOutput();
    }

    @Override
    public final void stop(int voice)
    {
        mixer.stop(voice);
    }

    @Override
    public final boolean isPlaying(int voice)
    {
        return mixer.isPlaying(voice);
    }

    /**
     * Stops every voice, closes the output and waits for the end of the mixing thread, at most one second; no effect if
     * already closed. A backend overriding it calls it.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            mixer.close();
            output.close();
            join();
            releaseOutput();
        }
    }

    /**
     * Prepares the output for a voice, unless closed: the mixer then refuses the voice.
     */
    private void prepareIfOpen()
    {
        if (!closed)
        {
            prepareVoice();
        }
    }

    /**
     * Waits for the end of the mixing thread, if it was started.
     */
    private void join()
    {
        if (thread != null)
        {
            try
            {
                thread.join(CLOSE_TIMEOUT_MILLIS);
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Runs the mixing, on its thread.
     */
    private void run()
    {
        enterThread();
        loop.run();
    }
}
