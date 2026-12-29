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

/**
 * Mixer group of an {@link Audio}: a gain shared by every sound of the group, changed at once or faded, a low-pass
 * filter and a part sent to the reverberation (ADR-0033, ADR-0071, ADR-0213, ADR-0597, REQ-AUDIO-012, REQ-AUDIO-016,
 * REQ-AUDIO-018).
 *
 * <p>
 * The groups {@link #MUSIC}, {@link #EFFECTS} and {@link #UI} exist in every {@link Audio}; a game adds its own with
 * {@link Audio#addGroup(String)}, and gets any of them with {@link Audio#getGroup(String)}. Each sound is in exactly
 * one group, named by its id on its handle: {@link #EFFECTS} by default for a {@link ShortSound}, {@link #MUSIC} for a
 * {@link LongSound} ({@link ShortSound#setGroup(String)}, {@link LongSound#setGroup(String)}). The effective gain of a
 * voice is master × group × sound.
 * </p>
 *
 * <p>
 * {@link #setGain(double)} reaches every voice of the group at once, as a step at its next audio buffer;
 * {@link #fade(double, double)} sets the gain of the group to a target and ramps every voice of the group to its new
 * effective gain in the backend, linearly over a duration, each voice reporting its completion to the
 * {@link FadeListener} of the {@link Audio}. A voice keeps the group it started with, as its looping.
 * </p>
 *
 * <p>
 * {@link #setLowPass(double)} muffles every voice of the group with a one-pole low-pass filter of a cutoff frequency
 * (6 dB per octave above it), applied by the backend to each voice, from its first frame for a voice played later: the
 * music under a pause menu, for example, with a fade of the group to duck it. The cutoff changes as a step at the next
 * audio buffer; a game sweeps it by setting it at each update, from a tween. {@link Audio#NO_LOW_PASS}, the default,
 * removes the filter.
 * </p>
 *
 * <p>
 * {@link #setReverbSend(double)} sends a part of every voice of the group to the reverberation of the place, given by
 * {@link Audio#setReverb(Reverb)}, which adds its echoes to the voices: the steps and the shots in a cave, for example,
 * while the music and the interface, in other groups, stay without echoes. {@link Audio#MIN_REVERB_SEND}, the default,
 * sends nothing.
 * </p>
 *
 * <p>
 * Threads: runtime thread only, as its {@link Audio}. Changing the gain, fading, changing the filter or the reverb send
 * allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class MixerGroup
{
    /** Id of the music group, the default group of the long sounds. */
    public static final String MUSIC = "music";
    /** Id of the effects group, the default group of the short sounds. */
    public static final String EFFECTS = "effects";
    /** Id of the user interface group. */
    public static final String UI = "ui";

    /**
     * Checks a group id.
     *
     * @param id The id.
     * @return The id.
     * @throws IllegalArgumentException If it is {@code null} or empty.
     */
    static String checkId(String id)
    {
        if (id == null || id.isEmpty())
        {
            throw new IllegalArgumentException("Mixer group id must not be null or empty");
        }
        return id;
    }

    /** The audio system of the group. */
    private final Audio audio;
    /** The id. */
    private final String id;
    /** The gain. */
    private double gain = Audio.MAX_GAIN;
    /** The cutoff of the low-pass filter, in Hz. */
    private double lowPass = Audio.NO_LOW_PASS;
    /** The part sent to the reverberation. */
    private double reverbSend = Audio.MIN_REVERB_SEND;

    /**
     * Creates a group of full gain.
     *
     * @param audio The audio system of the group.
     * @param id The id, checked.
     */
    MixerGroup(Audio audio, String id)
    {
        super();

        this.audio = audio;
        this.id = id;
    }

    /**
     * Returns the id of the group.
     *
     * @return The id, never {@code null} nor empty.
     */
    public String getId()
    {
        return id;
    }

    /**
     * Sets the gain of the group; every voice of the group gets its new effective gain at once, from its next audio
     * buffer; a voice of the group that is fading keeps fading, toward its new effective gain, in its remaining time.
     *
     * @param gain The gain, from {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     * @throws IllegalArgumentException If the gain is NaN or outside its range; nothing changes then.
     */
    public void setGain(double gain)
    {
        VoiceChecks.checkGain(gain);
        this.gain = gain;
        audio.getVoices().updateGain(this);
    }

    /**
     * Fades the group: its gain becomes the target at once, so that {@link #getGain()} returns it and a sound played
     * from now on starts at it, and every voice of the group ramps linearly from the gain it has to its new effective
     * gain over the duration, in the backend. Each voice reports the end of its ramp to the {@link FadeListener} of the
     * {@link Audio} through the inbox; a group with no voice playing reports nothing. A fade to {@code 0} stops no
     * voice. A voice fading out ({@link LongSound#fadeOut(double)}) keeps its own ramp.
     *
     * @param gain The target gain, from {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     * @param seconds The duration, in seconds, finite and not negative.
     * @throws IllegalArgumentException If the gain or the duration is invalid; nothing changes then.
     */
    public void fade(double gain, double seconds)
    {
        VoiceChecks.checkGain(gain);
        VoiceChecks.checkSeconds(seconds);
        this.gain = gain;
        audio.getVoices().fade(this, seconds);
    }

    /**
     * Returns the gain of the group.
     *
     * @return The gain, {@link Audio#MAX_GAIN} by default; the target of its last fade.
     */
    public double getGain()
    {
        return gain;
    }

    /**
     * Sets the cutoff of the low-pass filter of the group; every voice of the group gets it at once, from its next
     * audio buffer, and a voice played later from its first frame.
     *
     * @param cutoff The cutoff frequency, in Hz, positive; {@link Audio#NO_LOW_PASS} to remove the filter. A cutoff at
     *            or above half the output rate of the backend lets every frequency pass.
     * @throws IllegalArgumentException If the cutoff is NaN, zero or negative; nothing changes then.
     */
    public void setLowPass(double cutoff)
    {
        VoiceChecks.checkLowPass(cutoff);
        lowPass = cutoff;
        audio.getVoices().updateLowPass(this);
    }

    /**
     * Returns the cutoff of the low-pass filter of the group.
     *
     * @return The cutoff, in Hz, {@link Audio#NO_LOW_PASS} by default.
     */
    public double getLowPass()
    {
        return lowPass;
    }

    /**
     * Sets the part of the group sent to the reverberation; every voice of the group gets it at once, from its next
     * audio buffer, and a voice played later from its first frame. The echoes already heard go on (ADR-0597).
     *
     * @param send The part, from {@link Audio#MIN_REVERB_SEND} to {@link Audio#MAX_REVERB_SEND}, where the echoes of a
     *            sustained sound are about as loud as the sound itself.
     * @throws IllegalArgumentException If the send is NaN or outside its range; nothing changes then.
     */
    public void setReverbSend(double send)
    {
        VoiceChecks.checkReverbSend(send);
        reverbSend = send;
        audio.getVoices().updateReverbSend(this);
    }

    /**
     * Returns the part of the group sent to the reverberation.
     *
     * @return The part, {@link Audio#MIN_REVERB_SEND} by default.
     */
    public double getReverbSend()
    {
        return reverbSend;
    }
}
