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
package com.b3dgs.lionengine.audio.android;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Process;

/**
 * Audio device over one {@code AudioTrack} in streaming mode: 16-bit PCM stereo at the output rate of the device, with
 * the usage of games, and the audio focus through {@link AndroidFocus} (ADR-0126).
 *
 * <p>
 * The track buffer holds at least the frames asked, or the minimum of the device if larger. A write blocks until the
 * track accepted every byte; while the track is paused, the writes wait for {@link #play()} or {@link #close()}
 * without calling the track, so that the mixing thread sleeps. A pause or a stop interrupts a blocked write, which then
 * fails with a negative status when it wrote nothing ({@code -EINTR}, seen on API 21 and 22, below the minimum of the
 * engine): the write waits and goes on, and only three failures in a row while the track plays, a dead track, end the
 * mixing. {@link #close()} stops the track, which interrupts a blocked write, and {@link #release()} frees it once the
 * mixing thread has ended. The played frames are the playback head position of the track, an unsigned 32-bit count
 * extended to 64 bits.
 * </p>
 *
 * <p>
 * The track asks for the low latency output of the device: without it, a device may play a game through its output for
 * music, which holds much more sound. When the device gives it, the track is filled with the frames asked only, even if
 * its minimum is larger, and one more step of frames each time it ran dry (ADR-0623).
 * </p>
 */
final class AndroidTrack implements AndroidAudioDevice
{
    /** Bytes of a frame: two channels of 16 bits. */
    private static final int FRAME_BYTES = 2 * (Short.SIZE / Byte.SIZE);
    /** Sample rate used when the device reports none, in Hz: the desktop rate. */
    private static final int FALLBACK_RATE = 44_100;
    /** Mask of an unsigned 32-bit position. */
    private static final long POSITION_MASK = 0xFFFF_FFFFL;
    /** Message of a track that cannot be created. */
    private static final String MESSAGE_TRACK = "No Android audio track at ";
    /** Failed writes in a row while the track plays that end the mixing: a dead track. */
    private static final int MAX_FAILURES = 3;

    /**
     * Opens and plays a track at the output rate of the device.
     *
     * @param context The context, for the audio manager.
     * @param frames The frames the track buffer holds at least.
     * @param step The frames added to what a low latency track holds each time it ran dry.
     * @return The device, its track playing.
     * @throws IllegalStateException If the track cannot be created.
     */
    static AndroidTrack open(Context context, int frames, int step)
    {
        final AudioManager manager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        final int reported = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        final int rate = reported > 0 ? reported : FALLBACK_RATE;
        final int minimum = AudioTrack.getMinBufferSize(rate,
                                                        AudioFormat.CHANNEL_OUT_STEREO,
                                                        AudioFormat.ENCODING_PCM_16BIT);
        final int bytes = Math.max(minimum, frames * FRAME_BYTES);
        final AudioAttributes attributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build();
        final AudioFormat format = new AudioFormat.Builder().setSampleRate(rate)
                                                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                                            .build();
        final AudioTrack track;
        try
        {
            track = new AudioTrack.Builder().setAudioAttributes(attributes)
                                            .setAudioFormat(format)
                                            .setBufferSizeInBytes(bytes)
                                            .setTransferMode(AudioTrack.MODE_STREAM)
                                            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                                            .build();
        }
        catch (final IllegalArgumentException | UnsupportedOperationException exception)
        {
            throw new IllegalStateException(MESSAGE_TRACK + rate + " Hz: " + exception.getMessage(), exception);
        }
        if (track.getState() != AudioTrack.STATE_INITIALIZED)
        {
            track.release();
            throw new IllegalStateException(MESSAGE_TRACK + rate + " Hz: not initialized");
        }
        if (track.getPerformanceMode() == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        {
            track.setBufferSizeInFrames(frames);
        }
        track.play();
        return new AndroidTrack(track, new AndroidFocus(manager, attributes), rate, step);
    }

    /** The track. */
    private final AudioTrack track;
    /** The audio focus. */
    private final AndroidFocus focus;
    /** The sample rate, in Hz. */
    private final int rate;
    /** The frames added to what the track holds each time it ran dry. */
    private final int step;
    /** The times the track ran dry, as last read by the mixing thread. */
    private int underruns;
    /** The frames played, extended to 64 bits. */
    private long played;
    /** The last playback head position read. */
    private int head;
    /** {@code true} while paused. */
    private boolean paused;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the device.
     *
     * @param track The track, playing.
     * @param focus The audio focus.
     * @param rate The sample rate, in Hz.
     * @param step The frames added to what the track holds each time it ran dry.
     */
    private AndroidTrack(AudioTrack track, AndroidFocus focus, int rate, int step)
    {
        this.track = track;
        this.focus = focus;
        this.rate = rate;
        this.step = step;
    }

    @Override
    public int getSampleRate()
    {
        return rate;
    }

    @Override
    public void raisePriority()
    {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
    }

    @Override
    public boolean write(byte[] data, int length)
    {
        int offset = 0;
        int failures = 0;
        boolean open = true;
        while (open && offset < length)
        {
            open = awaitPlaying();
            if (open)
            {
                final int written = track.write(data, offset, length - offset);
                if (written >= 0)
                {
                    offset += written;
                    failures = 0;
                }
                else
                {
                    failures++;
                    open = isInterrupted() || failures < MAX_FAILURES;
                }
            }
        }
        if (open)
        {
            holdMore();
        }
        return open;
    }

    @Override
    public synchronized long getPlayedFrames()
    {
        if (!closed)
        {
            final int position = track.getPlaybackHeadPosition();
            played += (position - head) & POSITION_MASK;
            head = position;
        }
        return played;
    }

    @Override
    public synchronized void play()
    {
        if (!closed)
        {
            track.play();
            paused = false;
            notifyAll();
        }
    }

    @Override
    public synchronized void pause()
    {
        if (!closed)
        {
            paused = true;
            track.pause();
        }
    }

    @Override
    public boolean requestFocus(AndroidFocusListener listener)
    {
        return focus.request(listener);
    }

    @Override
    public void abandonFocus()
    {
        focus.abandon();
    }

    @Override
    public synchronized void close()
    {
        if (!closed)
        {
            getPlayedFrames();
            closed = true;
            notifyAll();
            track.stop();
        }
    }

    @Override
    public void release()
    {
        track.release();
    }

    /**
     * Lets the track hold more frames when it ran dry since the last call, up to its capacity.
     */
    private void holdMore()
    {
        final int count = track.getUnderrunCount();
        if (count != underruns)
        {
            underruns = count;
            track.setBufferSizeInFrames(Math.min(track.getBufferSizeInFrames() + step, track.getBufferCapacityInFrames()));
        }
    }

    /**
     * Tells whether a failed write comes from a pause or a stop of the track rather than from the track itself.
     *
     * @return {@code true} while paused or once closed.
     */
    private synchronized boolean isInterrupted()
    {
        return paused || closed;
    }

    /**
     * Waits while the track is paused.
     *
     * @return {@code true} to write, {@code false} once closed or interrupted.
     */
    private synchronized boolean awaitPlaying()
    {
        boolean open = !closed;
        while (open && paused)
        {
            try
            {
                wait();
                open = !closed;
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
                open = false;
            }
        }
        return open;
    }
}
