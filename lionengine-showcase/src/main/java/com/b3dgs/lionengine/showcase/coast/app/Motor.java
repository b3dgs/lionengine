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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * The sounds that follow the roadster: the loop of its engine, whose pitch follows its speed through the gears, the
 * loop of its tyres on the verge and in a hard bend, the air of a vehicle going by on its side, and the music heard
 * through a low-pass filter during a pause (ADR-0455, ADR-0213).
 *
 * <p>
 * The engine and the tyres are two looping sounds played through a {@link SoundEmitter} each: the pitch of the first
 * and the gain of the second change at every step while they play. On a {@link SilentAudioBackend} nothing plays and
 * every method does nothing. Runtime thread only, but for the creation and the release.
 * </p>
 */
final class Motor
{
    /** Number of gears. */
    private static final int GEARS = 5;
    /** Pitch of the engine at the bottom of a gear. */
    private static final double PITCH_LOW = 0.62;
    /** Pitch the engine gains through a gear. */
    private static final double PITCH_RANGE = 0.72;
    /** Pitch the engine gains per gear. */
    private static final double PITCH_GEAR = 0.08;
    /** Pitch of the engine revved on the start line. */
    private static final double PITCH_REV = 1.15;
    /** How fast the pitch follows its target, per second. */
    private static final double PITCH_RATE = 9.0;
    /** Gain of the engine idling. */
    private static final double GAIN_IDLE = 0.22;
    /** Gain of the engine pushing. */
    private static final double GAIN_LOAD = 0.36;
    /** Gain of the tyres on the verge. */
    private static final double GAIN_SKID = 0.3;
    /** Steering from which the tyres squeal in a bend at full speed. */
    private static final double SKID_STEER = 0.85;
    /** Part of the top speed from which the tyres squeal in a bend. */
    private static final double SKID_SPEED = 0.7;
    /** How fast the gain of the tyres follows its target, per second. */
    private static final double SKID_RATE = 8.0;
    /** Gain of a vehicle going by. */
    private static final double GAIN_WHOOSH = 0.55;
    /** Cutoff of the music during a pause, in hertz. */
    private static final double MUFFLED = 700.0;
    /** Priority of the loops, never stolen. */
    private static final int PRIORITY = Audio.MAX_PRIORITY;

    /** Emitter of the engine. */
    private final SoundEmitter engineEmitter = new SoundEmitter();
    /** Emitter of the vehicles going by. */
    private final SoundEmitter passEmitter = new SoundEmitter();
    /** The audio system, silent until the one of the game is attached. */
    private Audio audio = new Audio(new SilentAudioBackend());
    /** Loop of the engine. */
    private final ShortSound engine;
    /** Loop of the tyres. */
    private final ShortSound skid;
    /** Sound of a vehicle going by. */
    private final ShortSound whoosh;
    /** Voice of the engine, {@link AudioBackend#NO_VOICE} while stopped or silent. */
    private int engineVoice = AudioBackend.NO_VOICE;
    /** Voice of the tyres, {@link AudioBackend#NO_VOICE} while stopped or silent. */
    private int skidVoice = AudioBackend.NO_VOICE;
    /** Pitch of the engine. */
    private double pitch = PITCH_LOW;
    /** Gain of the tyres. */
    private double squeal;
    /** Vehicles overtaken at the last step. */
    private int passes;

    /**
     * Creates the motor and loads its sounds.
     *
     * @param resources The resources of the sound files.
     */
    Motor(Resources resources)
    {
        final ShortSoundCache cache = new ShortSoundCache(resources);
        engine = cache.load(Assets.ENGINE);
        engine.setLooping(true);
        skid = cache.load(Assets.SKID);
        skid.setLooping(true);
        whoosh = cache.load(Assets.WHOOSH);
        whoosh.setGain(GAIN_WHOOSH);
    }

    /**
     * Attaches the audio system the loops play through.
     *
     * @param system The audio system of the game.
     */
    void attach(Audio system)
    {
        audio = system;
    }

    /**
     * Starts the loops of a run.
     */
    void start()
    {
        if (!isRunning())
        {
            pitch = PITCH_LOW;
            squeal = 0.0;
            passes = 0;
            engineEmitter.setPitch(pitch);
            engine.setGain(GAIN_IDLE);
            skid.setGain(0.0);
            engineVoice = audio.play(engine, PRIORITY, engineEmitter);
            skidVoice = audio.play(skid, PRIORITY);
        }
    }

    /**
     * Follows the roadster for one update step.
     *
     * @param race The run.
     * @param gas {@code true} while the throttle is held.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, boolean gas, double stepSeconds)
    {
        if (isRunning())
        {
            final boolean waiting = race.getPhase() == Phase.COUNTDOWN;
            final boolean pushing = gas && (waiting || race.getPhase() == Phase.RACING);
            final double target = waiting && gas ? PITCH_REV : getPitch(race.getSpeed());
            pitch += (target - pitch) * Math.min(1.0, PITCH_RATE * stepSeconds);
            engineEmitter.setPitch(Math.clamp(pitch, Audio.MIN_PITCH, Audio.MAX_PITCH));
            engine.setGain(pushing ? GAIN_LOAD : GAIN_IDLE);
            updateTyres(race, stepSeconds);
            pass(race);
        }
    }

    /**
     * Makes the tyres heard on the verge and in a hard bend at speed.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    private void updateTyres(Race race, double stepSeconds)
    {
        final double ratio = race.getSpeed() / Tuning.MAX_SPEED;
        final boolean sliding = Math.abs(race.getSteer()) > SKID_STEER && ratio > SKID_SPEED;
        final double wanted = race.isOffRoad() || sliding ? GAIN_SKID * Math.min(1.0, ratio * 2.0) : 0.0;
        squeal += (wanted - squeal) * Math.min(1.0, SKID_RATE * stepSeconds);
        skid.setGain(squeal);
    }

    /**
     * Returns the pitch of the engine at a speed: it rises through each gear and falls back at the next one.
     *
     * @param speed The speed of the roadster, in meters per second.
     * @return The pitch.
     */
    private static double getPitch(double speed)
    {
        final double gears = Math.min(1.0, speed / Tuning.TURBO_SPEED) * GEARS;
        final int gear = Math.min(GEARS - 1, (int) gears);
        return PITCH_LOW + (gears - gear) * PITCH_RANGE + gear * PITCH_GEAR;
    }

    /**
     * Plays the air of a vehicle overtaken, on its side.
     *
     * @param race The run.
     */
    private void pass(Race race)
    {
        if (race.getPasses() > passes)
        {
            passEmitter.setPan(race.getLastSide() < 0.0 ? Audio.MIN_PAN : Audio.MAX_PAN);
            audio.play(whoosh, passEmitter);
        }
        passes = race.getPasses();
    }

    /**
     * Stops the loops.
     */
    void stop()
    {
        if (isRunning())
        {
            audio.stop(engineVoice);
            audio.stop(skidVoice);
            engineVoice = AudioBackend.NO_VOICE;
            skidVoice = AudioBackend.NO_VOICE;
            setMuffled(false);
        }
    }

    /**
     * Pauses or resumes the loops.
     *
     * @param paused {@code true} to pause them.
     */
    void setPaused(boolean paused)
    {
        if (isRunning())
        {
            if (paused)
            {
                audio.pause(engineVoice);
                audio.pause(skidVoice);
            }
            else
            {
                audio.resume(engineVoice);
                audio.resume(skidVoice);
            }
            setMuffled(paused);
        }
    }

    /**
     * Muffles the music, or clears it again.
     *
     * @param muffled {@code true} to hear the music through a low-pass filter.
     */
    private void setMuffled(boolean muffled)
    {
        audio.getGroup(MixerGroup.MUSIC).setLowPass(muffled ? MUFFLED : Audio.NO_LOW_PASS);
    }

    /**
     * Tells whether the loops play.
     *
     * @return {@code true} between {@link #start()} and {@link #stop()}, unless the audio is silent.
     */
    boolean isRunning()
    {
        return engineVoice != AudioBackend.NO_VOICE;
    }

    /**
     * Returns the pitch of the engine.
     *
     * @return The pitch.
     */
    double getPitch()
    {
        return pitch;
    }

    /**
     * Releases the sounds.
     */
    void release()
    {
        stop();
        engine.release();
        skid.release();
        whoosh.release();
    }
}
