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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Rumbles;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Traffic;

/**
 * A run: reads the input, runs the {@link Race} once per update step, plays its sounds, and draws the backdrop, the
 * road, the particles and the display (ADR-0455).
 *
 * <p>
 * A contact shakes the gamepad or the phone, a checkpoint flashes the screen as the sky of the next stretch takes over,
 * and the goal slows the time of the game down for a moment (the time scale of the loop). {@code P} or {@code START}
 * pauses and resumes; {@code ESCAPE} pauses a run going on, and leaves it once paused or over, so that one key pressed
 * by mistake never loses a run. A paused run is drawn where its last step left it, the music heard through a low-pass
 * filter. {@code ENTER}, a click or a tap resumes a pause and leaves an ended run.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Layer of the flash, above everything. */
    private static final int FLASH_LAYER = 13;
    /** Color of the flash. */
    private static final int WHITE = 0xFFFFFF;
    /** Opacity of the flash of a checkpoint. */
    private static final double CHECK_FLASH = 0.7;
    /** Duration of the flash of a checkpoint, in seconds. */
    private static final double CHECK_TIME = 0.5;
    /** Opacity of the flash of a crash. */
    private static final double CRASH_FLASH = 0.45;
    /** Duration of the flash of a crash, in seconds. */
    private static final double CRASH_TIME = 0.25;
    /** Heavy motor of the rumble of a contact with a vehicle. */
    private static final double BUMP_LOW = 0.6;
    /** Light motor of the rumble of a contact with a vehicle. */
    private static final double BUMP_HIGH = 0.3;
    /** Seconds of the rumble of a contact with a vehicle. */
    private static final double BUMP_SECONDS = 0.15;
    /** Seconds of the rumble of a crash. */
    private static final double CRASH_SECONDS = 0.4;
    /** Light motor of the rumble of the verge. */
    private static final double VERGE_HIGH = 0.25;
    /** Seconds of a rumble of the verge. */
    private static final double VERGE_SECONDS = 0.1;
    /** Speed from which the verge rumbles. */
    private static final double VERGE_SPEED = 8.0;
    /** Time scale of the slow motion of the goal. */
    private static final double GOAL_SLOW = 0.35;
    /** Real time of the slow motion of the goal, in seconds. */
    private static final double GOAL_SLOW_TIME = 1.2;

    /** The game. */
    private final Game game;
    /** Rules of the run. */
    private final Race race = new Race();
    /** What lies behind the road. */
    private final Backdrop backdrop;
    /** Drawing of the road. */
    private final RoadView view;
    /** Display. */
    private final Hud hud;
    /** {@code true} while paused. */
    private boolean paused;
    /** {@code true} if the run ended on a new best score. */
    private boolean newBest;
    /** Real time left of the slow motion, in seconds. */
    private double slow;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        this.game = game;
        backdrop = new Backdrop(game.getAssets());
        view = new RoadView(game.getAssets(), game.getCommands(), race, Traffic.CAPACITY);
        hud = new Hud(game);
    }

    @Override
    public void enter()
    {
        game.setCursorVisible(false);
        race.start(game.getSettings().getDifficulty());
        backdrop.reset();
        hud.reset();
        game.getAssets().getEffects().reset();
        game.getAssets().getFlash().clear();
        paused = false;
        newBest = false;
        slow = 0.0;
        game.getMotor().start();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        final Phase phase = race.getPhase();
        final boolean playing = phase != Phase.OVER && phase != Phase.GOAL;
        final boolean leave = controls.wasBack() && (paused || !playing);
        if (leave || race.isOver() && controls.wasConfirm())
        {
            game.showMenu();
        }
        else if (playing && isPauseAsked(controls))
        {
            paused = !paused;
            game.getMotor().setPaused(paused);
            game.getRumbles().stop();
        }
        if (!paused)
        {
            final boolean gas = controls.isGas();
            race.update(controls.getSteer(), gas, controls.isBrake(), controls.wasTurbo(), stepSeconds);
            backdrop.update(race, stepSeconds);
            game.getAssets().getEffects().update(race, stepSeconds);
            hud.update(race, stepSeconds);
            game.getMotor().update(race, gas, stepSeconds);
            react();
        }
    }

    /**
     * Tells whether the input asks to pause or to resume.
     *
     * @param controls The input.
     * @return {@code true} for the pause key, the back key during a run going on, or a confirmation during a pause.
     */
    private boolean isPauseAsked(Controls controls)
    {
        return controls.wasPause() || controls.wasBack() || paused && controls.wasConfirm();
    }

    /**
     * Plays the sounds of the events of the step, shakes, flashes, and keeps the best score at the end.
     */
    private void react()
    {
        final int events = race.getEvents();
        game.getSounds().play(events);
        final ScreenFlash flash = game.getAssets().getFlash();
        final Rumbles rumbles = game.getRumbles();
        if ((events & Race.EVENT_CRASH) != 0)
        {
            flash.start(WHITE, CRASH_TIME, CRASH_FLASH, 0.0, FlashCurve.LINEAR);
            rumbles.rumble(1.0, BUMP_LOW, CRASH_SECONDS);
        }
        else if ((events & Race.EVENT_BUMP) != 0)
        {
            rumbles.rumble(BUMP_LOW, BUMP_HIGH, BUMP_SECONDS);
        }
        else if (race.isOffRoad() && race.getSpeed() > VERGE_SPEED)
        {
            rumbles.rumble(0.0, VERGE_HIGH, VERGE_SECONDS);
        }
        if ((events & (Race.EVENT_CHECKPOINT | Race.EVENT_GOAL)) != 0)
        {
            flash.start(WHITE, CHECK_TIME, CHECK_FLASH, 0.0, FlashCurve.LINEAR);
        }
        if ((events & (Race.EVENT_GOAL | Race.EVENT_OVER)) != 0)
        {
            end((events & Race.EVENT_GOAL) != 0);
        }
    }

    /**
     * Ends the run: keeps its score if it is the best, and slows the time down at the goal.
     *
     * @param won {@code true} at the goal.
     */
    private void end(boolean won)
    {
        newBest = race.getScore() > game.getBest();
        game.keepBest(race.getScore());
        game.getMotor().stop();
        if (won)
        {
            slow = GOAL_SLOW_TIME;
            game.setTimeScale(GOAL_SLOW);
        }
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
        final double blend = paused ? 1.0 : alpha;
        backdrop.render(game.getCommands(), race.getStage(), blend);
        view.render(blend, true);
        game.getAssets().getEffects().render(game.getCommands(), view.getCarRow(), blend);
        hud.render(race, paused, newBest, unscaledDeltaSeconds);
        game.getControls().renderTouch(game);
        final ScreenFlash flash = game.getAssets().getFlash();
        flash.update(unscaledDeltaSeconds);
        flash.render(game.getCommands(), Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
    }

    @Override
    public void exit()
    {
        game.setCursorVisible(true);
        game.getRumbles().stop();
        game.getMotor().stop();
        slow = 0.0;
        game.setTimeScale(1.0);
    }

    @Override
    public void dispose()
    {
        // Nothing to release: the images belong to the game.
    }

    /**
     * Returns the rules of the run, for the tests.
     *
     * @return The run.
     */
    Race getRace()
    {
        return race;
    }

    /**
     * Returns the display, for the tests.
     *
     * @return The display.
     */
    Hud getHud()
    {
        return hud;
    }

    /**
     * Tells whether the run is paused, for the tests.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Tells whether the run ended on a new best score, for the tests.
     *
     * @return {@code true} after a run that beat the best score.
     */
    boolean isRecord()
    {
        return newBest;
    }

    /**
     * Tells whether the time of the game is slowed down, for the tests.
     *
     * @return {@code true} during the slow motion of the goal.
     */
    boolean isSlow()
    {
        return slow > 0.0;
    }
}
