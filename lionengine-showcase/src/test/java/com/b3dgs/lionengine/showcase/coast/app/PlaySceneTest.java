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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Pilot;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the race scene of Copper Coast through the loop, played with a gamepad and the keyboard: its start, the pause
 * and the ways out, the sounds, the shakes and the flash of the events, the slow motion of the goal and the best score
 * (REQ-DOC-001, ADR-0455).
 */
final class PlaySceneTest
{
    /** Most frames of a drive: a whole run. */
    private static final int LIMIT = 15_000;

    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    PlaySceneTest()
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
     * Connects the gamepad and starts a race.
     *
     * @return The scene.
     */
    private PlayScene playWithPad()
    {
        rig.getPad().connect();
        rig.frames(1);
        return rig.play();
    }

    /**
     * Runs frames until an event of the run.
     *
     * @param scene The scene.
     * @param event The event.
     * @param drive Gives the inputs of each frame.
     */
    private void until(PlayScene scene, int event, Runnable drive)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            drive.run();
            rig.frames(1);
            if ((scene.getRace().getEvents() & event) != 0)
            {
                return;
            }
        }
        assertEquals(event, scene.getRace().getEvents(), "Event never seen");
    }

    /**
     * Steers with the stick of the gamepad and pushes one of its triggers.
     *
     * @param steer The steering.
     * @param brake {@code true} for the brake, {@code false} for the throttle.
     */
    private void push(double steer, boolean brake)
    {
        rig.getPad().axis(GamepadAxis.LEFT_X, steer);
        rig.getPad().axis(GamepadAxis.RIGHT_TRIGGER, brake ? 0.0 : 1.0);
        rig.getPad().axis(GamepadAxis.LEFT_TRIGGER, brake ? 1.0 : 0.0);
    }

    /**
     * Tells whether the run was left.
     *
     * @return {@code true} while the menu is shown.
     */
    private boolean isMenu()
    {
        return rig.getGame().getScenes().getActive() instanceof MenuScene;
    }

    /**
     * Entering starts a run on its count, at the difficulty of the settings, with the loops of the motor; the frame has
     * the backdrop, one road, the roadster and the display.
     */
    @Test
    void testEnter()
    {
        rig.getGame().getSettings().cycleDifficulty(1);
        final PlayScene scene = rig.play();

        assertEquals(Phase.COUNTDOWN, scene.getRace().getPhase());
        assertEquals(Difficulty.HARD.getStartSeconds(), scene.getRace().getClock());
        assertTrue(rig.getGame().getMotor().isRunning());
        assertEquals(2, rig.getLoops().size());
        assertFalse(scene.isPaused());
        assertFalse(scene.isRecord());
        assertFalse(scene.isSlow());
        assertEquals(1, rig.getDrawn(RoadView.ROAD_LAYER).size());
        assertEquals(1, rig.getDrawn(RoadView.CAR_LAYER).size());
        assertFalse(rig.getDrawn(Hud.LAYER).isEmpty());
        assertFalse(rig.getDrawn(Backdrop.SKY_LAYER).isEmpty());
    }

    /**
     * Escape pauses a run going on, where its last step left it, and leaves it from the pause.
     */
    @Test
    void testEscape()
    {
        final PlayScene scene = rig.play();
        until(scene, Race.EVENT_GO, () -> rig.getGame().getInput().press(Key.UP));
        rig.frames(60);
        rig.tap(Key.ESCAPE);

        assertFalse(isMenu());
        assertTrue(scene.isPaused());
        rig.getGame().getInput().release(Key.UP);
        final double z = scene.getRace().getZ();
        final double clock = scene.getRace().getClock();
        assertTrue(z > 0.0);
        rig.frames(30);
        assertEquals(z, scene.getRace().getZ());
        assertEquals(clock, scene.getRace().getClock());
        assertTrue(rig.isShown("hud.paused", Palette.WHITE));
        assertTrue(rig.getLoops().stream().allMatch(voice -> rig.getAudio().isPaused(voice.intValue())));

        rig.tap(Key.ESCAPE);
        assertTrue(isMenu());
        assertFalse(rig.getGame().getMotor().isRunning());
        assertTrue(rig.getLoops().isEmpty());

        assertEquals(scene, rig.play(), "The same scene starts again");
        assertFalse(scene.isPaused());
        assertEquals(Phase.COUNTDOWN, scene.getRace().getPhase());
    }

    /**
     * The pause key pauses; the pause key, a confirmation or a click resumes.
     *
     * @param code The input code that resumes.
     */
    @ParameterizedTest
    @ValueSource(ints = { Key.P, Key.ENTER, PointerButton.LEFT })
    void testResume(int code)
    {
        final PlayScene scene = rig.play();
        rig.tap(Key.P);
        assertTrue(scene.isPaused());

        rig.tap(code);

        assertFalse(scene.isPaused());
        assertFalse(isMenu());
        assertEquals(Audio.NO_LOW_PASS,
                     rig.getGame().getSounds().getAudio().getGroup(MixerGroup.MUSIC).getLowPass());
    }

    /**
     * A confirmation during a run does nothing: it neither pauses nor leaves.
     */
    @Test
    void testConfirmWhilePlaying()
    {
        final PlayScene scene = rig.play();
        rig.tap(Key.ENTER);

        assertFalse(scene.isPaused());
        assertFalse(isMenu());
    }

    /**
     * A run lost is not paused, and is left by a confirmation once its end was shown, not before; its score, the
     * distance driven, is a new best only over the last one.
     *
     * @param best The best score before the run.
     * @param expected {@code true} if the run beats it.
     */
    @ParameterizedTest
    @CsvSource({ "0, true", "1000000, false" })
    void testOver(int best, boolean expected)
    {
        rig.getGame().keepBest(best);
        final PlayScene scene = rig.play();
        until(scene, Race.EVENT_GO, () -> rig.getGame().getInput().press(Key.UP));
        rig.frames(60);
        rig.getGame().getInput().release(Key.UP);
        until(scene, Race.EVENT_OVER, () -> rig.getGame().getInput().press(Key.DOWN));

        final int score = scene.getRace().getScore();
        assertTrue(score > 0);
        assertEquals(expected, scene.isRecord());
        assertEquals(Math.max(best, score), rig.getGame().getBest());
        assertFalse(scene.isSlow());
        assertFalse(rig.getGame().getMotor().isRunning());

        rig.tap(Key.P);
        assertFalse(scene.isPaused());
        rig.tap(Key.ENTER);
        assertFalse(isMenu(), "Too early to leave");
        while (!scene.getRace().isOver())
        {
            rig.frames(1);
        }
        rig.tap(Key.ENTER);
        assertTrue(isMenu());
    }

    /**
     * The back key leaves an ended run at once.
     */
    @Test
    void testBackAfterOver()
    {
        final PlayScene scene = rig.play();
        until(scene, Race.EVENT_OVER, () -> rig.getGame().getInput().release(Key.UP));
        assertFalse(scene.isRecord(), "No score, no best score");

        rig.tap(Key.ESCAPE);

        assertTrue(isMenu());
    }

    /**
     * The start is heard: each count, then the go.
     */
    @Test
    void testCountSounds()
    {
        final int before = rig.getAudio().getPlayed().size();
        final PlayScene scene = rig.play();
        // The sound of the menu, the two loops and the first count
        assertEquals(before + 4, rig.getAudio().getPlayed().size());

        until(scene, Race.EVENT_GO, () -> rig.getGame().getInput().release(Key.UP));

        assertEquals(before + 3 + Tuning.COUNTS + 1, rig.getAudio().getPlayed().size());
    }

    /**
     * The verge, then a roadside object shake the gamepad, the object harder, with a sound and a flash; a pause stops
     * the shaking.
     */
    @Test
    void testCrash()
    {
        final PlayScene scene = playWithPad();
        until(scene, Race.EVENT_GO, () -> push(0.0, false));
        assertEquals(0, rig.getPad().getRumbleCount());
        final int before = rig.getAudio().getPlayed().size();
        until(scene, Race.EVENT_CRASH, () -> push(1.0, false));

        assertEquals(1.0, rig.getPad().getRumbleLow());
        assertTrue(rig.getPad().getRumbleCount() > 1);
        assertTrue(rig.getAudio().getPlayed().size() > before);
        assertTrue(rig.getGame().getAssets().getFlash().isActive());

        rig.tap(GamepadButton.START);
        assertTrue(scene.isPaused());
        assertEquals(0.0, rig.getPad().getRumbleLow());
    }

    /**
     * A contact with a vehicle shakes the gamepad and throws sparks.
     */
    @Test
    void testBump()
    {
        final PlayScene scene = playWithPad();
        until(scene, Race.EVENT_BUMP, () -> push(Drives.aim(scene.getRace(), 0.0), false));

        assertTrue(rig.getPad().getRumbleCount() > 0);
        assertTrue(rig.getPad().getRumbleLow() > 0.0);
        assertTrue(rig.getGame().getAssets().getEffects().getCount() > 0);
    }

    /**
     * A turbo fired throws its flames and its sound.
     */
    @Test
    void testTurbo()
    {
        final PlayScene scene = playWithPad();
        until(scene, Race.EVENT_GO, () -> push(0.0, false));
        final int before = rig.getAudio().getPlayed().size();
        rig.getPad().press(GamepadButton.Y);
        rig.frames(10);

        assertTrue(scene.getRace().isTurbo());
        assertEquals(before + 1, rig.getAudio().getPlayed().size());
        assertTrue(rig.getGame().getAssets().getEffects().getCount() > 0);
        assertEquals(Tuning.START_CHARGES - 1, scene.getRace().getCharges());
    }

    /**
     * A whole run driven to the goal: a checkpoint flashes, the goal slows the time down for a moment then restores it,
     * stops the motor and keeps the best score.
     */
    @Test
    void testGoal()
    {
        final PlayScene scene = playWithPad();
        final Race race = scene.getRace();
        final Pilot pilot = new Pilot();
        final Runnable drive = () ->
        {
            pilot.update(race);
            push(pilot.getSteer(), pilot.isBrake());
        };
        until(scene, Race.EVENT_CHECKPOINT, drive);
        assertTrue(rig.getGame().getAssets().getFlash().isActive());
        assertTrue(scene.getHud().getNotices().isCheckpointShown());

        until(scene, Race.EVENT_GOAL, drive);
        assertTrue(scene.isSlow());
        assertTrue(scene.isRecord());
        assertEquals(race.getScore(), rig.getGame().getBest());
        assertFalse(rig.getGame().getMotor().isRunning());
        final int slow = countSteps(race, 60);
        assertTrue(slow > 0 && slow < 40, "Steps in slow motion: " + slow);

        rig.frames(60);
        assertFalse(scene.isSlow());
        assertEquals(30.0, countSteps(race, 30), 1.0);
        while (!race.isOver())
        {
            rig.frames(1);
        }
        rig.tap(Key.ENTER);
        assertTrue(isMenu());
    }

    /**
     * Counts the update steps of some frames of a run rolling on.
     *
     * @param race The run.
     * @param frames The number of frames.
     * @return The frames whose steps moved the roadster.
     */
    private int countSteps(Race race, int frames)
    {
        int steps = 0;
        for (int i = 0; i < frames; i++)
        {
            final double z = race.getZ();
            rig.frames(1);
            if (race.getZ() > z)
            {
                steps++;
            }
        }
        return steps;
    }

    /**
     * Leaving during the slow motion gives its time back to the game: the road of the menu rolls at its speed.
     */
    @Test
    void testLeaveSlow()
    {
        final PlayScene scene = playWithPad();
        final Race race = scene.getRace();
        final Pilot pilot = new Pilot();
        until(scene, Race.EVENT_GOAL, () ->
        {
            pilot.update(race);
            push(pilot.getSteer(), pilot.isBrake());
        });
        assertTrue(scene.isSlow());
        rig.getGame().getInput().press(Key.ESCAPE);
        rig.frames(5);
        assertTrue(isMenu());
        assertFalse(scene.isSlow());

        final Race attract = rig.getGame().getAttract().getRace();
        assertTrue(attract.getSpeed() > 0.0);
        assertEquals(30.0, countSteps(attract, 30), 1.0);
        scene.dispose();
    }
}
