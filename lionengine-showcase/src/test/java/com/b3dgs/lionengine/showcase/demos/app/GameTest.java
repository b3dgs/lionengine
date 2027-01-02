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
package com.b3dgs.lionengine.showcase.demos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the technical demos on a headless platform: the menu, then each demo opened, played and left.
 */
final class GameTest
{
    /** The time of a frame, in nanoseconds. */
    private static final long FRAME = 16_666_667L;

    /** What the program saves and logs. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The time. */
    private final long[] now = new long[1];
    /** What the program draws. */
    private RecordingBackend renderer;
    /** The window. */
    private HeadlessPlatform platform;
    /** What is tested. */
    private Game game;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Starts the program on its menu.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        renderer = new RecordingBackend();
        renderer.keepLastFrames(1);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()));
        game.keepSettings(saves.getStore());
        game.attach(new SilentAudioBackend());
        game.start();
        frames(2);
        game.getStrings().setLanguage(Language.ENGLISH);
    }

    /**
     * Ends the program.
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
     * @param count The number of frames.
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
     * Presses and releases a key or a button.
     *
     * @param code The code.
     */
    private void tap(int code)
    {
        game.getInput().press(code);
        game.getInput().release(code);
        frames(2);
    }

    /**
     * Clicks.
     *
     * @param x The place, in pixels.
     * @param y The place, in pixels.
     */
    private void click(double x, double y)
    {
        game.getInput().setPointer(0, x, y, true);
        tap(PointerButton.LEFT);
    }

    /**
     * Returns the scene shown.
     *
     * @return The scene.
     */
    private Scene getScene()
    {
        return game.getScenes().getActive();
    }

    /**
     * Returns the demo shown.
     *
     * @return The demo.
     */
    private Demo getDemo()
    {
        return ((StageScene) getScene()).getDemo();
    }

    /**
     * Runs the next action on the demo, as a click on its button does, then frames.
     *
     * @param action The action.
     */
    private void act(Action action)
    {
        game.getInbox().post(() -> game.getControls().take(action));
        frames(10);
    }

    /**
     * Test a demo: opened from the menu, played with its two actions, the keys and a finger held, in each language,
     * then left with each of its textures released.
     *
     * @param entry The demo.
     */
    @ParameterizedTest
    @EnumSource(DemoEntry.class)
    void testDemo(DemoEntry entry)
    {
        final Set<Integer> before = new HashSet<>();
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            before.add(Integer.valueOf(command.getTexture()));
        }
        game.getChoice().set(entry);
        tap(Key.ENTER);
        frames(30);
        final Set<Integer> drawn = new HashSet<>();

        assertTrue(renderer.getLastFrame().size() > 2);

        for (int i = 0; i < Language.EVERY_GAME.size(); i++)
        {
            act(DemoControls.FIRST);
            act(DemoControls.SECOND);
            game.getStrings().cycle(1);
            frames(1);
            for (final RecordedCommand command : renderer.getLastFrame())
            {
                drawn.add(Integer.valueOf(command.getTexture()));
            }
        }
        for (final int code : new int[]
        {
            Key.LEFT, Key.UP, Key.RIGHT, Key.DOWN
        })
        {
            game.getInput().press(code);
            frames(20);
            game.getInput().release(code);
        }
        game.getInput().setPointer(0, 200.0, 150.0, true);
        game.getInput().press(PointerButton.LEFT);
        frames(5);
        game.getInput().setPointer(0, 420.0, 250.0, true);
        frames(20);
        game.getInput().release(PointerButton.LEFT);
        frames(1);

        assertSame(entry, game.getChoice().get());

        game.showMenu();
        frames(2);
        drawn.removeAll(before);
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            drawn.remove(Integer.valueOf(command.getTexture()));
        }

        assertEquals(List.of(), drawn.stream().filter(renderer::isAlive).toList());
        assertEquals(List.of(), saves.getMessages());
    }

    /**
     * Test the keys of the menu: the arrows move the choice around, the same row from a family to the next.
     */
    @Test
    void testMenuKeys()
    {
        assertSame(DemoEntry.PARALLAX, game.getChoice().get());

        tap(Key.DOWN);
        tap(Key.RIGHT);

        assertSame(DemoEntry.RELIEF, game.getChoice().get());

        tap(Key.UP);
        tap(Key.UP);

        assertSame(DemoEntry.FILTERS, game.getChoice().get());

        tap(Key.LEFT);
        tap(Key.LEFT);

        assertSame(DemoEntry.NETWORK, game.getChoice().get());
    }

    /**
     * Test the pointer on the menu: a click opens the demo of the cell.
     */
    @Test
    void testMenuClick()
    {
        final Scene menu = getScene();
        click(MenuScene.getCellX(3) + 10.0, MenuScene.getCellY(2) + 10.0);
        frames(1);

        assertNotSame(menu, getScene());
        assertSame(DemoEntry.HEXAGONS, game.getChoice().get());
    }

    /**
     * Test the keys of a demo: the next ones, the texts hidden, then the menu, on the demo left.
     */
    @Test
    void testStageKeys()
    {
        final Scene menu = getScene();
        tap(Key.ENTER);
        frames(1);
        final Demo first = getDemo();
        tap(Key.N);
        frames(1);

        assertNotSame(first, getDemo());
        assertSame(DemoEntry.COPPER, game.getChoice().get());

        tap(Key.P);
        tap(Key.P);

        assertSame(DemoEntry.NETWORK, game.getChoice().get());

        final int shown = renderer.getLastFrame().size();
        tap(Key.H);
        frames(1);

        assertTrue(renderer.getLastFrame().size() < shown);

        tap(Key.ESCAPE);
        frames(1);

        assertSame(menu, getScene());
        assertSame(DemoEntry.NETWORK, game.getChoice().get());
    }

    /**
     * Test the buttons of a demo with a finger: next, menu, and a touch of the picture is not one of them.
     */
    @Test
    void testStageButtons()
    {
        final Scene menu = getScene();
        tap(Key.ENTER);
        frames(1);
        click(300.0, 150.0);

        assertSame(DemoEntry.PARALLAX, game.getChoice().get());

        click(540.0, 10.0);

        assertSame(DemoEntry.COPPER, game.getChoice().get());

        click(600.0, 10.0);
        frames(1);

        assertSame(menu, getScene());
    }

    /**
     * Test a gamepad: its buttons open a demo, change it and leave it.
     */
    @Test
    void testGamepad()
    {
        final FakeDevice pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, false);
        game.attachGamepads(List.<InputDevice>of(pad));
        pad.connect();
        final Scene menu = getScene();
        pad.press(GamepadButton.A);
        frames(1);
        pad.release(GamepadButton.A);
        frames(1);

        assertNotSame(menu, getScene());

        pad.press(GamepadButton.RIGHT_SHOULDER);
        frames(1);
        pad.release(GamepadButton.RIGHT_SHOULDER);
        frames(1);

        assertSame(DemoEntry.COPPER, game.getChoice().get());

        pad.press(GamepadButton.B);
        frames(2);

        assertSame(menu, getScene());
    }

    /**
     * Test what is kept: the demo left is the one chosen at the next start.
     */
    @Test
    void testSaved()
    {
        game.getChoice().set(DemoEntry.FLOCK);
        tap(Key.ENTER);
        game.close();
        start();

        assertSame(DemoEntry.FLOCK, game.getChoice().get());
    }

    /**
     * Test the language: a key of the menu changes its texts.
     */
    @Test
    void testLanguage()
    {
        final String help = game.getStrings().get("menu.help");
        tap(Key.L);

        assertNotEquals(help, game.getStrings().get("menu.help"));
    }

    /**
     * Test the end: the escape key of the menu stops the program.
     */
    @Test
    void testQuit()
    {
        game.getInput().press(Key.ESCAPE);
        frames(1);

        assertThrows(IllegalStateException.class, () -> frames(1));
        assertFalse(saves.getMessages().size() > 0);
    }
}
