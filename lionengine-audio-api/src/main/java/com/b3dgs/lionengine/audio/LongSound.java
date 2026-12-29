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

import java.io.IOException;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncLoading;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Handle of a long sound, music or ambient, created by a {@link LongSoundLoader}: streamed by default, or fully
 * decoded on request, with its gain, fades, mixer group and looping (ADR-0004, ADR-0005, ADR-0007, ADR-0018, ADR-0027,
 * ADR-0033, ADR-0055, ADR-0068, ADR-0069, ADR-0071, REQ-AUDIO-006, REQ-AUDIO-007, REQ-AUDIO-011, REQ-AUDIO-012,
 * REQ-RES-004).
 *
 * <p>
 * Lifecycle: a new handle reads nothing. {@link #prepare()} makes it ready for direct use: a streamed sound opens its
 * resource, reads its header and decodes its buffer ahead; a fully decoded sound decodes all its samples. Preparing
 * raises the errors of the resource, so a scene prepares its music on entry and the play starts at once; {@link
 * #prepareAsync(WorkerPool, Inbox)} does the same on a loading worker, without holding the runtime thread. {@link
 * Audio#play(LongSound)} plays it, preparing it first if needed, and {@link #stop()} stops it; a long sound plays on
 * one voice at a time, which the handle keeps, so that the game keeps the handle only. A streamed sound reads its
 * resource while it plays and closes it once it ends or is stopped, so it is prepared again for its next play; a fully
 * decoded sound keeps its samples until its release. {@link #release()} stops it if it plays and frees what it holds;
 * releasing again has no effect (ADR-0007).
 * </p>
 *
 * <p>
 * Memory: a streamed sound holds at most {@link #getChunks()} × {@link #getChunkFrames()} decoded frames, whatever its
 * length, so it is not limited to the 10 s of the short sounds. A fully decoded sound holds all its frames.
 * </p>
 *
 * <p>
 * Controls (ADR-0069): the gain of the handle ({@link #setGain(double)}, {@link Audio#MAX_GAIN} by default) multiplies
 * the gain of its mixer group and the master gain, and a change reaches its voice at once; {@link #fade(double,
 * double)} ramps it to a target gain over a duration instead (ADR-0071), and {@link #fadeOut(double)} ramps the voice
 * to silence, then stops it, the gain of the handle unchanged (ADR-0464). {@link #pause()} holds the sound where it is
 * and {@link #resume()} continues it. The group is {@link MixerGroup#MUSIC} by default ({@link #setGroup(String)}),
 * read at the play. A sound that loops ({@link #setLooping(boolean)}, off by default) is played looping from its next
 * play and never ends by itself: a fully decoded sound loops on its voice, a streamed sound goes on at the loop start
 * of its source when the source ends, if its format states one ({@link PcmSource#continueLoop()}, ADR-0453), else opens
 * its resource again, and goes on decoding in the same chunk, so the loop has no gap and its memory stays the same
 * buffer. A streamed loop that opens its resource again opens a new resource stream for each pass, ahead, on the
 * decoder thread of its loader (ADR-0473).
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018); {@link #prepare()} and {@link #release()} throw an {@link
 * IllegalStateException} on another thread than the owner of the loader (ADR-0055). While it plays, the decoder
 * thread of the loader reads and decodes the resource into its buffer, and the backend's thread pulls it (ADR-0473). A
 * failure of the stream, or to close it at the end, ends the voice and is reported on the runtime thread, to the {@link
 * LongSoundListener} of the sound ({@link #setListener(LongSoundListener)}) and to the {@link Playlist} that plays it.
 * Without either, it only ends the sound: set a listener to log it.
 * </p>
 *
 * @since 11.0.0
 */
public final class LongSound
{
    /** Chunk count and size of a fully decoded sound. */
    static final int NOT_STREAMED = 0;

    /** The loader of the sound. */
    private final LongSoundLoader loader;
    /** The resource key. */
    private final ResourceKey key;
    /** The decoder of the key. */
    private final AudioStreamDecoder decoder;
    /** The track played, from 1. */
    private final int track;
    /** The number of chunks of the stream buffer, {@link #NOT_STREAMED} if fully decoded. */
    private final int chunks;
    /** The frames of a chunk, {@link #NOT_STREAMED} if fully decoded. */
    private final int chunkFrames;
    /** The samples of a fully decoded sound once prepared, {@code null} otherwise. */
    private PcmBuffer buffer;
    /** The buffer of a streamed sound once prepared, {@code null} otherwise. */
    private StreamBuffer stream;
    /** The audio system playing it, {@code null} when not playing. */
    private Audio audio;
    /** The voice playing it, {@link AudioBackend#NO_VOICE} when not playing. */
    private int voice = AudioBackend.NO_VOICE;
    /** The playlist playing it, {@code null} if none. */
    private Playlist playlist;
    /** The listener of its ends, {@code null} if none. */
    private LongSoundListener listener;
    /** {@code true} once released. */
    private boolean released;
    /** The gain of the sound. */
    private double gain = Audio.MAX_GAIN;
    /** The id of the mixer group of the sound. */
    private String group = MixerGroup.MUSIC;
    /** {@code true} to play the sound looping. */
    private boolean looping;

    /**
     * Creates a handle, not prepared.
     *
     * @param loader The loader.
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @param track The track played, from 1.
     * @param chunks The number of chunks of the stream buffer, {@link #NOT_STREAMED} if fully decoded.
     * @param chunkFrames The frames of a chunk, {@link #NOT_STREAMED} if fully decoded.
     */
    LongSound(LongSoundLoader loader,
              ResourceKey key,
              AudioStreamDecoder decoder,
              int track,
              int chunks,
              int chunkFrames)
    {
        super();

        this.loader = loader;
        this.key = key;
        this.decoder = decoder;
        this.track = track;
        this.chunks = chunks;
        this.chunkFrames = chunkFrames;
    }

    /**
     * Returns the resource key.
     *
     * @return The key of the sound, also once released.
     */
    public ResourceKey getKey()
    {
        return key;
    }

    /**
     * Returns the track played (ADR-0359).
     *
     * @return The track, from 1: 1 unless the sound was created for another one.
     * @since 11.0.0
     */
    public int getTrack()
    {
        return track;
    }

    /**
     * Tells whether the sound is streamed.
     *
     * @return {@code true} if streamed through a bounded buffer, {@code false} if fully decoded.
     */
    public boolean isStreamed()
    {
        return chunks != NOT_STREAMED;
    }

    /**
     * Returns the number of chunks of the stream buffer.
     *
     * @return The chunk count of a streamed sound, {@code 0} for a fully decoded one.
     */
    public int getChunks()
    {
        return chunks;
    }

    /**
     * Returns the frames of a chunk of the stream buffer.
     *
     * @return The chunk size of a streamed sound, {@code 0} for a fully decoded one.
     */
    public int getChunkFrames()
    {
        return chunkFrames;
    }

    /**
     * Tells whether the sound is prepared: its next play starts at once.
     *
     * @return {@code true} from {@link #prepare()}, or the start of a play, until a streamed sound ends or is
     *         stopped, or until the release.
     */
    public boolean isPrepared()
    {
        return buffer != null || stream != null;
    }

    /**
     * Tells whether the sound is playing.
     *
     * @return {@code true} from its play until it is stopped, released or its end is delivered.
     */
    public boolean isPlaying()
    {
        return voice != AudioBackend.NO_VOICE;
    }

    /**
     * Tells whether the handle is released.
     *
     * @return {@code true} once {@link #release()} was called.
     */
    public boolean isReleased()
    {
        return released;
    }

    /**
     * Sets the gain of the sound; its voice, if it plays, gets its new effective gain at once; if it is fading, it
     * keeps fading, toward its new effective gain, in its remaining time; if it fades out, it goes on to silence and
     * the gain is for its next play.
     *
     * @param gain The gain, from {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     * @throws IllegalArgumentException If the gain is NaN or outside its range; nothing changes then.
     */
    public void setGain(double gain)
    {
        VoiceChecks.checkGain(gain);
        this.gain = gain;
        if (audio != null)
        {
            audio.getVoices().updateGain(this);
        }
    }

    /**
     * Returns the gain of the sound.
     *
     * @return The gain, {@link Audio#MAX_GAIN} by default.
     */
    public double getGain()
    {
        return gain;
    }

    /**
     * Fades the sound: its gain becomes the target at once, so that {@link #getGain()} returns it, and its voice, if it
     * plays, ramps linearly from the gain it has to its new effective gain over the duration, in the backend. Its voice
     * reports the end of the ramp to the {@link FadeListener} of the {@link Audio} through the inbox; a sound that does
     * not play only takes the gain and reports nothing. A fade to {@code 0} stops nothing: use {@link #fadeOut(double)}
     * to end the sound. A fade replaces the fade-out of the sound, which plays on then.
     *
     * @param gain The target gain, from {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     * @param seconds The duration, in seconds, finite and not negative; {@code 0} reaches the target at the next audio
     *            buffer.
     * @throws IllegalArgumentException If the gain or the duration is invalid; nothing changes then.
     */
    public void fade(double gain, double seconds)
    {
        VoiceChecks.checkGain(gain);
        VoiceChecks.checkSeconds(seconds);
        this.gain = gain;
        if (audio != null)
        {
            audio.getVoices().fadeLong(voice, seconds, false);
        }
    }

    /**
     * Fades the sound out, then stops it: its voice ramps linearly from the gain it has to silence over the duration,
     * in the backend, and is stopped at the inbox delivery of the end of the ramp, which calls the {@link
     * LongSoundListener} of the sound, not the {@link FadeListener} of the {@link Audio}. {@link #getGain()} does not
     * change, so the next play is heard. No effect if the sound does not play: nothing is to stop, and no listener is
     * called (ADR-0464).
     *
     * <p>
     * Meanwhile the sound still plays for {@link #isPlaying()}; a change of its gain, of its group or of the master
     * gain does not reach it; {@link #fade(double, double)} brings it back; the ramp holds while the sound or the
     * output is paused; {@link #stop()} ends it at once. A {@link Playlist} playing the sound stops with it, also when
     * the sound ends before the ramp.
     * </p>
     *
     * @param seconds The duration, in seconds, finite and not negative; {@code 0} reaches silence at the next audio
     *            buffer.
     * @throws IllegalArgumentException If the duration is invalid; nothing changes then.
     */
    public void fadeOut(double seconds)
    {
        VoiceChecks.checkSeconds(seconds);
        if (audio != null)
        {
            audio.getVoices().fadeLong(voice, seconds, true);
        }
    }

    /**
     * Stops the sound at once; no effect if it does not play. A streamed sound closes its resource and is no longer
     * prepared; a {@link Playlist} playing the sound stops with it. No listener is called.
     */
    public void stop()
    {
        if (audio != null)
        {
            audio.stop(voice);
        }
    }

    /**
     * Pauses the sound where it is; no effect if it does not play or is paused. It keeps its voice, and its resource is
     * not read meanwhile.
     */
    public void pause()
    {
        if (audio != null)
        {
            audio.pause(voice);
        }
    }

    /**
     * Resumes the sound from where it was paused; no effect if it does not play or is not paused.
     */
    public void resume()
    {
        if (audio != null)
        {
            audio.resume(voice);
        }
    }

    /**
     * Tells whether the sound is paused on its own, by {@link #pause()} or by {@link Audio#pause(int)} of its voice;
     * the master pause is told by {@link Audio#isMasterPaused()}.
     *
     * @return {@code true} while it plays paused.
     */
    public boolean isPaused()
    {
        return audio != null && audio.isPaused(voice);
    }

    /**
     * Sets the listener of the ends of the sound, for all its plays; it replaces the previous one. It is the only way
     * to know that a sound played by {@link Audio#play(LongSound)} failed while it was playing.
     *
     * @param listener The listener, {@code null} for none.
     */
    public void setListener(LongSoundListener listener)
    {
        this.listener = listener;
    }

    /**
     * Sets the mixer group of the sound, from its next play; a playing voice keeps the group it started with.
     *
     * @param group The id of the group, a group of the {@link Audio} that plays the sound (never {@code null} nor
     *            empty); an id unknown to that audio system is refused at the play.
     * @throws IllegalArgumentException If the id is {@code null} or empty.
     */
    public void setGroup(String group)
    {
        this.group = MixerGroup.checkId(group);
    }

    /**
     * Returns the mixer group of the sound.
     *
     * @return The id of the group, {@link MixerGroup#MUSIC} by default.
     */
    public String getGroup()
    {
        return group;
    }

    /**
     * Sets whether the sound is played looping, from its next play; a playing voice keeps its looping.
     *
     * @param looping {@code true} to loop: its voice never ends by itself; {@code false} to play it once (the
     *            default).
     */
    public void setLooping(boolean looping)
    {
        this.looping = looping;
    }

    /**
     * Tells whether the sound is played looping.
     *
     * @return {@code true} if its next plays loop.
     */
    public boolean isLooping()
    {
        return looping;
    }

    /**
     * Returns the format of the samples.
     *
     * @return The format.
     * @throws IllegalStateException If the sound is not prepared.
     */
    public PcmFormat getFormat()
    {
        final PcmFormat format;
        if (buffer != null)
        {
            format = buffer.getFormat();
        }
        else if (stream != null)
        {
            format = stream.getFormat();
        }
        else
        {
            throw new IllegalStateException("Long sound not prepared: " + key);
        }
        return format;
    }

    /**
     * Prepares the sound for direct use, on the calling thread; no effect if it is prepared. A streamed sound opens its
     * resource and decodes its buffer ahead, a fully decoded sound decodes all its samples.
     *
     * @throws IllegalStateException If the handle is released, or if called on another thread than the owner of the
     *             loader.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource is missing ({@code MISSING}) or cannot
     *             be read ({@code INACCESSIBLE}).
     * @throws AudioDecodingException If the content is not a valid sound, or a fully decoded sound is above the frame
     *             limit of its decoder; the message starts with the key.
     */
    public void prepare()
    {
        loader.checkThread();
        checkNotReleased();
        if (isPrepared())
        {
            return;
        }
        take(load());
    }

    /**
     * Prepares the sound without holding the runtime thread (ADR-0473): a loading worker opens the resource and decodes
     * the buffer of a streamed sound, or all the samples of a fully decoded one, and the sound is prepared when the
     * inbox delivers the result, on the runtime thread. {@link #isPrepared()} is {@code false} until then.
     *
     * <p>
     * A sound already prepared gives a handle ready at once. A sound prepared or played meanwhile keeps what it has,
     * and the result is freed. A cancelled request prepares nothing and its result is freed, its resource closed; so is
     * the result of a sound released meanwhile, whose handle fails. The value of a ready handle is this sound, not a
     * new one: it is released once, by its owner.
     * </p>
     *
     * @param workers The loading worker pool of the platform (never {@code null}).
     * @param inbox The inbox of the game loop, delivered on the runtime thread (never {@code null}).
     * @return The handle of this sound, prepared once ready; failed with the exceptions of {@link #prepare()}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the sound is released, if the pool is closed, or if called on another thread
     *             than the owner of the loader.
     */
    public AsyncHandle<LongSound> prepareAsync(WorkerPool workers, Inbox inbox)
    {
        loader.checkThread();
        Checks.notNull(workers, "Workers");
        Checks.notNull(inbox, "Inbox");
        checkNotReleased();
        final AsyncHandle<LongSound> handle;
        if (isPrepared())
        {
            handle = AsyncLoading.ready(this);
        }
        else
        {
            handle = AsyncLoading.submit(workers, inbox, this::load, this::prepared, Loaded::close);
        }
        return handle;
    }

    /**
     * Completes an asynchronous preparation, on the runtime thread.
     *
     * @param loaded What the worker loaded.
     * @return This sound, prepared.
     * @throws IllegalStateException If the sound was released meanwhile; what was loaded is closed.
     */
    private LongSound prepared(Loaded loaded)
    {
        if (released || isPrepared())
        {
            loaded.close();
        }
        else
        {
            take(loaded);
        }
        checkNotReleased();
        return this;
    }

    /**
     * Checks that the sound is not released.
     *
     * @throws IllegalStateException If it is released.
     */
    private void checkNotReleased()
    {
        if (released)
        {
            throw new IllegalStateException("Long sound released: " + key);
        }
    }

    /**
     * Opens the resource and decodes the buffer ahead, or every sample of a fully decoded sound, on the runtime thread
     * or on a loading worker: it changes nothing in the sound.
     *
     * @return What is loaded, to give to {@link #take(Loaded)} or to close.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource is missing or cannot be read.
     * @throws AudioDecodingException If the content is invalid.
     */
    private Loaded load()
    {
        final Loaded loaded;
        if (isStreamed())
        {
            final StreamBuffer ahead = new StreamBuffer(loader.getFeeder(),
                                                        loader.open(key, decoder, track),
                                                        chunks,
                                                        chunkFrames,
                                                        () -> loader.reopen(key, decoder, track));
            ahead.fill();
            final Exception failure = ahead.getFailure();
            if (failure != null)
            {
                throw closing(ahead, AudioDecoders.report(key, failure));
            }
            loaded = new Loaded(ahead, null);
        }
        else
        {
            loaded = new Loaded(null, loader.read(key, decoder, track));
        }
        return loaded;
    }

    /**
     * Makes the sound prepared, on the runtime thread.
     *
     * @param loaded What was loaded, owned by the sound from now on.
     */
    private void take(Loaded loaded)
    {
        stream = loaded.stream();
        buffer = loaded.buffer();
    }

    /**
     * Closes a buffer that failed to prepare.
     *
     * @param prepared The buffer, with its source and its stream.
     * @param reported The failure reported, to which a failure to close the stream is added.
     * @return The failure reported.
     */
    private static RuntimeException closing(StreamBuffer prepared, RuntimeException reported)
    {
        final IOException closeFailure = prepared.close();
        if (closeFailure != null)
        {
            reported.addSuppressed(closeFailure);
        }
        return reported;
    }

    /**
     * Releases the sound; no effect if already released. A playing sound is stopped first, then the stream of a
     * streamed sound is closed and the samples of a fully decoded one are freed.
     *
     * @throws IllegalStateException If called on another thread than the owner of the loader; nothing changes then.
     */
    public void release()
    {
        loader.checkThread();
        if (!released)
        {
            released = true;
            stop();
            close();
            buffer = null;
        }
    }

    /**
     * Prepares the sound and starts it on a voice of a backend.
     *
     * @param backend The backend.
     * @param effectiveGain The gain of the voice.
     * @param pan The pan of the voice.
     * @param pitch The pitch of the voice.
     * @param group The mixer group of the voice, for its low-pass cutoff and its reverb send.
     * @param loop {@code true} to loop the voice.
     * @return The voice, or {@link AudioBackend#NO_VOICE}; the sound stays prepared then.
     * @throws IllegalStateException If the sound is released, or for the errors of {@link #prepare()}.
     */
    int start(AudioBackend backend, double effectiveGain, double pan, double pitch, MixerGroup group, boolean loop)
    {
        prepare();
        final double lowPass = group.getLowPass();
        final double reverbSend = group.getReverbSend();
        final int started;
        if (stream != null)
        {
            stream.setLooping(loop);
            started = backend.play(stream, effectiveGain, pan, pitch, lowPass, reverbSend);
            if (started != AudioBackend.NO_VOICE)
            {
                stream.start();
            }
        }
        else
        {
            started = backend.play(buffer, effectiveGain, pan, pitch, lowPass, reverbSend, loop);
        }
        return started;
    }

    /**
     * Records the voice that plays the sound.
     *
     * @param owner The audio system playing it.
     * @param started The voice.
     * @param owningPlaylist The playlist playing it, {@code null} if none.
     */
    void started(Audio owner, int started, Playlist owningPlaylist)
    {
        audio = owner;
        voice = started;
        playlist = owningPlaylist;
    }

    /**
     * Notifies that the voice was stopped: a streamed sound closes its stream.
     */
    void stopped()
    {
        final int stopped = voice;
        final Playlist current = playlist;
        // A failure to close is dropped: the voice was stopped, so nothing reads the stream any more.
        finish();
        if (current != null)
        {
            current.trackStopped(stopped);
        }
    }

    /**
     * Notifies that the voice ended by itself or at the end of its fade-out, at the inbox delivery: a streamed sound
     * closes its stream, then the listener and the playlist are told, with the failure of the stream, if any.
     *
     * @param fadedOut {@code true} if the sound was fading out: its playlist stops then.
     */
    void ended(boolean fadedOut)
    {
        final int ended = voice;
        final Playlist current = playlist;
        final RuntimeException failure = finishReported();
        if (listener != null)
        {
            listener.onEnded(this, failure);
        }
        if (current != null && fadedOut)
        {
            current.trackStopped(ended);
        }
        else if (current != null)
        {
            current.trackEnded(ended, failure);
        }
    }

    /**
     * Closes the source and the stream of a streamed sound, which is no longer prepared; a fully decoded sound keeps
     * its samples.
     *
     * @return The failure to close the stream, {@code null} if it closed or there was none. The callers that stop a
     *         sound or release it drop it: nothing reads the stream any more.
     */
    IOException close()
    {
        IOException failure = null;
        if (stream != null)
        {
            failure = stream.close();
            stream = null;
        }
        return failure;
    }

    /**
     * Returns the buffer of a streamed sound, for the tests.
     *
     * @return The buffer, {@code null} if not prepared or fully decoded.
     */
    StreamBuffer getStream()
    {
        return stream;
    }

    /**
     * Forgets the voice once it no longer plays, and closes the stream.
     *
     * @return The failure to close the stream, {@code null} if none.
     */
    private IOException finish()
    {
        audio = null;
        voice = AudioBackend.NO_VOICE;
        playlist = null;
        return close();
    }

    /**
     * Forgets the voice once it ended, closes the stream, and gives the failure that ended it.
     *
     * @return The failure of the stream, or to close it, as reported for the key; {@code null} if none.
     */
    private RuntimeException finishReported()
    {
        Exception failure = null;
        if (stream != null)
        {
            failure = stream.getFailure();
        }
        final IOException closeFailure = finish();
        if (failure == null)
        {
            failure = closeFailure;
        }
        RuntimeException reported = null;
        if (failure != null)
        {
            reported = AudioDecoders.report(key, failure);
        }
        return reported;
    }

    /**
     * What a preparation loads: one of the two, the other {@code null}.
     *
     * @param stream The buffer of a streamed sound, filled.
     * @param buffer The samples of a fully decoded sound.
     */
    private record Loaded(StreamBuffer stream, PcmBuffer buffer)
    {
        /**
         * Closes what no sound took: the source and the resource of a streamed sound. A failure to close is dropped,
         * since nothing reads them any more.
         */
        void close()
        {
            if (stream != null)
            {
                stream.close();
            }
        }
    }
}
