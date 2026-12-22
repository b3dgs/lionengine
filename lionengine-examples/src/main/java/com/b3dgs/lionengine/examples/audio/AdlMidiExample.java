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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiDecoder;
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiEmulator;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Plays MIDI music on an emulated OPL3 chip: the title music from a MIDI file on an embedded bank, the level music
 * from the first song of an XMIDI file on the instruments of the game's own bank file, streamed and looped, and a
 * jingle from the second song of the same file (REQ-AUDIO-002, REQ-AUDIO-006, ADR-0359, ADR-0369).
 *
 * <p>
 * {@code audio-codec-adlmidi} plays the MIDI formats of libADLMIDI on an emulated OPL3 chip, through the libADLMIDI
 * native library: the game adds the natives of its platforms ({@code com.b3dgs:adlmidi} with a {@code natives-*}
 * classifier on the desktop, the {@code android} AAR on Android). A decoder plays the formats of one extension, so the
 * game registers one {@link AdlMidiDecoder} per extension it uses in its {@link AudioDecoders}, once at its start.
 * </p>
 *
 * <p>
 * The notes play with the instruments of a bank: an embedded bank of libADLMIDI by its number (the title music, on
 * the default bank; {@link AdlMidiDecoder#getBanks()} and {@link AdlMidiDecoder#getBankName(int)} list the others),
 * or a WOPL bank file the game reads from its data and gives to the decoder (the XMIDI songs). The XMIDI songs play
 * on the lighter emulator, {@link AdlMidiEmulator#DOSBOX}, as a game does on slow devices.
 * </p>
 *
 * @since 11.0.0
 */
public final class AdlMidiExample
{
    /** Extension of the MIDI files. */
    public static final String MID = "mid";
    /** Extension of the XMIDI files. */
    public static final String XMI = "xmi";
    /** Key of the bank file of the XMIDI songs, in the game data. */
    public static final ResourceKey BANK = new ResourceKey("music/game.wopl");
    /** Key of the title music, in the game data. */
    public static final ResourceKey TITLE = new ResourceKey("music/title.mid");
    /** Key of the XMIDI file of the level music and its jingle, in the game data. */
    public static final ResourceKey SONGS = new ResourceKey("music/songs.xmi");
    /** Song of the level music in {@link #SONGS}. */
    public static final int LEVEL = 1;
    /** Song of the jingle played when the level is completed, in {@link #SONGS}. */
    public static final int JINGLE = 2;

    /**
     * Private constructor.
     */
    private AdlMidiExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Registers a decoder per extension, as the game does once at its start: the MIDI decoder on the default embedded
     * bank, the XMIDI decoder with the bank file of the game data, on the lighter emulator.
     *
     * @param resources The game data, holding {@link #BANK}.
     * @return The decoders, for the long-sound loader, and the short-sound cache if it plays these formats.
     */
    public static AudioDecoders createDecoders(Resources resources)
    {
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set(MID, new AdlMidiDecoder(MID));
        final byte[] bank = resources.readBytes(BANK, AdlMidiDecoder.MAX_FILE_BYTES);
        decoders.set(XMI,
                       new AdlMidiDecoder(XMI,
                                          bank,
                                          AdlMidiEmulator.DOSBOX,
                                          AdlMidiDecoder.DEFAULT_SAMPLE_RATE,
                                          AdlMidiDecoder.DEFAULT_MAX_FRAMES));
        return decoders;
    }

    /**
     * Plays the title music once.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders(Resources)}, over the game data
     *             holding {@link #TITLE}.
     * @param audio The audio system.
     * @return The title music, playing; its release stops it.
     */
    public static LongSound playTitle(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(TITLE);
        audio.play(music);
        return music;
    }

    /**
     * Enters the level: streams its music, a song of {@link #SONGS}, looping, and plays it at once.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders(Resources)}, over the game data
     *             holding {@link #SONGS}.
     * @param audio The audio system.
     * @return The level music, playing; its release stops it.
     */
    public static LongSound playLevel(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(SONGS, LEVEL);
        music.setLooping(true);
        music.prepare();
        audio.play(music);
        return music;
    }

    /**
     * Completes the level: plays its jingle once, another song of {@link #SONGS}, short and decoded whole.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders(Resources)}, over the game data
     *             holding {@link #SONGS}.
     * @param audio The audio system.
     * @return The jingle, playing; its release stops it.
     */
    public static LongSound playJingle(LongSoundLoader loader, Audio audio)
    {
        final LongSound jingle = loader.decode(SONGS, JINGLE);
        audio.play(jingle);
        return jingle;
    }
}
