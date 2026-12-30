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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sounds of a game: the effects of the events of a step, by priority, the menu sound, and the music, streamed from
 * its OGG Vorbis file and looping from the start of the game (ADR-0133).
 *
 * <p>
 * The game names its events as bit flags and gives one effect per event, the most important first: of the events of a
 * step, only the first one with an effect is heard. The volumes are the gains of the music and effects groups of the
 * mixer; an effect may have a gain of its own ({@link #setGain(int, double)}). The sounds are on a {@link
 * SilentAudioBackend} until the audio backend is attached, which is a silent one too without sound device: the game
 * then plays silently, on the same calls (ADR-0464).
 * </p>
 *
 * @since 11.0.0
 */
public final class GameSounds
{
    /** Number of effects playing at once at most. */
    private static final int VOICES = 12;
    /** Extension of the music file. */
    private static final String OGG = "ogg";

    /** Event flags with an effect, by priority. */
    private final int[] events;
    /** Effects, in the order of the events. */
    private final ShortSound[] effects;
    /** Menu sound. */
    private final ShortSound menu;
    /** Music. */
    private final LongSound music;
    /** Player of the sounds, silent until the backend is attached. */
    private Audio audio = new Audio(new SilentAudioBackend(), VOICES, VoicePolicy.STEAL);

    /**
     * Loads the effects, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     * @param music The key of the music, an OGG Vorbis file.
     * @param menu The key of the menu sound.
     * @param events The event flags with an effect, the most important first; not copied.
     * @param effects The keys of their effects, in the same order.
     */
    public GameSounds(Resources resources, ResourceKey music, ResourceKey menu, int[] events, ResourceKey[] effects)
    {
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(OGG, new OggVorbisDecoder());
        final ShortSoundCache cache = new ShortSoundCache(resources, decoders);
        this.events = events;
        this.effects = new ShortSound[effects.length];
        for (int i = 0; i < effects.length; i++)
        {
            this.effects[i] = cache.load(effects[i]);
        }
        this.menu = cache.load(menu);
        this.music = new LongSoundLoader(resources, decoders).stream(music);
        this.music.setLooping(true);
    }

    /**
     * Attaches the audio backend and starts the music; called once, before the start.
     *
     * @param backend The audio backend, a {@link SilentAudioBackend} without sound device.
     */
    public void attach(AudioBackend backend)
    {
        audio = new Audio(backend, VOICES, VoicePolicy.STEAL);
        audio.play(music);
    }

    /**
     * Sets the volumes.
     *
     * @param musicVolume The music volume, from {@code 0} to the largest volume.
     * @param effectsVolume The effects volume, from {@code 0} to the largest volume.
     * @param maxVolume The largest volume, at a gain of {@code 1}.
     */
    public void setVolumes(int musicVolume, int effectsVolume, int maxVolume)
    {
        audio.getGroup(MixerGroup.MUSIC).setGain(musicVolume / (double) maxVolume);
        audio.getGroup(MixerGroup.EFFECTS).setGain(effectsVolume / (double) maxVolume);
    }

    /**
     * Plays the effect of the most important event of a step.
     *
     * @param flags The events of the step, a combination of event flags.
     */
    public void play(int flags)
    {
        for (int i = 0; i < events.length; i++)
        {
            if ((flags & events[i]) != 0)
            {
                audio.play(effects[i]);
                return;
            }
        }
    }

    /**
     * Sets the gain of the effect of an event: the voices playing it follow at once, so an effect can fade with what
     * it tells, such as the rain.
     *
     * @param flag The event flag, one of those given at the creation; another one changes nothing.
     * @param gain The gain, from {@code 0} (silent) to {@code 1} (as recorded).
     */
    public void setGain(int flag, double gain)
    {
        for (int i = 0; i < events.length; i++)
        {
            if (events[i] == flag)
            {
                effects[i].setGain(gain);
            }
        }
    }

    /**
     * Returns the gain of the effect of an event, as last set.
     *
     * @param flag The event flag, one of those given at the creation.
     * @return The gain, from {@code 0} (silent) to {@code 1} (as recorded); {@code 0} for another flag.
     */
    public double getGain(int flag)
    {
        double gain = 0.0;
        for (int i = 0; i < events.length; i++)
        {
            if (events[i] == flag)
            {
                gain = effects[i].getGain();
            }
        }
        return gain;
    }

    /**
     * Sets the place whose echoes are heard (ADR-0597), by the effects sent to it with {@link #setEchoes(double)}.
     *
     * @param place The reverberation of the place.
     */
    public void setPlace(Reverb place)
    {
        audio.setReverb(place);
    }

    /**
     * Sets the part of the effects that echoes in the place, the sounds playing included; the music never does.
     *
     * @param send The part, from {@code 0}, as at the start, to {@code 1}.
     */
    public void setEchoes(double send)
    {
        audio.getGroup(MixerGroup.EFFECTS).setReverbSend(send);
    }

    /**
     * Plays the menu sound.
     */
    public void playMenu()
    {
        audio.play(menu);
    }

    /**
     * Returns the audio system of the sounds, which the game attaches to its wiring so that it pauses in the background
     * (ADR-0147, ADR-0153).
     *
     * @return The audio system, never {@code null}.
     */
    public Audio getAudio()
    {
        return audio;
    }

    /**
     * Releases the sounds; called once, when the game ends.
     */
    public void release()
    {
        music.release();
        for (final ShortSound effect : effects)
        {
            effect.release();
        }
        menu.release();
    }
}
