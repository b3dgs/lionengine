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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * Tests what a match adds around its rules: its sounds through the pause and the menu, the help of the easy skill, and
 * the pace of a match nobody plays.
 */
final class PlaySceneTest
{
    /** The game. */
    private final RidgeRig rig = new RidgeRig();

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Counts the frames of the first {@link Phase#READY} of a match.
     *
     * @return The number of frames.
     */
    private int getReadyFrames()
    {
        final Match match = rig.play().getMatch();
        final int frames = rig.until(() -> match.getPhase() != Phase.READY);
        rig.tap(Key.ESCAPE);
        rig.tap(Key.ESCAPE);
        return frames;
    }

    /**
     * The pause muffles the music and holds the sounds of the match, and the menu gives the music back.
     */
    @Test
    void testPause()
    {
        final FakeAudioBackend audio = rig.getAudio();
        final int music = audio.getStreamVoices().getFirst();
        final Match match = rig.play().getMatch();
        rig.until(() -> match.getPhase() == Phase.AIM && match.getSeat(match.getCrew()) == Seat.PLAYER);
        rig.hold(Key.SPACE, 5);
        assertTrue(audio.isPlaying(music));
        rig.tap(Key.P);
        assertTrue(audio.getLowPass(music) < 1000.0);
        final int sounds = audio.getPlayed().size();
        rig.frames(60);
        assertEquals(sounds, audio.getPlayed().size());
        rig.tap(Key.ESCAPE);
        rig.frames(5);
        assertEquals(Audio.NO_LOW_PASS, audio.getLowPass(music));
    }

    /**
     * The dots of the aim are for the easy skill against the computer.
     */
    @Test
    void testHelp()
    {
        final PlayScene scene = rig.play();
        assertEquals(Skill.NORMAL, rig.getGame().getSettings().getSkill());
        assertFalse(scene.isHelped());
        rig.getGame().getSettings().cycleSkill(-1);
        assertTrue(scene.isHelped());
        rig.getGame().getSettings().cycleMode(1);
        assertFalse(scene.isHelped());
        rig.getGame().getSettings().cycleMode(1);
        assertEquals(Mode.DEMO, rig.getGame().getSettings().getMode());
        assertFalse(scene.isHelped());
    }

    /**
     * Nobody waits for the computer that plays against itself: its turns are announced in half the time.
     */
    @Test
    void testPace()
    {
        final double whole = Tuning.READY_TIME / Fixtures.STEP;
        assertEquals(whole, getReadyFrames(), 4.0);
        rig.getGame().getSettings().cycleMode(-1);
        assertEquals(whole / Bout.HURRY, getReadyFrames(), 4.0);
    }
}
