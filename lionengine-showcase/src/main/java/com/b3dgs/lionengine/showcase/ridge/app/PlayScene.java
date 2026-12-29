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
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * A match: it reads the person whose turn it is, plays the rules once per update step and shows them.
 *
 * <p>
 * {@code P} or {@code START} pauses and resumes; {@code ESCAPE} pauses a match going on and leaves it once paused or
 * over, so that one key pressed by mistake never loses a match. A confirmation resumes a pause and, a moment after the
 * end, starts another match. A match won against the computer is counted in the settings.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Time from the end of a match until another one can be asked for, in seconds. */
    private static final double AGAIN_DELAY = 1.5;
    /** Opacity of the veil of the pause. */
    private static final float PAUSE_ALPHA = 0.45F;
    /** Opacity of the veil of the line that offers a new match. */
    private static final float LINE_ALPHA = 0.7F;
    /** Top of the line that offers a new match, in pixels. */
    private static final int AGAIN_Y = 306;
    /** Margin of the veil around the line, in pixels. */
    private static final int MARGIN = 5;
    /** Height of the veil of the line, in pixels. */
    private static final int LINE = 20;

    /** The game. */
    private final Game game;
    /** The match. */
    private final Bout bout;
    /** What the person asks. */
    private final Command command = new Command();
    /** The lines of the pause. */
    private final String[] lines = new String[KeyLines.COUNT + 1];
    /** Seconds since the match is over. */
    private double over;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        super();

        this.game = game;
        bout = new Bout(game);
    }

    @Override
    public void enter()
    {
        play();
    }

    /**
     * Starts a match with what the settings hold.
     */
    private void play()
    {
        paused = false;
        over = 0.0;
        final Mode mode = game.getSettings().getMode();
        game.setCursorVisible(mode != Mode.DEMO);
        bout.start(game.getRandom().nextLong(), mode);
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        if (paused)
        {
            updatePaused(controls);
        }
        else if (isOver() && controls.wasBack())
        {
            game.showMenu();
        }
        else if (isAgainOffered() && controls.wasConfirm())
        {
            play();
        }
        else if (!isOver() && (controls.wasPause() || controls.wasBack()))
        {
            paused = true;
        }
        else
        {
            advance(stepSeconds);
        }
    }

    /**
     * Resumes a pause or leaves the match.
     *
     * @param controls The input.
     */
    private void updatePaused(Controls controls)
    {
        if (controls.wasBack())
        {
            game.showMenu();
        }
        else if (controls.wasPause() || controls.wasConfirm())
        {
            paused = false;
        }
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void advance(double stepSeconds)
    {
        final boolean ended = isOver();
        read();
        game.getStage().setOverview(game.getControls().isOverview());
        bout.advance(stepSeconds, command);
        if (ended)
        {
            over += stepSeconds;
        }
        else if (isOver())
        {
            count();
        }
    }

    /**
     * Reads what the person whose turn it is asks; the computer reads nothing.
     */
    private void read()
    {
        final Match match = bout.getMatch();
        final Controls controls = game.getControls();
        if (match.getSeat(match.getCrew()) == Seat.PLAYER)
        {
            controls.read(command, match.getPouch(match.getCrew()), match.getCrop());
            if (controls.isPointing())
            {
                command.setAngle(getPointerAngle(controls, match.getCart(match.getPlayer())));
            }
        }
        else
        {
            command.clear();
        }
    }

    /**
     * Returns the angle that points the barrel of a cart at the pointer.
     *
     * @param controls The input.
     * @param cart The cart.
     * @return The angle, in degrees counter-clockwise from the right.
     */
    private double getPointerAngle(Controls controls, Cart cart)
    {
        final Stage stage = game.getStage();
        final double x = stage.toWorldX(controls.getPointerX()) - cart.getX(1.0);
        final double y = stage.toWorldY(controls.getPointerY()) - cart.getY(1.0) - Tuning.PIVOT;
        final double angle;
        if (y < 0.0)
        {
            // Under the axle the barrel lies on the side of the pointer
            angle = x < 0.0 ? Tuning.ANGLE_MOST : 0.0;
        }
        else
        {
            angle = Math.toDegrees(Math.atan2(y, x));
        }
        return angle;
    }

    /**
     * Counts a match won against the computer.
     */
    private void count()
    {
        if (game.getSettings().getMode() == Mode.ONE_PLAYER && bout.getMatch().getWinner() == 0)
        {
            game.getSettings().addWin();
            game.saveSettings();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        final boolean pad = game.getControls().isPadUsed();
        game.getStage().render(game.getCommands(), text, paused ? 1.0 : alpha);
        game.getHud().render(game.getCommands(), text, Layers.HUD);
        if (paused)
        {
            renderVeil(0, Game.HEIGHT, PAUSE_ALPHA);
            KeyLines.fill(strings, pad, lines);
            lines[KeyLines.COUNT] = strings.get(pad ? "play.resume.pad" : "play.resume");
            game.getHud().renderPanel(game.getCommands(), text, strings.get("play.paused"), lines, Layers.PANEL);
        }
        else if (isAgainOffered())
        {
            renderVeil(AGAIN_Y - MARGIN, LINE, LINE_ALPHA);
            text.drawCentered(strings.get(pad ? "play.again.pad" : "play.again"),
                              Game.WIDTH / 2.0,
                              AGAIN_Y,
                              1,
                              Palette.CREAM);
        }
    }

    /**
     * Draws a veil as wide as the frame.
     *
     * @param top Its top, in pixels.
     * @param height Its height, in pixels.
     * @param opacity Its opacity.
     */
    private void renderVeil(int top, int height, float opacity)
    {
        Draw.bar(game.getCommands(), game.getAssets().getWhite(), 0.0, top, Game.WIDTH, height)
            .tint(Palette.NIGHT)
            .alpha(opacity)
            .layer(Layers.VEIL);
    }

    @Override
    public void exit()
    {
        paused = false;
        game.setCursorVisible(true);
    }

    /**
     * Tells whether the match is over.
     *
     * @return {@code true} once over.
     */
    private boolean isOver()
    {
        return bout.getMatch().getPhase() == Phase.OVER;
    }

    /**
     * Tells whether a new match can be asked for: a moment after the end, so that a key still played with does not skip
     * it.
     *
     * @return {@code true} once offered.
     */
    boolean isAgainOffered()
    {
        return over >= AGAIN_DELAY;
    }

    /**
     * Tells whether the match is paused.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Returns the match, for the tests.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return bout.getMatch();
    }
}
