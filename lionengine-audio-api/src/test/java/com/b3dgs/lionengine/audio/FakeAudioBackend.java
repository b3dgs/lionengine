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
package com.b3dgs.lionengine.audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;

/**
 * Audio backend that plays nothing, for headless tests of the audio logic (ADR-0045, ADR-0065, ADR-0068, ADR-0069,
 * ADR-0071, ADR-0213, REQ-AUDIO-009, REQ-AUDIO-011, REQ-AUDIO-012, REQ-AUDIO-014, REQ-AUDIO-016).
 *
 * <p>
 * Each buffer voice counts down the frames of its sound; each streamed voice pulls the frames of its stream, in pieces
 * of at most {@link #PULL_FRAMES} frames, as a real backend fills its output. {@link #advance(int)} is the clock of the
 * test: it moves every voice forward and posts the end of each one that runs out to the inbox, in the order the voices
 * started. The voice limit is set at creation. What was played is recorded, and the gain, the looping and the pause of
 * each voice playing: a looping buffer voice wraps to its first frame and never ends, a paused voice does not move and
 * its stream is not pulled, and nothing moves while the output is paused. The fake does not mix, so it applies no gain
 * to samples. A fade ramps the gain of its voice linearly over the frames the voice moves, its audio buffer being the
 * frame: a fade of {@code s} seconds lasts {@code ceil(s × rate)} frames of the voice (at least one), the rate being
 * the sample rate of its sound; the voice is at the target gain once they are played, and the completion is then
 * posted to the inbox (ADR-0071). The pan, the pitch and the low-pass cutoff of each voice are recorded; the frames
 * given to {@link #advance(int)} are time, so that a voice of pitch {@code p} moves {@code p} times as many frames of
 * its sound (rounded down, the remainder kept for the next advance), while its fade counts the frames of time
 * (ADR-0213). The stream of a long sound is decoded in time whatever the speed of the test, so it is never silent for a
 * late decoding ({@link StreamPump}, ADR-0473). Not thread-safe: the test drives it from its runtime thread, which also
 * pulls the streams.
 * </p>
 *
 * @since 11.0.0
 */
public final class FakeAudioBackend implements AudioBackend
{
    /** Default voice limit. */
    public static final int DEFAULT_MAX_VOICES = 32;
    /** Largest number of frames pulled from a stream at once, as an output buffer of a real backend. */
    public static final int PULL_FRAMES = 1_024;

    /** Inbox receiving the end events. */
    private final Inbox inbox;
    /** Voice limit. */
    private final int maxVoices;
    /** Playing voices, in start order. */
    private final Map<Integer, Voice> playing = new LinkedHashMap<>();
    /** Every buffer played, in order. */
    private final List<PcmBuffer> played = new ArrayList<>();
    /** Every stream played, in order. */
    private final List<PcmStream> streams = new ArrayList<>();
    /** The frames pulled from the streams, stereo at most. */
    private final short[] scratch = new short[PULL_FRAMES * PcmFormat.STEREO];
    /** Listener of the ended voices, {@code null} if none. */
    private VoiceListener listener;
    /** Listener of the ended fades, {@code null} if none. */
    private FadeListener fadeListener;
    /** Next voice. */
    private int nextVoice = 1;
    /** {@code true} once closed. */
    private boolean closed;
    /** {@code true} while the output is paused. */
    private boolean outputPaused;
    /** The reverberation set. */
    private Reverb reverb = Reverb.ROOM;

    /**
     * Creates a backend of {@link #DEFAULT_MAX_VOICES} voices.
     *
     * @param inbox The inbox receiving the end events (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} is {@code null}.
     */
    public FakeAudioBackend(Inbox inbox)
    {
        this(inbox, DEFAULT_MAX_VOICES);
    }

    /**
     * Creates a backend.
     *
     * @param inbox The inbox receiving the end events (never {@code null}).
     * @param maxVoices The voice limit (positive).
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or the limit is not positive.
     */
    public FakeAudioBackend(Inbox inbox, int maxVoices)
    {
        if (inbox == null || maxVoices <= 0)
        {
            throw new IllegalArgumentException("Invalid fake audio backend: " + maxVoices + " voices");
        }
        this.inbox = inbox;
        this.maxVoices = maxVoices;
    }

    /**
     * Moves every playing voice forward, by the frames times its pitch; each one that runs out ends and its end is
     * posted to the inbox. A streamed
     * voice pulls up to {@code frames} frames from its stream, and runs out when the stream returns fewer frames than
     * asked: a stream that gave exactly its last frame runs out at the next advance, as on a real backend. A looping
     * buffer voice wraps and never runs out; a paused voice does not move; nothing moves while the output is paused.
     *
     * @param frames The number of frames played (not negative).
     * @throws IllegalArgumentException If {@code frames} is negative.
     */
    public void advance(int frames)
    {
        if (frames < 0)
        {
            throw new IllegalArgumentException("Frames must not be negative: " + frames);
        }
        if (outputPaused)
        {
            return;
        }
        final Iterator<Map.Entry<Integer, Voice>> iterator = playing.entrySet().iterator();
        while (iterator.hasNext())
        {
            final Map.Entry<Integer, Voice> entry = iterator.next();
            final Voice voice = entry.getValue();
            if (!voice.paused)
            {
                final int number = entry.getKey().intValue();
                final int moved = voice.move(frames);
                if (voice.stream == null ? countDown(voice, moved) : pull(voice, moved))
                {
                    iterator.remove();
                    inbox.post(() -> deliver(number));
                }
                else if (voice.ramp(frames))
                {
                    final int fade = voice.fades;
                    inbox.post(() -> deliverFade(number, voice, fade));
                }
            }
        }
    }

    /**
     * Returns the buffers played.
     *
     * @return Every buffer given to {@link #play(PcmBuffer, double, boolean)} that got a voice, in order, unmodifiable.
     */
    public List<PcmBuffer> getPlayed()
    {
        return Collections.unmodifiableList(played);
    }

    /**
     * Returns the streams played.
     *
     * @return Every stream given to {@link #play(PcmStream, double)} that got a voice, in order, unmodifiable.
     */
    public List<PcmStream> getStreams()
    {
        return Collections.unmodifiableList(streams);
    }

    /**
     * Returns the frames pulled from the stream of a voice.
     *
     * @param voice The voice.
     * @return The frames pulled so far from its stream, {@code 0} if it is not a playing streamed voice.
     */
    public long getPulledFrames(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? 0L : playingVoice.pulled;
    }

    /**
     * Returns the gain of a voice.
     *
     * @param voice The voice.
     * @return The gain last given to the voice, NaN if it is not playing.
     */
    public double getGain(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? Double.NaN : playingVoice.gain;
    }

    /**
     * Tells whether a voice is fading.
     *
     * @param voice The voice.
     * @return {@code true} if it is a playing voice whose fade did not reach its target yet.
     */
    public boolean isFading(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice != null && playingVoice.fadeLeft > 0L;
    }

    /**
     * Returns the target gain of the fade of a voice.
     *
     * @param voice The voice.
     * @return The gain its fade reaches, NaN if it is not a playing voice that is fading.
     */
    public double getFadeTarget(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null || playingVoice.fadeLeft == 0L ? Double.NaN : playingVoice.fadeTarget;
    }

    /**
     * Tells whether a voice loops.
     *
     * @param voice The voice.
     * @return {@code true} if it is a playing buffer voice played looping.
     */
    public boolean isLooping(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice != null && playingVoice.looping;
    }

    /**
     * Tells whether a voice is paused on its own.
     *
     * @param voice The voice.
     * @return {@code true} if it is a playing voice paused by {@link #pause(int)}.
     */
    public boolean isPaused(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice != null && playingVoice.paused;
    }

    /**
     * Returns the frames a voice played.
     *
     * @param voice The voice.
     * @return The frames it moved forward, across its loops, {@code 0} if it is not playing.
     */
    public long getPlayedFrames(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? 0L : playingVoice.played;
    }

    /**
     * Tells whether the output is paused.
     *
     * @return {@code true} from {@link #pauseOutput()} until {@link #resumeOutput()} or {@link #close()}.
     */
    public boolean isOutputPaused()
    {
        return outputPaused;
    }

    /**
     * Returns the voices playing, for a test of code that keeps the handle of a sound and not its voice.
     *
     * @return The voices that neither ended nor were stopped, in start order, a new list.
     */
    public List<Integer> getPlayingVoices()
    {
        return new ArrayList<>(playing.keySet());
    }

    /**
     * Returns the voices playing a stream, those of the streamed long sounds.
     *
     * @return The streamed voices that neither ended nor were stopped, in start order, a new list.
     */
    public List<Integer> getStreamVoices()
    {
        final List<Integer> voices = new ArrayList<>();
        for (final Map.Entry<Integer, Voice> entry : playing.entrySet())
        {
            if (entry.getValue().stream != null)
            {
                voices.add(entry.getKey());
            }
        }
        return voices;
    }

    /**
     * Returns the number of voices playing.
     *
     * @return The number of voices that neither ended nor were stopped.
     */
    public int getPlayingCount()
    {
        return playing.size();
    }

    /**
     * Tells whether the backend is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    @Override
    public int getMaxVoices()
    {
        return maxVoices;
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

    /**
     * Returns the pan of a voice.
     *
     * @param voice The voice.
     * @return Its pan, NaN if it is not playing.
     */
    public double getPan(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? Double.NaN : playingVoice.pan;
    }

    /**
     * Returns the pitch of a voice.
     *
     * @param voice The voice.
     * @return Its pitch, NaN if it is not playing.
     */
    public double getPitch(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? Double.NaN : playingVoice.pitch;
    }

    /**
     * Returns the low-pass cutoff of a voice.
     *
     * @param voice The voice.
     * @return Its cutoff in Hz, {@link Audio#NO_LOW_PASS} for none, NaN if it is not playing.
     */
    public double getLowPass(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? Double.NaN : playingVoice.lowPass;
    }

    /**
     * Returns the reverb send of a playing voice.
     *
     * @param voice The voice.
     * @return The send, {@code NaN} if the voice is not playing.
     */
    public double getReverbSend(int voice)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        return playingVoice == null ? Double.NaN : playingVoice.reverbSend;
    }

    /**
     * Returns the reverberation set.
     *
     * @return The reverberation, {@link Reverb#ROOM} at first.
     */
    public Reverb getReverb()
    {
        return reverb;
    }

    @Override
    public void setReverb(Reverb reverb)
    {
        Checks.notNull(reverb, "Reverb");
        this.reverb = reverb;
    }

    @Override
    public void setReverbSend(int voice, double send)
    {
        VoiceChecks.checkReverbSend(send);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.reverbSend = send;
        }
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
        VoiceChecks.checkReverbSend(reverbSend);
        final int voice = play(buffer, gain, pan, pitch, lowPass, looping);
        setReverbSend(voice, reverbSend);
        return voice;
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass, double reverbSend)
    {
        VoiceChecks.checkReverbSend(reverbSend);
        final int voice = play(stream, gain, pan, pitch, lowPass);
        setReverbSend(voice, reverbSend);
        return voice;
    }

    @Override
    public int play(PcmBuffer buffer, double gain, double pan, double pitch, double lowPass, boolean looping)
    {
        VoiceChecks.checkPlay(buffer, gain, pan, pitch, lowPass);
        final Voice state = new Voice(buffer.getFrames(), null, buffer.getFormat().sampleRate(), gain, looping);
        state.shape(pan, pitch, lowPass);
        final int voice = start(state);
        if (voice != NO_VOICE)
        {
            played.add(buffer);
        }
        return voice;
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        VoiceChecks.checkPlay(stream, gain, pan, pitch, lowPass);
        final Voice state = new Voice(0, stream, stream.getFormat().sampleRate(), gain, false);
        state.shape(pan, pitch, lowPass);
        final int voice = start(state);
        if (voice != NO_VOICE)
        {
            streams.add(stream);
        }
        return voice;
    }

    @Override
    public void setGain(int voice, double gain)
    {
        VoiceChecks.checkGain(gain);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            if (playingVoice.fadeLeft > 0L)
            {
                playingVoice.fadeTarget = gain;
            }
            else
            {
                playingVoice.gain = gain;
            }
        }
    }

    @Override
    public void fade(int voice, double gain, double seconds)
    {
        VoiceChecks.checkGain(gain);
        VoiceChecks.checkSeconds(seconds);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.fades++;
            playingVoice.fadeTarget = gain;
            playingVoice.fadeLeft = Math.max(1L, (long) Math.ceil(seconds * playingVoice.rate));
        }
    }

    @Override
    public void setPan(int voice, double pan)
    {
        VoiceChecks.checkPan(pan);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.pan = pan;
        }
    }

    @Override
    public void setPitch(int voice, double pitch)
    {
        VoiceChecks.checkPitch(pitch);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.pitch = pitch;
        }
    }

    @Override
    public void setLowPass(int voice, double cutoff)
    {
        VoiceChecks.checkLowPass(cutoff);
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.lowPass = cutoff;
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
        outputPaused = !closed;
    }

    @Override
    public void resumeOutput()
    {
        outputPaused = false;
    }

    @Override
    public void stop(int voice)
    {
        playing.remove(Integer.valueOf(voice));
    }

    @Override
    public boolean isPlaying(int voice)
    {
        return playing.containsKey(Integer.valueOf(voice));
    }

    @Override
    public void close()
    {
        closed = true;
        outputPaused = false;
        playing.clear();
    }

    /**
     * Pauses or resumes a voice if it plays.
     *
     * @param voice The voice.
     * @param paused {@code true} to pause it.
     */
    private void setPaused(int voice, boolean paused)
    {
        final Voice playingVoice = playing.get(Integer.valueOf(voice));
        if (playingVoice != null)
        {
            playingVoice.paused = paused;
        }
    }

    /**
     * Starts a voice if one is free.
     *
     * @param voice The voice state.
     * @return The voice, or {@link #NO_VOICE}.
     * @throws IllegalStateException If closed.
     */
    private int start(Voice voice)
    {
        if (closed)
        {
            throw new IllegalStateException("Fake audio backend closed");
        }
        if (playing.size() >= maxVoices)
        {
            return NO_VOICE;
        }
        final int started = nextVoice++;
        playing.put(Integer.valueOf(started), voice);
        return started;
    }

    /**
     * Moves a buffer voice forward.
     *
     * @param voice The voice.
     * @param frames The frames played.
     * @return {@code true} if it ran out.
     */
    private static boolean countDown(Voice voice, int frames)
    {
        final boolean ended;
        if (voice.looping && voice.frames > 0)
        {
            // Wraps to the first frame: the frames left stay in 1 to the frames of the sound.
            final long left = voice.left - (long) frames % voice.frames;
            voice.left = (int) (left > 0 ? left : left + voice.frames);
            voice.played += frames;
            ended = false;
        }
        else
        {
            final int moved = Math.min(voice.left, frames);
            voice.left -= moved;
            voice.played += moved;
            ended = voice.left == 0;
        }
        return ended;
    }

    /**
     * Pulls frames from a streamed voice, in pieces of at most {@link #PULL_FRAMES} frames.
     *
     * @param voice The voice.
     * @param frames The frames played.
     * @return {@code true} if the stream returned fewer frames than asked, or threw an unchecked exception.
     */
    private boolean pull(Voice voice, int frames)
    {
        int left = frames;
        boolean ended = false;
        while (left > 0 && !ended)
        {
            final int asked = Math.min(left, PULL_FRAMES);
            int read;
            try
            {
                read = StreamPump.read(voice.stream, scratch, 0, asked);
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                // A failing stream ends its voice, as on a real backend (ADR-0072).
                read = -1;
            }
            if (read >= 0)
            {
                voice.pulled += read;
                voice.played += read;
                left -= read;
            }
            ended = read < asked;
        }
        return ended;
    }

    /**
     * Delivers the end of a voice to the listener, on the runtime thread.
     *
     * @param voice The voice.
     */
    private void deliver(int voice)
    {
        final VoiceListener current = listener;
        if (current != null)
        {
            current.onVoiceEnded(voice);
        }
    }

    /**
     * Delivers the end of the fade of a voice to the listener, on the runtime thread, unless a newer fade replaced it.
     *
     * @param voice The voice.
     * @param state The state of the voice.
     * @param fade The number of the fade that ended.
     */
    private void deliverFade(int voice, Voice state, int fade)
    {
        final FadeListener current = fadeListener;
        if (current != null && fade == state.fades)
        {
            current.onFadeEnded(voice);
        }
    }

    /**
     * State of a playing voice.
     */
    private static final class Voice
    {
        /** The stream of a streamed voice, {@code null} for a buffer voice. */
        private final PcmStream stream;
        /** The frames of the sound of a buffer voice. */
        private final int frames;
        /** {@code true} for a looping buffer voice. */
        private final boolean looping;
        /** The sample rate of its sound, in Hz. */
        private final int rate;
        /** The frames left of a buffer voice, before its end or its next wrap. */
        private int left;
        /** The frames pulled from the stream. */
        private long pulled;
        /** The frames played, across the loops. */
        private long played;
        /** The gain. */
        private double gain;
        /** {@code true} while paused on its own. */
        private boolean paused;
        /** The target gain of the fade. */
        private double fadeTarget;
        /** The frames left of the fade, {@code 0} when not fading. */
        private long fadeLeft;
        /** The fades started, so that the end of a fade replaced since is dropped. */
        private int fades;
        /** The pan. */
        private double pan = Audio.CENTER_PAN;
        /** The pitch. */
        private double pitch = Audio.NORMAL_PITCH;
        /** The low-pass cutoff, in Hz. */
        private double lowPass = Audio.NO_LOW_PASS;
        /** The part sent to the reverberation. */
        private double reverbSend = Audio.MIN_REVERB_SEND;
        /** The part of a frame of the sound moved by the previous advances, in {@code [0, 1)}. */
        private double remainder;

        /**
         * Creates the state.
         *
         * @param frames The frames of a buffer voice.
         * @param stream The stream of a streamed voice, {@code null} for a buffer voice.
         * @param rate The sample rate of its sound.
         * @param gain The gain.
         * @param looping {@code true} for a looping buffer voice.
         */
        Voice(int frames, PcmStream stream, int rate, double gain, boolean looping)
        {
            this.frames = frames;
            left = frames;
            this.stream = stream;
            this.rate = rate;
            this.gain = gain;
            this.looping = looping;
        }

        /**
         * Sets the pan, the pitch and the low-pass cutoff.
         *
         * @param voicePan The pan.
         * @param voicePitch The pitch.
         * @param voiceLowPass The cutoff.
         */
        void shape(double voicePan, double voicePitch, double voiceLowPass)
        {
            pan = voicePan;
            pitch = voicePitch;
            lowPass = voiceLowPass;
        }

        /**
         * Returns the frames of the sound the voice moves in frames of time, at its pitch.
         *
         * @param frames The frames of time.
         * @return The frames of the sound, rounded down, the remainder kept.
         */
        int move(int frames)
        {
            final double exact = frames * pitch + remainder;
            final int moved = (int) exact;
            remainder = exact - moved;
            return moved;
        }

        /**
         * Moves the fade forward by the frames the voice played.
         *
         * @param moved The frames played.
         * @return {@code true} if the fade reached its target now.
         */
        boolean ramp(long moved)
        {
            boolean reached = false;
            if (fadeLeft > 0L && moved > 0L)
            {
                if (moved >= fadeLeft)
                {
                    gain = fadeTarget;
                    fadeLeft = 0L;
                    reached = true;
                }
                else
                {
                    gain += (fadeTarget - gain) * moved / fadeLeft;
                    fadeLeft -= moved;
                }
            }
            return reached;
        }
    }
}
