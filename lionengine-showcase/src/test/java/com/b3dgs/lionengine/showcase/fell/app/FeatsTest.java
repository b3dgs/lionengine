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
package com.b3dgs.lionengine.showcase.fell.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.FeatKind;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;

/**
 * Tests of the special attacks and of the counterattacks in the scenes, played with the keys: what is shouted, the
 * flash and the slow motion (ADR-0516).
 */
final class FeatsTest
{
    /** Most frames of a wait. */
    private static final int LIMIT = 60 * 120;

    /** The game. */
    private FellRig rig;
    /** The keys. */
    private InputState keys;
    /** The match. */
    private PlayScene scene;
    /** The duel. */
    private Duel duel;
    /** The time slow. */
    private SlowMotion slow;

    /**
     * Creates the game.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        keys = rig.getGame().getInput();
        slow = rig.getGame().getSlowMotion();
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Starts a match of two players with swords and shields, without armor, and goes to its fight.
     *
     * @param rounds The rounds to win.
     */
    private void fight(int rounds)
    {
        final Settings settings = rig.getGame().getSettings();
        settings.cycleMode(1);
        settings.cycleRounds(rounds - settings.getRounds());
        for (final Side side : Side.values())
        {
            settings.setLoadout(side, Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE));
        }
        scene = rig.play();
        duel = scene.getBout().getDuel();
        rig.until(() -> duel.getPhase() == Phase.FIGHT);
        keys.press(Key.D);
    }

    /**
     * Tells whether a feat was done at the last step.
     *
     * @param kind The feat.
     * @return {@code true} if done by the crimson soldier.
     */
    private boolean has(FeatKind kind)
    {
        boolean found = false;
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            found |= duel.getFeat(i).getKind() == kind && duel.getFeat(i).getSide() == Side.LEFT;
        }
        return found;
    }

    /**
     * Tells whether something happened at the last step.
     *
     * @param kind What happened.
     * @return {@code true} if it happened.
     */
    private boolean has(EventKind kind)
    {
        boolean found = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            found |= duel.getEvent(i).getKind() == kind;
        }
        return found;
    }

    /**
     * Presses the keys of the crimson player for an attack, for a frame.
     *
     * @param zone The zone.
     */
    private void strike(Zone zone)
    {
        keys.release(Key.W);
        keys.release(Key.S);
        if (zone == Zone.HIGH)
        {
            keys.press(Key.W);
        }
        else if (zone == Zone.LOW)
        {
            keys.press(Key.S);
        }
        // One frame only: what the step of the press tells is still to be read
        keys.press(Key.F);
        rig.frames(1);
        keys.release(Key.F);
    }

    /**
     * Strikes if the opponent is near and the soldier may.
     *
     * @param zone The zone.
     * @return {@code false}: the blow has not landed yet.
     */
    private boolean strikeNear(Zone zone)
    {
        final Soldier left = duel.getSoldier(Side.LEFT);
        if (left.getMove() == Move.WALK && duel.getSoldier(Side.RIGHT).getX() - left.getX() < Tuning.BODY + 0.4)
        {
            strike(zone);
        }
        return false;
    }

    /**
     * Plays the crimson soldier until something happens: it walks on its opponent and strikes the zones of a
     * combination, each blow as soon as the one before is over, and rests before the first one.
     *
     * @param combo The combination.
     * @param kind What happens.
     */
    private void play(Combo combo, FeatKind kind)
    {
        final Soldier left = duel.getSoldier(Side.LEFT);
        final Soldier right = duel.getSoldier(Side.RIGHT);
        for (int i = 0; i < LIMIT && !has(kind); i++)
        {
            final int done = left.getTechnique().getProgress(combo);
            final boolean free = left.getMove() == Move.STAND || left.getMove() == Move.WALK
                                 || left.getMove() == Move.RECOVER && done > 1;
            final boolean near = right.getX() - left.getX() < Tuning.BODY + 0.4;
            if (free && near && (done > 0 || left.getEndurance() > 90.0))
            {
                strike(combo.getZone(done));
            }
            else
            {
                rig.frames(1);
            }
        }
        assertTrue(has(kind), kind + " never came");
    }

    /**
     * A special attack is named as it starts, beside its soldier; it flashes and slows the time down as it lands,
     * without a hit stop, and the fight goes on at its speed after about half a second.
     */
    @Test
    void testSpecial()
    {
        fight(2);
        play(Combo.SCYTHE, FeatKind.SPECIAL_START);
        assertEquals("SCYTHE", scene.getNotices().getShout(Side.LEFT));
        assertNull(scene.getNotices().getShout(Side.RIGHT));
        assertEquals(0.0, scene.getNotices().getFlash(Side.LEFT));
        assertFalse(slow.isActive());

        rig.until(() -> has(FeatKind.SPECIAL_LANDED));
        assertEquals(1.0, scene.getNotices().getFlash(Side.LEFT));
        assertEquals(0.0, scene.getNotices().getFlash(Side.RIGHT));
        assertEquals(SlowMotion.SPECIAL_SLOW, slow.getScale());
        assertFalse(scene.getBlows().isStopped());
        assertEquals(Phase.FIGHT, duel.getPhase());
        final double time = duel.getTimeLeft();
        final int frames = rig.until(() -> !slow.isActive());
        assertTrue(frames > 28 && frames < 38, "Slow for " + frames);
        assertTrue(time - duel.getTimeLeft() < 0.35, "The clock of the round slows with the fight");
    }

    /**
     * Each combination has its name.
     */
    @Test
    void testNames()
    {
        fight(3);
        for (final Combo combo : new Combo[] {Combo.LUNGE, Combo.CRUSHER})
        {
            play(combo, FeatKind.SPECIAL_START);
            assertEquals(combo.name(), scene.getNotices().getShout(Side.LEFT));
            rig.frames(2);
        }
    }

    /**
     * A special attack that cuts plays the slow motion of a cut, and one that wins the match that of the last blow.
     */
    @Test
    void testCutWins()
    {
        fight(2);
        killWithSpecial();
        assertTrue(rig.getGame().getFigures().isSevered());
        assertEquals(SlowMotion.SLOW, slow.getScale());
        int frames = rig.until(() -> !slow.isActive());
        assertTrue(frames > 55 && frames < 65, "Slow for " + frames);

        keys.release(Key.D);
        rig.until(() -> duel.getPhase() == Phase.FIGHT);
        keys.press(Key.D);
        killWithSpecial();
        assertEquals(Phase.MATCH_END, duel.getPhase());
        frames = rig.until(() -> !slow.isActive());
        assertTrue(frames > 90 && frames < 102, "Slow for " + frames);
    }

    /**
     * Plays combinations until a special attack kills: two of them take the health of a soldier without armor.
     */
    private void killWithSpecial()
    {
        play(Combo.SCYTHE, FeatKind.SPECIAL_LANDED);
        rig.until(() -> !has(FeatKind.SPECIAL_LANDED));
        play(Combo.SCYTHE, FeatKind.SPECIAL_LANDED);
        assertTrue(has(EventKind.DEATH), "Killed by the special attack");
    }

    /**
     * A special attack that is parried is named, but neither flashes nor slows the time down.
     */
    @Test
    void testParried()
    {
        fight(2);
        final Soldier left = duel.getSoldier(Side.LEFT);
        // The two first blows are blocked: a soldier that is hit has no time to parry the third one
        keys.press(Key.K);
        keys.press(Key.UP);
        rig.until(() -> left.getTechnique().getLanded() == 1 || strikeNear(Zone.HIGH));
        keys.release(Key.UP);
        play(Combo.SCYTHE, FeatKind.SPECIAL_START);
        assertEquals(Tuning.HEALTH, duel.getSoldier(Side.RIGHT).getHealth());
        keys.release(Key.K);
        rig.until(() -> left.getMove() == Move.WINDUP && left.getProgress() > 0.4);
        keys.press(Key.DOWN);
        keys.press(Key.K);
        rig.until(() -> has(EventKind.PARRY) || has(FeatKind.SPECIAL_LANDED));

        assertTrue(has(EventKind.PARRY));
        assertFalse(slow.isActive());
        assertEquals("PARRY!", scene.getNotices().getShout(Side.RIGHT));
        rig.frames(30);
        assertEquals(0.0, scene.getNotices().getFlash(Side.LEFT));
        assertFalse(slow.isActive());
    }

    /**
     * A counterattack is shouted as it lands, with a light flash and no slow motion: the blow keeps its hit stop.
     */
    @Test
    void testCounter()
    {
        fight(2);
        keys.press(Key.G);
        rig.until(() -> duel.getSoldier(Side.RIGHT).getX() - duel.getSoldier(Side.LEFT).getX() < Tuning.BODY + 0.4);
        rig.tap(Key.J);
        rig.until(() -> has(EventKind.BLOCK_SHIELD));
        assertTrue(duel.getSoldier(Side.LEFT).getTechnique().isCounterReady());
        rig.frames(10);
        keys.release(Key.G);
        strike(Zone.MID);
        rig.until(() -> has(FeatKind.COUNTER_LANDED));

        assertEquals("COUNTER!", scene.getNotices().getShout(Side.LEFT));
        assertEquals(0.4, scene.getNotices().getFlash(Side.LEFT));
        assertFalse(slow.isActive());
        assertTrue(scene.getBlows().isStopped());
    }

    /**
     * The pause of a match recalls the special attacks and the counterattack.
     */
    @Test
    void testPause()
    {
        fight(2);
        rig.tap(Key.P);

        assertTrue(rig.isDrawn("SCYTHE: HIGH FRONT LOW", Palette.PARCHMENT));
        assertTrue(rig.isDrawn("COUNTER: AFTER A BLOCK", Palette.PARCHMENT));
        assertEquals(5, rig.getGame().getMoves().getLineCount());
    }

    /**
     * What a feat asks for allocates nothing, nor does the pause that recalls the moves.
     */
    @Test
    void testAllocation()
    {
        fight(2);
        play(Combo.SCYTHE, FeatKind.SPECIAL_START);
        assertEquals(0L, AllocationMeasure.steadyState(() -> scene.getNotices().update(duel, 0.0), 1L));
        rig.until(() -> has(FeatKind.SPECIAL_LANDED));
        assertEquals(0L, AllocationMeasure.steadyState(() -> scene.getNotices().update(duel, 0.0), 1L));

        keys.press(Key.P);
        rig.until(scene::isPaused);
        final CommandBuffer commands = rig.getGame().getCommands();
        assertEquals(0L, AllocationMeasure.steadyState(() ->
        {
            commands.clear();
            scene.render(1.0, 0.0);
        }, 1L));
    }

    /**
     * The duel behind the menu slows down for a special attack too.
     */
    @Test
    void testMenu()
    {
        duel = rig.getGame().getAttract().getDuel();
        rig.until(() -> slow.getScale() == SlowMotion.SPECIAL_SLOW);

        boolean landed = false;
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            landed |= duel.getFeat(i).getKind() == FeatKind.SPECIAL_LANDED;
        }
        assertTrue(landed);
    }
}
