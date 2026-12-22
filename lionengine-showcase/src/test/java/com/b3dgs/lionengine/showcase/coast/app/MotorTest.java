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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the sounds that follow the roadster of Copper Coast, over the fake audio backend: the loops of the engine and of
 * the tyres, the gears, a vehicle going by, the pause and the game without sound (REQ-DOC-001, ADR-0455, ADR-0213).
 */
final class MotorTest
{
    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    MotorTest()
    {
        super();
    }

    /**
     * Starts the game.
     */
    @BeforeEach
    void start()
    {
        rig = new CoastRig(true);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Creates a run already going.
     *
     * @return The run.
     */
    private static Race race()
    {
        final Race race = new Race();
        race.startCruise();
        return race;
    }

    /**
     * Returns the low-pass cutoff of the music.
     *
     * @return The cutoff, in hertz.
     */
    private double getCutoff()
    {
        return rig.getGame().getSounds().getAudio().getGroup(MixerGroup.MUSIC).getLowPass();
    }

    /**
     * A start plays the two loops, once, and a stop ends them, twice without harm.
     */
    @Test
    void testStartStop()
    {
        final Motor motor = rig.getGame().getMotor();
        assertFalse(motor.isRunning());
        assertTrue(rig.getLoops().isEmpty());

        motor.start();
        motor.start();
        assertTrue(motor.isRunning());
        assertEquals(2, rig.getLoops().size());
        final int skid = rig.getLoops().getLast().intValue();
        assertEquals(0.0, rig.getAudio().getGain(skid), "The tyres are silent at the start");

        motor.stop();
        motor.stop();
        assertFalse(motor.isRunning());
        assertTrue(rig.getLoops().isEmpty());
    }

    /**
     * The pitch of the engine rises with the speed, falls back at each gear, and stays in the range of the audio; the
     * voice follows it.
     */
    @Test
    void testGears()
    {
        final Motor motor = rig.getGame().getMotor();
        final Race race = race();
        motor.start();
        final int engine = rig.getLoops().getFirst().intValue();
        final double idle = motor.getPitch();
        final List<Double> pitches = new ArrayList<>();
        Drives.hold(race, 0.0, true, run ->
        {
            motor.update(run, true, Drives.STEP);
            pitches.add(Double.valueOf(motor.getPitch()));
            assertEquals(motor.getPitch(), rig.getAudio().getPitch(engine), 1.0e-9);
            return run.getSpeed() > 45.0;
        });

        assertTrue(pitches.get(20).doubleValue() > idle);
        int falls = 0;
        for (int i = 1; i < pitches.size() - 1; i++)
        {
            final double pitch = pitches.get(i).doubleValue();
            if (pitch > pitches.get(i - 1).doubleValue() && pitch > pitches.get(i + 1).doubleValue())
            {
                falls++;
            }
        }
        assertTrue(falls >= 2, "Gear changes: " + falls);
        assertTrue(pitches.stream()
                          .allMatch(pitch -> pitch.doubleValue() >= Audio.MIN_PITCH
                                             && pitch.doubleValue() <= Audio.MAX_PITCH));
    }

    /**
     * On the start line the throttle revs the engine and makes it louder, released it idles again.
     */
    @Test
    void testRev()
    {
        final Motor motor = rig.getGame().getMotor();
        final Race race = new Race();
        race.start(Difficulty.NORMAL);
        motor.start();
        final int engine = rig.getLoops().getFirst().intValue();
        final double idle = motor.getPitch();
        motor.update(race, false, Drives.STEP);
        final double quiet = rig.getAudio().getGain(engine);
        assertEquals(idle, motor.getPitch(), 1.0e-9);

        for (int i = 0; i < 60; i++)
        {
            motor.update(race, true, Drives.STEP);
        }
        assertTrue(motor.getPitch() > idle);
        assertTrue(rig.getAudio().getGain(engine) > quiet);

        for (int i = 0; i < 120; i++)
        {
            motor.update(race, false, Drives.STEP);
        }
        assertEquals(idle, motor.getPitch(), 0.01);
        assertEquals(quiet, rig.getAudio().getGain(engine), 1.0e-9);
    }

    /**
     * The tyres are heard on the verge and in a hard steering at speed, and silent again after.
     */
    @Test
    void testTyres()
    {
        final Motor motor = rig.getGame().getMotor();
        final Race race = race();
        motor.start();
        final int tyres = rig.getLoops().getLast().intValue();
        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 20.0);
        motor.update(race, true, Drives.STEP);
        assertEquals(0.0, rig.getAudio().getGain(tyres));

        Drives.hold(race, 1.0, true, Race::isOffRoad);
        motor.update(race, true, Drives.STEP);
        assertTrue(rig.getAudio().getGain(tyres) > 0.0);

        final Race other = race();
        for (int i = 0; i < 120; i++)
        {
            motor.update(other, false, Drives.STEP);
        }
        assertEquals(0.0, rig.getAudio().getGain(tyres), 0.001);

        Drives.pilot(other, run -> run.getSpeed() > 0.9 * Tuning.MAX_SPEED);
        final double side = other.getX() > 0.0 ? -1.0 : 1.0;
        Drives.hold(other, side, true, run -> Math.abs(run.getSteer()) > 0.95);
        assertFalse(other.isOffRoad());
        motor.update(other, true, Drives.STEP);
        assertTrue(rig.getAudio().getGain(tyres) > 0.001);
    }

    /**
     * A vehicle overtaken is heard once, on one side only.
     */
    @Test
    void testPass()
    {
        final Motor motor = rig.getGame().getMotor();
        final Race race = race();
        motor.start();
        final int played = rig.getAudio().getPlayed().size();
        Drives.pilot(race, run ->
        {
            motor.update(run, true, Drives.STEP);
            return run.getPasses() > 0;
        });

        assertEquals(played + 1, rig.getAudio().getPlayed().size());
        assertNotEquals(0.0, race.getLastSide());
        assertEquals(1, rig.countPanned(race.getLastSide() < 0.0 ? Audio.MIN_PAN : Audio.MAX_PAN), "On its side");

        motor.update(race, true, Drives.STEP);
        assertEquals(played + 1, rig.getAudio().getPlayed().size());
    }

    /**
     * A pause holds the two loops and muffles the music, a resume and a stop clear it.
     */
    @Test
    void testPause()
    {
        final Motor motor = rig.getGame().getMotor();
        motor.setPaused(true);
        assertEquals(Audio.NO_LOW_PASS, getCutoff(), "No loop to pause");

        motor.start();
        motor.setPaused(true);
        assertTrue(rig.getLoops().stream().allMatch(voice -> rig.getAudio().isPaused(voice.intValue())));
        assertTrue(getCutoff() < Audio.NO_LOW_PASS);

        motor.setPaused(false);
        assertTrue(rig.getLoops().stream().noneMatch(voice -> rig.getAudio().isPaused(voice.intValue())));
        assertEquals(Audio.NO_LOW_PASS, getCutoff());

        motor.setPaused(true);
        motor.stop();
        assertEquals(Audio.NO_LOW_PASS, getCutoff());
    }

    /**
     * A release ends the loops, and the release of the game after it does no harm.
     */
    @Test
    void testRelease()
    {
        final Motor motor = rig.getGame().getMotor();
        motor.start();

        motor.release();

        assertFalse(motor.isRunning());
        assertTrue(rig.getLoops().isEmpty());
        motor.release();
        assertFalse(motor.isRunning());
    }

    /**
     * On a silent backend nothing runs and every method does nothing.
     */
    @Test
    void testSilent()
    {
        try (CoastRig silent = new CoastRig(false))
        {
            final Motor motor = silent.getGame().getMotor();
            final double pitch = motor.getPitch();
            motor.attach(new Audio(new SilentAudioBackend()));
            motor.start();
            motor.update(race(), true, Drives.STEP);
            motor.setPaused(true);
            motor.setPaused(false);
            assertFalse(motor.isRunning());
            assertEquals(pitch, motor.getPitch());
            motor.stop();

            final PlayScene scene = silent.play();
            silent.frames(5);
            assertEquals(Phase.COUNTDOWN, scene.getRace().getPhase());
            assertTrue(silent.getAudio().getPlayed().isEmpty());
        }
    }
}
