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
package com.b3dgs.lionengine.examples.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link InventoryDesktop}: the demonstrator played headless with scripted mouse presses and keys sent to the
 * listeners of a canvas, as the AWT event thread would, and the desktop window run once (platform test)
 * (REQ-INV-013, REQ-INV-014, REQ-INV-015, REQ-DOC-001, ADR-0179).
 *
 * <p>
 * The backpack panel is at {@code (36, 14)}, its grid at {@code (44, 78)}: the center of the cell {@code (c, r)} is
 * at {@code (52 + 16 c, 86 + 16 r)}. The pouch panel is at {@code (220, 14)}, its grid at {@code (224, 18)}.
 * </p>
 */
final class InventoryDesktopTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Longest wait of the window test, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two checks, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /** Size of a cell. */
    private static final int CELL = 16;
    /** Left edge of the backpack grid on the frame. */
    private static final int GRID_LEFT = InventoryScene.BACKPACK_X + 8;
    /** Top edge of the backpack grid on the frame. */
    private static final int GRID_TOP = InventoryScene.BACKPACK_Y + 64;
    /** Center of the button of the heads-up panel. */
    private static final int HUD = InventoryScene.HUD_X + 12;
    /** Tint of the name of a magic item. */
    private static final int MAGIC = 0xFF6969FF;

    /**
     * Returns the horizontal center of a cell of the backpack.
     *
     * @param column The column.
     * @return The position on the canvas.
     */
    private static int cellX(int column)
    {
        return GRID_LEFT + column * CELL + CELL / 2;
    }

    /**
     * Returns the vertical center of a cell of the backpack.
     *
     * @param row The row.
     * @return The position on the canvas.
     */
    private static int cellY(int row)
    {
        return GRID_TOP + row * CELL + CELL / 2;
    }

    /**
     * Creates a headless platform of the frame of the scene, presented at the scale 1.
     *
     * @param log The log.
     * @return The platform.
     */
    private static HeadlessPlatform platform(Log log)
    {
        return new HeadlessPlatform(InventoryScene.WIDTH,
                                    InventoryScene.HEIGHT,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       null,
                                                       ScalingPolicy.FIT,
                                                       Collections.emptyList()),
                                    log.getSink());
    }

    /**
     * Counts the commands of a tint in a frame.
     *
     * @param frame The commands of the frame.
     * @param tint The tint.
     * @return The number of commands with that tint.
     */
    private static int count(List<RecordedCommand> frame, int tint)
    {
        int count = 0;
        for (final RecordedCommand command : frame)
        {
            if (command.getTint() == tint)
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
    private InventoryDesktop.Game game;

    /**
     * Plays one step of the loop.
     */
    private void step()
    {
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();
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
     * Moves the mouse, clicks a button there, then plays one step.
     *
     * @param x The horizontal position on the canvas.
     * @param y The vertical position on the canvas.
     * @param button The AWT button, {@link MouseEvent#BUTTON1} or {@link MouseEvent#BUTTON3}.
     */
    private void click(int x, int y, int button)
    {
        canvas.getMouseMotionListeners()[0].mouseMoved(new MouseEvent(canvas,
                                                                      MouseEvent.MOUSE_MOVED,
                                                                      0L,
                                                                      0,
                                                                      x,
                                                                      y,
                                                                      0,
                                                                      false));
        final MouseListener[] listeners = canvas.getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mousePressed(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0L, 0, x, y, 1, false, button));
            listeners[i].mouseReleased(new MouseEvent(canvas,
                                                      MouseEvent.MOUSE_RELEASED,
                                                      0L,
                                                      0,
                                                      x,
                                                      y,
                                                      1,
                                                      false,
                                                      button));
        }
        step();
    }

    /**
     * Left-clicks, then plays one step.
     *
     * @param x The horizontal position on the canvas.
     * @param y The vertical position on the canvas.
     */
    private void click(int x, int y)
    {
        click(x, y, MouseEvent.BUTTON1);
    }

    /**
     * Types the key {@code I}, then plays one step.
     */
    private void typeI()
    {
        final KeyListener[] listeners = canvas.getKeyListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_I, 'i'));
            listeners[i].keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED, 0L, 0, KeyEvent.VK_I, 'i'));
        }
        step();
    }

    /**
     * Closes and opens the backpack panel by the key {@code I}, then by the heads-up button.
     *
     * @param screen The scene, its backpack panel open.
     */
    private void toggleBackpack(InventoryScene screen)
    {
        typeI();
        assertFalse(screen.isBackpackOpen());
        typeI();
        assertTrue(screen.isBackpackOpen());
        click(HUD, HUD);
        assertFalse(screen.isBackpackOpen());
        click(HUD, HUD);
        assertTrue(screen.isBackpackOpen());
    }

    /**
     * Plays the demonstrator headless: the description of the sword under the pointer, the backpack closed and opened
     * by the key {@code I} and by the heads-up button, the sword thrown away and counted, the pouch opened by a right
     * click and a potion carried from it to the backpack, the sort and close buttons; the scene releases its images
     * when the scenes are cleared.
     */
    @Test
    void testHeadless()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = platform(log);
        platform.setCapability(AwtSurface.class, () -> canvas);
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        game = InventoryDesktop.Game.wire(platform, backend, clock, log);
        assertTrue(game.input().isAttached());
        game.wiring().start(game.screen());
        game.wiring().getLoop().iterate();

        final InventoryScene screen = game.screen();
        final Inventory backpack = screen.getBackpack();
        assertTrue(screen.isBackpackOpen());
        assertNull(screen.getOpenPouch());
        final Item sword = backpack.getItemAt(0, 1);
        assertEquals("short_sword", sword.getDefinition().getId());

        move(cellX(0), cellY(1));
        assertSame(sword, screen.getUi().getTooltipItem());
        assertEquals("Short sword".length() - 1, count(backend.getLastFrame(), MAGIC));

        toggleBackpack(screen);

        click(cellX(0), cellY(1));
        assertSame(sword, screen.getUi().getHeld());
        assertNull(screen.getUi().getTooltipItem());
        click(300, 150);
        assertNull(screen.getUi().getHeld());
        assertEquals(1, screen.getThrown());
        assertFalse(backpack.getItems().contains(sword));

        click(cellX(7), cellY(3), MouseEvent.BUTTON3);
        final Item pouch = backpack.getItemAt(6, 2);
        assertSame(pouch, screen.getOpenPouch());
        final Item potions = pouch.getContent().getItemAt(0, 0);
        assertEquals(5, potions.getCount());
        click(InventoryScene.POUCH_X + 4 + CELL / 2, InventoryScene.POUCH_Y + 4 + CELL / 2);
        assertSame(potions, screen.getUi().getHeld());
        click(cellX(3), cellY(3));
        assertSame(potions, backpack.getItemAt(3, 3));
        assertNull(pouch.getContent().getItemAt(0, 0));

        assertNull(backpack.getItemAt(0, 0));
        click(InventoryScene.BACKPACK_X + 24, InventoryScene.BACKPACK_Y + 140);
        assertNotNull(backpack.getItemAt(0, 0));
        assertSame(pouch, screen.getOpenPouch());
        click(InventoryScene.BACKPACK_X + 152, InventoryScene.BACKPACK_Y + 140);
        assertFalse(screen.isBackpackOpen());
        assertNull(screen.getOpenPouch());
        assertEquals(1, screen.getThrown());

        final int texture = backend.getLastFrame().get(0).getTexture();
        game.wiring().getScenes().clear();
        assertFalse(backend.isAlive(texture));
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

        assertThrows(IllegalArgumentException.class, () -> InventoryDesktop.Game.wire(platform, backend, clock, log));
    }

    /**
     * In a real window the scene enters and draws; closing the window stops the game and releases the images.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If an AWT task fails.
     */
    @Tag("platform")
    @Test
    void testWindow() throws InterruptedException, InvocationTargetException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final InventoryDesktop.Game window = InventoryDesktop.create(new Log());
        final Canvas surface = window.platform().getCapability(AwtSurface.class).getCanvas();
        final Thread thread = new Thread(window::run);
        final long end = System.nanoTime() + TIMEOUT;
        thread.start();
        try
        {
            while (window.screen().getUi() == null || !surface.isShowing())
            {
                assertTrue(System.nanoTime() < end, "Window not shown in time");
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
