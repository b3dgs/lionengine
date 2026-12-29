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
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * A match as it is shown: the rules played by a step, then what happened told to the stage and to the display. The
 * match of the players and the one behind the menu are both played so, one at a time.
 *
 * <p>
 * {@link #react()} is the one place where the events of a step are read: everything that shows, sounds or shakes for
 * an event starts there.
 * </p>
 */
final class Bout
{
    /** The game. */
    private final Game game;
    /** The rules. */
    private final Match match;
    /** What the display shows. */
    private final Board board;

    /**
     * Creates the match, not started.
     *
     * @param game The game.
     */
    Bout(Game game)
    {
        super();

        this.game = game;
        match = new Match(game.getData());
        board = new Board(game);
    }

    /**
     * Starts a match with the landscape and the skill of the settings.
     *
     * @param seed The seed.
     * @param mode Who plays.
     */
    void start(long seed, Mode mode)
    {
        match.start(seed,
                    game.getSettings().getLand().getLandscape(seed),
                    mode.getFirst(),
                    mode.getSecond(),
                    game.getSettings().getSkill());
        game.getStage().start(match);
        board.start();
        board.update(match, 0.0);
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     * @param command What the person who plays asks.
     */
    void advance(double stepSeconds, Command command)
    {
        match.update(stepSeconds, command);
        react();
        game.getStage().update(stepSeconds);
        board.update(match, stepSeconds);
    }

    /**
     * Tells the stage and the display what happened at the step.
     */
    private void react()
    {
        final Events events = match.getEvents();
        for (int i = 0; i < events.getCount(); i++)
        {
            react(events, i);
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
     * Returns the rules.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }
}
