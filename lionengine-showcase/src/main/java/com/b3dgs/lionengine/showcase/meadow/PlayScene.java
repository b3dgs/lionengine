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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * A game: reads the keys, runs the {@link Stage} once per update step, plays its sounds, shakes the camera and flashes
 * the screen briefly when the fox is hit and long when the game is over, and draws the meadow through the camera.
 *
 * <p>
 * The camera shows {@value #VIEW_WIDTH} meters across, 32 pixels a meter, stays inside the level and follows the fox,
 * a little ahead of it, with a dead zone in the middle of the screen; it stops following when the fox loses a life.
 * {@code P} pauses and resumes; {@code ESCAPE} goes back to the menu, as does {@code ENTER} once the game is over or
 * the level cleared.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Width of the view, in meters. */
    static final double VIEW_WIDTH = 20.0;
    /** Layer of the flash, above everything. */
    private static final int FLASH_LAYER = 13;
    /** Look ahead of the camera, in meters. */
    private static final double LOOK_AHEAD = 2.0;
    /** Dead zone of the camera, as a fraction of the view width. */
    private static final double DEAD_WIDTH = 0.1;
    /** Dead zone of the camera, as a fraction of the view height. */
    private static final double DEAD_HEIGHT = 0.3;
    /** Smoothing of the camera, in seconds. */
    private static final double SMOOTHING = 0.12;

    /** The game. */
    private final Game game;
    /** Rules of the game. */
    private final Stage stage;
    /** Camera over the level. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, VIEW_WIDTH);
    /** Drawing of the stage. */
    private final View view;
    /** Display. */
    private final Hud hud;
    /** {@code true} while paused. */
    private boolean paused;
    /** Time left of the short flash, in seconds. */
    private double flash;
    /** Time left of the long flash, in seconds. */
    private double longFlash;
    /** The objects the camera follows. */
    private Actors followed;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        this.game = game;
        final Assets assets = game.getAssets();
        stage = new Stage(assets.getLevel(), assets.getMap());
        view = new View(game);
        hud = new Hud(game);
        camera.setBounds(0.0, 0.0, assets.getLevel().getWidth(), assets.getLevel().getHeight());
        final CameraFollow follow = camera.getFollow();
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
    }

    @Override
    public void enter()
    {
        stage.start(game.getSettings().getLives(), game.getSettings().getHealth());
        paused = false;
        flash = 0.0;
        longFlash = 0.0;
        follow();
    }

    /**
     * Follows the fox of the current life, the camera cut to it.
     */
    private void follow()
    {
        followed = stage.getActors();
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(followed);
        follow.start(followed.getHero());
        follow.setOffset(LOOK_AHEAD, 0.0);
        camera.snap();
    }

    @Override
    public void update(double stepSeconds)
    {
        final MenuInput input = game.getControls().getInput();
        final StageState state = stage.getState();
        final boolean over = state == StageState.OVER || state == StageState.CLEARED && stage.getClock() <= 0.0;
        if (input.wasPressed(Controls.BACK) || over && input.wasPressed(Controls.CONFIRM))
        {
            game.showMenu();
        }
        if (input.wasPressed(Controls.PAUSE) && (state == StageState.PLAYING || state == StageState.READY))
        {
            paused = !paused;
        }
        camera.capture();
        if (!paused)
        {
            final Controls controls = game.getControls();
            stage.update(controls.getMove(), controls.isJump(), stepSeconds);
            react(stepSeconds);
        }
        camera.update(stepSeconds);
    }

    /**
     * Plays the sounds of the events of the step, shakes and flashes on a hit, and follows the fox of a new life.
     *
     * @param stepSeconds The time of the step.
     */
    private void react(double stepSeconds)
    {
        final int events = stage.getEvents();
        game.getSounds().play(events);
        flash = Math.max(0.0, flash - stepSeconds);
        longFlash = Math.max(0.0, longFlash - stepSeconds);
        if ((events & Stage.EVENT_HURT) != 0)
        {
            camera.shake(Tuning.SHAKE_AMPLITUDE, Tuning.SHAKE_FREQUENCY, Tuning.SHAKE_TIME);
            flash = Tuning.SHAKE_TIME;
        }
        if ((events & Stage.EVENT_DIE) != 0)
        {
            camera.getFollow().stop();
        }
        if ((events & Stage.EVENT_OVER) != 0)
        {
            longFlash = Tuning.GAME_OVER_FLASH;
        }
        if (stage.getActors() == followed)
        {
            final int facing = followed.getHeroes().get(followed.getHero()).getFacing();
            camera.getFollow().setOffset(facing * LOOK_AHEAD, 0.0);
        }
        else
        {
            follow();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render(camera.getPixelX(alpha));
        view.render(stage, camera, alpha);
        hud.render(stage, paused);
        final double opacity = Math.max(Tuning.FLASH_ALPHA * flash / Tuning.SHAKE_TIME,
                                        longFlash / Tuning.GAME_OVER_FLASH);
        if (opacity > 0.0)
        {
            final Image white = game.getAssets().getWhite();
            game.getCommands()
                .add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                .scale((float) ((double) Game.WIDTH / white.getWidth()),
                       (float) ((double) Game.HEIGHT / white.getHeight()))
                .alpha((float) opacity)
                .layer(FLASH_LAYER);
        }
    }

    @Override
    public void exit()
    {
        // The game holds nothing of its own: the images and the map belong to the game.
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the rules of the game, for the tests.
     *
     * @return The stage.
     */
    Stage getStage()
    {
        return stage;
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
