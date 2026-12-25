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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Cpu;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;

/**
 * Tests of {@link SlowMotion}: its curve in real time, and the time of the game around a cut, in a match and behind the
 * menu (ADR-0515).
 */
final class SlowMotionTest
{
    /** Real time of a frame, in seconds. */
    private static final double FRAME = 1.0 / 60.0;
    /** Frames of a whole slow motion of a cut. */
    private static final int WHOLE = 60;
    /** Frames of a match or of duels, at most. */
    private static final int LIMIT = 60 * 240;

    /** The time scales given to the loop, in order. */
    private final List<Double> given = new ArrayList<>();
    /** The match played last. */
    private MatchSettings match;
    /** A slow motion alone. */
    private final SlowMotion alone = new SlowMotion(given::add);

    /**
     * Makes frames pass on the slow motion alone.
     *
     * @param frames The number of frames.
     */
    private void pass(int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            alone.pass(FRAME);
        }
    }

    /**
     * Prepares a match of the computer against itself, both soldiers with a greataxe and no armor.
     *
     * @param rig The game.
     * @param gore What the blows show.
     */
    private static void arm(FellRig rig, Gore gore)
    {
        final Settings settings = rig.getGame().getSettings();
        while (settings.getMode() != Mode.CPU_VS_CPU)
        {
            settings.cycleMode(1);
        }
        while (settings.getGore() != gore)
        {
            settings.cycleGore(1);
        }
        rig.getGame().applyGore();
        for (final Side side : Side.values())
        {
            settings.setLoadout(side, Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE));
        }
    }

    /**
     * Tells whether a soldier was killed at the last step.
     *
     * @param duel The duel.
     * @return {@code true} if killed.
     */
    private static boolean isKill(Duel duel)
    {
        boolean kill = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            kill |= duel.getEvent(i).getKind() == EventKind.DEATH;
        }
        return kill;
    }

    /**
     * Plays a match until the first kill, which does not end it.
     *
     * @param rig The game.
     * @return The duel.
     */
    private static Duel playToKill(FellRig rig)
    {
        final Duel duel = rig.play().getBout().getDuel();
        rig.until(() -> isKill(duel));
        assertEquals(Phase.ROUND_END, duel.getPhase());
        return duel;
    }

    /**
     * The time drops at once, holds, then eases back without a jump to exactly its speed, in one second of real time.
     */
    @Test
    void testCurve()
    {
        alone.pass(FRAME);
        assertEquals(List.of(), given);
        alone.cut();
        assertEquals(SlowMotion.SLOW, alone.getScale());
        pass(38);
        assertEquals(SlowMotion.SLOW, alone.getScale());
        assertEquals(1, given.size());

        double before = alone.getScale();
        for (int i = 38; i < WHOLE - 1; i++)
        {
            pass(1);
            assertTrue(alone.getScale() >= before && alone.getScale() - before < 0.07, "At frame " + i);
            before = alone.getScale();
        }
        assertTrue(alone.isActive());
        pass(2);
        assertFalse(alone.isActive());
        assertEquals(1.0, alone.getScale());
        assertEquals(1.0, given.getLast());

        final int count = given.size();
        pass(10);
        alone.end();
        assertEquals(count, given.size());
    }

    /**
     * A cut during the slow motion starts it again, a long frame ends it, and the last blow lasts longer.
     */
    @Test
    void testAgain()
    {
        alone.cut();
        pass(55);
        assertTrue(alone.getScale() > 0.8);
        alone.cut();
        assertEquals(SlowMotion.SLOW, alone.getScale());
        pass(WHOLE - 2);
        assertTrue(alone.isActive());
        pass(3);
        assertFalse(alone.isActive());

        alone.cut();
        alone.pass(5.0);
        assertEquals(1.0, alone.getScale());

        alone.finish();
        pass(75);
        assertEquals(SlowMotion.SLOW, alone.getScale());
        alone.end();
        assertEquals(1.0, alone.getScale());
        assertFalse(alone.isActive());
    }

    /**
     * A special attack slows the time down less than a cut, for a bit more than half a second; a cut after it takes
     * over.
     */
    @Test
    void testStrike()
    {
        alone.strike();
        pass(17);
        assertEquals(SlowMotion.SPECIAL_SLOW, alone.getScale());
        pass(15);
        assertTrue(alone.isActive());
        pass(2);
        assertFalse(alone.isActive());
        assertEquals(1.0, alone.getScale());

        alone.strike();
        pass(5);
        alone.cut();
        assertEquals(SlowMotion.SLOW, alone.getScale());
        pass(WHOLE - 2);
        assertTrue(alone.isActive());
    }

    /**
     * A cut slows every step of a match for a second, the round over, and the next round starts at the normal speed.
     */
    @Test
    void testCut()
    {
        try (FellRig rig = new FellRig())
        {
            arm(rig, Gore.FULL);
            final SlowMotion slow = rig.getGame().getSlowMotion();
            final Duel duel = playToKill(rig);
            assertTrue(rig.getGame().getFigures().isSevered());
            assertEquals(SlowMotion.SLOW, slow.getScale());
            final double hour = rig.getGame().getStage().getHour();
            final double left = duel.getTimeLeft();
            rig.frames(36);
            final double part = rig.getGame().getStage().getHour() - hour;
            assertEquals(SlowMotion.SLOW, slow.getScale());
            assertTrue(duel.getPhaseTime() < 0.2);
            rig.frames(WHOLE - 36 + 1);
            assertFalse(slow.isActive());
            assertEquals(1.0, slow.getScale());

            final double after = rig.getGame().getStage().getHour();
            rig.frames(36);
            assertEquals(4.0, (rig.getGame().getStage().getHour() - after) / part, 0.6, "The hours slow with the rest");
            assertEquals(left, duel.getTimeLeft(), "The round is over: its clock stands");
            rig.until(() -> duel.getPhase() == Phase.INTRO);
            assertEquals(1.0, slow.getScale());
        }
    }

    /**
     * Without the cuts, the blow that ends a round plays at the normal speed.
     *
     * @param gore What the blows show.
     */
    @ParameterizedTest
    @EnumSource(value = Gore.class, names = "FULL", mode = EnumSource.Mode.EXCLUDE)
    void testNoCut(Gore gore)
    {
        try (FellRig rig = new FellRig())
        {
            arm(rig, gore);
            final Duel duel = playToKill(rig);
            assertFalse(rig.getGame().getSlowMotion().isActive());
            rig.frames(WHOLE);
            assertTrue(duel.getPhaseTime() > 0.7);
        }
    }

    /**
     * A pause gives the time its speed back, and so does leaving the match.
     */
    @Test
    void testPause()
    {
        try (FellRig rig = new FellRig())
        {
            arm(rig, Gore.FULL);
            playToKill(rig);
            rig.getGame().getInput().press(Key.P);
            rig.until(() -> rig.getPlay().isPaused());
            rig.getGame().getInput().release(Key.P);
            assertEquals(1.0, rig.getGame().getSlowMotion().getScale());
            rig.frames(2);
            rig.tap(Key.P);
            assertFalse(rig.getPlay().isPaused());
            assertEquals(1.0, rig.getGame().getSlowMotion().getScale());

            rig.getGame().getSlowMotion().cut();
            rig.getGame().showMenu();
            rig.until(() -> rig.getGame().getScenes().getActive() instanceof MenuScene);
            assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
            assertEquals(1.0, rig.getGame().getSlowMotion().getScale());
        }
    }

    /**
     * The slow motion changes no step: a match has the same events and feats, at the same steps, with the cuts,
     * without them, and played by the rules alone.
     */
    @Test
    void testDeterminism()
    {
        final List<String> with = playEvents(Gore.FULL);

        assertTrue(with.stream().anyMatch(event -> event.contains("DEATH")));
        assertTrue(with.stream().anyMatch(event -> event.contains("COUNTER_LANDED")));
        assertEquals(with, playEvents(Gore.BLOOD));
        final List<String> rules = playRules();
        assertTrue(rules.removeFirst().contains("ROUND_START"), "Before the first frame seen of the match");
        assertEquals(with, rules);
    }

    /**
     * Plays the match of {@link #playEvents(Gore)} by the rules alone.
     *
     * @return The events until the end of the match.
     */
    private List<String> playRules()
    {
        final List<String> events = new ArrayList<>();
        final double step = FellRig.FRAME / 1_000_000_000.0;
        final Duel duel = new Duel();
        final Cpu[] cpus = {new Cpu(Side.LEFT), new Cpu(Side.RIGHT)};
        final Intent[] intents = {new Intent(), new Intent()};
        for (final Cpu cpu : cpus)
        {
            cpu.start(match.leftCpu(), match.seed());
        }
        duel.start(match);
        while (duel.getPhase() != Phase.MATCH_END)
        {
            for (int i = 0; i < cpus.length; i++)
            {
                cpus[i].update(duel, intents[i], step);
            }
            duel.update(intents[0], intents[1], step);
            for (final Intent intent : intents)
            {
                intent.setAttack(false);
                intent.setJump(false);
            }
            write(duel, events);
        }
        return events;
    }

    /**
     * Writes the events and the feats of the last step.
     *
     * @param duel The duel.
     * @param events The events written.
     */
    private static void write(Duel duel, List<String> events)
    {
        final String when = duel.getPhase() + " " + duel.getPhaseTime() + " ";
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            events.add(when + duel.getEvent(i).getKind() + " " + duel.getEvent(i).getX());
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            events.add(when + duel.getFeat(i).getKind() + " " + duel.getFeat(i).getX());
        }
    }

    /**
     * Plays a match and writes its events with their steps.
     *
     * @param gore What the blows show.
     * @return The events until the end of the match.
     */
    private List<String> playEvents(Gore gore)
    {
        final List<String> events = new ArrayList<>();
        try (FellRig rig = new FellRig())
        {
            arm(rig, gore);
            final Duel duel = rig.play().getBout().getDuel();
            match = duel.getSettings();
            double time = -1.0;
            Phase phase = duel.getPhase();
            while (duel.getPhase() != Phase.MATCH_END)
            {
                rig.frames(1);
                if (Double.compare(duel.getPhaseTime(), time) != 0 || duel.getPhase() != phase)
                {
                    time = duel.getPhaseTime();
                    phase = duel.getPhase();
                    write(duel, events);
                }
            }
        }
        return events;
    }

    /**
     * A cut of the duel behind the menu slows the time down, and a key of the player gives the menu its speed back at
     * once; without the cuts nothing slows.
     */
    @Test
    void testMenu()
    {
        try (FellRig rig = new FellRig())
        {
            final SlowMotion slow = rig.getGame().getSlowMotion();
            rig.until(() -> slow.getScale() == SlowMotion.SLOW);
            assertTrue(isKill(rig.getGame().getAttract().getDuel()));
            rig.getGame().getInput().press(Key.DOWN);
            rig.frames(5);
            rig.getGame().getInput().release(Key.DOWN);
            assertEquals(1.0, slow.getScale());
            assertEquals(Options.MOVES, rig.getMenu().getSelected());

            rig.getGame().getSettings().cycleGore(-1);
            rig.getGame().applyGore();
            final Duel duel = rig.getGame().getAttract().getDuel();
            int kills = 0;
            boolean before = true;
            for (int i = 0; i < LIMIT && kills < 2; i++)
            {
                rig.frames(1);
                final boolean kill = isKill(duel);
                kills += kill && !before ? 1 : 0;
                before = kill;
                assertTrue(slow.getScale() >= SlowMotion.SPECIAL_SLOW, "A special attack at most");
            }
            assertEquals(2, kills);
        }
    }

    /**
     * The slow motion allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final double[] last = new double[1];
        final SlowMotion slow = new SlowMotion(value -> last[0] = value);
        final Runnable round = () ->
        {
            slow.cut();
            for (int i = 0; i < 200; i++)
            {
                slow.pass(FRAME);
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
        assertEquals(1.0, last[0]);
    }
}
