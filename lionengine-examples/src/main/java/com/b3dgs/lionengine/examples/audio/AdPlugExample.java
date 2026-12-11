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

import java.util.Collections;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugDecoder;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugEmulator;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Plays AdLib music: the title music from a DOSBox capture (DRO), the level music from a Ken Silverman song (KSM) with
 * the instrument file it reads beside it, streamed and looped, and a jingle from the second subsong of an EdLib song
 * (D00) (REQ-AUDIO-002, REQ-AUDIO-006, ADR-0359, ADR-0360).
 *
 * <p>
 * {@code audio-codec-adplug} plays the formats of AdPlug on an emulated OPL chip, through the AdPlug native library:
 * the game adds the natives of its platforms ({@code com.b3dgs:adplug} with a {@code natives-*} classifier on the
 * desktop, the {@code android} AAR on Android). AdPlug recognizes some formats by their extension only, so the game
 * registers one {@link AdPlugDecoder} per extension it uses, on its long-sound loader, once at its start.
 * </p>
 *
 * <p>
 * Some formats read other files besides the music: the game reads them from its data and gives them to the decoder of
 * the format, by the name the format asks for, here the instruments {@code insts.dat} of the KSM songs. The level music
 * plays on the lighter emulator, {@link AdPlugEmulator#WOODY}, as a game does on slow devices.
 * </p>
 *
 * @since 11.0.0
 */
public final class AdPlugExample
{
    /** Extension of the DOSBox captures. */
    public static final String DRO = "dro";
    /** Extension of the Ken Silverman songs. */
    public static final String KSM = "ksm";
    /** Extension of the EdLib songs. */
    public static final String D00 = "d00";
    /** Name of the instrument file of the KSM songs, as the format asks for it. */
    public static final String INSTRUMENTS_NAME = "insts.dat";
    /** Key of the instrument file of the KSM songs, in the game data. */
    public static final ResourceKey INSTRUMENTS = new ResourceKey("music/insts.dat");
    /** Key of the title music, in the game data. */
    public static final ResourceKey TITLE = new ResourceKey("music/title.dro");
    /** Key of the music of the level, in the game data. */
    public static final ResourceKey LEVEL = new ResourceKey("music/level.ksm");
    /** Key of the song of the jingles, in the game data. */
    public static final ResourceKey JINGLES = new ResourceKey("music/jingles.d00");
    /** Subsong of the jingles played when the level is completed. */
    public static final int JINGLE = 2;

    /**
     * Private constructor.
     */
    private AdPlugExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Registers a decoder per extension on the long-sound loader, as the game does once at its start: the KSM decoder
     * with the instrument file of the game data, on the lighter emulator.
     *
     * @param resources The game data, holding {@link #INSTRUMENTS}.
     * @param loader The long-sound loader.
     */
    public static void register(Resources resources, LongSoundLoader loader)
    {
        loader.setDecoder(DRO, new AdPlugDecoder(DRO));
        loader.setDecoder(D00, new AdPlugDecoder(D00));
        final byte[] instruments = resources.readBytes(INSTRUMENTS, AdPlugDecoder.MAX_FILE_BYTES);
        loader.setDecoder(KSM,
                          new AdPlugDecoder(KSM,
                                            Collections.singletonMap(INSTRUMENTS_NAME, instruments),
                                            AdPlugEmulator.WOODY,
                                            AdPlugDecoder.DEFAULT_SAMPLE_RATE,
                                            AdPlugDecoder.DEFAULT_MAX_FRAMES));
    }

    /**
     * Plays the title music once.
     *
     * @param loader The long-sound loader, with the decoders registered, over the game data holding {@link #TITLE}.
     * @param audio The audio system.
     * @return The title music, playing on its voice.
     */
    public static Music playTitle(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(TITLE);
        return new Music(music, audio.play(music));
    }

    /**
     * Enters the level: streams its music, looping, and plays it at once.
     *
     * @param loader The long-sound loader, with the decoders registered, over the game data holding {@link #LEVEL}.
     * @param audio The audio system.
     * @return The level music, playing on its voice.
     */
    public static Music playLevel(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(LEVEL);
        music.setLooping(true);
        music.prepare();
        return new Music(music, audio.play(music));
    }

    /**
     * Completes the level: plays its jingle once, a subsong of the song of the jingles, short and decoded whole.
     *
     * @param loader The long-sound loader, with the decoders registered, over the game data holding {@link #JINGLES}.
     * @param audio The audio system.
     * @return The jingle, playing on its voice.
     */
    public static Music playJingle(LongSoundLoader loader, Audio audio)
    {
        final LongSound jingle = loader.decode(JINGLES, JINGLE);
        return new Music(jingle, audio.play(jingle));
    }

    /**
     * Stops a music and releases it.
     *
     * @param audio The audio system.
     * @param music The music.
     */
    public static void stop(Audio audio, Music music)
    {
        audio.stop(music.voice());
        music.sound().release();
    }

    /**
     * A music playing.
     *
     * @param sound The long sound.
     * @param voice The voice playing it.
     * @since 11.0.0
     */
    public record Music(LongSound sound, int voice)
    {
        // Value type of the example.
    }
}
