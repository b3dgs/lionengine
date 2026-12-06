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
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Places sounds in the world, bends a pitch and muffles the sound under a pause menu (REQ-AUDIO-014 to REQ-AUDIO-016,
 * ADR-0033, ADR-0213).
 *
 * <p>
 * A race along a valley: the motor of the car loops through a {@link SoundEmitter} that follows the car, its pitch
 * rising with the speed, from {@link Audio#NORMAL_PITCH} at rest to {@link Audio#MAX_PITCH} at {@link #MAX_SPEED}; a
 * waterfall streams its loop through a second emitter placed at {@link #WATERFALL_X}; the music plays without an
 * emitter, centered. At each update the game moves the car's emitter and sets the listener to the center of the
 * camera: each positional sound takes its pan from its horizontal offset and its gain from its distance, full within
 * the near distance, silent from the far distance ({@link Audio#DEFAULT_NEAR_DISTANCE},
 * {@link Audio#DEFAULT_FAR_DISTANCE}). The pause menu ducks the music with a fade of its group to {@link #DUCK_GAIN}
 * and muffles the music and the effects with the low-pass filter of their groups at {@link #PAUSE_CUTOFF}; leaving the
 * menu fades the music back and removes the filters. Every update allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class SpatialSoundExample
{
    /** Key of the motor loop, in the game data. */
    public static final ResourceKey MOTOR = new ResourceKey("sounds/motor.wav");
    /** Key of the waterfall loop, in the game data. */
    public static final ResourceKey WATERFALL = new ResourceKey("sounds/waterfall.wav");
    /** Key of the music, in the game data. */
    public static final ResourceKey THEME = new ResourceKey("music/valley.wav");
    /** Horizontal position of the waterfall, in meters. */
    public static final double WATERFALL_X = 30.0;
    /** Speed of the car at which the motor reaches the highest pitch, in meters per second. */
    public static final double MAX_SPEED = 40.0;
    /** Gain of the music group under the pause menu. */
    public static final double DUCK_GAIN = 0.3;
    /** Duration of the duck and of its return, in seconds. */
    public static final double DUCK_SECONDS = 0.25;
    /** Cutoff of the low-pass filter under the pause menu, in Hz. */
    public static final double PAUSE_CUTOFF = 600.0;

    /**
     * Private constructor.
     */
    private SpatialSoundExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Enters the valley: plays the music, the motor of the car at rest at the origin and the waterfall at its place,
     * the two loops through their emitters.
     *
     * @param cache The short-sound cache over the game data holding {@link #MOTOR}.
     * @param loader The long-sound loader over the game data holding {@link #WATERFALL} and {@link #THEME}.
     * @param audio The audio system.
     * @return The sounds of the scene, playing.
     */
    public static Valley enter(ShortSoundCache cache, LongSoundLoader loader, Audio audio)
    {
        final ShortSound motor = cache.load(MOTOR);
        motor.setLooping(true);
        final LongSound waterfall = loader.stream(WATERFALL);
        waterfall.setLooping(true);
        waterfall.setGroup(MixerGroup.EFFECTS);
        final LongSound theme = loader.stream(THEME);
        theme.setLooping(true);

        final SoundEmitter car = new SoundEmitter();
        car.setPosition(0.0, 0.0);
        final SoundEmitter fall = new SoundEmitter();
        fall.setPosition(WATERFALL_X, 0.0);
        final int motorVoice = audio.play(motor, Audio.MAX_PRIORITY, car);
        final int waterfallVoice = audio.play(waterfall, fall);
        final int themeVoice = audio.play(theme);
        return new Valley(motor, waterfall, theme, car, motorVoice, waterfallVoice, themeVoice);
    }

    /**
     * Updates the sounds of the race, at each update of the game: moves the motor with the car, sets its pitch from
     * the speed, and puts the listener at the center of the camera.
     *
     * @param audio The audio system.
     * @param valley The sounds of the scene.
     * @param carX The horizontal position of the car, in meters.
     * @param speed The speed of the car, in meters per second, not negative.
     * @param cameraX The horizontal position of the center of the camera, in meters.
     */
    public static void update(Audio audio, Valley valley, double carX, double speed, double cameraX)
    {
        final SoundEmitter car = valley.car();
        car.setPosition(carX, 0.0);
        car.setPitch(Math.clamp(Audio.NORMAL_PITCH + speed / MAX_SPEED, Audio.NORMAL_PITCH, Audio.MAX_PITCH));
        audio.setListener(cameraX, 0.0);
    }

    /**
     * Opens the pause menu: ducks the music and muffles the music and the effects.
     *
     * @param audio The audio system.
     */
    public static void openPauseMenu(Audio audio)
    {
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        music.fade(DUCK_GAIN, DUCK_SECONDS);
        music.setLowPass(PAUSE_CUTOFF);
        audio.getGroup(MixerGroup.EFFECTS).setLowPass(PAUSE_CUTOFF);
    }

    /**
     * Closes the pause menu: brings the music back and removes the filters.
     *
     * @param audio The audio system.
     */
    public static void closePauseMenu(Audio audio)
    {
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        music.fade(Audio.MAX_GAIN, DUCK_SECONDS);
        music.setLowPass(Audio.NO_LOW_PASS);
        audio.getGroup(MixerGroup.EFFECTS).setLowPass(Audio.NO_LOW_PASS);
    }

    /**
     * Leaves the valley: stops every sound and releases them.
     *
     * @param audio The audio system.
     * @param valley The sounds of the scene.
     */
    public static void exit(Audio audio, Valley valley)
    {
        audio.stopAll();
        valley.waterfall().release();
        valley.theme().release();
        valley.motor().release();
    }

    /**
     * The sounds of the valley.
     *
     * @param motor The motor loop, a short sound.
     * @param waterfall The waterfall loop, streamed, in the effects group.
     * @param theme The music, streamed, in the music group.
     * @param car The emitter of the car.
     * @param motorVoice The voice of the motor.
     * @param waterfallVoice The voice of the waterfall.
     * @param themeVoice The voice of the music.
     * @since 11.0.0
     */
    public record Valley(ShortSound motor,
                         LongSound waterfall,
                         LongSound theme,
                         SoundEmitter car,
                         int motorVoice,
                         int waterfallVoice,
                         int themeVoice)
    {
        // Value type of the example.
    }
}
