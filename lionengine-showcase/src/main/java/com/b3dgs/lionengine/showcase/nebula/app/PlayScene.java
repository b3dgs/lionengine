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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.nebula.Phase;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.showcase.nebula.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A flight: reads the input, runs the {@link Stage} once per update step, plays its sounds, and draws the nebula, the
 * flight through the camera and the display.
 *
 * <p>
 * The camera shows the whole world, {@value Tuning#WIDTH} meters across, 32 pixels a meter. A shield lost shakes it,
 * flashes the screen and slows the time of the game down for a moment (the time scale of the loop: fewer update steps
 * for the same real time, the frames keeping their rate) and knocks the view askew until it comes back; the last one
 * slows it more, flashes longer, zooms the camera on the moth and turns it. The nebula and the flight turn with the
 * camera, the display never does. {@code P} or {@code START} pauses and resumes: a paused flight is drawn where its
 * last step left it, without interpolation, since no step follows. {@code ESCAPE} goes back to the menu, as does
 * {@code ENTER}, a click or a tap once the flight is over.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Real time of the slow motion of a hit. */
    static final double HURT_SLOW_TIME = 0.45;
    /** Zoom of the camera on the last hit. */
    static final double OVER_ZOOM = 1.5;

    /** Angle the view is knocked to by a hit, in degrees. */
    static final double KNOCK = 5.0;
    /** Angle the view turns to on the last hit, in degrees. */
    static final double OVER_TURN = -9.0;

    /** Seconds the view takes to come back from a hit, in the slowed time of the game. */
    private static final double KNOCK_TIME = 0.6;
    /** Time scale of the slow motion of a hit. */
    private static final double HURT_SLOW = 0.35;
    /** Time scale of the slow motion of the last hit. */
    private static final double OVER_SLOW = 0.25;
    /** Real time of the slow motion, of the flash and of the zoom of the last hit. */
    private static final double OVER_SLOW_TIME = 1.4;
    /** Amplitude of the shake of a hit, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.3;
    /** Frequency of the shake of a hit, in hertz. */
    private static final double SHAKE_FREQUENCY = 24.0;
    /** Duration of the shake and of the flash of a hit. */
    private static final double SHAKE_TIME = 0.35;
    /** Opacity of the flash of a hit at its start. */
    private static final double FLASH_ALPHA = 0.5;
    /** Color of the flash. */
    private static final int WHITE = 0xFFFFFF;
    /** Heavy motor of the rumble of a shield lost. */
    private static final double HURT_LOW = 0.8;
    /** Light motor of the rumble of a shield lost. */
    private static final double HURT_HIGH = 0.4;
    /** Seconds of the rumble of a shield lost. */
    private static final double HURT_SECONDS = 0.25;
    /** Heavy motor of the rumble of the flight lost. */
    private static final double LOST_LOW = 1.0;
    /** Light motor of the rumble of the flight lost. */
    private static final double LOST_HIGH = 0.6;
    /** Seconds of the rumble of the flight lost. */
    private static final double LOST_SECONDS = 0.6;

    /** The game. */
    private final Game game;
    /** Rules of the flight. */
    private final Stage stage;
    /** Camera over the world. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, Tuning.WIDTH);
    /** The whole frame, turned with the camera. */
    private final Viewport frame = new Viewport(0, 0, Game.WIDTH, Game.HEIGHT);
    /** Drawing of the flight. */
    private final View view;
    /** Display. */
    private final Hud hud;
    /** {@code true} while paused. */
    private boolean paused;
    /** Real time left of the slow motion, in seconds. */
    private double slow;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the waves.
     */
    PlayScene(Game game, long seed)
    {
        this.game = game;
        stage = new Stage(seed);
        view = new View(game);
        hud = new Hud(game);
    }

    @Override
    public void enter()
    {
        game.setCursorVisible(false);
        game.getControls().setCaptured(true);
        stage.start(game.getSettings().getShields());
        view.reset();
        paused = false;
        slow = 0.0;
        game.getAssets().getFlash().clear();
        hud.start();
        camera.getZoom().set(1.0);
        camera.getRotation().set(0.0);
        camera.setPosition(Tuning.WIDTH / 2.0, Tuning.HEIGHT / 2.0);
        camera.capture();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        final MenuInput input = controls.getInput();
        if (input.wasPressed(Controls.BACK) || stage.isOver() && controls.wasConfirm())
        {
            game.showMenu();
        }
        final Phase phase = stage.getPhase();
        if (input.wasPressed(Controls.PAUSE) && (phase == Phase.READY || phase == Phase.FLYING))
        {
            paused = !paused;
            controls.setCaptured(!paused);
            game.getPlayer().stopRumble();
        }
        camera.capture();
        if (paused)
        {
            controls.forgetDrag();
        }
        else
        {
            stage.update(controls.takeMoveX(stepSeconds), controls.takeMoveY(stepSeconds), controls.isFire(),
                         stepSeconds);
            view.update(stage, stepSeconds);
            react();
        }
        camera.update(stepSeconds);
    }

    /**
     * Plays the sounds of the events of the step; shakes, flashes and slows the time down on a shield lost, and zooms
     * on the moth on the last one.
     */
    private void react()
    {
        final int events = stage.getEvents();
        game.getSounds().play(events);
        final ScreenFlash flash = game.getAssets().getFlash();
        if ((events & Stage.EVENT_LOST) != 0)
        {
            final Transformable moth = stage.getSky().getMothPosition();
            camera.getZoom().animate(OVER_ZOOM, OVER_SLOW_TIME, Easing.QUAD_OUT, moth.getX(), moth.getY());
            camera.getRotation().animate(OVER_TURN, OVER_SLOW_TIME, Easing.QUAD_OUT);
            flash.flash(WHITE, OVER_SLOW_TIME, 1.0);
            slowDown(OVER_SLOW, OVER_SLOW_TIME);
            game.getPlayer().rumble(LOST_LOW, LOST_HIGH, LOST_SECONDS);
        }
        else if ((events & Stage.EVENT_HURT) != 0)
        {
            knock();
            flash.flash(WHITE, SHAKE_TIME, FLASH_ALPHA);
            slowDown(HURT_SLOW, HURT_SLOW_TIME);
            game.getPlayer().rumble(HURT_LOW, HURT_HIGH, HURT_SECONDS);
        }
        if ((events & Stage.EVENT_HURT) != 0)
        {
            camera.getShake().start(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_TIME);
        }
        if ((events & (Stage.EVENT_LOST | Stage.EVENT_CROSSED)) != 0)
        {
            game.keepBest(stage.getScore());
        }
    }

    /**
     * Knocks the view to one side, by the half of the sky the moth is in, and lets it come back.
     */
    private void knock()
    {
        final boolean above = stage.getSky().getMothPosition().getY() > Tuning.HEIGHT / 2.0;
        camera.getRotation().set(above ? KNOCK : -KNOCK);
        camera.getRotation().animate(0.0, KNOCK_TIME, Easing.QUAD_OUT);
    }

    /**
     * Slows the time of the game down for a moment.
     *
     * @param scale The time scale.
     * @param seconds The real time it lasts, in seconds.
     */
    private void slowDown(double scale, double seconds)
    {
        slow = seconds;
        game.setTimeScale(scale);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        if (slow > 0.0)
        {
            slow -= unscaledDeltaSeconds;
            if (slow <= 0.0)
            {
                game.setTimeScale(1.0);
            }
        }
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        final double part = paused ? 1.0 : alpha;
        final CameraView shown = view.look(camera, part);
        final CommandBuffer commands = game.getCommands();
        commands.setViewport(frame, shown.getRotation());
        backdrop.render(shown.getMarginX(), shown.getMarginY());
        view.render(stage, part);
        commands.resetViewport();
        hud.update(stage, paused, unscaledDeltaSeconds);
        hud.render(stage);
        if (game.getControls().getTouch().isEnabled())
        {
            game.getControls().getTouch().render(game, game.getAssets().getWhite(), Layers.TEXT - 1);
        }
        final ScreenFlash flash = game.getAssets().getFlash();
        flash.update(unscaledDeltaSeconds);
        flash.render(commands, Game.WIDTH, Game.HEIGHT, Layers.FLASH);
    }

    @Override
    public void exit()
    {
        game.getControls().setCaptured(false);
        game.setCursorVisible(true);
        game.getPlayer().stopRumble();
        slow = 0.0;
        game.setTimeScale(1.0);
    }

    /**
     * Returns the rules of the flight, for the tests.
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
     * Tells whether the flight is paused, for the tests.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Tells whether the time of the game is slowed down, for the tests.
     *
     * @return {@code true} during a slow motion.
     */
    boolean isSlow()
    {
        return slow > 0.0;
    }
}
