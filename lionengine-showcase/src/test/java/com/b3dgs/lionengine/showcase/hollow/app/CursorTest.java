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
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.FakeSystemCursor;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the cursor of the game (ADR-0313): with a system cursor, the game hides it while its window has
 * the focus and draws its own at the pointer, over everything, in the menu, in the hunt and over the inventory screen,
 * the sight over a monster; the system cursor shows again and the game draws none while the window has lost the focus;
 * without a system cursor, or played by touch, no cursor is drawn.
 */
final class CursorTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** A place of the frame, in pixels. */
    private static final double POINT_X = 100.0;
    /** A place of the frame, in pixels. */
    private static final double POINT_Y = 80.0;
    /** Distance of the monster from the soldier, in meters. */
    private static final double APART = 2.0;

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
    CursorTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     *
     * @param system The system cursor of the platform, {@code null} for none.
     * @param touch {@code true} to play by touch.
     */
    private void start(FakeSystemCursor system, boolean touch)
    {
        renderer = new RecordingBackend();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        if (system != null)
        {
            platform.setCapability(SystemCursor.class, system);
        }
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        if (touch)
        {
            game.enableTouch();
        }
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
        }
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
     * Moves the mouse to a place of the frame.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void point(double x, double y)
    {
        game.getInput().setPointer(0, x, y, true);
        frames(1);
    }

    /**
     * Presses and releases a key.
     *
     * @param key The key.
     */
    private void tap(int key)
    {
        game.getInput().press(key);
        frames(1);
        game.getInput().release(key);
        frames(1);
    }

    /**
     * Returns the cursor drawn in the last frame.
     *
     * @return The shape drawn, {@link Cursor#ARROW} or {@link Cursor#AIM}; {@code -1} if none is drawn.
     */
    private int drawn()
    {
        final SpriteSheet sheet = game.getAssets().getCursor();
        int shape = -1;
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Cursor.LAYER)
            {
                count++;
                final boolean aim = command.getSourceX() == sheet.getCellX(Cursor.AIM)
                                    && command.getSourceY() == sheet.getCellY(Cursor.AIM);
                shape = aim ? Cursor.AIM : Cursor.ARROW;
            }
        }
        assertTrue(count <= 1);
        return shape;
    }

    /**
     * Returns the hunt shown.
     *
     * @return The scene.
     */
    private PlayScene scene()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * The system cursor is hidden once the game is created; the menu draws the arrow at the pointer, its tip on the
     * pointer, over everything, and nothing while the pointer is outside; the window losing the focus shows the system
     * cursor and the game draws none, and gaining it back hides it again.
     */
    @Test
    void testMenu()
    {
        final FakeSystemCursor system = new FakeSystemCursor();
        start(system, false);
        assertFalse(system.isVisible());

        point(POINT_X, POINT_Y);
        assertEquals(Cursor.ARROW, drawn());
        final RecordedCommand last = renderer.getLastFrame().get(renderer.getLastFrame().size() - 1);
        assertEquals(Cursor.LAYER, last.getLayer());
        assertEquals(POINT_X - 1.0, last.getX(), 1.0e-6);
        assertEquals(POINT_Y - 1.0, last.getY(), 1.0e-6);

        game.getInput().setPointer(0, POINT_X, POINT_Y, false);
        frames(1);
        assertEquals(-1, drawn());

        point(POINT_X, POINT_Y);
        platform.post(PlatformEvent.Kind.FOCUS_LOST);
        frames(1);
        assertTrue(system.isVisible());
        assertEquals(-1, drawn());

        platform.post(PlatformEvent.Kind.FOCUS_GAINED);
        frames(1);
        assertFalse(system.isVisible());
        assertEquals(Cursor.ARROW, drawn());
    }

    /**
     * In the hunt, the cursor is the arrow over the ground and the sight over a living monster; with the inventory
     * screen open, it is the arrow.
     */
    @Test
    void testHunt()
    {
        start(new FakeSystemCursor(), false);
        tap(Key.ENTER);
        final Realm realm = scene().getStage().getRealm();
        final Level level = scene().getStage().getLevel();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        final Query query = realm.getMonsterQuery();
        assertTrue(query.getCount() > 0);
        final long monster = query.getId(0);
        double x = soldier.getX() + APART;
        if (!level.isFree((int) Math.floor(x), (int) Math.floor(soldier.getY())))
        {
            x = soldier.getX() - APART;
        }
        final Transformable position = realm.getPosition(monster);
        position.setPosition(x, soldier.getY());
        position.setPreviousPosition(x, soldier.getY());
        frames(1);

        point(POINT_X, POINT_Y);
        assertEquals(Cursor.ARROW, drawn());

        final Camera camera = scene().getCamera();
        final double scale = camera.getPixelsPerMeter();
        point(Game.WIDTH / 2.0 + (position.getX() - camera.getX()) * scale,
              Game.HEIGHT / 2.0 - (position.getY() + Tuning.BODY_HEIGHT - camera.getY()) * scale);
        assertEquals(Cursor.AIM, drawn());

        tap(Key.I);
        assertTrue(scene().getScreen().isOpen());
        assertEquals(Cursor.ARROW, drawn());
    }

    /**
     * Without a system cursor, as on Android or the headless platform, the game draws none, in the menu and in the
     * hunt.
     */
    @Test
    void testNoSystemCursor()
    {
        start(null, false);
        point(POINT_X, POINT_Y);
        assertEquals(-1, drawn());

        tap(Key.ENTER);
        point(POINT_X, POINT_Y);
        assertEquals(-1, drawn());
    }

    /**
     * Played by touch, the game draws no cursor even where the platform has a system cursor.
     */
    @Test
    void testTouch()
    {
        start(new FakeSystemCursor(), true);
        point(POINT_X, POINT_Y);
        assertEquals(-1, drawn());
    }
}
