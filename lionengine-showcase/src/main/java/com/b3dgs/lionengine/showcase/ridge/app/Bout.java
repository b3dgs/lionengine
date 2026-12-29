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

import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.app.audio.Sounds;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Tape;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * A match as it is shown: the rules played by a step, then what happened told to the stage, to the display, to the
 * sounds and to the hands of the players. The match of the players and the one behind the menu are both played so, one
 * at a time; the one behind the menu lets only its wind be heard.
 *
 * <p>
 * {@link #react()} is the one place where the events of a step are read: everything that shows, sounds or shakes for
 * an event starts there.
 * </p>
 *
 * <p>
 * Pace: when nobody plays, the time the computer takes to aim passes at {@value #HURRY} times its speed, by as many
 * steps of the same rules, so that a match to look at has no long wait; the shots fly at their speed.
 * </p>
 */
final class Bout
{
    /** Steps of the rules in a step while the computer aims against itself. */
    static final int HURRY = 2;

    /** The game. */
    private final Game game;
    /** {@code true} for the match of the players, {@code false} for the one behind the menu. */
    private final boolean played;
    /** The rules. */
    private final Match match;
    /** Which crews are held from this machine. */
    private final Hands hands;
    /** What the display shows. */
    private final Board board;
    /** What the hands of the players feel. */
    private final Shocks shocks;
    /** Records the match until its end, {@code null} for a match that is not kept. */
    private Tape tape;

    /**
     * Creates the match, not started.
     *
     * @param game The game.
     * @param played {@code true} for the match of the players, {@code false} for the one behind the menu.
     */
    Bout(Game game, boolean played)
    {
        super();

        this.game = game;
        this.played = played;
        match = new Match(game.getData());
        hands = new Hands(match);
        board = new Board(game, hands);
        shocks = new Shocks(match, hands, game.getControls());
    }

    /**
     * Starts a match, which is not kept.
     *
     * @param seed The seed.
     * @param setup What it starts from.
     * @param held The crew held from this machine, {@link Hands#ALL} or {@link Hands#NONE}.
     */
    void start(long seed, Setup setup, int held)
    {
        tape = null;
        match.start(seed, setup);
        hands.take(held);
        game.getStage().start(match);
        board.start();
        board.update(match, 0.0);
    }

    /**
     * Records the match that starts: once over, it becomes the last match, the one that can be watched again.
     *
     * @param seed The seed of the match.
     * @param setup What it starts from.
     */
    void recordFrom(long seed, Setup setup)
    {
        tape = new Tape(seed, setup);
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     * @param command What the person who plays asks.
     */
    void advance(double stepSeconds, Command command)
    {
        final Stage stage = game.getStage();
        final Sounds sounds = game.getSounds();
        sounds.setView(stage.getCenterX(), stage.getCenterY(), stage.getWidth());
        int steps = isWaiting() ? HURRY : 1;
        while (steps > 0)
        {
            final int crew = match.getCrew();
            match.update(stepSeconds, command);
            if (tape != null)
            {
                keep(stepSeconds, crew, command);
            }
            react();
            steps--;
        }
        stage.update(stepSeconds);
        sounds.update(match, played, stepSeconds);
        board.update(match, stepSeconds);
    }

    /**
     * Records a step, and keeps the match once it is over.
     *
     * @param stepSeconds The step, in seconds.
     * @param crew The crew that played.
     * @param command What it asked.
     */
    private void keep(double stepSeconds, int crew, Command command)
    {
        tape.add(stepSeconds, crew, command, match.getHash());
        if (match.getPhase() == Phase.OVER)
        {
            game.getShelf().keep(tape);
            tape = null;
        }
    }

    /**
     * Shows what helps the person who aims, from the next step.
     *
     * @param dots {@code true} for the start of the arc of the shot.
     * @param pull The power a finger holds, {@code 0} without.
     */
    void setAim(boolean dots, double pull)
    {
        game.getStage().setPreview(dots, pull);
        board.setPull(pull);
    }

    /**
     * Tells whether nobody plays and the next shot is still to come.
     *
     * @return {@code true} while only the computer is waited for.
     */
    private boolean isWaiting()
    {
        final Phase phase = match.getPhase();
        final boolean waiting = phase == Phase.READY || phase == Phase.AIM || phase == Phase.SUPPLY;
        return waiting && match.getSeat(0) == Seat.COMPUTER && match.getSeat(1) == Seat.COMPUTER;
    }

    /**
     * Tells what happened at the step.
     */
    private void react()
    {
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            react(events, i);
            game.getStage().show(i);
            if (played)
            {
                game.getSounds().play(match, i);
                shocks.feel(i);
            }
        }
    }

    /**
     * Tells the stage and the display an event.
     *
     * @param events The events of the step.
     * @param index The rank of the event.
     */
    private void react(Events events, int index)
    {
        final Stage stage = game.getStage();
        switch (events.getKind(index))
        {
            case TURN ->
            {
                stage.turn();
                board.showTurn(match.getCrew());
            }
            case FIRE -> stage.fire(match.getPlayer());
            case HURT -> stage.hurt(events.getCart(index));
            case BLAST, HEAP, SPLASH, LOST, SUNK -> stage.hit(events.getX(index), events.getY(index));
            case CRATE -> board.showSupply();
            case TIDE -> board.showTide();
            case OVER -> board.showResult(match.getWinner());
            default ->
            {
                // The other events are neither shown by a banner nor looked at
            }
        }
    }

    /**
     * Returns the crews held from this machine.
     *
     * @return The hands.
     */
    Hands getHands()
    {
        return hands;
    }

    /**
     * Returns the rules.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }
}
