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

import java.util.Arrays;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.Feat;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;

/**
 * What the display tells of a match, in the language of the player: the round, the signal to fight, the winners, and a
 * shout beside the soldier that parries, loses its shield or its breath, starts a special attack or strikes back.
 *
 * <p>
 * The winner of a round is told a moment after the blow, which is left to be seen, or after the notice of the end of
 * the time. The texts are written when a match starts: a step allocates nothing.
 * </p>
 */
final class Notices
{
    /** Largest number of the rounds of a match: a drawn round keeps its number. */
    private static final int ROUNDS = 2 * Tuning.MAX_ROUNDS - 1;
    /** Time the number of a round stays, in seconds. */
    private static final double ROUND_TIME = 1.5;
    /** Time the signal to fight stays, in seconds. */
    private static final double FIGHT_TIME = 0.8;
    /** Time the end of the time stays, in seconds. */
    private static final double TIME_UP_TIME = 1.0;
    /** Time from the last blow of a round to its winner, in seconds. */
    private static final double RESULT_DELAY = 0.7;
    /** Time the winner of a round stays, in seconds. */
    private static final double RESULT_TIME = 1.8;
    /** Time the winner of the match stays, in seconds. */
    private static final double MATCH_TIME = 5.0;
    /** Strength of the flash of a special attack that lands. */
    private static final double SPECIAL_FLASH = 1.0;
    /** Strength of the flash of a counterattack that lands. */
    private static final double COUNTER_FLASH = 0.4;
    /** The key of the text of a round, its number {@code {0}}. */
    private static final String ROUND = "notice.round";

    /** The game. */
    private final Game game;
    /** The notice of each round. */
    private final String[] roundNames = new String[ROUNDS];
    /** Revision of the texts of the rounds. */
    private int revision = -1;
    /** The last shout beside each soldier, by side. */
    private final String[] shouts = new String[2];
    /** The strength of the last flash of each soldier, by side. */
    private final double[] flashes = new double[2];
    /** The last notice shown, {@code null} before the first one. */
    private String shown;
    /** The notice to come, {@code null} for none. */
    private String next;
    /** Color of the notice to come. */
    private int nextColor;
    /** Time the notice to come stays, in seconds. */
    private double nextTime;
    /** Time before the notice to come, in seconds. */
    private double delay;

    /**
     * Creates the notices.
     *
     * @param game The game.
     */
    Notices(Game game)
    {
        super();

        this.game = game;
    }

    /**
     * Readies the texts for a match, and gives the display the names of the armies.
     */
    void start()
    {
        final GameStrings strings = game.getStrings();
        next = null;
        shown = null;
        Arrays.fill(shouts, null);
        Arrays.fill(flashes, 0.0);
        delay = 0.0;
        game.getHud().setName(Side.LEFT, strings.get("army.left"));
        game.getHud().setName(Side.RIGHT, strings.get("army.right"));
        if (revision != strings.getRevision())
        {
            revision = strings.getRevision();
            for (int round = 0; round < ROUNDS; round++)
            {
                roundNames[round] = strings.append(new StringBuilder(), ROUND, Integer.toString(round + 1)).toString();
            }
        }
    }

    /**
     * Tells what happened in the last step.
     *
     * @param duel The duel, its step done.
     * @param stepSeconds The step, in seconds.
     */
    void update(Duel duel, double stepSeconds)
    {
        if (next != null)
        {
            delay -= stepSeconds;
            if (delay <= 0.0)
            {
                announce(next, nextTime, nextColor);
            }
        }
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            tellFight(duel, event);
            tellResult(event);
            shout(event);
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            tellFeat(duel.getFeat(i));
        }
    }

    /**
     * Tells the start of a round and its signal to fight.
     *
     * @param duel The duel.
     * @param event The event.
     */
    private void tellFight(Duel duel, DuelEvent event)
    {
        switch (event.getKind())
        {
            case ROUND_START -> show(getRound(duel), ROUND_TIME, Palette.GOLD);
            case FIGHT_START -> show(game.getStrings().get("notice.fight"), FIGHT_TIME, Palette.WHITE);
            default ->
            {
                // Told elsewhere, or not told
            }
        }
    }

    /**
     * Returns the notice of a round.
     *
     * @param duel The duel.
     * @return The number of the round, or the last round when both sides need only one more.
     */
    private String getRound(Duel duel)
    {
        final int rest = duel.getSettings().rounds() - 1;
        final boolean last = rest > 0 && duel.getWins(Side.LEFT) == rest && duel.getWins(Side.RIGHT) == rest;
        return last ? game.getStrings().get("notice.round.last") : roundNames[duel.getRound() - 1];
    }

    /**
     * Tells the end of the time, then who won.
     *
     * @param event The event.
     */
    private void tellResult(DuelEvent event)
    {
        final GameStrings strings = game.getStrings();
        final boolean left = event.getSide() == Side.LEFT;
        switch (event.getKind())
        {
            case TIME_UP ->
            {
                show(strings.get("notice.time"), TIME_UP_TIME, Palette.GOLD);
                delay = TIME_UP_TIME;
            }
            case ROUND_DRAWN -> showLater(strings.get("notice.draw"), RESULT_TIME, Palette.PARCHMENT);
            case ROUND_WON -> showLater(strings.get(left ? "notice.round.left" : "notice.round.right"),
                                        RESULT_TIME,
                                        Palette.getArmy(event.getSide()));
            case MATCH_WON -> showLater(strings.get(left ? "notice.match.left" : "notice.match.right"),
                                        MATCH_TIME,
                                        Palette.getArmy(event.getSide()));
            default ->
            {
                // Told elsewhere, or not told
            }
        }
    }

    /**
     * Shouts what turns a fight, beside its soldier.
     *
     * @param event The event.
     */
    private void shout(DuelEvent event)
    {
        final String key = switch (event.getKind())
        {
            case PARRY -> "shout.parry";
            case SHIELD_BROKEN -> "shout.shield";
            case GUARD_BROKEN -> "shout.exhausted";
            default -> null;
        };
        if (key != null)
        {
            final String word = game.getStrings().get(key);
            shouts[event.getSide().ordinal()] = word;
            game.getHud().shout(event.getSide(), word);
        }
    }

    /**
     * Shouts the name of a special attack that starts and the counterattack that lands, and flashes the frame for the
     * one and for the other when they land.
     *
     * @param feat The feat.
     */
    private void tellFeat(Feat feat)
    {
        switch (feat.getKind())
        {
            case SPECIAL_START -> shoutFeat(feat, game.getStrings().getChoice(feat.getCombo()));
            case SPECIAL_LANDED -> flash(feat, SPECIAL_FLASH);
            case COUNTER_LANDED ->
            {
                shoutFeat(feat, game.getStrings().get("shout.counter"));
                flash(feat, COUNTER_FLASH);
            }
            default ->
            {
                // Told by the display and the sounds themselves
            }
        }
    }

    /**
     * Shouts a feat beside the soldier that did it.
     *
     * @param feat The feat.
     * @param word The word.
     */
    private void shoutFeat(Feat feat, String word)
    {
        shouts[feat.getSide().ordinal()] = word;
        game.getHud().shoutFeat(feat.getSide(), word);
    }

    /**
     * Flashes the frame in the color of the soldier that did a feat.
     *
     * @param feat The feat.
     * @param strength The strength, in {@code [0, 1]}.
     */
    private void flash(Feat feat, double strength)
    {
        flashes[feat.getSide().ordinal()] = strength;
        game.getHud().flash(feat.getSide(), strength);
    }

    /**
     * Shows a notice now, and forgets the one to come.
     *
     * @param text The notice.
     * @param seconds The time it stays, in seconds.
     * @param color Its color.
     */
    private void show(String text, double seconds, int color)
    {
        delay = 0.0;
        announce(text, seconds, color);
    }

    /**
     * Gives a notice to the display.
     *
     * @param text The notice.
     * @param seconds The time it stays, in seconds.
     * @param color Its color.
     */
    private void announce(String text, double seconds, int color)
    {
        next = null;
        shown = text;
        game.getHud().announce(text, seconds, Palette.getRgb(color));
    }

    /**
     * Shows a notice in a moment, after the one of the end of the time if it is shown.
     *
     * @param text The notice.
     * @param seconds The time it stays, in seconds.
     * @param color Its color.
     */
    private void showLater(String text, double seconds, int color)
    {
        next = text;
        nextTime = seconds;
        nextColor = color;
        delay = Math.max(delay, RESULT_DELAY);
    }

    /**
     * Returns the last notice shown, for the tests.
     *
     * @return The notice, {@code null} before the first one of the match.
     */
    String getShown()
    {
        return shown;
    }

    /**
     * Returns the last word shouted beside a soldier, for the tests.
     *
     * @param side The side.
     * @return The word, {@code null} before the first one of the match.
     */
    String getShout(Side side)
    {
        return shouts[side.ordinal()];
    }

    /**
     * Returns the strength of the last flash of a soldier, for the tests.
     *
     * @param side The side.
     * @return The strength, {@code 0} before the first one of the match.
     */
    double getFlash(Side side)
    {
        return flashes[side.ordinal()];
    }

    /**
     * Returns the notice to come, for the tests.
     *
     * @return The notice, {@code null} for none.
     */
    String getNext()
    {
        return next;
    }
}
