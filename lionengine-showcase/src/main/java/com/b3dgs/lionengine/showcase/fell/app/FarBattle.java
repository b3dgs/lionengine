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

import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Links the battle far behind the duel to the duel and to the sounds (ADR-0518): each army has the ardour its soldier
 * gives it, and the murmur of the battle and its cries are heard.
 *
 * <p>
 * The armies wait while the soldiers walk in, and charge as the fight starts. During it, the one whose soldier has more
 * health gains a little ground. The army of the winner of a round cheers and drives the other one back, and at the end
 * of the match the army of the beaten soldier flees. Behind the menu the battle is even, and heard lower.
 * </p>
 *
 * <p>
 * At each step of the stage: {@link #follow(Duel)} or {@link #rest()} before it, {@link #speak()} after it. The ardour
 * comes from the rules alone, so a match of a seed has the same battle. Allocates nothing.
 * </p>
 */
final class FarBattle
{
    /** Ardour of an army in an even battle. */
    static final double EVEN = 0.5;
    /** Ardour of an army that waits for the fight. */
    static final double WAIT = 0.2;
    /** Ardour of the army of a winner. */
    static final double PROUD = 1.0;
    /** Ardour of the army of the soldier that lost a round. */
    static final double BEATEN = 0.2;
    /** Ardour of the army of the soldier that lost the match: it flees. */
    static final double ROUT = 0.0;
    /** What a whole health more than the opponent adds to the ardour during a fight, and takes from the other army. */
    static final double LEAD = 0.15;
    /** Part of the strength heard behind the menu, under its music. */
    static final double MENU_LEVEL = 0.6;
    /** Strength of a cry over the faintest battle: it is what the murmur is not, a moment to notice. */
    static final double CRY_LEVEL = 0.6;

    /** The stage that shows the battle. */
    private final Stage stage;
    /** The sounds. */
    private final Sounds sounds;
    /** Ardour of the crimson army. */
    private double crimson = EVEN;
    /** Ardour of the azure army. */
    private double azure = EVEN;
    /** Winner whose army stands proud, {@code null} until a round is won. */
    private Side winner;
    /** Cry of the army of a winner to come, which the stage may keep to itself after another cry. */
    private int cheer = Stage.CRY_NONE;
    /** Part of the strength heard. */
    private double level = 1.0;

    /**
     * Creates the link.
     *
     * @param stage The stage.
     * @param sounds The sounds.
     */
    private FarBattle(Stage stage, Sounds sounds)
    {
        super();

        this.stage = stage;
        this.sounds = sounds;
    }

    /**
     * Creates the link between the battle of a stage and the sounds.
     *
     * @param stage The stage.
     * @param sounds The sounds.
     * @return The link.
     */
    static FarBattle create(Stage stage, Sounds sounds)
    {
        return new FarBattle(stage, sounds);
    }

    /**
     * Gives the armies the ardour of a moment of a match.
     *
     * @param duel The duel.
     */
    void follow(Duel duel)
    {
        level = 1.0;
        celebrate(duel.getRoundWinner());
        switch (duel.getPhase())
        {
            case INTRO -> set(WAIT, WAIT);
            case FIGHT ->
            {
                final double lead = duel.getSoldier(Side.LEFT).getHealth() - duel.getSoldier(Side.RIGHT).getHealth();
                final double more = LEAD * lead / Tuning.HEALTH;
                set(EVEN + more, EVEN - more);
            }
            case ROUND_END -> crown(duel.getRoundWinner(), BEATEN);
            default -> crown(duel.getMatchWinner(), ROUT);
        }
    }

    /**
     * Gives the armies an even battle, heard lower: that behind the menu, whatever its duel does.
     */
    void rest()
    {
        level = MENU_LEVEL;
        winner = null;
        cheer = Stage.CRY_NONE;
        set(EVEN, EVEN);
    }

    /**
     * Makes the army of a soldier cheer, once, as it wins a round.
     *
     * @param side The winner of the round, {@code null} while nobody won it.
     */
    private void celebrate(Side side)
    {
        if (side != null && side != winner)
        {
            cheer = side == Side.LEFT ? Stage.CRY_CRIMSON : Stage.CRY_AZURE;
        }
        winner = side;
    }

    /**
     * Gives the ardour of the end of a round.
     *
     * @param side The winner, {@code null} for a draw.
     * @param beaten The ardour of the other army.
     */
    private void crown(Side side, double beaten)
    {
        if (side == null)
        {
            set(EVEN, EVEN);
        }
        else if (side == Side.LEFT)
        {
            set(PROUD, beaten);
        }
        else
        {
            set(beaten, PROUD);
        }
    }

    /**
     * Gives the stage the ardour of its armies.
     *
     * @param left The ardour of the crimson army.
     * @param right The ardour of the azure army.
     */
    private void set(double left, double right)
    {
        crimson = left;
        azure = right;
        stage.setMood(left, right);
    }

    /**
     * Gives the sounds the battle of the last step of the stage: its murmur, and its cry if there is one. The cheer for
     * a winner takes the place of any other, and never waits: the stage keeps silent a while after each cry.
     */
    void speak()
    {
        final double strength = stage.getBattle();
        sounds.setBattle(level * strength);
        final int heard = stage.pollCry();
        cry(cheer == Stage.CRY_NONE ? heard : cheer, level * (CRY_LEVEL + (1.0 - CRY_LEVEL) * strength));
        cheer = Stage.CRY_NONE;
    }

    /**
     * Plays a cry of the battle.
     *
     * @param kind The constant of the stage.
     * @param strength The strength, in {@code [0, 1]}.
     */
    void cry(int kind, double strength)
    {
        switch (kind)
        {
            case Stage.CRY_CHARGE -> sounds.playHorn(strength);
            case Stage.CRY_CRIMSON -> sounds.playCheer(Side.LEFT.ordinal(), strength);
            case Stage.CRY_AZURE -> sounds.playCheer(Side.RIGHT.ordinal(), strength);
            default ->
            {
                // No cry at this step
            }
        }
    }

    /**
     * Returns the ardour of an army, for the tests.
     *
     * @param side The side.
     * @return The ardour given last, in {@code [0, 1]}.
     */
    double getArdour(Side side)
    {
        return side == Side.LEFT ? crimson : azure;
    }
}
