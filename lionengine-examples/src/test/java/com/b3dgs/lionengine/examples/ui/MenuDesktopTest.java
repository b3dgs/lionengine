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
package com.b3dgs.lionengine.examples.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * Test {@link MenuDesktop}: the demonstrator played headless with scripted keys and mouse presses sent to the
 * listeners of a canvas, as the AWT event thread would, and the desktop window run once with a capture of its frame
 * (platform test) (REQ-UI-001 to REQ-UI-006, REQ-DOC-001, ADR-0222).
 *
 * <p>
 * The title page is a column at {@code x = 70}, 180 pixels wide, from {@code y = 50}, rows of 16 pixels 2 pixels
 * apart: the heading, then play at {@code y = 68}, load at {@code 86}, options at {@code 104} and quit at {@code 122};
 * the buttons of the pause dialog are at {@code y = 74} and {@code 94}, from {@code x = 110}, 100 pixels wide.
 * </p>
 */
final class MenuDesktopTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Longest wait of the window test, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Time the button stays pressed, then released, in the window test, in nanoseconds. */
    private static final long CLICK_NANOS = TimeUnit.MILLISECONDS.toNanos(150L);
    /** Vertical center of the options button. */
    private static final int OPTIONS_Y = 112;
    /** Wait for the events of the window shown, before the keys of the window test, in nanoseconds. */
    private static final long SETTLE_NANOS = TimeUnit.MILLISECONDS.toNanos(500L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /** Horizontal center of the title buttons. */
    private static final int CENTER = 160;
    /** Vertical center of the play button. */
    private static final int PLAY_Y = 76;
    /** Vertical center of the load button. */
    private static final int LOAD_Y = 94;
    /** Vertical center of the quit button. */
    private static final int QUIT_Y = 130;
    /** Vertical center of the title menu button of the dialog. */
    private static final int TITLE_MENU_Y = 102;
    /** Edge color of the focused frame, opaque. */
    private static final int FOCUSED_EDGE = 0xFFF4CC54;

    /**
     * Creates a headless platform of the frame of the scene, presented at the scale 1.
     *
     * @param log The log.
     * @return The platform.
     */
    private static HeadlessPlatform platform(Log log)
    {
        return new HeadlessPlatform(MenuDemoScene.WIDTH,
                                    MenuDemoScene.HEIGHT,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       null,
                                                       ScalingPolicy.FIT,
                                                       Collections.emptyList()),
                                    log.getSink());
    }

    /**
     * Counts the commands of a texture in a frame.
     *
     * @param frame The commands of the frame.
     * @param texture The texture.
     * @return The number of commands drawing that texture.
     */
    private static int count(List<RecordedCommand> frame, int texture)
    {
        int count = 0;
        for (final RecordedCommand command : frame)
        {
            if (command.getTexture() == texture)
            {
                count++;
            }
        }
        return count;
    }

    /** The canvas receiving the events. */
    private final Canvas canvas = new Canvas();
    /** The clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** The game. */
    private MenuDesktop.Game game;

    /**
     * Plays one step of the loop.
     */
    private void step()
    {
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();
    }

    /**
     * Presses a key for one step, then releases it for one step.
     *
     * @param code The AWT key code.
     */
    private void type(int code)
    {
        final KeyListener[] listeners = canvas.getKeyListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0L, 0, code, KeyEvent.CHAR_UNDEFINED));
        }
        step();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED, 0L, 0, code, KeyEvent.CHAR_UNDEFINED));
        }
        step();
    }

    /**
     * Moves the mouse, then plays one step.
     *
     * @param x The horizontal position on the canvas.
     * @param y The vertical position on the canvas.
     */
    private void move(int x, int y)
    {
        canvas.getMouseMotionListeners()[0].mouseMoved(new MouseEvent(canvas,
                                                                      MouseEvent.MOUSE_MOVED,
                                                                      0L,
                                                                      0,
                                                                      x,
                                                                      y,
                                                                      0,
                                                                      false));
        step();
    }

    /**
     * Moves the mouse, presses the left button for one step, then releases it for one step.
     *
     * @param x The horizontal position on the canvas.
     * @param y The vertical position on the canvas.
     */
    private void click(int x, int y)
    {
        move(x, y);
        final MouseListener[] listeners = canvas.getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mousePressed(new MouseEvent(canvas,
                                                     MouseEvent.MOUSE_PRESSED,
                                                     0L,
                                                     0,
                                                     x,
                                                     y,
                                                     1,
                                                     false,
                                                     MouseEvent.BUTTON1));
        }
        step();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mouseReleased(new MouseEvent(canvas,
                                                      MouseEvent.MOUSE_RELEASED,
                                                      0L,
                                                      0,
                                                      x,
                                                      y,
                                                      1,
                                                      false,
                                                      MouseEvent.BUTTON1));
        }
        step();
    }

    /**
     * Returns the id of the focused widget of the top page of a screen.
     *
     * @param screen The screen.
     * @return The id.
     */
    private static String focus(UiScreen screen)
    {
        return screen.getPage().getFocus().getId();
    }

    /**
     * Plays the options page with the keys: the options button opened by enter, the fullscreen toggle flipped, the
     * difficulty and the music volume changed, the disabled key button skipped, escape back to the title page.
     *
     * @param scene The scene, on the title page with play focused.
     */
    private void playOptions(MenuDemoScene scene)
    {
        final UiScreen menus = scene.getMenus();
        final MenuDemoPages pages = scene.getPages();
        type(KeyEvent.VK_DOWN);
        type(KeyEvent.VK_DOWN);
        assertEquals(MenuDemoPages.OPTIONS_ID, focus(menus));
        type(KeyEvent.VK_ENTER);
        assertEquals(MenuDemoPages.FULLSCREEN_ID, focus(menus));
        type(KeyEvent.VK_SPACE);
        assertTrue(pages.getFullscreen().isOn());
        type(KeyEvent.VK_DOWN);
        type(KeyEvent.VK_RIGHT);
        assertEquals(1, pages.getDifficulty().getIndex());
        type(KeyEvent.VK_DOWN);
        type(KeyEvent.VK_LEFT);
        assertEquals(60, pages.getMusic().getValue());
        type(KeyEvent.VK_DOWN);
        type(KeyEvent.VK_DOWN);
        assertEquals("options-return", focus(menus));
        type(KeyEvent.VK_ESCAPE);
        assertEquals(MenuDemoPages.OPTIONS_ID, focus(menus));
    }

    /**
     * Plays the demonstrator headless: the title menu drawn with the frame images, the options page with the keys, the
     * load page opened with the mouse and a save slot chosen with the keys, the pause dialog by escape with its buttons
     * and escape, back to the title menu, then quit, which stops the loop; the scene releases its images when the
     * scenes are cleared.
     */
    @Test
    void testHeadless()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = platform(log);
        platform.setCapability(AwtSurface.class, () -> canvas);
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        game = MenuDesktop.Game.wire(platform, backend, clock, log);
        assertTrue(game.input().isAttached());
        game.wiring().start(game.scene());
        game.wiring().getLoop().iterate();

        final MenuDemoScene scene = game.scene();
        final UiScreen menus = scene.getMenus();
        final Page title = menus.getPage();
        assertEquals(MenuDemoPages.PLAY_ID, focus(menus));
        final List<RecordedCommand> frame = backend.getLastFrame();
        final int backdrop = frame.get(0).getTexture();
        final int framed = frame.get(1).getTexture();
        assertTrue(count(frame, framed) >= 9);

        playOptions(scene);

        click(CENTER, LOAD_Y);
        assertEquals(MenuDemoPages.SLOTS_ID, focus(menus));
        type(KeyEvent.VK_DOWN);
        assertEquals(1, scene.getPages().getSlots().getSelected());
        type(KeyEvent.VK_ENTER);
        assertTrue(scene.isPlaying());
        assertFalse(scene.isPaused());

        move(0, 0);
        type(KeyEvent.VK_ESCAPE);
        assertTrue(scene.isPaused());
        assertEquals(PauseDialog.RESUME, focus(scene.getDialog()));
        type(KeyEvent.VK_DOWN);
        type(KeyEvent.VK_ENTER);
        assertFalse(scene.isPlaying());
        assertSame(title, menus.getPage());

        click(CENTER, PLAY_Y);
        assertTrue(scene.isPlaying());
        type(KeyEvent.VK_ESCAPE);
        assertTrue(scene.isPaused());
        type(KeyEvent.VK_ESCAPE);
        assertTrue(scene.isPlaying());
        assertFalse(scene.isPaused());
        type(KeyEvent.VK_ESCAPE);
        click(CENTER, TITLE_MENU_Y);
        assertFalse(scene.isPlaying());

        click(CENTER, QUIT_Y);
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(backend.isAlive(backdrop));
        assertTrue(backend.isAlive(framed));
        game.wiring().getScenes().clear();
        assertFalse(backend.isAlive(backdrop));
        assertFalse(backend.isAlive(framed));
    }

    /**
     * Without the AWT surface the game cannot be wired.
     */
    @Test
    void testNoSurface()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = platform(log);
        final RecordingBackend backend = new RecordingBackend();

        assertThrows(IllegalArgumentException.class, () -> MenuDesktop.Game.wire(platform, backend, clock, log));
    }

    /**
     * In a real window the menus enter and draw, and a click opens the options page (by the mouse: the pointer of Xvfb
     * rests in the middle of the window, over a button it focuses when the window is shown): a capture of the logical
     * frame shows the gold edge of the focused frame, and is written to {@code target/menu-desktop.png}; closing the
     * window stops the game and releases the images.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT task fails.
     * @throws IOException If the capture cannot be written.
     */
    @Tag("platform")
    @Test
    void testWindow() throws InterruptedException, InvocationTargetException, IOException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final MenuDesktop.Game window = MenuDesktop.create(new Log());
        final Canvas surface = window.platform().getCapability(AwtSurface.class).getCanvas();
        final Thread thread = new Thread(window::run);
        final int[] pixels = new int[MenuDemoScene.WIDTH * MenuDemoScene.HEIGHT];
        final long end = System.nanoTime() + TIMEOUT;
        thread.start();
        try
        {
            while (window.scene().getMenus() == null || !surface.isShowing())
            {
                assertTrue(System.nanoTime() < end, "Window not shown in time");
                LockSupport.parkNanos(RETRY_NANOS);
            }
            LockSupport.parkNanos(SETTLE_NANOS);
            clickOptions(surface);
            LockSupport.parkNanos(SETTLE_NANOS);
            window.capture().request(pixels);
            while (!window.capture().isTaken(pixels))
            {
                assertTrue(System.nanoTime() < end, "Frame not captured in time");
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
        finally
        {
            close(surface);
            thread.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
        }

        assertFalse(thread.isAlive());
        assertEquals(LoopState.STOPPED, window.wiring().getLoop().getState());
        assertNull(window.wiring().getScenes().getActive());
        int gold = 0;
        for (final int pixel : pixels)
        {
            if (pixel == FOCUSED_EDGE)
            {
                gold++;
            }
        }
        assertTrue(gold > 0);
        Files.write(Path.of("target", "menu-desktop.png"),
                    PngWriter.rgba(MenuDemoScene.WIDTH, MenuDemoScene.HEIGHT, pixels).write());
    }

    /**
     * Sends a click on the options button to the listeners of a canvas, as the AWT event thread would, while the game
     * runs on its own thread: the frame is fitted in the canvas, centered.
     *
     * @param surface The canvas.
     */
    private static void clickOptions(Canvas surface)
    {
        final double scale = Math.min(surface.getWidth() / (double) MenuDemoScene.WIDTH,
                                      surface.getHeight() / (double) MenuDemoScene.HEIGHT);
        final int x = (int) Math.round((surface.getWidth() - MenuDemoScene.WIDTH * scale) / 2.0 + CENTER * scale);
        final int y = (int) Math.round((surface.getHeight() - MenuDemoScene.HEIGHT * scale) / 2.0 + OPTIONS_Y * scale);
        surface.getMouseMotionListeners()[0].mouseMoved(new MouseEvent(surface,
                                                                       MouseEvent.MOUSE_MOVED,
                                                                       0L,
                                                                       0,
                                                                       x,
                                                                       y,
                                                                       0,
                                                                       false));
        final MouseListener[] listeners = surface.getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mousePressed(new MouseEvent(surface,
                                                     MouseEvent.MOUSE_PRESSED,
                                                     0L,
                                                     0,
                                                     x,
                                                     y,
                                                     1,
                                                     false,
                                                     MouseEvent.BUTTON1));
        }
        LockSupport.parkNanos(CLICK_NANOS);
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mouseReleased(new MouseEvent(surface,
                                                      MouseEvent.MOUSE_RELEASED,
                                                      0L,
                                                      0,
                                                      x,
                                                      y,
                                                      1,
                                                      false,
                                                      MouseEvent.BUTTON1));
        }
    }

    /**
     * Closes the window of a canvas if it is shown.
     *
     * @param surface The canvas.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the close fails.
     */
    private static void close(Canvas surface) throws InterruptedException, InvocationTargetException
    {
        final AtomicReference<Window> window = new AtomicReference<>();
        EventQueue.invokeAndWait(() ->
        {
            final Container parent = surface.getParent();
            if (parent instanceof final Window opened && opened.isShowing())
            {
                window.set(opened);
            }
        });
        final Window opened = window.get();
        if (opened != null)
        {
            EventQueue.invokeAndWait(() -> opened.dispatchEvent(new WindowEvent(opened, WindowEvent.WINDOW_CLOSING)));
        }
    }
}
