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

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.input.Device;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Reel;
import com.b3dgs.lionengine.showcase.ridge.app.replay.Shelf;

/**
 * The last match watched again: the rules play it from its seed with the commands recorded, faster while the player
 * holds what fires. Each step is compared with the recorded one, and the match stops where it is not the same.
 */
final class ReplayScene implements Scene
{
    /** Steps of the match in a step while the player holds what fires. */
    static final int FAST = 4;
    /** Keys of the line shown while the match is watched, by device. */
    private static final String[] HELP =
    {
        "replay.help", "replay.help.pad", "replay.help.touch"
    };
    /** Keys of the line shown at its end, by device. */
    private static final String[] AGAIN =
    {
        "replay.again", "replay.again.pad", "replay.again.touch"
    };

    /** The game. */
    private final Game game;
    /** Keeps the last match. */
    private final Shelf shelf;
    /** The match. */
    private final Bout bout;
    /** No command, for what still moves once the match is over. */
    private final Command idle = new Command();
    /** Gives the commands. */
    private Reel reel;
    /** Whether the match is held still. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    ReplayScene(Game game)
    {
        super();

        this.game = game;
        shelf = new Shelf(game.getLog());
        bout = new Bout(game, true);
    }

    @Override
    public void enter()
    {
        play();
    }

    /**
     * Plays the match from its first step.
     */
    private void play()
    {
        paused = false;
        reel = shelf.openLast();
        bout.start(reel.getSeed(), reel.getSetup(), Hands.NONE);
        bout.setAim(false, 0.0);
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        controls.showButtons(false, reel.hasNext());
        if (controls.wasBack())
        {
            game.showMenu();
        }
        else if (!reel.hasNext() && (controls.wasConfirm() || controls.wasTouched()))
        {
            play();
        }
        else if (reel.hasNext() && controls.wasPause())
        {
            paused = !paused;
            game.getSounds().setPaused(paused);
        }
        else if (!paused)
        {
            game.getStage().setOverview(controls.isOverview());
            advance(stepSeconds, controls.isRushed() ? FAST : 1);
        }
    }

    /**
     * Plays the steps that are left, then only lets the last effects end.
     *
     * @param stepSeconds The step, in seconds.
     * @param steps The number of steps of the match.
     */
    private void advance(double stepSeconds, int steps)
    {
        for (int i = 0; i < steps && reel.hasNext(); i++)
        {
            bout.advance(reel.getStepSeconds(), reel.next(getMatch().getCrew()));
            reel.check(getMatch().getHash());
        }
        if (!reel.hasNext() && getMatch().getPhase() == Phase.OVER)
        {
            bout.advance(stepSeconds, idle);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final GameStrings strings = game.getStrings();
        final Device device = game.getControls().getDevice();
        game.getStage().render(game.getCommands(), game.getText(), isStill() ? 1.0 : alpha);
        game.getHud().render(game.getCommands(), game.getText(), Layers.HUD);
        game.getStage().renderNumbers(game.getText());
        game.getStage().renderMinimap(game.getCommands(), Layers.HUD);
        game.getControls()
            .renderTouch(game.getCommands(),
                         game.getAssets().getWhite(),
                         game.getHud().getIcons(),
                         game.getText(),
                         Layers.HUD);
        final String shown;
        if (reel.isDifferent())
        {
            shown = strings.get("replay.different");
        }
        else
        {
            shown = KeyLines.get(strings, device, reel.hasNext() ? HELP : AGAIN);
        }
        Curtain.drawLine(game, shown);
    }

    /**
     * Tells whether nothing moves.
     *
     * @return {@code true} while paused, or once stopped before the end.
     */
    private boolean isStill()
    {
        return paused || reel.isDifferent();
    }

    @Override
    public void exit()
    {
        paused = false;
        game.getSounds().setPaused(false);
        game.getSounds().stop();
        game.getControls().showButtons(false, false);
        game.getControls().resetTouch();
    }

    /**
     * Returns what keeps the last match.
     *
     * @return The shelf.
     */
    Shelf getShelf()
    {
        return shelf;
    }

    /**
     * Returns the reel, for the tests.
     *
     * @return The reel.
     */
    Reel getReel()
    {
        return reel;
    }

    /**
     * Returns the match.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return bout.getMatch();
    }
}
