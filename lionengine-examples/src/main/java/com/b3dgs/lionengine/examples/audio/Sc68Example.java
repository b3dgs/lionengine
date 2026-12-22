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
import com.b3dgs.lionengine.audio.codec.sc68.Sc68Decoder;
import com.b3dgs.lionengine.audio.codec.sc68.SonicArrangerDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Plays Atari ST and Amiga music: the title music from an SC68 file, the level music from a Sonic Arranger module of
 * the game data, streamed and looped, and a jingle from another subsong of the same module (REQ-AUDIO-002,
 * REQ-AUDIO-006, ADR-0358, ADR-0359).
 *
 * <p>
 * {@code audio-codec-sc68} emulates the machine the music was written for, through the sc68 native library: the game
 * adds the natives of its platforms ({@code com.b3dgs:sc68} with a {@code natives-*} classifier on the desktop, the
 * {@code android} AAR on Android). It registers {@link Sc68Decoder} for the {@code sc68} and {@code sndh} extensions
 * and {@link SonicArrangerDecoder} for {@code sa} in its {@link AudioDecoders}, once at its start.
 * </p>
 *
 * <p>
 * Games store their Sonic Arranger modules without the player routine of the editor, and the engine ships none: the
 * game gives it, read from its own data, here a module saved with its player by the editor, from which the decoder
 * takes the player. Each module of the game then plays with it. A module saved with its player plays as well.
 * </p>
 *
 * <p>
 * A module holds several subsongs, often a level music and its jingles: the game names the subsong it plays when it
 * creates the long sound ({@link LongSoundLoader#decode(ResourceKey, int)}), the same decoder serving every subsong.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sc68Example
{
    /** Extension of the SC68 files. */
    public static final String SC68 = "sc68";
    /** Extension of the SNDH files. */
    public static final String SNDH = "sndh";
    /** Extension of the Sonic Arranger modules. */
    public static final String SA = "sa";
    /** Key of a module saved with its player, in the game data: the player of the other modules. */
    public static final ResourceKey PLAYER = new ResourceKey("music/player.sa");
    /** Key of the title music, in the game data. */
    public static final ResourceKey TITLE = new ResourceKey("music/title.sc68");
    /** Key of the music of the level, a module alone, in the game data. */
    public static final ResourceKey LEVEL = new ResourceKey("music/level.sa");
    /** Subsong of the level module played when the level is completed. */
    public static final int JINGLE = 2;

    /**
     * Private constructor.
     */
    private Sc68Example()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Registers the decoders, as the game does once at its start: the Sonic Arranger decoder with the player of the
     * game data.
     *
     * @param resources The game data, holding {@link #PLAYER}.
     * @return The decoders, for the long-sound loader, and the short-sound cache if it plays these formats.
     */
    public static AudioDecoders createDecoders(Resources resources)
    {
        final AudioDecoders decoders = new AudioDecoders();
        final Sc68Decoder sc68 = new Sc68Decoder();
        decoders.set(SC68, sc68);
        decoders.set(SNDH, sc68);
        final byte[] player = resources.readBytes(PLAYER, Sc68Decoder.MAX_FILE_BYTES);
        decoders.set(SA, new SonicArrangerDecoder(player));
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
     * Enters the level: streams its music, looping, and plays it at once.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders(Resources)}, over the game data
     *             holding {@link #LEVEL}.
     * @param audio The audio system.
     * @return The level music, playing; its release stops it.
     */
    public static LongSound playLevel(LongSoundLoader loader, Audio audio)
    {
        final LongSound music = loader.stream(LEVEL);
        music.setLooping(true);
        music.prepare();
        audio.play(music);
        return music;
    }

    /**
     * Completes the level: plays its jingle once, another subsong of the level module, short and decoded whole.
     *
     * @param loader The long-sound loader, with the decoders of {@link #createDecoders(Resources)}, over the game data
     *             holding {@link #LEVEL}.
     * @param audio The audio system.
     * @return The jingle, playing; its release stops it.
     */
    public static LongSound playJingle(LongSoundLoader loader, Audio audio)
    {
        final LongSound jingle = loader.decode(LEVEL, JINGLE);
        audio.play(jingle);
        return jingle;
    }
}
