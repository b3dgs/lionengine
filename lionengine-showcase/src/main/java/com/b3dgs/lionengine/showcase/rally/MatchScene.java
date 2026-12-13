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
import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * A match: reads the players' input, runs the {@link Match} rules once per update step, plays their sounds and
 * effects, and draws the court, the paddles, the ball and the {@link Hud} at the positions interpolated between the
 * last two steps.
 *
 * <p>
 * Player 1 plays with the mouse, and with the keyboard too when there is no second human player: the paddle follows
 * the pointer as soon as it moves, and the keys take over when pressed. Player 2 is the computer, the keyboard player
 * or the wall. A point shakes the court and flashes the screen; the end of a match does it longer, in the color of
 * the winner. {@code TAB} turns the court at any time, and the keys follow the new view; {@code ESCAPE} goes back to
 * the menu, as does a click or {@code ENTER} once the match is won.
 * </p>
 *
 * <p>
 * In the demo ({@link Settings.Mode#CPU_VS_CPU}) the computer plays both paddles and the input moves neither: a click,
 * {@code ENTER} or the serve key goes back to the menu at any time, and a new match starts
 * {@value Tuning#DEMO_RESTART} seconds after the end of one. The system cursor is hidden during a match and shown
 * again in the menu.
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
    /** Center of the court across. */
    private static final double CENTER_Y = Tuning.WIDTH / 2.0;
    /** Position of the solo wall center along the court. */
    private static final double WALL_X = Tuning.LENGTH - Tuning.WALL_INSET + Tuning.PADDLE_HALF_THICKNESS;

    /** The game. */
    private final Game game;
    /** Rules of the match. */
    private final Match match;
    /** Heads-up display. */
    private final Hud hud;
    /** Trail of the ball. */
    private final Trail trail = new Trail();
    /** {@code true} while the paddle of player 1 follows the mouse. */
    private boolean mouse;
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
        match = new Match(new RandomSource(seed));
        hud = new Hud(game.getText(), game.getStrings());
    }

    @Override
    public void enter()
    {
        start();
        game.setCursorVisible(false);
    }

    /**
     * Starts a match with the current settings.
     */
    private void start()
    {
        final Settings settings = game.getSettings();
        restart.stop();
        match.start(settings);
        hud.prepare(settings);
        game.getCourt().setView(settings.getView());
        game.getSparks().reset();
        trail.clear();
        mouse = false;
    }

    @Override
    public void update(double stepSeconds)
    {
        game.getCourt().update(stepSeconds);
        final Controls controls = game.getControls();
        final boolean demo = game.getSettings().getMode().isDemo();
        leave(controls, demo, stepSeconds);
        if (controls.getInput().wasPressed(Controls.ROTATE))
        {
            final Settings settings = game.getSettings();
            settings.rotate();
            controls.apply(settings);
            game.getCourt().setView(settings.getView());
        }
        readFirst(controls, match.getPaddle(Match.FIRST));
        readSecond(controls, match.getPaddle(Match.SECOND));
        match.update(stepSeconds);
        followBall();
        game.getSparks().update(match, game.getCourt(), stepSeconds);
        final int events = match.getEvents();
        game.getSounds().play(events);
        if ((events & Match.EVENT_OVER) != 0)
        {
            if (demo)
            {
                restart.start(Tuning.DEMO_RESTART, false);
            }
            final int color = match.getWinner() == Match.FIRST ? Hud.CYAN : Hud.MAGENTA;
            game.getCourt().impact(Tuning.END_SHAKE, Tuning.END_EFFECT, color);
        }
        else if ((events & Match.EVENT_GOAL) != 0)
        {
            game.getCourt().impact(Tuning.SHAKE, Tuning.POINT_EFFECT, NO_TINT);
        }
    }

    /**
     * Goes back to the menu when the player asks, and starts the next match of the demo once its delay is over.
     *
     * @param controls The input.
     * @param demo {@code true} in the demo.
     * @param stepSeconds The step duration, in seconds.
     */
    private void leave(Controls controls, boolean demo, double stepSeconds)
    {
        if (controls.getInput().wasPressed(Controls.BACK) || (demo || match.isOver()) && isAgainAsked(controls))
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
     * @param controls The input.
     * @return {@code true} on a click, {@code ENTER}, the serve key or {@code A} of the first gamepad.
     */
    private static boolean isAgainAsked(Controls controls)
    {
        return controls.getInput().wasPressed(Controls.CLICK)
               || controls.getInput().wasPressed(Controls.CONFIRM)
               || controls.getInput().wasPressed(Controls.SERVE);
    }

    /**
     * Reads the input of player 1: the mouse, the first gamepad, and the keyboard when it is not the second player's;
     * nothing in the demo, where the computer plays it.
     *
     * @param controls The input.
     * @param paddle The paddle of player 1, given its input.
     */
    private void readFirst(Controls controls, Paddle paddle)
    {
        if (game.getSettings().getMode().isDemo())
        {
            paddle.clear();
        }
        else
        {
            readPlayer(controls, paddle);
        }
    }

    /**
     * Reads the input of player 1 when it is a human.
     *
     * @param controls The input.
     * @param paddle The paddle of player 1, given its input.
     */
    private void readPlayer(Controls controls, Paddle paddle)
    {
        final boolean keyboard = game.getSettings().getMode() != Settings.Mode.TWO_PLAYERS;
        final double move = strongest(keyboard ? controls.getMove() : 0.0, controls.getPadMove());
        if (controls.getInput().hasPointerMoved())
        {
            mouse = true;
        }
        if (Double.compare(move, 0.0) != 0)
        {
            mouse = false;
        }
        paddle.clear();
        if (mouse)
        {
            paddle.aim(game.getCourt().toCourtY(controls.getInput().getPointerX(), controls.getInput().getPointerY()));
        }
        else
        {
            paddle.push(move * getKeySpeed());
        }
        final MenuInput keys = controls.getInput();
        final boolean served = keys.wasPressed(Controls.CLICK) || keys.wasPressed(Controls.PAD_SERVE);
        if (served || keyboard && keys.wasPressed(Controls.SERVE))
        {
            paddle.serve();
        }
    }

    /**
     * Reads the input of player 2 when it is a human: the keyboard and the second gamepad.
     *
     * @param controls The input.
     * @param paddle The paddle of player 2, given its input.
     */
    private void readSecond(Controls controls, Paddle paddle)
    {
        paddle.clear();
        if (game.getSettings().getMode() == Settings.Mode.TWO_PLAYERS)
        {
            paddle.push(strongest(controls.getMove(), controls.getSecondMove()) * getKeySpeed());
            if (controls.getInput().wasPressed(Controls.SERVE) || controls.wasSecondServe())
            {
                paddle.serve();
            }
        }
    }

    /**
     * Returns the value of the larger magnitude.
     *
     * @param first The first value.
     * @param second The second value.
     * @return The first value unless the second is larger in magnitude.
     */
    private static double strongest(double first, double second)
    {
        return Math.abs(second) > Math.abs(first) ? second : first;
    }

    /**
     * Returns the speed of a paddle moved with the keyboard.
     *
     * @return The speed, in court units per second.
     */
    private double getKeySpeed()
    {
        return Tuning.KEY_SPEED * game.getSettings().getSpeed().factor;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Court court = game.getCourt();
        final Assets assets = game.getAssets();
        court.drawBackground(alpha);
        court.drawCourt(COURT_LAYER);
        if (game.getSettings().getMode() == Settings.Mode.SOLO_WALL)
        {
            final double stretch = Tuning.WIDTH / Tuning.IMAGE_LENGTH;
            court.drawNeon(assets.getPaddle(), WALL_X, CENTER_Y, stretch, Hud.LAVENDER, PADDLE_LAYER);
        }
        else
        {
            renderPaddle(match.getPaddle(Match.SECOND), Hud.MAGENTA, alpha);
        }
        renderPaddle(match.getPaddle(Match.FIRST), Hud.CYAN, alpha);
        final Ball ball = match.getBall();
        trail.render(court, assets.getBall(), ball.getSpeed(), BALL_LAYER);
        court.drawNeon(assets.getBall(), ball.getX(alpha), ball.getY(alpha), 1.0, NO_TINT, BALL_LAYER);
        game.getSparks().render(game.getCommands(), alpha);
        court.drawFlash(unscaledDeltaSeconds);
        hud.render(match, court.getView());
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
        final double stretch = paddle.getLength() / Tuning.IMAGE_LENGTH;
        game.getCourt()
               .drawNeon(game.getAssets().getPaddle(),
                         paddle.getX(),
                         paddle.getY(alpha),
                         stretch,
                         color,
                         PADDLE_LAYER);
    }

    @Override
    public void exit()
    {
        // The match holds nothing else of its own: the images belong to the game.
        game.setCursorVisible(true);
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
