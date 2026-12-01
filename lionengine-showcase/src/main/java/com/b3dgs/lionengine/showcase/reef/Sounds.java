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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sounds of the game: the effects of the events of a round, the menu sound, and the music, streamed from its OGG
 * Vorbis file and looping from the start of the game. The volumes of the settings are the gains of the music and
 * effects groups. Without an audio backend (no sound device), the game plays silently.
 */
final class Sounds
{
    /** Number of effects playing at once at most. */
    private static final int VOICES = 12;
    /** Extension of the music file. */
    private static final String OGG = "ogg";
    /** Events with a sound, by priority: the first one of a step is played. */
    private static final int[] EVENTS =
    {
        Round.EVENT_CAUGHT,
        Round.EVENT_START,
        Round.EVENT_CLEAR,
        Round.EVENT_GULP,
        Round.EVENT_STAR,
        Round.EVENT_PEARL
    };
    /** Sounds of the events, in the same order. */
    private static final ResourceKey[] EFFECT_KEYS =
    {
        Assets.CAUGHT, Assets.START, Assets.CLEAR, Assets.GULP, Assets.STAR, Assets.PEARL
    };

    /** Effects of the game. */
    private final ShortSoundCache cache;
    /** Loader of the music. */
    private final LongSoundLoader loader;
    /** Effects, in the order of the event flags of {@link Round}: pearl, star, gulp, caught, start, clear. */
    private final ShortSound[] effects = new ShortSound[EVENTS.length];
    /** Player of the sounds, {@code null} without backend. */
    private Audio audio;
    /** Pearl sound of the other pitch. */
    private ShortSound pearl;
    /** Menu sound. */
    private ShortSound menu;
    /** Music. */
    private LongSound music;
    /** {@code true} to play the other pitch at the next pearl. */
    private boolean alternate;

    /**
     * Creates the sounds, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     */
    Sounds(Resources resources)
    {
        cache = new ShortSoundCache(resources);
        loader = new LongSoundLoader(resources);
        loader.setDecoder(OGG, new OggVorbisDecoder());
    }

    /**
     * Attaches the audio backend, loads the sounds and starts the music.
     *
     * @param backend The audio backend, {@code null} to stay silent.
     * @param settings The settings, for the volumes.
     */
    void attach(AudioBackend backend, Settings settings)
    {
        if (backend != null)
        {
            audio = new Audio(backend, VOICES, VoicePolicy.STEAL);
            for (int i = 0; i < EVENTS.length; i++)
            {
                effects[i] = cache.load(EFFECT_KEYS[i]);
            }
            pearl = cache.load(Assets.PEARL2);
            menu = cache.load(Assets.MENU);
            music = loader.stream(Assets.MUSIC);
            music.setLooping(true);
            music.prepare();
            setVolumes(settings);
            audio.play(music);
        }
    }

    /**
     * Applies the volumes of the settings.
     *
     * @param settings The settings.
     */
    void setVolumes(Settings settings)
    {
        if (audio != null)
        {
            audio.getGroup(MixerGroup.MUSIC).setGain(settings.getMusic() / (double) Settings.MAX_VOLUME);
            audio.getGroup(MixerGroup.EFFECTS).setGain(settings.getEffects() / (double) Settings.MAX_VOLUME);
        }
    }

    /**
     * Plays the sound of the most important event of a step; the pearls alternate two pitches.
     *
     * @param events The events, a combination of the event flags of {@link Round}.
     */
    void play(int events)
    {
        if (audio != null)
        {
            int index = 0;
            while (index < EVENTS.length && (events & EVENTS[index]) == 0)
            {
                index++;
            }
            if (index < EVENTS.length)
            {
                final boolean other = EVENTS[index] == Round.EVENT_PEARL && alternate;
                audio.play(other ? pearl : effects[index]);
                alternate = EVENTS[index] == Round.EVENT_PEARL && !alternate;
            }
        }
    }

    /**
     * Plays the menu sound.
     */
    void playMenu()
    {
        if (audio != null)
        {
            audio.play(menu);
        }
    }

    /**
     * Pauses or resumes the output of the sounds (ADR-0117 decision 3, ADR-0145); nothing without an audio backend.
     *
     * @param paused {@code true} to pause the output, {@code false} to resume it.
     */
    void setPaused(boolean paused)
    {
        if (audio != null)
        {
            audio.setMasterPaused(paused);
        }
    }

    /**
     * Releases the sounds; called once, when the game ends.
     */
    void release()
    {
        if (audio != null)
        {
            music.release();
            for (final ShortSound effect : effects)
            {
                effect.release();
            }
            pearl.release();
            menu.release();
        }
    }
}
