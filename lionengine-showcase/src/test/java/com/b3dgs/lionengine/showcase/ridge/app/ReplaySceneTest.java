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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Reel;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Shelf;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Tape;

/**
 * Tests the last match watched again (ADR-0576).
 */
final class ReplaySceneTest
{
    /** Steps a shot is charged. */
    private static final int CHARGE = 45;

    /**
     * Plays a match against the computer to its end.
     *
     * @param rig The machine.
     * @return The match.
     */
    private static Match play(RidgeRig rig)
    {
        final Match match = rig.play().getMatch();
        while (match.getPhase() != Phase.OVER)
        {
            rig.until(() -> match.getPhase() == Phase.OVER || match.getPhase() == Phase.AIM && match.getCrew() == 0);
            if (match.getPhase() == Phase.AIM)
            {
                rig.tap(Key.E);
                rig.hold(Key.UP, 5);
                rig.hold(Key.SPACE, CHARGE);
                rig.until(() -> match.getPhase() != Phase.AIM);
            }
        }
        return match;
    }

    /**
     * Returns the replay shown.
     *
     * @param rig The machine.
     * @return The scene.
     */
    private static ReplayScene watch(RidgeRig rig)
    {
        rig.choose(Options.REPLAY);
        rig.tap(Key.ENTER);
        return assertInstanceOf(ReplayScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * Tests a match kept in the saves, then watched to the same end after a new start of the game.
     */
    @Test
    void testWatch()
    {
        final SettingsFixture saves = new SettingsFixture();
        final int winner;
        final int turn;
        try (RidgeRig rig = new RidgeRig(saves))
        {
            assertEquals(7, rig.getMenu().size());
            final Match match = play(rig);
            turn = match.getTurn();
            winner = match.getWinner();
            assertTrue(rig.getGame().getShelf().hasLast());
        }
        try (RidgeRig rig = new RidgeRig(saves))
        {
            assertEquals(8, rig.getMenu().size());
            final ReplayScene scene = watch(rig);
            assertTrue(rig.isShown("replay.help", Palette.CREAM));
            assertEquals(Seat.PLAYER, scene.getMatch().getSeat(0));

            rig.tap(Key.P);
            final double time = scene.getMatch().getPhaseTime();
            rig.frames(10);
            assertEquals(time, scene.getMatch().getPhaseTime());
            rig.tap(Key.P);
            final double before = scene.getMatch().getPhaseTime();
            rig.frames(10);
            final double normal = scene.getMatch().getPhaseTime() - before;
            rig.hold(Key.SPACE, 9);
            assertTrue(scene.getMatch().getPhaseTime() - before > normal * 3.0);

            rig.getGame().getInput().press(Key.SPACE);
            rig.until(() -> !scene.getReel().hasNext());
            rig.getGame().getInput().release(Key.SPACE);
            assertFalse(scene.getReel().isDifferent());
            assertEquals(Phase.OVER, scene.getMatch().getPhase());
            assertEquals(turn, scene.getMatch().getTurn());
            assertEquals(winner, scene.getMatch().getWinner());
            rig.frames(2);
            assertTrue(rig.isShown("replay.again", Palette.CREAM));

            rig.tap(Key.ENTER);
            assertTrue(scene.getReel().hasNext());
            rig.tap(Key.ESCAPE);
            assertEquals(MenuPages.MAIN, rig.getMenu().getPage());
        }
    }

    /**
     * Tests that a match left before its end is not kept.
     */
    @Test
    void testLeft()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            rig.play();
            rig.frames(120);
            rig.tap(Key.ESCAPE);
            rig.tap(Key.ESCAPE);
            assertEquals(7, rig.getMenu().size());
            assertFalse(rig.getGame().getShelf().hasLast());
            final Shelf shelf = rig.getGame().getShelf();
            assertThrows(IllegalStateException.class, shelf::openLast);
        }
    }

    /**
     * Tests that a damaged file is left out, and told.
     */
    @Test
    void testDamaged()
    {
        final SettingsFixture saves = new SettingsFixture();
        saves.getStore().write(Shelf.FILE, "Not a replay".getBytes(StandardCharsets.UTF_8));
        try (RidgeRig rig = new RidgeRig(saves))
        {
            assertEquals(7, rig.getMenu().size());
        }
    }

    /**
     * Tests that a match that this machine plays in another way stops, and that the player is told.
     */
    @Test
    void testDifferent()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            final Setup setup = new Setup(rig.getGame().getAttract().getMatch().getLandscape(),
                                          Seat.PLAYER,
                                          Seat.PLAYER,
                                          Skill.EASY);
            final Tape tape = new Tape(5L, setup);
            final Command command = new Command();
            for (int step = 0; step < 20; step++)
            {
                tape.add(1.0 / 60.0, 0, command, step);
            }
            rig.getGame().getShelf().keep(tape);
            rig.frames(1);
            final ReplayScene scene = watch(rig);
            rig.frames(1);
            assertTrue(scene.getReel().isDifferent());
            assertTrue(rig.isShown("replay.different", Palette.CREAM));
            final double time = scene.getMatch().getPhaseTime();
            rig.frames(5);
            assertEquals(time, scene.getMatch().getPhaseTime());
        }
    }

    /**
     * Tests that a tape without step gives nothing, and a replay of another game is refused.
     */
    @Test
    void testRefused()
    {
        final Setup setup = Setup.decode("ISLES PLAYER COMPUTER HARD");
        final Tape tape = new Tape(1L, setup);
        assertNull(tape.toReplay());
        final ReplayInfo info = new ReplayInfo("other", "1", "", 1L, 0.1, 2, List.of());
        final Replay replay = new ReplayRecorder(info).toReplay();
        assertThrows(IllegalArgumentException.class, () -> new Reel(replay));
    }
}
