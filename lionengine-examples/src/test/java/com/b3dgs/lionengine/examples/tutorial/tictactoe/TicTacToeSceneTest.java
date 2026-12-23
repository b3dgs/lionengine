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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays whole rounds of {@link TicTacToeScene} headless, wired by {@link TicTacToeDesktop.Game#wire} on a headless
 * platform carrying a canvas: AWT key and mouse events are sent to the listeners of the canvas, as the AWT event
 * thread would, and go through the input adapter and the inbox of the loop; the frames are recorded by
 * {@link RecordingBackend} and the sounds by {@link FakeAudioBackend}. Checks the result of each round, the sounds
 * requested, what is drawn, and the release of the images and the sounds when the scene is left.
 */
final class TicTacToeSceneTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /**
     * Commands of a frame of a new round: the background, the cursor, the 9 letters of the title and the 7 of the
     * message, a space drawing nothing.
     */
    private static final int NEW_ROUND_COMMANDS = 18;

    /** Canvas of the headless platform, whose listeners receive the events. */
    private final Canvas canvas = new Canvas();
    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Renderer recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The game, wired on the headless platform. */
    private final TicTacToeDesktop.Game game;

    /**
     * Creates the test: the game wired and its scene entered after a first iteration.
     */
    TicTacToeSceneTest()
    {
        final Log log = new Log();
        final HeadlessPlatform platform = new HeadlessPlatform(BoardView.WIDTH,
                                                               BoardView.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               log.getSink());
        platform.setCapability(AwtSurface.class, () -> canvas);
        game = TicTacToeDesktop.Game.wire(platform, backend, clock, log, FakeAudioBackend::new);
        game.wiring().start(game.scene());
        game.wiring().getLoop().iterate();
    }

    /**
     * Leaves the scene and closes the audio backend.
     */
    @AfterEach
    void close()
    {
        game.wiring().getScenes().clear();
        game.audio().close();
    }

    /**
     * Runs one iteration of one step.
     */
    private void step()
    {
        clock.advance(STEP_NANOS);
        game.wiring().getLoop().iterate();
    }

    /**
     * Presses and releases keys, one step each.
     *
     * @param keyCodes The AWT key codes.
     */
    private void keys(int... keyCodes)
    {
        for (final int keyCode : keyCodes)
        {
            for (final KeyListener listener : canvas.getKeyListeners())
            {
                listener.keyPressed(key(KeyEvent.KEY_PRESSED, keyCode));
                listener.keyReleased(key(KeyEvent.KEY_RELEASED, keyCode));
            }
            step();
        }
    }

    /**
     * Creates a key event of the canvas.
     *
     * @param id {@link KeyEvent#KEY_PRESSED} or {@link KeyEvent#KEY_RELEASED}.
     * @param keyCode The AWT key code.
     * @return The event.
     */
    private KeyEvent key(int id, int keyCode)
    {
        return new KeyEvent(canvas, id, 0L, 0, keyCode, KeyEvent.CHAR_UNDEFINED, KeyEvent.KEY_LOCATION_STANDARD);
    }

    /**
     * Clicks the middle of cells with the left mouse button, one step each.
     *
     * @param cells The cells.
     */
    private void click(int... cells)
    {
        for (final int cell : cells)
        {
            final int x = BoardView.BOARD_LEFT + Board.columnOf(cell) * BoardView.STEP + BoardView.CELL / 2;
            final int y = BoardView.BOARD_TOP + Board.rowOf(cell) * BoardView.STEP + BoardView.CELL / 2;
            for (final MouseMotionListener listener : canvas.getMouseMotionListeners())
            {
                listener.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, x, y, MouseEvent.NOBUTTON));
            }
            for (final MouseListener listener : canvas.getMouseListeners())
            {
                listener.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, x, y, MouseEvent.BUTTON1));
                listener.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, x, y, MouseEvent.BUTTON1));
            }
            step();
        }
    }

    /**
     * Creates a mouse event of the canvas.
     *
     * @param id The event id.
     * @param x The horizontal position, in window pixels.
     * @param y The vertical position, in window pixels.
     * @param button The button.
     * @return The event.
     */
    private MouseEvent mouse(int id, int x, int y, int button)
    {
        return new MouseEvent(canvas, id, 0L, 0, x, y, 1, false, button);
    }

    /**
     * Returns the frames of each sound played so far, in the order they were requested.
     *
     * @return The frames of each played sound.
     */
    private int[] played()
    {
        final List<PcmBuffer> played = ((FakeAudioBackend) game.audio()).getPlayed();
        return played.stream().mapToInt(PcmBuffer::getFrames).toArray();
    }

    /**
     * Plays a round to a win with the keys: {@link Mark#X} completes the diagonal from the top right, with a click
     * sound at each move and the fanfare at the last one; {@code ENTER} then starts a new round, silently.
     */
    @Test
    void testWinWithKeys()
    {
        final Board board = game.scene().getBoard();
        keys(KeyEvent.VK_ENTER);
        keys(KeyEvent.VK_UP, KeyEvent.VK_LEFT, KeyEvent.VK_ENTER);
        keys(KeyEvent.VK_RIGHT, KeyEvent.VK_RIGHT, KeyEvent.VK_ENTER);
        keys(KeyEvent.VK_DOWN, KeyEvent.VK_DOWN, KeyEvent.VK_ENTER);
        keys(KeyEvent.VK_LEFT, KeyEvent.VK_LEFT, KeyEvent.VK_ENTER);

        assertEquals(Mark.X, board.getWinner());
        assertArrayEquals(new int[]
        {
            2, 4, 6
        }, board.getWinningLine());
        assertEquals(Mark.O, board.get(0));
        assertEquals(Mark.O, board.get(8));
        final int place = TicTacToeAssets.PLACE_FRAMES;
        assertArrayEquals(new int[]
        {
            place, place, place, place, TicTacToeAssets.WIN_FRAMES
        }, played());

        keys(KeyEvent.VK_ENTER);

        assertEquals(Mark.NONE, board.getWinner());
        assertEquals(Mark.NONE, board.get(4));
        assertEquals(Mark.X, board.getTurn());
        assertEquals(5, played().length);
    }

    /**
     * Plays a round to a draw with the mouse: a click on a taken cell is refused without a sound, and the last move
     * plays the sound of a draw.
     */
    @Test
    void testDrawWithMouse()
    {
        final Board board = game.scene().getBoard();
        click(0, 4, 8, 1);
        click(0);
        assertEquals(Mark.X, board.getTurn());
        assertEquals(4, played().length);

        click(7, 6, 2, 5, 3);

        assertTrue(board.isDraw());
        final int place = TicTacToeAssets.PLACE_FRAMES;
        assertArrayEquals(new int[]
        {
            place, place, place, place, place, place, place, place, TicTacToeAssets.DRAW_FRAMES
        }, played());
    }

    /**
     * A frame draws the background, the cursor and the texts. Leaving the scene after a round releases its images.
     */
    @Test
    void testRenderAndExit()
    {
        step();
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(NEW_ROUND_COMMANDS, frame.size());
        assertEquals(BoardView.WIDTH, frame.get(0).getSourceWidth());
        final int background = frame.get(0).getTexture();

        click(0, 3, 1, 4, 2);
        assertEquals(Mark.X, game.scene().getBoard().getWinner());

        game.wiring().getScenes().clear();

        assertNull(game.wiring().getScenes().getActive());
        assertFalse(backend.isAlive(background));
    }
}
