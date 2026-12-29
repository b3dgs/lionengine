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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;

/**
 * One voice of the {@link SoftwareMixer}: its sound, gain, fade, looping, pause, pan, pitch, low-pass filter, and its
 * position in the sound (ADR-0070, ADR-0071, ADR-0213).
 *
 * <p>
 * The voice reads its sound through a window of {@link #WINDOW_FRAMES} frames, copied from the buffer or pulled from
 * the stream, so that it allocates nothing while mixing. It converts its sound to the output format as it mixes: a
 * mono sound is played on both channels, and a sound of another sample rate is resampled by linear interpolation
 * between two frames, its position advancing by a fixed-point step of {@link #FRACTION_BITS} fractional bits per
 * output frame. A sound of the output rate is copied as it is. The pitch multiplies that step, so that the sound is
 * read faster or slower, from where it is.
 * </p>
 *
 * <p>
 * Each frame read goes through a one-pole {@link LowPassFilter}; the filter starts at rest with the voice and keeps
 * its state when its cutoff changes. The frame is then
 * scaled by the gain and by the balance of the pan: the left channel by {@code min(1, 1 - pan)}, the right one by
 * {@code min(1, 1 + pan)}.
 * </p>
 *
 * <p>
 * The part of the voice sent to the reverberation is the mean of its two channels, as it is heard, times its reverb
 * send: a farther or quieter sound sends less (ADR-0597).
 * </p>
 *
 * <p>
 * A fade ramps the gain once per mixed buffer, by {@link #step()}, as {@link FadedGain} tells.
 * </p>
 *
 * <p>
 * Not thread-safe: the mixer calls it under its lock, except {@link #mix(double[], int, double)}. The pan, the pitch,
 * the cutoff and the reverb send set by the runtime thread are copied to the values the mixing reads by
 * {@link #latch()}, under the lock, when the voice is claimed for a buffer.
 * </p>
 */
final class MixVoice
{
    /** Frames of the window through which the sound is read. */
    static final int WINDOW_FRAMES = 1_024;
    /** Fractional bits of the position in the sound. */
    static final int FRACTION_BITS = 16;
    /** Mask of the fractional part of a position. */
    private static final long FRACTION_MASK = (1L << FRACTION_BITS) - 1L;
    /** Factor turning a fractional part into a weight in {@code [0, 1)}. */
    private static final double FRACTION_SCALE = 1.0 / (1L << FRACTION_BITS);
    /** Frames of a stream before its end is read. */
    private static final long UNKNOWN_FRAMES = Long.MAX_VALUE;

    /** The window: frames of the sound from {@link #windowFirst}, interleaved. */
    private final short[] window = new short[WINDOW_FRAMES * PcmFormat.STEREO];
    /** The sample rate of the output, in Hz. */
    private final int outputRate;
    /** The buffer played, {@code null} for a stream or a free voice. */
    private PcmBuffer buffer;
    /** The stream played, {@code null} for a buffer or a free voice. */
    private PcmStream stream;
    /** The voice number, {@code 0} when free. */
    private int voice;
    /** The channels of the sound. */
    private int channels;
    /** The frames of the sound; for a stream, unknown until it returned fewer frames than asked. */
    private long frames;
    /** The position in the sound, in frames with {@link #FRACTION_BITS} fractional bits. */
    private long position;
    /** The step of the position per output frame. */
    private long step;
    /** The frame of the sound at the start of the window. */
    private long windowFirst;
    /** The frames in the window. */
    private int windowFrames;
    /** {@code true} when the buffer loops. */
    private boolean looping;
    /** {@code true} when the voice is paused on its own. */
    private boolean paused;
    /** {@code true} once the stream returned fewer frames than asked: it is never read again. */
    private boolean exhausted;
    /** The gain and its fade, stepped once per mixed buffer. */
    private final FadedGain gain = new FadedGain();
    /** The first frame of a looping buffer, left then right, the neighbor of its last frame. */
    private final short[] firstFrame = new short[PcmFormat.STEREO];
    /** The step of the position per output frame at the normal pitch, with its fractional bits. */
    private double baseStep;
    /** The pan, set under the lock. */
    private double pan;
    /** The pitch, set under the lock. */
    private double pitch;
    /** What the voices send to the reverberation, one sample for each frame of the buffer being mixed. */
    private final double[] sends;
    /** The reverb send, set under the lock. */
    private double reverbSend;
    /** The scale of the sum of the two channels sent to the reverberation, latched from the send. */
    private double sendScale;
    /** The scale of the left channel for the buffer being mixed, latched from the pan. */
    private double leftScale;
    /** The scale of the right channel for the buffer being mixed, latched from the pan. */
    private double rightScale;
    /** The low-pass filter. */
    private final LowPassFilter filter = new LowPassFilter();

    /**
     * Creates a free voice.
     *
     * @param outputRate The sample rate of the output, in Hz.
     * @param sends The samples sent to the reverberation, shared by the voices, one for each frame of a buffer.
     */
    MixVoice(int outputRate, double[] sends)
    {
        this.outputRate = outputRate;
        this.sends = sends;
    }

    /**
     * Starts playing a buffer.
     *
     * @param number The voice number (positive).
     * @param sound The buffer.
     * @param voiceGain The gain.
     * @param loop {@code true} to loop.
     */
    void start(int number, PcmBuffer sound, double voiceGain, boolean loop)
    {
        start(number, sound.getFormat(), voiceGain);
        buffer = sound;
        frames = sound.getFrames();
        looping = loop && frames > 0;
        if (looping)
        {
            sound.readFrames(0, window, 0, 1);
            firstFrame[0] = window[0];
            firstFrame[1] = window[channels - 1];
        }
    }

    /**
     * Starts playing a stream.
     *
     * @param number The voice number (positive).
     * @param source The stream.
     * @param voiceGain The gain.
     */
    void start(int number, PcmStream source, double voiceGain)
    {
        start(number, source.getFormat(), voiceGain);
        stream = source;
        frames = UNKNOWN_FRAMES;
        looping = false;
    }

    /**
     * Sets the pan, applied from the next mixed buffer.
     *
     * @param voicePan The pan, in {@code [-1, 1]}.
     */
    void setPan(double voicePan)
    {
        pan = voicePan;
    }

    /**
     * Sets the pitch, applied from the next mixed buffer.
     *
     * @param voicePitch The pitch, in {@code [0.5, 2]}.
     */
    void setPitch(double voicePitch)
    {
        pitch = voicePitch;
    }

    /**
     * Sets the cutoff of the low-pass filter, applied from the next mixed buffer, keeping the state of the filter.
     *
     * @param cutoff The cutoff, in Hz, positive; at or above half the output rate, the filter is bypassed.
     */
    void setLowPass(double cutoff)
    {
        filter.setCutoff(cutoff, outputRate);
    }

    /**
     * Sets the part of the voice sent to the reverberation, applied from the next mixed buffer.
     *
     * @param send The send, in {@code [0, 1]}.
     */
    void setReverbSend(double send)
    {
        reverbSend = send;
    }

    /**
     * Copies the pan, the pitch, the cutoff and the reverb send set so far to the values read while mixing the next
     * buffer; called under the lock, when the voice is claimed.
     */
    void latch()
    {
        leftScale = Math.min(1.0, 1.0 - pan);
        rightScale = Math.min(1.0, 1.0 + pan);
        step = Math.max(1L, Math.round(baseStep * pitch));
        sendScale = reverbSend / PcmFormat.STEREO;
        filter.latch();
    }

    /**
     * Returns the pan, for the tests.
     *
     * @return The pan.
     */
    double getPan()
    {
        return pan;
    }

    /**
     * Returns the pitch, for the tests.
     *
     * @return The pitch.
     */
    double getPitch()
    {
        return pitch;
    }

    /**
     * Frees the voice; its sound is no longer referenced, so a stream is never read again.
     */
    void release()
    {
        voice = 0;
        gain.stopFade();
        buffer = null;
        stream = null;
    }

    /**
     * Returns the voice number.
     *
     * @return The voice, {@code 0} when free.
     */
    int getVoice()
    {
        return voice;
    }

    /**
     * Sets the gain, applied from the next mixed buffer.
     *
     * @param voiceGain The gain, in {@code [0, 1]}.
     */
    void setGain(double voiceGain)
    {
        gain.set(voiceGain);
    }

    /**
     * Starts a fade from the current gain, replacing the current one.
     *
     * @param target The target gain, in {@code [0, 1]}.
     * @param buffers The buffers of the ramp (positive).
     */
    void fade(double target, long buffers)
    {
        gain.fade(target, buffers);
    }

    /**
     * Returns the number of the last fade, so that the end of a fade it replaced is told apart.
     *
     * @return The fades started since the voice started, {@code 0} if none.
     */
    int getFades()
    {
        return gain.getFades();
    }

    /**
     * Tells whether the voice is fading.
     *
     * @return {@code true} until its fade reaches its target.
     */
    boolean isFading()
    {
        return gain.isFading();
    }

    /**
     * Moves the fade by one buffer, before the buffer is mixed.
     *
     * @return {@code true} if this buffer is the last one of the fade, at its target gain.
     */
    boolean step()
    {
        return gain.step();
    }

    /**
     * Returns the gain.
     *
     * @return The gain.
     */
    double getGain()
    {
        return gain.get();
    }

    /**
     * Pauses or resumes the voice.
     *
     * @param pause {@code true} to pause.
     */
    void setPaused(boolean pause)
    {
        paused = pause;
    }

    /**
     * Tells whether the voice is paused on its own.
     *
     * @return {@code true} if paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Adds frames of the voice, times a gain, to a stereo mix. Called by the mixing thread without the lock of the
     * mixer, once it claimed the voice: it touches the reading state of the voice only (its position, its window, its
     * sound), never its controls (gain, fade, pause), which the runtime thread changes meanwhile.
     *
     * @param mix The mix, interleaved stereo.
     * @param count The frames to mix.
     * @param voiceGain The gain of the voice for these frames, read under the lock.
     * @return {@code true} if the sound ended during these frames.
     */
    boolean mix(double[] mix, int count, double voiceGain)
    {
        final double leftGain = voiceGain * leftScale;
        final double rightGain = voiceGain * rightScale;
        boolean ended = false;
        int out = 0;
        while (out < count && !ended)
        {
            long index = position >>> FRACTION_BITS;
            if (looping && index >= frames)
            {
                position %= frames << FRACTION_BITS;
                index = position >>> FRACTION_BITS;
            }
            ended = !locate(index);
            if (!ended)
            {
                mixFrame(mix, out * PcmFormat.STEREO, index, leftGain, rightGain);
                position += step;
                out++;
            }
        }
        return ended;
    }

    /**
     * Starts the voice: number, gain, step, centered at the normal pitch, unfiltered, not reverberated, the
     * filter at rest, and an empty window.
     *
     * @param number The voice number.
     * @param format The format of the sound.
     * @param voiceGain The gain.
     */
    private void start(int number, PcmFormat format, double voiceGain)
    {
        voice = number;
        channels = format.channels();
        gain.start(voiceGain);
        baseStep = (double) format.sampleRate() * (1L << FRACTION_BITS) / outputRate;
        pan = Audio.CENTER_PAN;
        pitch = Audio.NORMAL_PITCH;
        reverbSend = Audio.MIN_REVERB_SEND;
        filter.reset();
        latch();
        position = 0L;
        windowFirst = 0L;
        windowFrames = 0;
        exhausted = false;
        paused = false;
    }

    /**
     * Makes a frame and its next one available in the window, if the sound has them.
     *
     * @param index The frame.
     * @return {@code true} if the frame is in the window, {@code false} if the sound ended before it.
     */
    private boolean locate(long index)
    {
        if (index < windowFirst || index + 1L >= windowFirst + windowFrames)
        {
            if (stream == null)
            {
                fillFromBuffer(index);
            }
            else
            {
                fillFromStream(index);
            }
        }
        return index < frames && index < windowFirst + windowFrames;
    }

    /**
     * Copies frames of the buffer to the window, from a frame.
     *
     * @param index The first frame of the window.
     */
    private void fillFromBuffer(long index)
    {
        windowFirst = index;
        windowFrames = Math.clamp(frames - index, 0, WINDOW_FRAMES);
        if (windowFrames > 0)
        {
            buffer.readFrames((int) index, window, 0, windowFrames);
        }
    }

    /**
     * Pulls the next frames of the stream to the window, keeping the frames from a frame on; does nothing once the
     * stream returned fewer frames than asked.
     *
     * @param index The frame that must stay in the window.
     */
    private void fillFromStream(long index)
    {
        if (!exhausted)
        {
            final long end = windowFirst + windowFrames;
            final long first = Math.min(index, end);
            final int kept = (int) (end - first);
            System.arraycopy(window, (int) (first - windowFirst) * channels, window, 0, kept * channels);
            windowFirst = first;
            final int asked = WINDOW_FRAMES - kept;
            final int read = stream.read(window, kept * channels, asked);
            windowFrames = kept + read;
            if (read < asked)
            {
                exhausted = true;
                frames = windowFirst + windowFrames;
            }
        }
    }

    /**
     * Adds one frame, interpolated at the position and filtered, to the mix, and its part to the reverberation.
     *
     * @param mix The mix.
     * @param target The index of the left sample in the mix.
     * @param index The frame at the position.
     * @param leftGain The gain of the left channel for this buffer.
     * @param rightGain The gain of the right channel for this buffer.
     */
    private void mixFrame(double[] mix, int target, long index, double leftGain, double rightGain)
    {
        final int sample = (int) (index - windowFirst) * channels;
        double left = window[sample];
        double right = window[sample + channels - 1];
        final long fraction = position & FRACTION_MASK;
        if (fraction != 0L)
        {
            final double weight = fraction * FRACTION_SCALE;
            final boolean inWindow = index + 1L < windowFirst + windowFrames;
            final int next = sample + channels;
            left += (neighbor(inWindow, next, firstFrame[0], left) - left) * weight;
            right += (neighbor(inWindow, next + channels - 1, firstFrame[1], right) - right) * weight;
        }
        left = filter.left(left) * leftGain;
        right = filter.right(right) * rightGain;
        mix[target] += left;
        mix[target + 1] += right;
        if (sendScale > 0.0)
        {
            sends[target / PcmFormat.STEREO] += (left + right) * sendScale;
        }
    }

    /**
     * Returns the sample after the current one: in the window, the first one of a looping buffer at its end, or the
     * current one at the end of the sound.
     *
     * @param inWindow {@code true} if the next frame is in the window.
     * @param next The index of the next sample in the window.
     * @param first The sample of the first frame of a looping buffer.
     * @param current The current sample.
     * @return The neighbor sample.
     */
    private double neighbor(boolean inWindow, int next, short first, double current)
    {
        final double value;
        if (inWindow)
        {
            value = window[next];
        }
        else if (looping)
        {
            value = first;
        }
        else
        {
            value = current;
        }
        return value;
    }
}
