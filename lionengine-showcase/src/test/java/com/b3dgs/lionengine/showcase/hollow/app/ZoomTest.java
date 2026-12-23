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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.CameraZoom;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the zoom of the camera of Grim Hollow (ADR-0352): the steps asked by the keys and the wheel and
 * their clamp, only while the hunt runs; the world drawn under the zoom and the display at its own size, the tiles
 * covering the frame; the pointer aiming at what is under it at every zoom; the zoom slots of the keys page taking a
 * notch of the wheel; the names of the new codes.
 */
final class ZoomTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Frames an animated zoom needs to end, with a margin. */
    private static final int SETTLE = (int) (PlayScene.ZOOM_TIME * SECOND) + 3;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Largest gap between a point of the world and the point the pointer shows over it, in meters: four map pixels. */
    private static final double AIM = 4.0 / 32.0;
    /** Rank of the option of the keys on the options page, without the CRT. */
    private static final int KEYS_ROW = 7;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    ZoomTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a key.
     *
     * @param code The key.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Turns the wheel by a notch: a press and a release seen by the same step, as the adapters post it.
     *
     * @param code {@link PointerButton#WHEEL_UP} or {@link PointerButton#WHEEL_DOWN}.
     */
    private void notch(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        input.release(code);
        frames(1);
    }

    /**
     * Starts a hunt in the hollow of the game, waits for the end of the ready pause and removes the monsters but the
     * first one, which is put far away.
     *
     * @return The scene of the hunt.
     */
    private PlayScene play()
    {
        tap(Key.ENTER);
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        final Realm realm = scene.getStage().getRealm();
        final Query query = realm.getMonsterQuery();
        for (int i = query.getCount() - 1; i > 0; i--)
        {
            realm.remove(query.getId(i));
        }
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        return scene;
    }

    /**
     * Puts a fighter somewhere, still.
     *
     * @param position The position of the fighter.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private static void place(Transformable position, double x, double y)
    {
        position.setPosition(x, y);
        position.setPreviousPosition(x, y);
    }

    /**
     * Asks a zoom and lets the camera reach it.
     *
     * @param scene The scene of the hunt.
     * @param code The key or the notch.
     * @return The zoom reached.
     */
    private double zoom(PlayScene scene, int code)
    {
        if (code == PointerButton.WHEEL_UP || code == PointerButton.WHEEL_DOWN)
        {
            notch(code);
        }
        else
        {
            tap(code);
        }
        frames(SETTLE);
        return scene.getCamera().getZoom().getValue();
    }

    /**
     * Each press of {@code +} or of the add key of the keypad, and each notch of the wheel turned up, multiplies the
     * zoom by 1.25 up to the highest zoom, eased; {@code -}, the subtract key and the wheel turned down divide it down
     * to the lowest; the zoom of the start comes back exactly.
     */
    @Test
    void testSteps()
    {
        final PlayScene scene = play();
        final Camera camera = scene.getCamera();
        assertEquals(CameraZoom.DEFAULT_VALUE, camera.getZoom().getValue());
        assertEquals(PlayScene.ZOOM_MIN, camera.getZoom().getMin());
        assertEquals(PlayScene.ZOOM_MAX, camera.getZoom().getMax());

        game.getInput().press(Key.EQUAL);
        frames(2);
        assertTrue(camera.getZoom().isRunning());
        assertTrue(camera.getZoom().getValue() > 1.0 && camera.getZoom().getValue() < PlayScene.ZOOM_STEP);
        game.getInput().release(Key.EQUAL);
        frames(SETTLE);
        assertEquals(PlayScene.ZOOM_STEP, camera.getZoom().getValue());

        assertEquals(PlayScene.ZOOM_STEP * PlayScene.ZOOM_STEP, zoom(scene, PointerButton.WHEEL_UP));
        assertEquals(PlayScene.ZOOM_MAX, zoom(scene, Key.NUMPAD_ADD));
        assertEquals(PlayScene.ZOOM_MAX, zoom(scene, Key.EQUAL));
        assertEquals(PlayScene.ZOOM_STEP * PlayScene.ZOOM_STEP, zoom(scene, Key.MINUS));
        assertEquals(PlayScene.ZOOM_STEP, zoom(scene, PointerButton.WHEEL_DOWN));
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, Key.NUMPAD_SUBTRACT));
        assertEquals(PlayScene.ZOOM_MIN, zoom(scene, Key.MINUS));
        assertEquals(PlayScene.ZOOM_MIN, zoom(scene, PointerButton.WHEEL_DOWN));
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, PointerButton.WHEEL_UP));
    }

    /**
     * The zoom is asked only while the hunt runs: not over the open backpack nor in the pause; each hunt starts at
     * zoom 1.
     */
    @Test
    void testOnlyWhilePlaying()
    {
        final PlayScene scene = play();
        final Camera camera = scene.getCamera();

        tap(Key.I);
        assertTrue(scene.getScreen().isOpen());
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, Key.EQUAL));
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, PointerButton.WHEEL_UP));
        tap(Key.I);

        tap(Key.P);
        assertTrue(scene.isPaused());
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, Key.EQUAL));
        tap(Key.P);

        assertEquals(PlayScene.ZOOM_STEP, zoom(scene, Key.EQUAL));
        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertEquals(CameraZoom.DEFAULT_VALUE, camera.getZoom().getValue());
    }

    /**
     * The world, from the ground to the effects, is drawn under the zoom of the camera, and the weather, the display
     * and the cursor at their own size; at zoom 1 nothing is zoomed.
     */
    @Test
    void testWorldOnly()
    {
        final PlayScene scene = play();
        assertWorld(Viewport.NO_ZOOM);

        final double zoom = zoom(scene, Key.EQUAL);
        assertWorld((float) zoom);
        assertEquals(zoom, scene.getView().getBrush().getZoom());
    }

    /**
     * Checks the zoom of the entries of the last frame: those of the layers of the world carry a zoom, the others none.
     *
     * @param zoom The zoom of the world.
     */
    private void assertWorld(float zoom)
    {
        int world = 0;
        int screen = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() <= View.EFFECT_LAYER)
            {
                assertEquals(zoom, command.getViewport().zoom());
                world++;
            }
            else
            {
                assertEquals(Viewport.NO_ZOOM, command.getViewport().zoom());
                screen++;
            }
        }
        assertTrue(world > 0);
        assertTrue(screen > 0);
    }

    /**
     * At the lowest zoom the tiles of the ground cover the whole frame, and the camera keeps the view inside the
     * hollow in its corners.
     */
    @Test
    void testWidestView()
    {
        final PlayScene scene = play();
        assertEquals(PlayScene.ZOOM_MIN, zoom(scene, Key.MINUS));
        final Realm realm = scene.getStage().getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        final Level level = scene.getStage().getLevel();
        final Camera camera = scene.getCamera();

        place(soldier, 0.5, 0.5);
        camera.snap();
        frames(2);
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        assertTrue(view.getLeft() >= -1.0e-9, () -> "Left: " + view.getLeft());
        assertTrue(view.getBottom() >= -1.0e-9, () -> "Bottom: " + view.getBottom());
        assertCovered();

        place(soldier, level.getWidth() - 0.5, level.getHeight() - 0.5);
        camera.snap();
        frames(2);
        view.sample(camera, 1.0);
        final double right = view.getLeft() + view.getWidth();
        final double top = view.getBottom() + view.getHeight();
        assertTrue(right <= level.getWidth() + 1.0e-9, () -> "Right: " + right);
        assertTrue(top <= level.getHeight() + 1.0e-9, () -> "Top: " + top);
        assertCovered();
    }

    /**
     * Checks that the tiles of the ground of the last frame cover the frame once zoomed.
     */
    private void assertCovered()
    {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        float zoom = 0.0F;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == View.GROUND_LAYER)
            {
                zoom = command.getViewport().zoom();
                left = Math.min(left, command.getX());
                top = Math.min(top, command.getY());
                right = Math.max(right, command.getX() + command.getSourceWidth() * Math.abs(command.getScaleX()));
                bottom = Math.max(bottom, command.getY() + command.getSourceHeight() * Math.abs(command.getScaleY()));
            }
        }
        assertEquals((float) PlayScene.ZOOM_MIN, zoom);
        assertTrue(left <= 0.0F && top <= 0.0F, left + " " + top);
        assertTrue(right * zoom >= Game.WIDTH && bottom * zoom >= Game.HEIGHT, right + " " + bottom);
    }

    /**
     * At the highest and at the lowest zoom, the point of the world the pointer aims at is the one drawn under it, and
     * the sight shows over a monster drawn under the pointer only.
     */
    @Test
    void testPointer()
    {
        final PlayScene scene = play();
        assertEquals(PlayScene.ZOOM_STEP, zoom(scene, Key.EQUAL));
        zoom(scene, Key.EQUAL);
        assertEquals(PlayScene.ZOOM_MAX, zoom(scene, Key.EQUAL));
        assertAim(scene);

        zoom(scene, Key.MINUS);
        zoom(scene, Key.MINUS);
        zoom(scene, Key.MINUS);
        assertEquals(PlayScene.ZOOM_MIN, zoom(scene, Key.MINUS));
        assertAim(scene);
    }

    /**
     * Pauses the hunt, puts the monster beside the soldier, and checks the aim over it.
     *
     * @param scene The scene of the hunt.
     */
    private void assertAim(PlayScene scene)
    {
        final Realm realm = scene.getStage().getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        final Transformable monster = realm.getPosition(realm.getMonsterQuery().getId(0));
        tap(Key.P);
        final double x = soldier.getX() + 2.0;
        final double y = soldier.getY();
        place(monster, x, y);
        frames(1);

        final Brush brush = scene.getView().getBrush();
        final double frameX = brush.screenX(x) * brush.getZoom();
        final double frameY = brush.screenY(y + 0.5) * brush.getZoom();
        assertEquals(x, brush.toWorldX(frameX), AIM);
        assertEquals(y + 0.5, brush.toWorldY(frameY), AIM);
        assertEquals(x, scene.toWorldX(frameX), AIM);
        assertEquals(y + 0.5, scene.toWorldY(frameY), AIM);
        assertTrue(scene.getView().isMonsterAt(scene.getStage(), frameX, frameY));
        final double away = 2.0 * brush.getScale() * brush.getZoom();
        assertFalse(scene.getView().isMonsterAt(scene.getStage(), frameX + away, frameY));
        tap(Key.P);
    }

    /**
     * The zoom slots of the keys page show {@code +} and {@code -} and take a notch of the wheel, which then zooms; the
     * other slots ignore the wheel.
     */
    @Test
    void testKeysPage()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        tap(Key.DOWN);
        tap(Key.ENTER);
        for (int i = 0; i < KEYS_ROW; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals("KEYS", menu.getChosen());
        tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, menu.getPage());
        assertEquals("+", menu.getValue(Settings.ZOOM_IN));
        assertEquals("-", menu.getValue(Settings.ZOOM_OUT));
        assertEquals("ZOOM OUT", menu.getLabel(Settings.ZOOM_OUT));

        for (int i = 0; i < Settings.SWING; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals("SWING", menu.getChosen());
        tap(Key.ENTER);
        notch(PointerButton.WHEEL_UP);
        assertTrue(game.getControls().getInput().isCapturing());
        tap(Key.ESCAPE);
        assertEquals(Key.SPACE, game.getSettings().getKeys().get(Settings.SWING));

        tap(Key.DOWN);
        tap(Key.DOWN);
        assertEquals("ZOOM IN", menu.getChosen());
        tap(Key.ENTER);
        notch(PointerButton.WHEEL_DOWN);
        assertFalse(game.getControls().getInput().isCapturing());
        assertEquals(PointerButton.WHEEL_DOWN, game.getSettings().getKeys().get(Settings.ZOOM_IN));
        assertEquals("WHEEL DOWN", menu.getValue(Settings.ZOOM_IN));

        tap(Key.ESCAPE);
        tap(Key.ESCAPE);
        tap(Key.UP);
        final PlayScene scene = play();
        assertEquals(PlayScene.ZOOM_STEP, zoom(scene, PointerButton.WHEEL_DOWN));
        assertEquals(PlayScene.ZOOM_STEP, zoom(scene, Key.EQUAL));
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom(scene, Key.MINUS));
    }

    /**
     * The new codes have names in the font: {@code +} and {@code -} by their character, the wheel in words.
     */
    @Test
    void testKeyNames()
    {
        assertEquals("+", KeySlots.label(Key.EQUAL));
        assertEquals("-", KeySlots.label(Key.MINUS));
        assertEquals("NUMPAD +", KeySlots.label(Key.NUMPAD_ADD));
        assertEquals("NUMPAD -", KeySlots.label(Key.NUMPAD_SUBTRACT));
        assertEquals("WHEEL UP", KeySlots.label(PointerButton.WHEEL_UP));
        assertEquals("WHEEL DOWN", KeySlots.label(PointerButton.WHEEL_DOWN));
        assertEquals("SHIFT LEFT", KeySlots.label(Key.SHIFT_LEFT));
        for (final int code : new int[]
        {
            Key.EQUAL, Key.MINUS, Key.NUMPAD_ADD, Key.NUMPAD_SUBTRACT, PointerButton.WHEEL_UP, PointerButton.WHEEL_DOWN
        })
        {
            final String label = KeySlots.label(code);
            for (int i = 0; i < label.length(); i++)
            {
                assertTrue(GameText.CHARACTERS.indexOf(label.charAt(i)) >= 0, label);
            }
        }
        assertTrue(KeySlots.isWheel(PointerButton.WHEEL_UP));
        assertFalse(KeySlots.isWheel(PointerButton.LEFT));
    }
}
