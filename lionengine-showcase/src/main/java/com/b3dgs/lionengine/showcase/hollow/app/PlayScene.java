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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.camera.CameraZoom;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Orders;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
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
 * weather, and falls silent with it, even in the middle of its sound, and when the hunt is left.
 * </p>
 *
 * <p>
 * The zoom in and the zoom out of the {@link Controls} zoom the camera by steps of {@value #ZOOM_STEP} from
 * {@value #ZOOM_MIN} to about 2, only while the hunt runs, not paused, its inventory screen closed; each hunt
 * starts at zoom 1. The world is drawn zoomed, the display and the screens over it at their own size (ADR-0352).
 * Played by touch, two fingers that touched down off the buttons pinch under the same conditions: the zoom follows
 * the scale of the pinch at each step, in the same range, pivoting on the center of the view as the steps do
 * (ADR-0353).
 * </p>
 */
final class PlayScene implements Scene
{
    /** Factor of a zoom in, divisor of a zoom out, for each press or notch of the wheel (ADR-0352). */
    static final double ZOOM_STEP = 1.25;
    /** Lowest zoom, the widest view: one step out of zoom 1, 25 meters across. */
    static final double ZOOM_MIN = 1.0 / ZOOM_STEP;
    /** Highest zoom, the closest view: three steps in from zoom 1, about 2, 10.24 meters across. */
    static final double ZOOM_MAX = ZOOM_STEP * ZOOM_STEP * ZOOM_STEP;
    /** Time the camera takes to reach the zoom asked, in seconds. */
    static final double ZOOM_TIME = 0.15;
    /** Color of the flash of a blow taken. */
    private static final int RED = 0xB01818;
    /** Color of the flash of a burn. */
    private static final int ORANGE = 0xE07020;
    /** Amplitude of the shake of the camera when the soldier is struck, in meters. */
    private static final double SHAKE_AMPLITUDE = 0.18;
    /** Frequency of the shake, in hertz. */
    private static final double SHAKE_FREQUENCY = 28.0;
    /** Duration of the shake. */
    private static final double SHAKE_TIME = 0.25;
    /** Opacity of the red flash when the soldier is struck. */
    private static final double FLASH_ALPHA = 0.28;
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
    /** The controls. */
    private final Controls controls;
    /** The sounds. */
    private final GameSounds sounds;
    /** The blood, the smoke, the rain splashes and the dust. */
    private final Particles particles;
    /** The flash of the screen. */
    private final ScreenFlash flash;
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
    /** The night and the weather, drawn. */
    private final Sky sky;
    /** The echoes of the sounds. */
    private final Echo echo;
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
        controls = game.getControls();
        sounds = game.getSounds();
        echo = Echo.create(sounds);
        particles = game.getParticles();
        final Assets assets = game.getAssets();
        flash = assets.getFlash();
        final Level level = assets.getLevel();
        stage = new Stage(level, assets.getWares().getCatalog(), seed);
        view = new View(game);
        sky = new Sky(game, view.getBrush());
        hud = new Hud(game);
        screen = new BagScreen(assets.getWares(), game.getStrings());
        camera.getBounds().set(0.0, 0.0, level.getWidth(), level.getHeight());
        camera.getZoom().setRange(ZOOM_MIN, ZOOM_MAX);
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
        particles.reset();
        camera.getBounds().set(0.0, 0.0, level.getWidth(), level.getHeight());
        weather.reset(seed + hunts, settings.isWeather());
        ambience = 0;
        screen.bind(stage);
        controls.getTouch().translate(game.getStrings());
        controls.getTouch().setPlaying(true);
        paused = false;
        flash.clear();
        final Realm realm = stage.getRealm();
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(realm);
        follow.start(realm.getSoldier());
        camera.getZoom().set(CameraZoom.DEFAULT_VALUE);
        camera.snap();
        particles.getRain().reset(seed + hunts);
    }

    @Override
    public void update(double stepSeconds)
    {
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
            play(stepSeconds);
            react();
        }
        camera.update(stepSeconds);
        particles.getRain().update(weather, camera, paused ? 0.0 : stepSeconds);
        letPinch();
    }

    /**
     * Lets two fingers pinch at the next step only while the hunt runs: not paused, not over, the backpack closed.
     */
    private void letPinch()
    {
        controls.getTouch().setPinchable(!paused && !stage.isOver() && !screen.isOpen());
    }

    /**
     * Gives the orders of the step to the soldier and runs the rules.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void play(double stepSeconds)
    {
        final double worldX = toWorldX(controls.getPointerX());
        final double worldY = toWorldY(controls.getPointerY());
        if (stage.isOver())
        {
            screen.close();
        }
        else if (!screen.isOpen())
        {
            zoom(controls.getZoom());
            pinch(controls.getPinchScale());
        }
        final boolean taken = screen.update(controls, worldX, worldY, stepSeconds);
        final Orders orders = stage.getOrders();
        orders.move(controls.getMoveX(), controls.getMoveY(), controls.isRun());
        if (controls.isTouch())
        {
            final TouchAim target = controls.getTouch().getTarget();
            target.walk(controls.getMoveX(), controls.getMoveY());
            target.update(stage.getRealm(), controls, worldX, worldY);
            orders.aim(controls.isSwing(!taken), target.getX(), target.getY());
            controls.getTouch().setHolding(screen.getUi().getHeld() != null);
        }
        else
        {
            orders.aim(controls.isSwing(!taken), worldX, worldY - Battle.CHEST);
        }
        orders.guard(controls.isGuard(!taken));
        stage.update(stepSeconds);
        ambience |= weather.update(stepSeconds);
        hearAmbience(true);
        final Realm realm = stage.getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        echo.update(stage.getLevel().getShelter(soldier.getX(), soldier.getY()), stepSeconds);
        particles.update(stage, weather.getRain(), camera.getX(), camera.getY(), stepSeconds);
    }

    /**
     * Zooms the camera in or out by one step from the zoom it goes to, eased over {@value #ZOOM_TIME} seconds
     * and clamped by its zoom range, pivoting on the center of the view (ADR-0352).
     *
     * @param direction {@code 1} to zoom in, {@code -1} to zoom out, {@code 0} for none.
     */
    private void zoom(int direction)
    {
        if (direction > 0)
        {
            camera.getZoom().animate(camera.getZoom().getTarget() * ZOOM_STEP, ZOOM_TIME);
        }
        else if (direction < 0)
        {
            camera.getZoom().animate(camera.getZoom().getTarget() / ZOOM_STEP, ZOOM_TIME);
        }
    }

    /**
     * Zooms the camera at once by the scale of a pinch, clamped by its zoom range, pivoting on the center of the view
     * (ADR-0353).
     *
     * @param scale The scale of the pinch of the step, {@code 1} for none.
     */
    private void pinch(double scale)
    {
        if (Double.compare(scale, 1.0) != 0)
        {
            camera.getZoom().set(camera.getZoom().getValue() * scale);
        }
    }

    /**
     * Returns the world coordinate of a horizontal pixel of the frame, at the zoom of the step: the pointer aims there.
     *
     * @param x The pixel, in the logical frame.
     * @return The coordinate, in meters.
     */
    double toWorldX(double x)
    {
        return camera.getX() + (x - Game.WIDTH / 2.0) / camera.getPixelsPerMeter();
    }

    /**
     * Returns the world coordinate of a vertical pixel of the frame, at the zoom of the step.
     *
     * @param y The pixel, in the logical frame, Y down.
     * @return The coordinate, in meters, Y up.
     */
    double toWorldY(double y)
    {
        return camera.getY() - (y - Game.HEIGHT / 2.0) / camera.getPixelsPerMeter();
    }

    /**
     * Plays the sounds of what happened and shakes the screen when the soldier is struck.
     */
    private void react()
    {
        final int events = stage.takeEvents() | screen.takeEvents();
        sounds.play(events & ~Events.AMBIENCE);
        ambience |= events & Events.AMBIENCE;
        boolean heard = false;
        for (int i = 0; i < AMBIENT.length && !heard; i++)
        {
            heard = (ambience & AMBIENT[i]) != 0;
            if (heard)
            {
                sounds.play(AMBIENT[i]);
                ambience &= ~AMBIENT[i];
            }
        }
        if ((events & Events.HURT) != 0)
        {
            camera.getShake().start(SHAKE_AMPLITUDE, SHAKE_FREQUENCY, SHAKE_TIME);
            flash.flash(RED, SHAKE_TIME, FLASH_ALPHA);
        }
        else if ((events & Events.BURN) != 0)
        {
            flash.flash(ORANGE, SHAKE_TIME, FLASH_ALPHA);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        view.render(stage, camera, paused ? 1.0 : alpha);
        sky.render(stage, weather);
        hud.render(stage, paused);
        screen.render(game.getCommands());
        controls.getTouch()
            .render(game,
                    game.getAssets().getWhite(),
                    screen.getUi().isInspect(),
                    screen.isSplit());
        flash.update(unscaledDeltaSeconds);
        flash.render(game.getCommands(), Game.WIDTH, Game.HEIGHT, FLASH_LAYER);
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
        sounds.setGain(Events.RAIN, heard ? weather.getRainVolume() : 0.0);
        sounds.setGain(Events.FIRE, heard && stage.isFireNear() ? 1.0 : 0.0);
        final double whole = heard ? 1.0 : 0.0;
        sounds.setGain(Events.WIND, whole);
        sounds.setGain(Events.THUNDER, whole);
    }

    @Override
    public void exit()
    {
        controls.getTouch().setPinchable(false);
        controls.getTouch().setPlaying(false);
        hearAmbience(false);
        echo.stop();
        screen.close();
        screen.takeEvents();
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
     * Returns the view of the hollow.
     *
     * @return The view, with the brush of the last frame drawn.
     */
    View getView()
    {
        return view;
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
