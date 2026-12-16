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
import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ScreenFlash;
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
 * the level cleared. In a development build with the in-game editor, the editor ({@link Editing}) runs before each
 * step and may pause the world.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Width of the view, in meters. */
    static final double VIEW_WIDTH = 20.0;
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
    private static final double LOOK_AHEAD = 1.0;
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
    /** Drawing of the stage. */
    private final View view;
    /** Display. */
    private final Hud hud;
    /** Height of the level, in lines of pixels. */
    private final int levelLines;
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
        hud = new Hud(game);
        camera.setBounds(0.0, 0.0, assets.getLevel().getWidth(), assets.getLevel().getHeight());
        levelLines = assets.getLevel().getHeight() * Assets.CELL;
        final CameraFollow follow = camera.getFollow();
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
    }

    @Override
    public void enter()
    {
        game.getMyMeadow().prepare(game.getAssets().getLevel());
        stage.start(game.getSettings().getLives(), game.getSettings().getHealth());
        paused = false;
        // The mouse edits the level in a development build: the cursor stays shown there.
        game.setCursorVisible(game.getSceneEditing() != null);
        game.getControls().translate(game.getStrings());
        game.getAssets().getFlash().clear();
        game.getParticles().reset();
        follow();
        final Editing editing = game.getSceneEditing();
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
            followWater();
            stage.update(controls.getMove(), controls.isJump(), stepSeconds);
            game.getParticles().update(stage, stepSeconds);
            react(stepSeconds);
        }
        camera.update(stepSeconds);
    }

    /**
     * Gives the stage and the dust the height of the surface of the water at rest, from the water file.
     */
    private void followWater()
    {
        final double height = game.getRaster().getWaterHeight();
        stage.setWaterHeight(height);
        game.getParticles().getDust().setWaterHeight(height);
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
            game.getRumbles().stop();
        }
    }

    /**
     * Lets the in-game editor of a development build, if any, take the back key to close its interface.
     *
     * @return {@code true} if the editor took the key, so that the scene stays.
     */
    private boolean closeEditor()
    {
        final Editing editing = game.getSceneEditing();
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
        final Editing editing = game.getSceneEditing();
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
            camera.shake(Tuning.SHAKE_AMPLITUDE, Tuning.SHAKE_FREQUENCY, Tuning.SHAKE_TIME);
            flash.start(WHITE, Tuning.SHAKE_TIME, Tuning.FLASH_ALPHA, 0.0, FlashCurve.LINEAR);
        }
        if ((events & Stage.EVENT_DIE) != 0)
        {
            camera.getFollow().stop();
            game.getRumbles().rumble(DIE_LOW, DIE_HIGH, DIE_SECONDS);
        }
        else if ((events & Stage.EVENT_HURT) != 0)
        {
            game.getRumbles().rumble(HURT_LOW, HURT_HIGH, HURT_SECONDS);
        }
        if ((events & Stage.EVENT_OVER) != 0)
        {
            flash.start(WHITE, Tuning.GAME_OVER_FLASH, 1.0, 0.0, FlashCurve.LINEAR);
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

    /**
     * Returns the look ahead of the camera toward the direction the fox faces.
     *
     * @return The look ahead, in meters.
     */
    static double getLookAhead()
    {
        return LOOK_AHEAD;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render(camera.getPixelX(alpha));
        final Raster raster = game.getRaster();
        raster.resolve(levelLines - camera.getPixelY(alpha) - Game.HEIGHT, backdrop.getTime());
        view.render(stage, camera, alpha);
        raster.renderWater(game.getCommands(), game.getAssets().getWhite());
        hud.render(stage, paused);
        if (!game.getControls().isGamepadConnected())
        {
            final Image white = game.getAssets().getWhite();
            game.getControls().getTouch().render(game.getCommands(), white, game.getText(), TOUCH_LAYER);
        }
        game.getAssets().getFlash().update(unscaledDeltaSeconds);
        game.getAssets().getFlash().render(game.getCommands(), Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
        final Probe probe = game.getProbe();
        if (probe != null)
        {
            probe.render(stage.getActors(), camera, alpha, unscaledDeltaSeconds);
        }
        final Editing editing = game.getSceneEditing();
        if (editing != null)
        {
            editing.render(camera, alpha);
        }
    }

    @Override
    public void exit()
    {
        game.setCursorVisible(true);
        game.getRumbles().stop();
        final Editing editing = game.getSceneEditing();
        if (editing != null)
        {
            editing.exit();
        }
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
