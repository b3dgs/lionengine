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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A match: reads the players' input, runs the {@link Match} rules once per update step, plays their sounds, and draws
 * the court, the paddles, the ball and the {@link Hud} at the positions interpolated between the last two steps.
 *
 * <p>
 * Player 1 plays with the mouse, and with the keyboard too when there is no second human player: the paddle follows
 * the pointer as soon as it moves, and the keys take over when pressed. Player 2 is the computer, the keyboard player
 * or the wall. {@code TAB} turns the court at any time, and the keys follow the new view; {@code ESCAPE} goes back to
 * the menu, as does a click or {@code ENTER} once the match is won.
 * </p>
 */
final class MatchScene implements Scene
{
    /** Layer of the court. */
    private static final int COURT_LAYER = 1;
    /** Layer of the paddles and the wall. */
    private static final int PADDLE_LAYER = 2;
    /** Layer of the ball. */
    private static final int BALL_LAYER = 3;
    /** No tint. */
    private static final int NO_TINT = 0xFFFFFFFF;
    /** Center of the court. */
    private static final double CENTER_X = Tuning.LENGTH / 2.0;
    /** Center of the court. */
    private static final double CENTER_Y = Tuning.WIDTH / 2.0;
    /** Position of the solo wall center along the court. */
    private static final double WALL_X = Tuning.LENGTH - Tuning.WALL_INSET + Tuning.PADDLE_HALF_THICKNESS;

    /** Context of the game. */
    private final Context context;
    /** Rules of the match. */
    private final Match match;
    /** Heads-up display. */
    private final Hud hud;
    /** {@code true} while the paddle of player 1 follows the mouse. */
    private boolean mouse;

    /**
     * Creates the scene.
     *
     * @param context The context of the game.
     * @param seed The seed of the computer's random source.
     */
    MatchScene(Context context, long seed)
    {
        this.context = context;
        match = new Match(new RandomSource(seed));
        hud = new Hud(context.getText());
    }

    @Override
    public void enter()
    {
        final Settings settings = context.getSettings();
        match.start(settings);
        hud.prepare(settings);
        context.getCourt().setView(settings.getView());
        mouse = false;
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = context.getControls();
        if (controls.wasPressed(Controls.BACK) || match.isOver() && isAgainAsked(controls))
        {
            context.showMenu();
        }
        if (controls.wasPressed(Controls.ROTATE))
        {
            final Settings settings = context.getSettings();
            settings.rotate();
            controls.apply(settings);
            context.getCourt().setView(settings.getView());
        }
        readFirst(controls, match.getInput(Match.FIRST));
        readSecond(controls, match.getInput(Match.SECOND));
        match.update(stepSeconds);
        context.getSounds().play(match.getEvents());
    }

    /**
     * Tells whether the player asks to leave the end of the match.
     *
     * @param controls The input.
     * @return {@code true} on a click, {@code ENTER} or the serve key.
     */
    private static boolean isAgainAsked(Controls controls)
    {
        return controls.wasPressed(Controls.CLICK)
               || controls.wasPressed(Controls.CONFIRM)
               || controls.wasPressed(Controls.SERVE);
    }

    /**
     * Reads the input of player 1: the mouse, and the keyboard when it is not the second player's.
     *
     * @param controls The input.
     * @param input The input of player 1, filled.
     */
    private void readFirst(Controls controls, PaddleInput input)
    {
        final boolean keyboard = context.getSettings().getMode() != Mode.DUO;
        final double move = keyboard ? controls.getMove() : 0.0;
        if (controls.hasPointerMoved())
        {
            mouse = true;
        }
        if (Double.compare(move, 0.0) != 0)
        {
            mouse = false;
        }
        input.clear();
        if (mouse)
        {
            input.aim(context.getCourt().toCourtY(controls.getPointerX(), controls.getPointerY()));
        }
        else
        {
            input.push(move * getKeySpeed());
        }
        if (controls.wasPressed(Controls.CLICK) || keyboard && controls.wasPressed(Controls.SERVE))
        {
            input.serve();
        }
    }

    /**
     * Reads the input of player 2 when it is the keyboard player.
     *
     * @param controls The input.
     * @param input The input of player 2, filled.
     */
    private void readSecond(Controls controls, PaddleInput input)
    {
        input.clear();
        if (context.getSettings().getMode() == Mode.DUO)
        {
            input.push(controls.getMove() * getKeySpeed());
            if (controls.wasPressed(Controls.SERVE))
            {
                input.serve();
            }
        }
    }

    /**
     * Returns the speed of a paddle moved with the keyboard.
     *
     * @return The speed, in court units per second.
     */
    private double getKeySpeed()
    {
        return Tuning.KEY_SPEED * context.getSettings().getSpeed().getFactor();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        context.drawBackground();
        final Assets assets = context.getAssets();
        final Court court = context.getCourt();
        court.draw(assets.getCourt(), CENTER_X, CENTER_Y, 1.0, NO_TINT, COURT_LAYER);
        if (context.getSettings().getMode() == Mode.SOLO)
        {
            final double stretch = Tuning.WIDTH / (2.0 * Tuning.PADDLE_HALF_LENGTH);
            court.draw(assets.getPaddle(), WALL_X, CENTER_Y, stretch, Hud.LAVENDER, PADDLE_LAYER);
        }
        else
        {
            final Paddle second = match.getPaddle(Match.SECOND);
            court.draw(assets.getPaddle(), second.getX(), second.getY(alpha), 1.0, Hud.MAGENTA, PADDLE_LAYER);
        }
        final Paddle first = match.getPaddle(Match.FIRST);
        court.draw(assets.getPaddle(), first.getX(), first.getY(alpha), 1.0, Hud.CYAN, PADDLE_LAYER);
        final Ball ball = match.getBall();
        court.draw(assets.getBall(), ball.getX(alpha), ball.getY(alpha), 1.0, NO_TINT, BALL_LAYER);
        hud.render(match, court.getView());
    }

    @Override
    public void exit()
    {
        // The match holds nothing of its own: the images belong to the context.
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the rules of the match, for the tests.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }
}
