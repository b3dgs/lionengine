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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;

/**
 * A game: reads the keys, runs the {@link Stage} once per update step, plays its sounds, shakes the camera and flashes
 * the screen briefly when the fox is hit and long when the game is over, and draws the meadow through the camera.
 *
 * <p>
 * The camera shows {@value #VIEW_WIDTH} meters across, 32 pixels a meter, stays inside the level and follows the fox,
 * a little ahead of it, with a dead zone in the middle of the screen; it stops following when the fox loses a life.
 * {@code P} pauses and resumes; {@code ESCAPE} goes back to the menu, as does {@code ENTER} once the game is over or
 * the level cleared. In a development build with the in-game editor, the editor ({@link Editing}) runs before each
 * step and may pause the world.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Width of the view, in meters. */
    static final double VIEW_WIDTH = 20.0;
    /** Amplitude of the shake of the camera at a hit, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.25;
    /** Frequency of the shake of the camera at a hit. */
    private static final double SHAKE_FREQUENCY = 22.0;
    /** Seconds of the shake of the camera and of the short flash at a hit. */
    private static final double SHAKE_TIME = 0.3;
    /** Opacity of the short flash at its start. */
    private static final double FLASH_ALPHA = 0.55;
    /** Seconds of the long flash of the game over. */
    private static final double GAME_OVER_FLASH = 2.0;
    /** Color of the flash. */
    private static final int WHITE = 0xFFFFFF;
    /** Heavy motor of the rumble of a hit. */
    private static final double HURT_LOW = 0.7;
    /** Light motor of the rumble of a hit. */
    private static final double HURT_HIGH = 0.3;
    /** Seconds of the rumble of a hit. */
    private static final double HURT_SECONDS = 0.2;
    /** Heavy motor of the rumble of a life lost. */
    private static final double DIE_LOW = 1.0;
    /** Light motor of the rumble of a life lost. */
    private static final double DIE_HIGH = 0.5;
    /** Seconds of the rumble of a life lost. */
    private static final double DIE_SECONDS = 0.5;
    /** Layer of the flash, above everything. */
    private static final int FLASH_LAYER = 13;
    /** Layer of the virtual buttons, above the icons of the display and under its text (ADR-0145). */
    private static final int TOUCH_LAYER = 11;
    /** Look ahead of the camera, in meters. */
    static final double LOOK_AHEAD = 1.0;
    /** Time the look ahead of the camera takes to cover most of a change of direction, in seconds. */
    private static final double LOOK_EASE = 0.5;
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
    /** The reader of the camera, sampled once per frame. */
    private final CameraView cameraView = new CameraView();
    /** Drawing of the stage. */
    private final View view;
    /** The iris between two lives. */
    private final Iris iris;
    /** Display. */
    private final Hud hud;
    /** Height of the level, in lines of pixels. */
    private final int levelLines;
    /** The in-game editor of the run, set when the scene is entered, {@code null} for none. */
    private Editing editing;
    /** {@code true} while paused. */
    private boolean paused;
    /** The objects the camera follows. */
    private Actors followed;
    /** Current look ahead of the camera, in meters, signed by the direction. */
    private double look = LOOK_AHEAD;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        this.game = game;
        final Assets assets = game.getAssets();
        stage = new Stage(assets.getLevel());
        view = new View(game);
        iris = new Iris(assets.getWhite());
        hud = new Hud(game);
        camera.getBounds().set(0.0, 0.0, assets.getLevel().getWidth(), assets.getLevel().getHeight());
        levelLines = assets.getLevel().getHeight() * Assets.CELL;
        final CameraFollow follow = camera.getFollow();
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
    }

    @Override
    public void enter()
    {
        editing = game.getSceneEditing();
        game.getMyMeadow().prepare(game.getAssets().getLevel());
        stage.start(game.getSettings().getLives(), game.getSettings().getHealth());
        paused = false;
        // The mouse edits the level in a development build: the cursor stays shown there.
        game.setCursorVisible(editing != null);
        game.getControls().translate(game.getStrings());
        game.getControls().getTouch().setPlaying(true);
        game.getAssets().getFlash().clear();
        game.getParticles().reset();
        follow();
        if (editing != null)
        {
            editing.enter(stage);
        }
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
        look = LOOK_AHEAD;
        follow.setOffset(look, 0.0);
        camera.snap();
    }

    @Override
    public void update(double stepSeconds)
    {
        final MenuInput input = game.getControls().getInput();
        final StageState state = stage.getState();
        final boolean over = state == StageState.OVER || state == StageState.CLEARED && stage.getClock() <= 0.0;
        if (input.wasPressed(Controls.BACK) && !closeEditor() || over && game.getControls().wasConfirm())
        {
            game.showMenu();
        }
        togglePause(state);
        camera.capture();
        if (!paused && runEditor(stepSeconds))
        {
            final Controls controls = game.getControls();
            stage.setWaterHeight(game.getRaster().getWaterHeight());
            stage.update(controls.getMove(), controls.isJump(), stepSeconds);
            game.getParticles().update(stage, stepSeconds);
            react(stepSeconds);
        }
        camera.update(stepSeconds);
    }

    /**
     * Pauses or resumes the game when the pause key was pressed, while the fox is played.
     *
     * @param state The state of the stage.
     */
    private void togglePause(StageState state)
    {
        if (game.getControls().wasPause() && (state == StageState.PLAYING || state == StageState.READY))
        {
            paused = !paused;
            game.getControls().getPlayer().stopRumble();
        }
    }

    /**
     * Lets the in-game editor of a development build, if any, take the back key to close its interface.
     *
     * @return {@code true} if the editor took the key, so that the scene stays.
     */
    private boolean closeEditor()
    {
        return editing != null && editing.back();
    }

    /**
     * Runs the in-game editor of a development build, if any, before the step.
     *
     * @param stepSeconds The time of the step, in seconds.
     * @return {@code true} if the world steps now, {@code false} while the editor pauses it.
     */
    private boolean runEditor(double stepSeconds)
    {
        return editing == null || editing.update(stage, camera, stepSeconds);
    }

    /**
     * Plays the sounds of the events of the step, shakes and flashes on a hit, and follows the fox of a new life.
     *
     * @param stepSeconds The time of the step, in seconds.
     */
    private void react(double stepSeconds)
    {
        final int events = stage.getEvents();
        game.getSounds().play(events);
        final ScreenFlash flash = game.getAssets().getFlash();
        if ((events & Stage.EVENT_HURT) != 0)
        {
            camera.getShake().start(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_TIME);
            flash.flash(WHITE, SHAKE_TIME, FLASH_ALPHA);
        }
        if ((events & Stage.EVENT_DIE) != 0)
        {
            camera.getFollow().stop();
            game.getControls().getPlayer().rumble(DIE_LOW, DIE_HIGH, DIE_SECONDS);
        }
        else if ((events & Stage.EVENT_HURT) != 0)
        {
            game.getControls().getPlayer().rumble(HURT_LOW, HURT_HIGH, HURT_SECONDS);
        }
        if ((events & Stage.EVENT_OVER) != 0)
        {
            flash.flash(WHITE, GAME_OVER_FLASH, 1.0);
        }
        if (stage.getActors() == followed)
        {
            final int facing = followed.getHeroes().get(followed.getHero()).getFacing();
            look = ease(look, facing * LOOK_AHEAD, stepSeconds);
            camera.getFollow().setOffset(look, 0.0);
        }
        else
        {
            follow();
        }
    }

    /**
     * Eases the look ahead of the camera toward its target, so that a change of direction does not swing the view.
     *
     * @param current The current look ahead, in meters.
     * @param target The look ahead to reach, in meters.
     * @param stepSeconds The time of the step, in seconds, not negative.
     * @return The look ahead after the step, between the current one and the target.
     */
    static double ease(double current, double target, double stepSeconds)
    {
        return current + (target - current) * (1.0 - Math.exp(-stepSeconds / LOOK_EASE));
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        cameraView.sample(camera, alpha);
        backdrop.render(cameraView.getPixelX());
        final Raster raster = game.getRaster();
        raster.resolve(levelLines - cameraView.getPixelY() - Game.HEIGHT, backdrop.getTime());
        view.render(stage, cameraView, alpha);
        raster.renderWater(game.getCommands());
        iris.render(game.getCommands(), stage, cameraView, alpha);
        hud.render(stage, paused, game.getMyMeadow().getLost());
        if (!game.getControls().isGamepadConnected())
        {
            final Image white = game.getAssets().getWhite();
            game.getControls().getTouch().render(game, white, TOUCH_LAYER);
        }
        game.getAssets().getFlash().update(unscaledDeltaSeconds);
        game.getAssets().getFlash().render(game.getCommands(), Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
        final Probe probe = game.getProbe();
        if (probe != null)
        {
            probe.render(stage.getActors(), cameraView, alpha, unscaledDeltaSeconds);
        }
        if (editing != null)
        {
            editing.render(cameraView);
        }
    }

    @Override
    public void exit()
    {
        game.setCursorVisible(true);
        game.getControls().getTouch().setPlaying(false);
        game.getControls().getPlayer().stopRumble();
        if (editing != null)
        {
            editing.exit();
        }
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
