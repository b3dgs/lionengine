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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The hunt: turns the keys and the pointer into the orders of the soldier and the actions of its bag, runs the rules,
 * follows the soldier with the camera, plays the sounds of what happens, shakes and reddens the screen when the
 * soldier is struck, and draws the hollow, the display and the inventory screen.
 *
 * <p>
 * Each hunt takes place where the {@link Settings} say: in the hollow drawn for the game, or in a random one made for
 * that hunt. The weather runs beside the rules; what it tells to hear and the crackle of a fire are the ambience,
 * played one sound a frame beside the sound of the hunt (ADR-0188, ADR-0305). The rain is heard at the volume of the
 * drops drawn, and falls silent with them, even in the middle of its sound, and when the hunt is left.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Color of the flash of a blow taken. */
    private static final int RED = 0xB01818;
    /** Color of the flash of a burn. */
    private static final int ORANGE = 0xE07020;
    /** The events of the ambience, by decreasing priority. */
    private static final int[] AMBIENT =
    {
        Events.THUNDER, Events.FIRE, Events.RAIN, Events.WIND
    };
    /** Layer of the flash, above everything. */
    private static final int FLASH_LAYER = 15;
    /** Width of the area the soldier walks in before the camera follows, as a part of the view. */
    private static final double DEAD_WIDTH = 0.08;
    /** Height of the area the soldier walks in before the camera follows, as a part of the view. */
    private static final double DEAD_HEIGHT = 0.1;
    /** Time constant of the camera, in seconds. */
    private static final double SMOOTHING = 0.12;

    /** The game. */
    private final Game game;
    /** The rules. */
    private final Stage stage;
    /** The camera. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, Tuning.VIEW_WIDTH);
    /** The view of the hollow. */
    private final View view;
    /** The display. */
    private final Hud hud;
    /** The inventory screen. */
    private final BagScreen screen;
    /** The weather. */
    private final Weather weather = new Weather();
    /** The weather, drawn. */
    private final Sky sky;
    /** The seed of the game. */
    private final long seed;
    /** Hunts entered: each one has its own random hollow and its own weather. */
    private int hunts;
    /** The events of the ambience not heard yet. */
    private int ambience;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the first hunt.
     */
    PlayScene(Game game, long seed)
    {
        this.game = game;
        this.seed = seed;
        sky = new Sky(game);
        final Assets assets = game.getAssets();
        final Level level = assets.getLevel();
        stage = new Stage(level, assets.getWares().getCatalog(), game.getItems(), seed);
        view = new View(game);
        hud = new Hud(game);
        screen = new BagScreen(assets.getWares(), game.getStrings());
        camera.setBounds(0.0, 0.0, level.getWidth(), level.getHeight());
        final CameraFollow follow = camera.getFollow();
        follow.setDeadZone(DEAD_WIDTH, DEAD_HEIGHT);
        follow.setTimeConstant(SMOOTHING);
    }

    @Override
    public void enter()
    {
        final Settings settings = game.getSettings();
        final Assets assets = game.getAssets();
        hunts++;
        final Level level = settings.isRandom() ? assets.createWilds(seed + hunts) : assets.getLevel();
        stage.start(level, settings.getFoes(), settings.getLoot());
        game.getParticles().reset();
        camera.setBounds(0.0, 0.0, level.getWidth(), level.getHeight());
        weather.reset(seed + hunts, settings.isWeather());
        ambience = 0;
        screen.bind(stage);
        game.getControls().getTouch().translate(game.getStrings());
        paused = false;
        game.getAssets().getFlash().clear();
        final Realm realm = stage.getRealm();
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(realm);
        follow.start(realm.getSoldier());
        camera.snap();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        final MenuInput input = controls.getInput();
        final boolean waited = stage.isOver() && stage.getPhaseTime() >= Tuning.OVER_TIME;
        final boolean left = input.wasPressed(Controls.BACK) && !screen.close();
        if (left || waited && controls.wasConfirm())
        {
            game.showMenu();
        }
        if (controls.wasPause() && !stage.isOver())
        {
            paused = !paused;
            hearAmbience(!paused);
        }
        camera.capture();
        if (!paused)
        {
            play(controls, stepSeconds);
            react();
        }
        camera.update(stepSeconds);
    }

    /**
     * Gives the orders of the step to the soldier and runs the rules.
     *
     * @param controls The controls.
     * @param stepSeconds The step, in seconds.
     */
    private void play(Controls controls, double stepSeconds)
    {
        final double scale = camera.getPixelsPerMeter();
        final double worldX = camera.getX() + (controls.getPointerX() - Game.WIDTH / 2.0) / scale;
        final double worldY = camera.getY() - (controls.getPointerY() - Game.HEIGHT / 2.0) / scale;
        if (stage.isOver())
        {
            screen.close();
        }
        final boolean taken = screen.update(controls, worldX, worldY, stepSeconds);
        final Orders orders = stage.getOrders();
        orders.move(controls.getMoveX(), controls.getMoveY(), controls.isRun());
        orders.aim(controls.isSwing(!taken), worldX, worldY - Battle.CHEST);
        orders.guard(controls.isGuard(!taken));
        stage.update(stepSeconds);
        game.getParticles().getGore().update(stage.getSplashes(), stepSeconds);
        final Transformable soldier = stage.getRealm().getPosition(stage.getRealm().getSoldier());
        game.getParticles().getDust().update(soldier, stepSeconds);
        game.getParticles().getFumes().update(stage.getRealm().getField(), soldier.getX(), soldier.getY(), stepSeconds);
        ambience |= weather.update(stepSeconds);
        hearAmbience(true);
        game.getParticles().getDrizzle().update(weather.getRain(), camera.getX(), camera.getY(), stepSeconds);
    }

    /**
     * Plays the sounds of what happened and shakes the screen when the soldier is struck.
     */
    private void react()
    {
        final int events = stage.takeEvents() | screen.takeEvents();
        game.getSounds().play(events & ~Events.AMBIENCE);
        ambience |= events & Events.AMBIENCE;
        boolean heard = false;
        for (int i = 0; i < AMBIENT.length && !heard; i++)
        {
            heard = (ambience & AMBIENT[i]) != 0;
            if (heard)
            {
                game.getSounds().play(AMBIENT[i]);
                ambience &= ~AMBIENT[i];
            }
        }
        if ((events & Events.HURT) != 0)
        {
            camera.shake(Tuning.SHAKE_AMPLITUDE, Tuning.SHAKE_FREQUENCY, Tuning.SHAKE_TIME);
            game.getAssets()
                .getFlash()
                .start(RED, Tuning.SHAKE_TIME, Tuning.FLASH_ALPHA, 0.0, FlashCurve.LINEAR);
        }
        else if ((events & Events.BURN) != 0)
        {
            game.getAssets()
                .getFlash()
                .start(ORANGE, Tuning.SHAKE_TIME, Tuning.FLASH_ALPHA, 0.0, FlashCurve.LINEAR);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        view.render(stage, camera, paused ? 1.0 : alpha);
        sky.render(weather, view.getBrush().getPixelX(), view.getBrush().getPixelY());
        hud.render(stage, paused);
        screen.render(game.getCommands());
        game.getControls()
            .getTouch()
            .render(game.getCommands(),
                    game.getAssets().getWhite(),
                    game.getText(),
                    screen.getUi().isInspect(),
                    screen.isSplit());
        final ScreenFlash flash = game.getAssets().getFlash();
        flash.update(unscaledDeltaSeconds);
        flash.render(game.getCommands(), Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
        final Controls controls = game.getControls();
        final boolean world = !paused && !screen.isOpen();
        final boolean aim = world && view.isMonsterAt(stage, controls.getPointerX(), controls.getPointerY());
        game.renderCursor(aim ? Cursor.AIM : Cursor.ARROW);
    }

    /**
     * Lets the ambience be heard as the hunt goes, or silences it at once, the sounds still playing included: the rain
     * at the volume of the weather, the fire only while one is near the soldier, the wind and the thunder whole; all
     * silent while paused and once the hunt is left.
     *
     * @param heard {@code true} while the hunt runs.
     */
    private void hearAmbience(boolean heard)
    {
        final GameSounds sounds = game.getSounds();
        sounds.setGain(Events.RAIN, heard ? weather.getRainVolume() : 0.0);
        sounds.setGain(Events.FIRE, heard && stage.isFireNear() ? 1.0 : 0.0);
        final double whole = heard ? 1.0 : 0.0;
        sounds.setGain(Events.WIND, whole);
        sounds.setGain(Events.THUNDER, whole);
    }

    @Override
    public void exit()
    {
        hearAmbience(false);
        screen.close();
        screen.takeEvents();
    }

    @Override
    public void dispose()
    {
        // Nothing to release: the images and the panels belong to the game.
    }

    /**
     * Returns the rules.
     *
     * @return The rules.
     */
    Stage getStage()
    {
        return stage;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the inventory screen.
     *
     * @return The screen.
     */
    BagScreen getScreen()
    {
        return screen;
    }

    /**
     * Tells whether the hunt is paused.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Returns the weather.
     *
     * @return The weather of the hunt.
     */
    Weather getWeather()
    {
        return weather;
    }
}
