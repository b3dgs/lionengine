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

import java.util.Arrays;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Scene playing a looping OGG Vorbis music and a WAV chime once a second, with a light that flashes at each chime
 * (REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, REQ-DOC-001, ADR-0073, ADR-0126).
 *
 * <p>
 * The same code runs on both platforms: only the audio backend and the files differ, given by the wiring
 * ({@code JavaSoundBackend} and the files packaged with the classes on the desktop, {@code AndroidAudioBackend} and the
 * assets of the application on Android), under the keys {@link #MUSIC} and {@link #CHIME} of the folder
 * {@link #FOLDER}. The scene creates its short-sound cache and long-sound loader over the resources and registers the
 * {@link OggVorbisDecoder} of {@code audio-codec-ogg} on both for the {@code ogg} extension, the same decoder on both
 * platforms; WAV is decoded by the engine. When it enters, it loads the chime, streams the music, looping without gap,
 * and plays it; at each step it plays the chime once every {@link #PERIOD} seconds, the first one at once; when it
 * exits, it stops the music and releases both sounds.
 * </p>
 *
 * <p>
 * Background: the scene does nothing itself; the wiring pauses the output with {@link Audio#setMasterPaused(boolean)}
 * while the application is in the background (ADR-0117). The textures are created when the scene enters and released
 * when it exits, as in {@code MovingRectangle}.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoundCheck implements Scene
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;
    /** Folder of the sounds: next to the class on the desktop, in the assets on Android. */
    public static final String FOLDER = "sounds";
    /** Key of the music, an 8 s loop of 22,050 Hz mono OGG Vorbis. */
    public static final ResourceKey MUSIC = new ResourceKey("music.ogg");
    /** Key of the chime, 0.4 s of 22,050 Hz mono PCM WAV. */
    public static final ResourceKey CHIME = new ResourceKey("chime.wav");
    /** Extension of the OGG Vorbis files. */
    public static final String OGG = "ogg";
    /** Time between two chimes, in seconds. */
    public static final double PERIOD = 1.0;
    /** Time the light takes to fade after a chime, in seconds. */
    public static final double FLASH = 0.3;

    /** Side of the light, in pixels. */
    private static final int LIGHT = 64;
    /** Side of a chime dot, in pixels. */
    private static final int DOT = 4;
    /** Distance between two chime dots, in pixels. */
    private static final int DOT_STEP = 6;
    /** Chime dots drawn before the row starts again. */
    private static final int DOTS = 8;
    /** Opacity of the light between two flashes. */
    private static final double DIM = 0.2;
    /** Color of the light. */
    private static final int LIGHT_COLOR = 0xFFFFD040;
    /** Color of the chime dots. */
    private static final int DOT_COLOR = 0xFF40A0FF;

    /** The audio system. */
    private final Audio audio;
    /** The short sounds. */
    private final ShortSoundCache effects;
    /** The long sounds. */
    private final LongSoundLoader loader;
    /** The textures of the render backend. */
    private final TextureStore textures;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The chime, loaded when the scene enters. */
    private ShortSound chimeSound;
    /** The music, streamed when the scene enters. */
    private LongSound musicSound;
    /** The voice of the music. */
    private int musicVoice;
    /** The texture of the light. */
    private int lightTexture;
    /** The texture of the chime dots. */
    private int dotTexture;
    /** Time since the last chime at the start of the next step, in seconds. */
    private double elapsed;
    /** Time left of the flash at the last step, in seconds. */
    private double glow;
    /** Time left of the flash at the step before, in seconds. */
    private double previousGlow;
    /** Chimes played. */
    private int chimes;

    /**
     * Creates the scene and its sound caches, the OGG Vorbis decoder registered on both.
     *
     * @param audio The audio system, on the backend of the platform.
     * @param resources The resources holding {@link #MUSIC} and {@link #CHIME}.
     * @param textures The textures of the render backend.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     */
    public SoundCheck(Audio audio, Resources resources, TextureStore textures, CommandBuffer commands)
    {
        super();

        this.audio = audio;
        this.textures = textures;
        this.commands = commands;
        effects = new ShortSoundCache(resources);
        loader = new LongSoundLoader(resources);
        final OggVorbisDecoder ogg = new OggVorbisDecoder();
        effects.setDecoder(OGG, ogg);
        loader.setDecoder(OGG, ogg);
    }

    /**
     * Returns the chimes played since the scene entered.
     *
     * @return The chimes.
     */
    public int getChimes()
    {
        return chimes;
    }

    /**
     * Returns the voice of the music.
     *
     * @return The voice, {@code AudioBackend.NO_VOICE} if it could not play.
     */
    public int getMusicVoice()
    {
        return musicVoice;
    }

    /**
     * Returns the music.
     *
     * @return The music, {@code null} before the scene entered.
     */
    public LongSound getMusic()
    {
        return musicSound;
    }

    /**
     * Returns the chime.
     *
     * @return The chime, {@code null} before the scene entered.
     */
    public ShortSound getChime()
    {
        return chimeSound;
    }

    @Override
    public void enter()
    {
        lightTexture = square(LIGHT, LIGHT_COLOR);
        dotTexture = square(DOT, DOT_COLOR);
        chimeSound = effects.load(CHIME);
        musicSound = loader.stream(MUSIC);
        musicSound.setLooping(true);
        musicSound.prepare();
        musicVoice = audio.play(musicSound);
        elapsed = PERIOD;
        chimes = 0;
    }

    @Override
    public void update(double stepSeconds)
    {
        previousGlow = glow;
        glow = Math.max(0.0, glow - stepSeconds);
        if (elapsed >= PERIOD - stepSeconds / 2.0)
        {
            elapsed -= PERIOD;
            audio.play(chimeSound);
            chimes++;
            glow = FLASH;
            previousGlow = FLASH;
        }
        elapsed += stepSeconds;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final double level = (previousGlow + (glow - previousGlow) * alpha) / FLASH;
        final int left = (WIDTH - LIGHT) / 2;
        final int top = (HEIGHT - LIGHT) / 2;
        commands.add(lightTexture, 0, 0, LIGHT, LIGHT)
                .position((float) left, (float) top)
                .alpha((float) (DIM + (1.0 - DIM) * level));
        final int dots = chimes > 0 ? (chimes - 1) % DOTS + 1 : 0;
        final int dotTop = top + LIGHT + DOT;
        for (int i = 0; i < dots; i++)
        {
            final int x = left + i * DOT_STEP;
            commands.add(dotTexture, 0, 0, DOT, DOT).position((float) x, (float) dotTop);
        }
    }

    @Override
    public void exit()
    {
        audio.stop(musicVoice);
        musicSound.release();
        chimeSound.release();
        textures.release(lightTexture);
        textures.release(dotTexture);
    }

    @Override
    public void dispose()
    {
        // Nothing more to release: the sounds and the textures are released at exit.
    }

    /**
     * Creates a square texture of one color.
     *
     * @param side The side, in pixels.
     * @param color The color, {@code 0xAARRGGBB}.
     * @return The texture.
     */
    private int square(int side, int color)
    {
        final int[] pixels = new int[side * side];
        Arrays.fill(pixels, color);
        return textures.create(side, side, pixels);
    }
}
