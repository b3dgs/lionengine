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

import com.b3dgs.lionengine.Checks;

/**
 * Emitter of sounds: the pan, the pitch and the optional position in the world that the voices played through it
 * follow while they play (ADR-0033, ADR-0213, REQ-AUDIO-014, REQ-AUDIO-015).
 *
 * <p>
 * A game keeps one emitter per object that makes sounds, such as a car, an enemy or a waterfall, and plays its sounds
 * through it: {@link Audio#play(ShortSound, int, SoundEmitter)}, {@link Audio#play(VariantSet, int, SoundEmitter)},
 * {@link Audio#playAll(VariantSet, int, SoundEmitter, int[])} and {@link Audio#play(LongSound, SoundEmitter)}. A voice
 * starts with the values of its emitter at the play, from its first frame, and a change of the emitter reaches every
 * voice still playing through it at once, from its next audio buffer: a motor whose pitch follows its speed, a moving
 * enemy. A sound played without an emitter is centered, at its own pitch, and not positional.
 * </p>
 *
 * <ul>
 * <li>Pitch: the playback rate, from {@link Audio#MIN_PITCH} to {@link Audio#MAX_PITCH}, {@link Audio#NORMAL_PITCH} by
 * default; a pitch of {@code 2} plays an octave higher and twice as fast. A pitch varied at each play is set before
 * the play; the voices still playing through the emitter take it too.</li>
 * <li>Pan: from {@link Audio#MIN_PAN} (left) to {@link Audio#MAX_PAN} (right), {@link Audio#CENTER_PAN} by default, a
 * balance: at the center both channels play at full gain, as a sound played without an emitter.</li>
 * <li>Position: once {@link #setPosition(double, double)} is called, the emitter is positional until
 * {@link #clearPosition()}: its pan and a distance factor of its gain come from its position relative to the listener
 * of the {@link Audio} ({@link Audio#setListener(double, double)}, normally the center of the camera), in meters of
 * the world (Y up), and its own pan is not used. The pan is the horizontal offset divided by the far distance, kept in
 * {@code [-1, 1]}; the distance factor is {@code 1} within the near distance, falls linearly to {@code 0} at the far
 * distance and stays {@code 0} beyond ({@link Audio#setSpatialRange(double, double)}). The effective gain of a voice
 * becomes master × group × sound × distance factor.</li>
 * </ul>
 *
 * <p>
 * An emitter belongs to the {@link Audio} of its last play, which its changes reach; it holds no resource. Threads:
 * runtime thread only, as its {@link Audio}. Changing an emitter allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class SoundEmitter
{
    /** Name of the argument in the message of a check. */
    private static final String COORDINATE_NAME = "Coordinate";

    /** The audio system of its last play, {@code null} before. */
    private Audio audio;
    /** The pan, when not positional. */
    private double pan = Audio.CENTER_PAN;
    /** The pitch. */
    private double pitch = Audio.NORMAL_PITCH;
    /** The horizontal position, in meters. */
    private double x;
    /** The vertical position, in meters. */
    private double y;
    /** {@code true} once a position is set, until it is cleared. */
    private boolean positional;

    /**
     * Creates an emitter centered, at the normal pitch, not positional.
     */
    public SoundEmitter()
    {
        super();
    }

    /**
     * Sets the pan, used while the emitter is not positional; the voices playing through it get it at once.
     *
     * @param pan The pan, from {@link Audio#MIN_PAN} to {@link Audio#MAX_PAN}.
     * @throws IllegalArgumentException If the pan is NaN or outside its range; nothing changes then.
     */
    public void setPan(double pan)
    {
        VoiceChecks.checkPan(pan);
        this.pan = pan;
        update();
    }

    /**
     * Returns the pan set by {@link #setPan(double)}, used while the emitter is not positional.
     *
     * @return The pan, {@link Audio#CENTER_PAN} by default.
     */
    public double getPan()
    {
        return pan;
    }

    /**
     * Sets the pitch; the voices playing through it get it at once, from where they are in their sound.
     *
     * @param pitch The pitch, from {@link Audio#MIN_PITCH} to {@link Audio#MAX_PITCH}.
     * @throws IllegalArgumentException If the pitch is NaN or outside its range; nothing changes then.
     */
    public void setPitch(double pitch)
    {
        VoiceChecks.checkPitch(pitch);
        this.pitch = pitch;
        update();
    }

    /**
     * Returns the pitch.
     *
     * @return The pitch, {@link Audio#NORMAL_PITCH} by default.
     */
    public double getPitch()
    {
        return pitch;
    }

    /**
     * Sets the position and makes the emitter positional; the voices playing through it get their new pan and gain at
     * once.
     *
     * @param x The horizontal position, in meters of the world.
     * @param y The vertical position, in meters of the world, Y up.
     * @throws IllegalArgumentException If a coordinate is NaN or infinite; nothing changes then.
     */
    public void setPosition(double x, double y)
    {
        Checks.finite(x, COORDINATE_NAME);
        Checks.finite(y, COORDINATE_NAME);
        this.x = x;
        this.y = y;
        positional = true;
        update();
    }

    /**
     * Makes the emitter not positional: its voices take its own pan again and lose their distance factor, at once.
     */
    public void clearPosition()
    {
        positional = false;
        update();
    }

    /**
     * Tells whether the emitter is positional.
     *
     * @return {@code true} from {@link #setPosition(double, double)} until {@link #clearPosition()}.
     */
    public boolean isPositional()
    {
        return positional;
    }

    /**
     * Returns the horizontal position.
     *
     * @return The last horizontal position set, in meters, {@code 0} if none.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position.
     *
     * @return The last vertical position set, in meters, {@code 0} if none.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Records the audio system that played through the emitter, which gets its changes.
     *
     * @param player The audio system.
     */
    void played(Audio player)
    {
        audio = player;
    }

    /**
     * Gives the voices playing through the emitter its new values.
     */
    private void update()
    {
        if (audio != null)
        {
            audio.getVoices().update(this);
        }
    }
}
