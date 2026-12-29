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

import java.util.Arrays;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FadeListener;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.VoiceChecks;
import com.b3dgs.lionengine.audio.VoiceListener;

/**
 * Software mixer of the audio backends: the voices, their controls, and the mixing of one audio buffer at a time into
 * 16-bit signed little-endian stereo (ADR-0018, ADR-0069, ADR-0070, ADR-0071, ADR-0126, ADR-0213, ADR-0597).
 *
 * <p>
 * It implements the backend SPI without thread or output, so that its mixing is tested headless: {@link #mix(byte[])}
 * is called by a {@link MixLoop} on the mixing thread of a backend ({@code JavaSoundBackend} on the desktop,
 * {@code AndroidAudioBackend} on Android), or by a test as its clock. Every voice is mixed into a double accumulator,
 * times its gain read once per buffer, then the sum is clipped to 16 bits. A voice that ends during a buffer, or whose
 * stream throws an unchecked exception (ADR-0072), is freed at once and its end is posted to the inbox from the mixing
 * thread, with an event taken from a pool, so that mixing allocates nothing. The pool grows, if ever, on the runtime
 * thread at a play or a fade.
 * </p>
 *
 * <p>
 * Conversion: every sound is converted to the output as it is mixed, never ahead: a mono sound is played on both
 * channels, a sound of another sample rate is resampled by linear interpolation, and each voice reads its sound
 * through a window of 1,024 frames, copied from the buffer or pulled from the stream (ADR-0070). The pitch of a voice
 * multiplies its resampling step; each frame goes through the one-pole low-pass filter of the voice, then is scaled by
 * its gain and the balance of its pan (ADR-0213). The pan, the pitch and the cutoff, as the gain, are read once per
 * buffer, when the voice is claimed.
 * </p>
 *
 * <p>
 * Reverberation: each voice adds its part, its reverb send, to one channel of the size of a buffer, from which one
 * {@link Reverberator} adds the echoes of the place to the sum of the voices, before the clipping. The echoes of a
 * voice that ended or was stopped go on; the pause of the output holds them (ADR-0597).
 * </p>
 *
 * <p>
 * A fade lasts its duration rounded up to whole buffers, at least one: each buffer of the ramp, before it is mixed,
 * moves the gain of its voice linearly toward the target, and once its last buffer is mixed at the target, the
 * completion is posted from the mixing thread with an event of the same pool. The pool keeps a free event for every
 * voice playing and every fade running, so that both posts always find one. A completion posted, then followed by a new
 * fade of its voice before its delivery, is dropped at the delivery (ADR-0464).
 * </p>
 *
 * <p>
 * Threads: the controls are called on the runtime thread, {@link #mix(byte[])} on the mixing thread. One lock guards
 * the voices and their states, and the mixing thread never holds it while it reads a sound: for each voice it takes
 * the lock to move the fade, read the gain and claim the voice, releases it to read the buffer or pull the stream,
 * and takes it again to free the voice and post its end. So a control never waits for a stream to decode, with one
 * exception: {@link #stop(int)} and {@link #pause(int)} of the voice being read at that instant, and
 * {@link #pauseOutput()} and {@link #close()} while any voice is being read, wait for the end of that read (one
 * buffer of one voice), because a stream must not be read once its voice is stopped or paused ({@link PcmStream},
 * ADR-0160). A control that returns is seen by the mixing from the next buffer of its voice. The listeners
 * are set and called on the runtime thread only. Lifecycle: the backend that creates the mixer closes it; once closed,
 * {@link #mix(byte[])} returns {@code false} and a play throws.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoftwareMixer implements AudioBackend
{
    /** Bits of a byte, to split a sample into its two bytes. */
    private static final int BYTE_BITS = Byte.SIZE;
    /** Bytes of a stereo frame. */
    private static final int FRAME_BYTES = PcmFormat.STEREO * (Short.SIZE / Byte.SIZE);
    /** Message of a closed mixer. */
    private static final String MESSAGE_CLOSED = "Audio mixer closed";

    /** The lock of the voices, the pool and the states; never held while a voice is mixed. */
    private final ReentrantLock lock = new ReentrantLock();
    /** Signaled each time the mixing thread is done with the voice it was mixing. */
    private final Condition mixed = lock.newCondition();
    /** The inbox receiving the ends. */
    private final Inbox inbox;
    /** The voices, free or playing. */
    private final MixVoice[] voices;
    /** The accumulator of one buffer, interleaved stereo. */
    private final double[] accumulator;
    /** The reverberation, mixing thread only. */
    private final Reverberator reverberator;
    /** The place whose echoes are heard. */
    private Reverb reverb = Reverb.ROOM;
    /** The frames of one buffer. */
    private final int bufferFrames;
    /** The sample rate of the output, in Hz. */
    private final int outputRate;
    /** The pool of end events: the free ones are in {@code [0, freeEnds)}. */
    private VoiceEnd[] ends;
    /** The free end events. */
    private int freeEnds;
    /** The listener, runtime thread only. */
    private VoiceListener listener;
    /** The fade listener, runtime thread only. */
    private FadeListener fadeListener;
    /** The voices fading. */
    private int fading;
    /** The next voice number. */
    private int nextVoice = 1;
    /** The voices playing. */
    private int playing;
    /** The frames mixed since the creation. */
    private long mixedFrames;
    /** {@code true} while the output is paused. */
    private boolean outputPaused;
    /** {@code true} once closed. */
    private boolean closed;
    /** The last unchecked failure of a stream, for the tests. */
    private RuntimeException streamFailure;
    /** The voice the mixing thread is mixing outside the lock, {@code null} between two voices. */
    private MixVoice mixing;
    /** The failure of the stream of the voice being mixed, mixing thread only. */
    private RuntimeException mixFailure;
    /** The number of the voice claimed, mixing thread only. */
    private int claimedNumber;
    /** The gain of the voice claimed for its buffer, mixing thread only. */
    private double claimedGain;
    /** The fade of the claimed voice that reached its target now, {@code 0} if none, mixing thread only. */
    private int claimedFade;

    /**
     * Creates a mixer, open, with every voice free.
     *
     * @param inbox The inbox of the loop, receiving the ends of the voices and of their fades (never {@code null}).
     * @param maxVoices The voice limit (positive); a backend keeps it above the short-voice limit of {@code Audio}, so
     *            that the long sounds have voices (ADR-0070).
     * @param outputRate The sample rate of the output, in Hz (positive); every sound is resampled to it.
     * @param bufferFrames The frames of one mixed buffer (positive): the step of a gain change and of a fade.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or a value is not positive.
     */
    public SoftwareMixer(Inbox inbox, int maxVoices, int outputRate, int bufferFrames)
    {
        if (inbox == null || maxVoices <= 0 || outputRate <= 0 || bufferFrames <= 0)
        {
            throw new IllegalArgumentException("Invalid mixer: " + maxVoices + " voices, " + bufferFrames + " frames");
        }
        this.inbox = inbox;
        this.bufferFrames = bufferFrames;
        this.outputRate = outputRate;
        reverberator = new Reverberator(outputRate, bufferFrames);
        voices = new MixVoice[maxVoices];
        for (int i = 0; i < maxVoices; i++)
        {
            voices[i] = new MixVoice(outputRate, reverberator.getInput());
        }
        accumulator = new double[bufferFrames * PcmFormat.STEREO];
        ends = new VoiceEnd[maxVoices];
        for (int i = 0; i < maxVoices; i++)
        {
            ends[i] = new VoiceEnd(this);
        }
        freeEnds = maxVoices;
    }

    /**
     * Returns the size of a mixed buffer: its frames times 4 bytes (two channels of 16 bits).
     *
     * @return The bytes {@link #mix(byte[])} writes.
     */
    public int getBufferBytes()
    {
        return bufferFrames * FRAME_BYTES;
    }

    /**
     * Returns the frames mixed so far: the output frame at which a voice played now starts. Any thread.
     *
     * @return The frames mixed since the creation, silent buffers included.
     */
    public long getMixedFrames()
    {
        lock.lock();
        try
        {
            return mixedFrames;
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Mixes the next buffer, on the mixing thread: every playing voice that is not paused, silence while the output is
     * paused; posts the ends of the voices and of the fades that end during it. Allocates nothing.
     *
     * @param target The bytes of the buffer, 16-bit signed little-endian interleaved stereo, at least
     *            {@link #getBufferBytes()} long (never {@code null}).
     * @return {@code true} if mixed, {@code false} once closed, and {@code target} is left as it is.
     * @throws IllegalArgumentException If {@code target} is {@code null} or too short; nothing is mixed then.
     */
    public boolean mix(byte[] target)
    {
        if (target == null || target.length < getBufferBytes())
        {
            throw new IllegalArgumentException("Mix target null or shorter than " + getBufferBytes() + " bytes");
        }
        final boolean silent;
        final Reverb place;
        boolean open;
        lock.lock();
        try
        {
            open = !closed;
            silent = outputPaused;
            place = reverb;
        }
        finally
        {
            lock.unlock();
        }
        if (open)
        {
            Arrays.fill(accumulator, 0.0);
            if (!silent)
            {
                mixVoices(place);
            }
            lock.lock();
            try
            {
                open = !closed;
                if (open)
                {
                    mixedFrames += bufferFrames;
                }
            }
            finally
            {
                lock.unlock();
            }
            if (open)
            {
                write(target);
            }
        }
        return open;
    }

    /**
     * Mixes every voice into the accumulator, then the echoes of what they sent to the reverberation.
     *
     * @param place The place whose echoes are heard.
     */
    private void mixVoices(Reverb place)
    {
        reverberator.clearInput();
        for (final MixVoice voice : voices)
        {
            mixVoice(voice);
        }
        reverberator.set(place);
        reverberator.mix(accumulator);
    }

    /**
     * Gives back an end event and calls the listener of its kind, on the runtime thread; the end of a fade that a newer
     * fade of its voice replaced is dropped.
     *
     * @param end The event delivered.
     */
    void deliver(VoiceEnd end)
    {
        final int voice;
        final int fade;
        final boolean replaced;
        lock.lock();
        try
        {
            voice = end.getVoice();
            fade = end.getFade();
            final MixVoice found = find(voice);
            replaced = found != null && found.getFades() != fade;
            ends[freeEnds] = end;
            freeEnds++;
        }
        finally
        {
            lock.unlock();
        }
        final VoiceListener currentListener = listener;
        final FadeListener currentFadeListener = fadeListener;
        if (fade == VoiceEnd.NO_FADE && currentListener != null)
        {
            currentListener.onVoiceEnded(voice);
        }
        else if (fade != VoiceEnd.NO_FADE && !replaced && currentFadeListener != null)
        {
            currentFadeListener.onFadeEnded(voice);
        }
    }

    /**
     * Returns the last unchecked failure of a stream, which ended its voice, for the tests.
     *
     * @return The failure, {@code null} if none.
     */
    RuntimeException getStreamFailure()
    {
        lock.lock();
        try
        {
            return streamFailure;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public int getMaxVoices()
    {
        return voices.length;
    }

    @Override
    public void setVoiceListener(VoiceListener listener)
    {
        this.listener = listener;
    }

    @Override
    public void setFadeListener(FadeListener listener)
    {
        fadeListener = listener;
    }

    @Override
    public int play(PcmBuffer buffer, double gain, double pan, double pitch, double lowPass, boolean looping)
    {
        return play(buffer, gain, pan, pitch, lowPass, Audio.MIN_REVERB_SEND, looping);
    }

    @Override
    public int play(PcmBuffer buffer,
                    double gain,
                    double pan,
                    double pitch,
                    double lowPass,
                    double reverbSend,
                    boolean looping)
    {
        VoiceChecks.checkPlay(buffer, gain, pan, pitch, lowPass);
        VoiceChecks.checkReverbSend(reverbSend);
        lock.lock();
        try
        {
            final MixVoice voice = take();
            int number = NO_VOICE;
            if (voice != null)
            {
                number = nextVoice;
                voice.start(number, buffer, gain, looping);
                started(voice, pan, pitch, lowPass, reverbSend);
            }
            return number;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        return play(stream, gain, pan, pitch, lowPass, Audio.MIN_REVERB_SEND);
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass, double reverbSend)
    {
        VoiceChecks.checkPlay(stream, gain, pan, pitch, lowPass);
        VoiceChecks.checkReverbSend(reverbSend);
        lock.lock();
        try
        {
            final MixVoice voice = take();
            int number = NO_VOICE;
            if (voice != null)
            {
                number = nextVoice;
                voice.start(number, stream, gain);
                started(voice, pan, pitch, lowPass, reverbSend);
            }
            return number;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setGain(int voice, double gain)
    {
        VoiceChecks.checkGain(gain);
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                found.setGain(gain);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void fade(int voice, double gain, double seconds)
    {
        VoiceChecks.checkGain(gain);
        VoiceChecks.checkSeconds(seconds);
        final long buffers = Math.max(1L, (long) Math.ceil(seconds * outputRate / bufferFrames));
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                if (!found.isFading())
                {
                    fading++;
                    growEnds();
                }
                found.fade(gain, buffers);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setPan(int voice, double pan)
    {
        VoiceChecks.checkPan(pan);
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                found.setPan(pan);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setPitch(int voice, double pitch)
    {
        VoiceChecks.checkPitch(pitch);
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                found.setPitch(pitch);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setLowPass(int voice, double cutoff)
    {
        VoiceChecks.checkLowPass(cutoff);
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                found.setLowPass(cutoff);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setReverbSend(int voice, double send)
    {
        VoiceChecks.checkReverbSend(send);
        lock.lock();
        try
        {
            final MixVoice found = find(voice);
            if (found != null)
            {
                found.setReverbSend(send);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void setReverb(Reverb reverb)
    {
        Checks.notNull(reverb, "Reverb");
        lock.lock();
        try
        {
            this.reverb = reverb;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void pause(int voice)
    {
        setPaused(voice, true);
    }

    @Override
    public void resume(int voice)
    {
        setPaused(voice, false);
    }

    @Override
    public void pauseOutput()
    {
        lock.lock();
        try
        {
            outputPaused = !closed;
            awaitMixed(null);
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void resumeOutput()
    {
        lock.lock();
        try
        {
            outputPaused = false;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void stop(int voice)
    {
        lock.lock();
        try
        {
            MixVoice found = find(voice);
            if (found != null && found == mixing)
            {
                // The mixing thread is reading this voice: its stream must not be read once stop returns.
                awaitMixed(found);
                found = find(voice);
            }
            if (found != null)
            {
                free(found);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public boolean isPlaying(int voice)
    {
        lock.lock();
        try
        {
            return find(voice) != null;
        }
        finally
        {
            lock.unlock();
        }
    }

    @Override
    public void close()
    {
        lock.lock();
        try
        {
            closed = true;
            outputPaused = false;
            awaitMixed(null);
            for (final MixVoice voice : voices)
            {
                if (voice.getVoice() != NO_VOICE)
                {
                    free(voice);
                }
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Gives a voice that starts its controls, in force from its first buffer, and moves to the next voice number.
     *
     * @param voice The voice, started.
     * @param pan The pan, checked.
     * @param pitch The pitch, checked.
     * @param lowPass The cutoff, checked.
     * @param reverbSend The reverb send, checked.
     */
    private void started(MixVoice voice, double pan, double pitch, double lowPass, double reverbSend)
    {
        nextVoice++;
        voice.setPan(pan);
        voice.setPitch(pitch);
        voice.setLowPass(lowPass);
        voice.setReverbSend(reverbSend);
        voice.latch();
    }

    /**
     * Pauses or resumes a playing voice.
     *
     * @param voice The voice.
     * @param paused {@code true} to pause.
     */
    private void setPaused(int voice, boolean paused)
    {
        lock.lock();
        try
        {
            MixVoice found = find(voice);
            if (paused && found != null && found == mixing)
            {
                // The mixing thread is reading this voice: a paused stream must not be read once pause returns.
                awaitMixed(found);
                found = find(voice);
            }
            if (found != null)
            {
                found.setPaused(paused);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Takes a free voice, under the lock, and makes sure the pool has an end event for every playing voice.
     *
     * @return The voice, counted as playing, {@code null} if every voice is busy.
     * @throws IllegalStateException If closed.
     */
    private MixVoice take()
    {
        if (closed)
        {
            throw new IllegalStateException(MESSAGE_CLOSED);
        }
        MixVoice free = null;
        for (int i = 0; i < voices.length && free == null; i++)
        {
            if (voices[i].getVoice() == NO_VOICE)
            {
                free = voices[i];
            }
        }
        if (free != null)
        {
            playing++;
            growEnds();
        }
        return free;
    }

    /**
     * Grows the pool of end events when it has fewer free events than playing voices and running fades, which happens
     * only when ends are not delivered while voices keep being played or faded.
     */
    private void growEnds()
    {
        if (freeEnds < playing + fading)
        {
            final VoiceEnd[] grown = Arrays.copyOf(ends, ends.length * 2);
            final int added = grown.length - ends.length;
            System.arraycopy(grown, 0, grown, added, freeEnds);
            for (int i = 0; i < added; i++)
            {
                grown[i] = new VoiceEnd(this);
            }
            ends = grown;
            freeEnds += added;
        }
    }

    /**
     * Finds a playing voice, under the lock, or in a test that mixes on its own thread.
     *
     * @param voice The voice number.
     * @return The voice, {@code null} if it does not play.
     */
    MixVoice find(int voice)
    {
        MixVoice found = null;
        for (int i = 0; i < voices.length && found == null && voice != NO_VOICE; i++)
        {
            if (voices[i].getVoice() == voice)
            {
                found = voices[i];
            }
        }
        return found;
    }

    /**
     * Frees a playing voice, under the lock, without end.
     *
     * @param voice The voice.
     */
    private void free(MixVoice voice)
    {
        if (voice.isFading())
        {
            fading--;
        }
        voice.release();
        playing--;
    }

    /**
     * Mixes one voice into the accumulator, if it plays and is not paused: under the lock, moves its fade, reads its
     * gain and claims it; without the lock, reads its sound, so that a slow stream holds no control back; under the
     * lock again, frees it if it ended and posts its end or the end of its fade. A voice that ends during the last
     * buffer of its fade posts its end only.
     *
     * <p>
     * A claimed voice is always given back, even when its read throws an {@link Error}, which leaves this mixer and
     * ends the mixing thread: the voice ends, and no control waits for a read that is over (ADR-0464).
     * </p>
     *
     * @param voice The voice.
     */
    private void mixVoice(MixVoice voice)
    {
        if (claim(voice))
        {
            boolean ended = true;
            try
            {
                ended = read(voice, claimedGain);
            }
            finally
            {
                settle(voice, ended);
            }
        }
    }

    /**
     * Claims a voice for the mixing thread, under the lock, if it plays, is not paused, and the output was not paused
     * nor the mixer closed since this buffer started: moves its fade and keeps its number and its gain for the buffer.
     *
     * @param voice The voice.
     * @return {@code true} if the voice is claimed and must be read.
     */
    private boolean claim(MixVoice voice)
    {
        lock.lock();
        try
        {
            final int number = voice.getVoice();
            final boolean claimed = number != NO_VOICE && !voice.isPaused() && !closed && !outputPaused;
            if (claimed)
            {
                claimedFade = voice.step() ? voice.getFades() : VoiceEnd.NO_FADE;
                claimedNumber = number;
                claimedGain = voice.getGain();
                voice.latch();
                mixing = voice;
            }
            return claimed;
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Gives a claimed voice back, under the lock: wakes the controls waiting for it, frees it if it ended and posts its
     * end, or the end of its fade. A fade that reached its target is counted as running until here, so that the pool
     * keeps its event while the voice is read without the lock (ADR-0464).
     *
     * @param voice The voice read.
     * @param ended {@code true} if it ended during this buffer.
     */
    private void settle(MixVoice voice, boolean ended)
    {
        lock.lock();
        try
        {
            mixing = null;
            mixed.signalAll();
            if (mixFailure != null)
            {
                streamFailure = mixFailure;
                mixFailure = null;
            }
            if (claimedFade != VoiceEnd.NO_FADE)
            {
                fading--;
            }
            if (ended)
            {
                free(voice);
                post(claimedNumber, VoiceEnd.NO_FADE);
            }
            else if (claimedFade != VoiceEnd.NO_FADE)
            {
                post(claimedNumber, claimedFade);
            }
        }
        finally
        {
            lock.unlock();
        }
    }

    /**
     * Reads the sound of a claimed voice into the accumulator, without the lock; a voice whose stream throws an
     * unchecked exception ends there, so that the mixing thread keeps mixing the other voices (ADR-0072). The frames
     * it added before the failure stay in the buffer.
     *
     * @param voice The voice, claimed by the mixing thread.
     * @param gain The gain of the voice for this buffer.
     * @return {@code true} if the voice ended during this buffer.
     */
    private boolean read(MixVoice voice, double gain)
    {
        boolean ended;
        try
        {
            ended = voice.mix(accumulator, bufferFrames, gain);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            // A failing stream must not end the mixing thread: its voice ends as if its stream had ended (ADR-0072),
            // and the failure is kept for the tests only, since the engine reports its own stream failures.
            mixFailure = exception;
            ended = true;
        }
        return ended;
    }

    /**
     * Waits, under the lock, until the mixing thread is done with a voice, so that its sound is read by no one once
     * the caller frees or pauses it. Not interruptible: the wait is at most the reading of one buffer of that voice.
     *
     * @param voice The voice, {@code null} for any voice.
     */
    private void awaitMixed(MixVoice voice)
    {
        while (mixing != null && (voice == null || mixing == voice))
        {
            mixed.awaitUninterruptibly();
        }
    }

    /**
     * Posts the end of a voice or of its fade with an event of the pool, under the lock; a rejected event goes back to
     * the pool and the end is lost, as the inbox counts it.
     *
     * @param voice The voice.
     * @param fade The number of its fade that ended, {@link VoiceEnd#NO_FADE} for its own end.
     */
    private void post(int voice, int fade)
    {
        freeEnds--;
        final VoiceEnd end = ends[freeEnds];
        end.set(voice, fade);
        if (!inbox.post(end))
        {
            freeEnds++;
        }
    }

    /**
     * Writes the accumulator to bytes, clipped to 16 bits, little-endian.
     *
     * @param target The bytes.
     */
    private void write(byte[] target)
    {
        for (int i = 0; i < accumulator.length; i++)
        {
            final int sample = (int) Math.clamp(accumulator[i], Short.MIN_VALUE, Short.MAX_VALUE);
            target[i * 2] = (byte) sample;
            target[i * 2 + 1] = (byte) (sample >> BYTE_BITS);
        }
    }
}
