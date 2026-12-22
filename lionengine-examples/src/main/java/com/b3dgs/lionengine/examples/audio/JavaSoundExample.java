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
package com.b3dgs.lionengine.examples.audio;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * Plays an effect and a music on the speakers of a desktop: the whole path of the sounds of a game, from the backend to
 * the release (REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, REQ-AUDIO-006, ADR-0070, ADR-0464).
 *
 * <p>
 * The desktop application opens the backend on the inbox of its loop with {@link
 * JavaSoundBackend#openOrSilent(com.b3dgs.lionengine.Inbox, Log)}: on a machine without sound device it is a silent
 * one, and nothing else changes. It creates one {@link Audio} over it, the only user of the backend, and plays every
 * sound through it: a chime decoded in memory, a music streamed from its file. Here the music fades out at once, over
 * {@link #MUSIC_SECONDS}, and the example ends with it. The backend mixes on its own thread; what ends reaches the game
 * at the inbox delivery of the loop, on the runtime thread.
 * </p>
 *
 * <p>
 * The game logic, {@link #enter(Audio, Resources)}, only knows {@link Audio}, so that it runs headless on {@code
 * FakeAudioBackend} in the tests; only {@link #main(String[])} opens the Java Sound backend, and closes it at the end.
 * </p>
 *
 * @since 11.0.0
 */
public final class JavaSoundExample
{
    /** Duration of the music, which fades out from its start, in seconds. */
    public static final double MUSIC_SECONDS = 3.0;

    /** Pause between two iterations of the loop, in nanoseconds. */
    private static final long ITERATION_NANOS = TimeUnit.MILLISECONDS.toNanos(10L);

    /**
     * Private constructor.
     */
    private JavaSoundExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the sounds, plays the music, fading out, and the effect over it.
     *
     * @param audio The audio system.
     * @param resources The resources holding {@link SoundCheck#MUSIC} and {@link SoundCheck#CHIME}.
     * @return The sounds, the music playing until it is silent.
     */
    public static Sounds enter(Audio audio, Resources resources)
    {
        final AudioDecoders decoders = OggVorbisExample.createDecoders();
        final ShortSound chime = new ShortSoundCache(resources, decoders).load(SoundCheck.CHIME);
        final LongSound music = new LongSoundLoader(resources, decoders).stream(SoundCheck.MUSIC);
        audio.play(music);
        music.fadeOut(MUSIC_SECONDS);
        audio.play(chime);
        return new Sounds(chime, music);
    }

    /**
     * Opens the audio backend on the inbox of a game loop, plays the sounds until the music ended, then releases them
     * and closes the backend.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        final Idle idle = new Idle();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, idle, idle);
        // #region java-sound-backend
        try (AudioBackend backend = JavaSoundBackend.openOrSilent(loop.getInbox(), log))
        {
            final Sounds sounds = enter(new Audio(backend), SoundFiles.createResources());
            while (sounds.music().isPlaying())
            {
                loop.iterate();
                LockSupport.parkNanos(ITERATION_NANOS);
            }
            sounds.release();
        }
        // #endregion java-sound-backend
    }

    /**
     * The sounds of the example.
     *
     * @param chime The effect.
     * @param music The music.
     * @since 11.0.0
     */
    public record Sounds(ShortSound chime, LongSound music)
    {
        /**
         * Releases both sounds, which stops the music if it plays.
         */
        public void release()
        {
            chime.release();
            music.release();
        }
    }

    /**
     * The game of the example, which does nothing but let the loop deliver the inbox.
     */
    private static final class Idle implements UpdateCallback, RenderCallback
    {
        /**
         * Creates the game.
         */
        Idle()
        {
            super();
        }

        @Override
        public void update(double stepSeconds)
        {
            // Nothing to simulate: the end of the music comes at the inbox delivery.
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // Nothing to draw.
        }
    }
}
