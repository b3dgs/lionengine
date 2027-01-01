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
package com.b3dgs.lionengine.showcase.rally.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.rally.Ball;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Paddle;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.showcase.rally.Tuning;

/**
 * A match: gives the input of the {@link Players} to the {@link Match} rules once per update step, plays their sounds
 * and effects, and draws the court, the paddles, the ball and the {@link Hud} at the positions interpolated between
 * the last two steps.
 *
 * <p>
 * A point shakes the court and flashes the screen; the end of a match does it longer, in the color of
 * the winner. {@code TAB} turns the court at any time, and the keys follow the new view; {@code ESCAPE} goes back to
 * the menu, as does the button of a game played by touch, and a click or {@code ENTER} once the match is won.
 * </p>
 *
 * <p>
 * In the demo ({@link Settings.Mode#CPU_VS_CPU}) the computer plays both paddles and the input moves neither: a click,
 * {@code ENTER} or the serve key goes back to the menu at any time, and a new match starts {@value #DEMO_RESTART}
 * seconds after the end of one. The system cursor is hidden during a match and shown again in the menu.
 * </p>
 */
final class MatchScene implements Scene
{
    /** Time the end of a match of the demo stays shown before the next match starts, in seconds. */
    static final double DEMO_RESTART = 4.0;

    /** Layer of the court. */
    private static final int COURT_LAYER = 1;
    /** Layer of the paddles and the wall. */
    private static final int PADDLE_LAYER = 2;
    /** Layer of the ball. */
    private static final int BALL_LAYER = 3;
    /** Length of the paddle image core, which the drawing stretches to the paddle length. */
    private static final double IMAGE_LENGTH = 44.0;
    /** Position of the solo wall center along the court. */
    private static final double WALL_X = Tuning.LENGTH - Tuning.WALL_INSET + Tuning.PADDLE_HALF_THICKNESS;

    /** The game. */
    private final Game game;
    /** Options of the game. */
    private final Settings settings;
    /** Input. */
    private final Controls controls;
    /** Images. */
    private final Assets assets;
    /** View of the court. */
    private final Court court;
    /** Sparks of the contacts of the ball. */
    private final Sparks sparks;
    /** The human players. */
    private final Players players;
    /** Rules of the match. */
    private final Match match;
    /** Heads-up display. */
    private final Hud hud;
    /** Trail of the ball. */
    private final Trail trail = new Trail();
    /** Time left before the next match of the demo, running once a match of the demo is over. */
    private final Timer restart = new Timer();

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the computer's random source.
     */
    MatchScene(Game game, long seed)
    {
        this.game = game;
        settings = game.getSettings();
        controls = game.getControls();
        assets = game.getAssets();
        court = game.getCourt();
        sparks = game.getSparks();
        players = new Players(controls, settings, court);
        match = new Match(new RandomSource(seed));
        hud = new Hud(game.getText(), game.getStrings());
    }

    @Override
    public void enter()
    {
        start();
        game.setCursorVisible(false);
        controls.showBack(true);
    }

    /**
     * Starts a match with the current settings.
     */
    private void start()
    {
        restart.stop();
        match.start(settings);
        hud.prepare(settings);
        sparks.reset();
        trail.clear();
        players.reset();
    }

    @Override
    public void update(double stepSeconds)
    {
        court.update(stepSeconds);
        leave(stepSeconds);
        if (controls.getInput().wasPressed(Controls.ROTATE))
        {
            game.rotateView();
        }
        players.read(match);
        match.update(stepSeconds);
        followBall();
        sparks.update(match, court, stepSeconds);
        final int events = match.getEvents();
        game.getSounds().play(events);
        if ((events & Match.EVENT_OVER) != 0)
        {
            if (settings.getMode().isDemo())
            {
                restart.start(DEMO_RESTART);
            }
            final int color = match.getWinner() == Match.FIRST ? Palette.CYAN : Palette.MAGENTA;
            court.impact(Court.END_SHAKE, Court.END_EFFECT, color);
        }
        else if ((events & Match.EVENT_GOAL) != 0)
        {
            court.impact(Court.SHAKE, Court.POINT_EFFECT, Palette.WHITE);
        }
    }

    /**
     * Goes back to the menu when the player asks, and starts the next match of the demo once its delay is over.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void leave(double stepSeconds)
    {
        final boolean demo = settings.getMode().isDemo();
        if (controls.getInput().wasPressed(Controls.BACK) || (demo || match.isOver()) && isAgainAsked())
        {
            game.showMenu();
        }
        if (demo && restart.update(stepSeconds) > 0)
        {
            start();
        }
    }

    /**
     * Records the ball in its trail while it is in play, and forgets the trail while it waits for a serve.
     */
    private void followBall()
    {
        final Ball ball = match.getBall();
        if (match.isServing() || match.isOver())
        {
            trail.clear();
        }
        else
        {
            trail.add(ball.getX(), ball.getY());
        }
    }

    /**
     * Tells whether the player asks to leave the end of the match, or the demo at any time.
     *
     * @return {@code true} on a click, {@code ENTER}, the serve key or {@code A} of the first gamepad.
     */
    private boolean isAgainAsked()
    {
        return controls.getInput().wasPressed(Controls.CLICK)
               || controls.getInput().wasPressed(Controls.CONFIRM)
               || controls.getInput().wasPressed(Controls.SERVE);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        court.drawBackground(alpha);
        court.drawCourt(COURT_LAYER);
        if (settings.getMode() == Settings.Mode.SOLO_WALL)
        {
            final double stretch = Tuning.WIDTH / IMAGE_LENGTH;
            court.drawNeon(assets.getPaddle(), WALL_X, Tuning.CENTER, stretch, Palette.LAVENDER, PADDLE_LAYER);
        }
        else
        {
            renderPaddle(match.getPaddle(Match.SECOND), Palette.MAGENTA, alpha);
        }
        renderPaddle(match.getPaddle(Match.FIRST), Palette.CYAN, alpha);
        final Ball ball = match.getBall();
        final double ballX = ball.getX(alpha);
        final double ballY = ball.getY(alpha);
        trail.render(game.getCommands(), court, assets.getWhite(), ballX, ballY, ball.getSpeed(), BALL_LAYER);
        court.drawNeon(assets.getBall(), ballX, ballY, 1.0, Palette.WHITE, BALL_LAYER);
        sparks.render(game.getCommands(), alpha);
        court.drawFlash(unscaledDeltaSeconds);
        hud.render(match, settings.getView());
        if (controls.getTouch().isEnabled())
        {
            controls.getTouch().render(game.getCommands(), assets.getWhite(), game.getText(), Assets.TEXT_LAYER - 1);
        }
    }

    /**
     * Draws a paddle, its image stretched to its length.
     *
     * @param paddle The paddle.
     * @param color The color of its player.
     * @param alpha The interpolation factor of the frame.
     */
    private void renderPaddle(Paddle paddle, int color, double alpha)
    {
        final double stretch = paddle.getLength() / IMAGE_LENGTH;
        court.drawNeon(assets.getPaddle(), paddle.getX(), paddle.getY(alpha), stretch, color, PADDLE_LAYER);
    }

    @Override
    public void exit()
    {
        // The match holds nothing else of its own: the images belong to the game.
        game.setCursorVisible(true);
        controls.showBack(false);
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
