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
package com.b3dgs.lionengine.showcase.reef.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.reef.Maze;
import com.b3dgs.lionengine.showcase.reef.Round;
import com.b3dgs.lionengine.showcase.reef.RoundState;

/**
 * A game: reads the players' keys, runs the {@link Round} once per update step, plays its sounds, shakes the camera and
 * flashes the screen when the computer eats a player, and draws the round through the camera with its display.
 *
 * <p>
 * The camera shows the whole maze, one tile a meter, {@value #VIEW_WIDTH} meters across, the maze at the bottom of the
 * frame under the top band. {@code P} pauses and resumes; {@code ESCAPE} goes back to the menu, as does {@code ENTER}
 * once the game is over. Played by touch, a swipe turns player 1 and a virtual button pauses (ADR-0145).
 * </p>
 */
final class MatchScene implements Scene
{
    /** Width of the view, in meters: 16 pixels a tile. */
    static final double VIEW_WIDTH = 40.0;
    /** Horizontal center of the view: the center of the maze. */
    private static final double CENTER_X = Maze.WIDTH / 2.0;
    /** Vertical center of the view: the maze at the bottom of the frame. */
    private static final double CENTER_Y = Game.HEIGHT / 2.0 / (Game.WIDTH / VIEW_WIDTH);
    /** Shake of the camera when the computer eats a player, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.35;
    /** Frequency of the shake, in hertz. */
    private static final double SHAKE_FREQUENCY = 20.0;
    /** Duration of the shake and of the flash. */
    private static final double SHAKE_TIME = 0.45;
    /** Opacity of the flash at its start. */
    private static final double FLASH_ALPHA = 0.7;
    /** Color of the flash. */
    private static final int WHITE = 0xFFFFFF;

    /** The game. */
    private final Game game;
    /** Rules of the game. */
    private final Round round = new Round();
    /** Camera over the maze. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, VIEW_WIDTH);
    /** Drawing of the round. */
    private final Board board;
    /** Display. */
    private final Hud hud;
    /** Sounds of the round. */
    private final Sounds sounds;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Seed of the next game. */
    private long seed;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the first game; each next game takes the next one.
     */
    MatchScene(Game game, long seed)
    {
        this.game = game;
        this.seed = seed;
        commands = game.getCommands();
        board = new Board(game);
        hud = new Hud(game);
        sounds = new Sounds(game.getSounds());
    }

    @Override
    public void enter()
    {
        round.start(game.getSettings().toRoundOptions(), seed);
        seed++;
        paused = false;
        game.getAssets().getFlash().clear();
        camera.setPosition(CENTER_X, CENTER_Y);
        camera.snap();
        game.setCursorVisible(false);
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        final MenuInput input = controls.getInput();
        final boolean over = round.getState() == RoundState.OVER && controls.wasConfirm();
        if (input.wasPressed(Controls.BACK) || over)
        {
            game.showMenu();
        }
        if (controls.wasPause() && round.getState() != RoundState.OVER)
        {
            paused = !paused;
        }
        camera.capture();
        if (!paused)
        {
            round.setIntent(0, controls.getPressed(0, round.getPlayers() == 1));
            round.setIntent(1, controls.getPressed(1, false));
            round.update(stepSeconds);
            sounds.play(round.getEvents());
            if ((round.getEvents() & Round.EVENT_HIT) != 0)
            {
                camera.shake(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_TIME);
                game.getAssets().getFlash().start(WHITE, SHAKE_TIME, FLASH_ALPHA, 0.0, FlashCurve.LINEAR);
            }
        }
        camera.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render();
        board.render(round, camera, alpha);
        hud.render(round, paused);
        final Controls controls = game.getControls();
        if (!controls.getSeats().isConnected(0))
        {
            controls.getTouch().render(commands, game.getAssets().getWhite(), game.getText(), Layers.PANEL);
        }
        game.getAssets().getFlash().update(unscaledDeltaSeconds);
        game.getAssets().getFlash().render(commands, Game.WIDTH, Game.HEIGHT, Layers.FLASH);
    }

    @Override
    public void exit()
    {
        // The game holds nothing else of its own: the images and the walls belong to the game.
        game.setCursorVisible(true);
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the rules of the game, for the tests.
     *
     * @return The round.
     */
    Round getRound()
    {
        return round;
    }

    /**
     * Returns the camera, for the tests.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Tells whether the game is paused, for the tests.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }
}
