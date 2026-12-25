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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Weather;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Tests of the battle far behind the duel in the game: the ardour of its armies at each moment of a match, its murmur
 * and its cries, behind the menu, in a match and during a pause (ADR-0518).
 */
final class FarBattleTest
{
    /** Rank of the loop of the battle: after the music, the wind, the rain and the gale. */
    private static final int BATTLE = 4;
    /** Gain of the loop at the height of the battle, with the volume a new game gives the music. */
    private static final double LOUDEST = 0.12;
    /** Bytes of the header of a sound file. */
    private static final int HEADER = 44;
    /** Bytes of a frame of a sound, one channel of 16 bits. */
    private static final int FRAME = 2;
    /** Frames of twenty seconds. */
    private static final int WHILE = 60 * 20;
    /** Matches played to hear many rounds won: about one win in three comes just after another cry. */
    private static final int MATCHES = 5;
    /** Precision of an ardour. */
    private static final double PRECISION = 1.0e-9;

    /** The game. */
    private FellRig rig;
    /** The battle. */
    private FarBattle battle;

    /**
     * Creates the game under a clear sky, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        battle = rig.getGame().getBattle();
        rig.getGame().getSettings().cycleWeather(Weather.CLEAR.ordinal());
        rig.getGame().getAttract().applyWeather();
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
     * Starts a match of the computer against itself.
     *
     * @return The duel.
     */
    private Duel watch()
    {
        rig.getGame().getSettings().cycleMode(Mode.CPU_VS_CPU.ordinal());
        return rig.play().getBout().getDuel();
    }

    /**
     * Checks the ardour of the two armies.
     *
     * @param crimson That of the crimson one.
     * @param azure That of the azure one.
     */
    private void check(double crimson, double azure)
    {
        assertEquals(crimson, battle.getArdour(Side.LEFT), PRECISION);
        assertEquals(azure, battle.getArdour(Side.RIGHT), PRECISION);
    }

    /**
     * Checks the ardour of the army of a winner and that of the other one.
     *
     * @param winner The winner.
     * @param beaten The ardour of the other army.
     */
    private void checkWon(Side winner, double beaten)
    {
        assertEquals(FarBattle.PROUD, battle.getArdour(winner));
        assertEquals(beaten, battle.getArdour(winner.getOther()));
    }

    /**
     * Returns the gain the murmur is heard with.
     *
     * @return The gain, {@code 0} while it is paused.
     */
    private double getMurmur()
    {
        final int voice = rig.getAudio().getStreamVoices().get(BATTLE).intValue();
        return rig.getAudio().isPaused(voice) ? 0.0 : rig.getAudio().getGain(voice);
    }

    /**
     * Counts the sounds played that have the length of a file.
     *
     * @param name The name of the file, whose length no sound of another kind has.
     * @return The number of sounds since the game started.
     */
    private int count(String name)
    {
        final int frames;
        try (InputStream input = Assets.createResources().open(new ResourceKey("sounds/" + name + ".wav")))
        {
            frames = (input.readAllBytes().length - HEADER) / FRAME;
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        int count = 0;
        for (final PcmBuffer buffer : rig.getAudio().getPlayed())
        {
            count += buffer.getFrames() == frames ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the cheers played, whose two files have the same length.
     *
     * @return The number of cheers since the game started.
     */
    private int countCheers()
    {
        return count("cheer-1");
    }

    /**
     * The armies wait until the fight, follow the health of their soldiers during it, and the end of a round and of the
     * match raises one over the other; a new match makes them wait again, and the menu fight evenly.
     */
    @Test
    void testMatch()
    {
        final Duel duel = watch();
        final Set<Phase> seen = EnumSet.noneOf(Phase.class);
        boolean led = false;
        while (duel.getPhase() != Phase.MATCH_END)
        {
            final double lead = duel.getSoldier(Side.LEFT).getHealth() - duel.getSoldier(Side.RIGHT).getHealth();
            seen.add(duel.getPhase());
            switch (duel.getPhase())
            {
                case INTRO -> check(0.2, 0.2);
                case FIGHT ->
                {
                    check(0.5 + lead * 0.0015, 0.5 - lead * 0.0015);
                    led |= Math.abs(lead) > 10.0;
                }
                default -> checkWon(duel.getRoundWinner(), 0.2);
            }
            rig.frames(1);
        }
        assertEquals(EnumSet.of(Phase.INTRO, Phase.FIGHT, Phase.ROUND_END), seen);
        assertTrue(led);
        checkWon(duel.getMatchWinner(), 0.0);

        rig.until(rig.getPlay()::isAgainOffered);
        rig.tap(Key.ENTER);
        assertEquals(Phase.INTRO, duel.getPhase());
        check(0.2, 0.2);

        rig.getGame().showMenu();
        rig.until(() -> rig.getGame().getScenes().getActive() instanceof MenuScene);
        rig.frames(2);
        check(0.5, 0.5);
    }

    /**
     * A round that nobody wins leaves the battle even.
     */
    @Test
    void testDraw()
    {
        rig.getGame().getSettings().cycleMode(Mode.TWO_PLAYERS.ordinal());
        final Duel duel = rig.play().getBout().getDuel();
        rig.until(() -> duel.getPhase() == Phase.ROUND_END);

        assertNull(duel.getRoundWinner());
        check(0.5, 0.5);
    }

    /**
     * A charge has its horn in the middle, and each army cheers on its side.
     */
    @Test
    void testCries()
    {
        final int horns = count("far-horn");
        final int cheers = countCheers();
        battle.cry(Stage.CRY_NONE, 1.0);
        assertEquals(horns, count("far-horn"));
        assertEquals(cheers, countCheers());

        final List<Double> pans = new ArrayList<>();
        for (final int kind : new int[] {Stage.CRY_CHARGE, Stage.CRY_CRIMSON, Stage.CRY_AZURE})
        {
            battle.cry(kind, 1.0);
            rig.frames(1);
            pans.add(Double.valueOf(rig.getAudio().getPan(rig.getAudio().getPlayingVoices().getLast().intValue())));
        }
        assertEquals(horns + 1, count("far-horn"));
        assertEquals(cheers + 2, countCheers());
        assertEquals(0.0, pans.get(0).doubleValue());
        assertTrue(pans.get(1).doubleValue() < 0.0);
        assertTrue(pans.get(2).doubleValue() > 0.0);
    }

    /**
     * The murmur is heard in matches, higher as their battle is, with the horns of the charges, and the army of a
     * winner cheers once at each round won, whatever was just heard.
     */
    @Test
    void testHeard()
    {
        final Duel duel = watch();
        double loudest = 0.0;
        for (int i = 0; i < MATCHES; i++)
        {
            while (duel.getPhase() != Phase.MATCH_END)
            {
                final Side winner = duel.getRoundWinner();
                final int cheers = countCheers();
                rig.frames(1);
                loudest = Math.max(loudest, getMurmur());
                if (winner == null && duel.getRoundWinner() != null)
                {
                    assertEquals(cheers + 1, countCheers());
                }
            }
            rig.until(rig.getPlay()::isAgainOffered);
            rig.tap(Key.ENTER);
        }
        assertTrue(loudest <= LOUDEST);
        assertTrue(loudest > LOUDEST * FarBattle.MENU_LEVEL, "Heard up to " + loudest);
        assertTrue(count("far-horn") > 0);
    }

    /**
     * Behind the menu the murmur follows the battle of the stage, lower than in a match.
     */
    @Test
    void testMenu()
    {
        double loudest = 0.0;
        for (int i = 0; i < WHILE; i++)
        {
            rig.frames(1);
            check(0.5, 0.5);
            loudest = Math.max(loudest, getMurmur());
        }
        assertTrue(loudest > 0.0);
        assertTrue(loudest <= LOUDEST * FarBattle.MENU_LEVEL);

        rig.openPage(Options.LEFT);
        for (int i = 0; i < WHILE; i++)
        {
            rig.frames(1);
            check(0.5, 0.5);
        }
        assertEquals(LOUDEST * FarBattle.MENU_LEVEL * rig.getGame().getStage().getBattle(), getMurmur(), 0.01);
    }

    /**
     * A pause holds the battle: its murmur stays, muffled, and no cry comes until it ends.
     */
    @Test
    void testPause()
    {
        final Duel duel = watch();
        rig.until(() -> duel.getPhase() == Phase.FIGHT && getMurmur() > 0.03);
        rig.tap(Key.P);
        assertTrue(rig.getPlay().isPaused());
        final double murmur = getMurmur();
        final double strength = rig.getGame().getStage().getBattle();
        final int played = rig.getAudio().getPlayed().size();
        rig.frames(WHILE);

        assertEquals(murmur, getMurmur());
        assertEquals(strength, rig.getGame().getStage().getBattle());
        assertEquals(played, rig.getAudio().getPlayed().size());
    }

    /**
     * A match of a seed has the same battle, step after step.
     */
    @Test
    void testDeterminism()
    {
        final List<Double> first = play();
        close();
        create();

        assertEquals(first, play());
    }

    /**
     * Plays a match and writes its battle.
     *
     * @return The strength of the battle and the ardour of an army at each frame.
     */
    private List<Double> play()
    {
        final List<Double> strengths = new ArrayList<>();
        final Duel duel = watch();
        while (duel.getPhase() != Phase.MATCH_END)
        {
            rig.frames(1);
            strengths.add(Double.valueOf(rig.getGame().getStage().getBattle()));
            strengths.add(Double.valueOf(battle.getArdour(Side.LEFT)));
        }
        return strengths;
    }
}
