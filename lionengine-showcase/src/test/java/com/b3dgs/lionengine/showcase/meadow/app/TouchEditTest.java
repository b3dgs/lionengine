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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.TouchButtons;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the in-game editor of Fox Hop on a touch screen, over the recording backend (REQ-EDIT-004,
 * REQ-EDIT-005, in-game-editor.md, "Fox Hop"): the decision of the development build, no editor without it, the gesture
 * of two fingers that opens the interface, the back key that closes it, a tap that selects the dust, and a tap on the
 * {@code +} part of the stepper of its drag, sized for a finger.
 */
final class TouchEditTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Frames of a hold of the two fingers, a few more than the second of the gesture. */
    private static final int HOLD_FRAMES = SECOND + 5;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / SECOND;
    /** First free finger, in pixels of the frame. */
    private static final double FIRST_X = 260.0;
    /** Second free finger, in pixels of the frame. */
    private static final double SECOND_X = 300.0;
    /** Height of both free fingers, in pixels of the frame: clear of the virtual buttons. */
    private static final double FINGERS_Y = 150.0;
    /** Drag of the dust of a run in its file. */
    private static final double RUN_DRAG = 4.0;
    /** Step of the stepper of a real without bounds on touch. */
    private static final double DRAG_STEP = 0.1;
    /** Tolerance on the drag. */
    private static final double EPSILON = 1.0e-9;
    /** Row of the button of the next rows in the first page of the dust: after the header and six rows. */
    private static final int MORE_ROW = 7;
    /** Row of the drag in the second page of the dust: after the header and the second member of the gravity. */
    private static final int ROWS_BEFORE_DRAG = 2;
    /** Top of the page of an inspector, in pixels: under the controls bar and its status line. */
    private static final int PAGE_TOP = 2 * (LiveEditor.TOUCH_ROW + LiveEditor.SPACING);
    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The saves, the writable storage of the game. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    TouchEditTest()
    {
        super();
    }

    /**
     * Closes the game, once.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
            game = null;
        }
    }

    /**
     * Creates the game played by touch and plays up to the end of the ready pause.
     *
     * @param edit {@code true} for a development build.
     */
    private void play(boolean edit)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        final Resources resources = Assets.createResources();
        if (edit)
        {
            game = DevelopmentBuild.createEditing(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                                                  resources,
                                                  null);
        }
        else
        {
            game = DevelopmentBuild.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                                           resources);
        }
        game.keepSettings(saves.getStore());
        game.enableTouch();
        game.start();
        frames(2);
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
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
     * @param code The code.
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
     * Holds two fingers on the frame, then lifts them.
     *
     * @param firstX The horizontal position of the first finger, in pixels of the frame.
     * @param firstY The vertical position of the first finger, in pixels of the frame.
     * @param count The frames the fingers are held.
     */
    private void hold(double firstX, double firstY, int count)
    {
        final InputState input = game.getInput();
        input.setPointer(0, firstX, firstY, true);
        input.setPointer(1, SECOND_X, FINGERS_Y, true);
        input.press(PointerButton.LEFT);
        frames(count);
        input.setPointer(0, firstX, firstY, false);
        input.setPointer(1, SECOND_X, FINGERS_Y, false);
        input.release(PointerButton.LEFT);
        frames(2);
    }

    /**
     * Touches the frame with one finger, holds it for two frames, then lifts it.
     *
     * @param x The horizontal position, in pixels of the frame.
     * @param y The vertical position, in pixels of the frame.
     */
    private void touch(double x, double y)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        frames(2);
        input.setPointer(0, x, y, false);
        input.release(PointerButton.LEFT);
        frames(3);
    }

    /**
     * Returns the editor of the play scene.
     *
     * @return The editor.
     */
    private LiveEditor editor()
    {
        return DevelopmentBuild.getEditor(game);
    }

    /**
     * Returns the drag of the emitter of the dust of a run.
     *
     * @return The drag.
     */
    private double drag()
    {
        return DevelopmentBuild.getDefinition(game, Dust.RUN_FILE).getDrag();
    }

    /**
     * Reads the journal the editor saved.
     *
     * @return The text of the journal, {@code null} if none was saved.
     */
    private String saved()
    {
        String text = null;
        if (!saves.getStore().list("edit").isEmpty())
        {
            text = saves.getStore().read(LiveEditor.JOURNAL, (key, data) -> new String(data, StandardCharsets.UTF_8));
        }
        return text;
    }

    /**
     * Latches the pointers set on an input state, as the loop does before each step.
     *
     * @param state The input state.
     * @return The same state.
     */
    private static InputState advance(InputState state)
    {
        state.advance();
        return state;
    }

    /**
     * The application is a development build only when its meta-data says {@code true}: absent, {@code false} and
     * anything else are not.
     */
    @Test
    void testDecision()
    {
        assertFalse(DevelopmentBuild.isDevelopment(null));
        assertFalse(DevelopmentBuild.isDevelopment(Boolean.FALSE));
        assertFalse(DevelopmentBuild.isDevelopment("false"));
        assertFalse(DevelopmentBuild.isDevelopment("yes"));
        assertFalse(DevelopmentBuild.isDevelopment(Integer.valueOf(1)));
        assertTrue(DevelopmentBuild.isDevelopment(Boolean.TRUE));
        assertTrue(DevelopmentBuild.isDevelopment("true"));
        assertTrue(DevelopmentBuild.isDevelopment("TRUE"));
    }

    /**
     * Without the development build the game holds no editor, and two fingers held for longer than the gesture open
     * nothing.
     */
    @Test
    void testNoEditorWithoutTheProperty()
    {
        play(false);
        hold(FIRST_X, FINGERS_Y, 2 * HOLD_FRAMES);
        final double[] pixel = new double[2];

        assertNull(game.getEditing());
        assertNull(editor());
        assertNull(DevelopmentBuild.getDefinition(game, Dust.RUN_FILE));
        assertFalse(DevelopmentBuild.locate(game, Dust.RUN_FILE, pixel));
        assertNull(saved());
    }

    /**
     * The gesture fires once after two free fingers were held for a second, and again only after they were lifted; one
     * finger, a finger on a virtual button and three fingers never fire it.
     */
    @Test
    void testGesture()
    {
        final InputState state = new InputState(Controls.bindings(new Settings()));
        final TouchButtons buttons = new TouchButtons(state);
        buttons.setEnabled(true);
        buttons.add("<", Controls.RUN_LEFT, 0.0, 0.0, 64.0, 64.0);
        final EditGesture gesture = new EditGesture();

        assertTrue(buttons.isOnButton(32.0, 32.0));
        assertFalse(buttons.isOnButton(FIRST_X, FINGERS_Y));
        state.setPointer(0, FIRST_X, FINGERS_Y, true);
        assertFalse(gesture.update(advance(state), buttons, 2.0 * EditGesture.HOLD));
        state.setPointer(1, SECOND_X, FINGERS_Y, true);
        assertFalse(gesture.update(advance(state), buttons, EditGesture.HOLD / 2.0));
        assertTrue(gesture.update(advance(state), buttons, EditGesture.HOLD / 2.0));
        assertFalse(gesture.update(advance(state), buttons, EditGesture.HOLD));
        state.setPointer(1, SECOND_X, FINGERS_Y, false);
        assertFalse(gesture.update(advance(state), buttons, STEP));
        state.setPointer(1, SECOND_X, FINGERS_Y, true);
        assertTrue(gesture.update(advance(state), buttons, EditGesture.HOLD));
        state.setPointer(1, 32.0, 32.0, true);
        assertFalse(gesture.update(advance(state), buttons, EditGesture.HOLD));
        assertFalse(gesture.update(advance(state), buttons, EditGesture.HOLD));
        state.setPointer(1, SECOND_X, FINGERS_Y, true);
        state.setPointer(2, FIRST_X, FINGERS_Y + 1.0, true);
        assertFalse(gesture.update(advance(state), buttons, EditGesture.HOLD));
    }

    /**
     * Two fingers held for a second open the interface over the play scene and pause the world; held for less, or on
     * the two halves as the thumbs that play, they do not.
     */
    @Test
    void testGestureOpens()
    {
        play(true);
        assertNotNull(editor());
        assertFalse(editor().isInterfaceOpen());

        hold(FIRST_X, FINGERS_Y, SECOND / 2);
        assertFalse(editor().isInterfaceOpen());
        hold(Game.WIDTH - 100.0, FINGERS_Y, 2 * HOLD_FRAMES);
        assertFalse(editor().isInterfaceOpen());
        assertFalse(editor().isPaused());

        hold(FIRST_X, FINGERS_Y, HOLD_FRAMES);
        assertTrue(editor().isInterfaceOpen());
        assertTrue(editor().isPaused());
        assertNull(saved());
    }

    /**
     * The back key closes the interface, saving the journal and resuming the world, and the scene stays; with the
     * interface closed it leaves the scene as before.
     */
    @Test
    void testBackCloses()
    {
        play(true);
        hold(FIRST_X, FINGERS_Y, HOLD_FRAMES);
        assertTrue(editor().isInterfaceOpen());

        tap(Key.BACK);
        assertFalse(editor().isInterfaceOpen());
        assertFalse(editor().isPaused());
        assertNotNull(saved());
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());

        tap(Key.BACK);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * A tap on the dust at the feet of the fox selects it and shows its page; a tap on the {@code +} part of the
     * stepper of its drag, a square of a row sized for a finger, changes the drag by one step at the next step, and
     * the journal saved on closing holds the change.
     */
    @Test
    void testSelectAndChange()
    {
        play(true);
        hold(FIRST_X, FINGERS_Y, HOLD_FRAMES);
        final double[] pixel = new double[2];
        assertTrue(DevelopmentBuild.locate(game, Dust.RUN_FILE, pixel));

        touch(pixel[0], pixel[1]);
        assertEquals(Dust.RUN_FILE, editor().getShownFile());
        assertEquals(RUN_DRAG, drag(), EPSILON);

        final double pitch = LiveEditor.TOUCH_ROW + LiveEditor.SPACING;
        touch(LiveEditor.PANEL_WIDTH / 2.0, PAGE_TOP + MORE_ROW * pitch + LiveEditor.TOUCH_ROW / 2.0);
        final double x = LiveEditor.PANEL_WIDTH - LiveEditor.TOUCH_ROW / 2.0;
        final double y = PAGE_TOP + ROWS_BEFORE_DRAG * pitch + LiveEditor.TOUCH_ROW / 2.0;
        touch(x, y);
        assertEquals(RUN_DRAG + DRAG_STEP, drag(), EPSILON);
        assertTrue(editor().isPaused());

        tap(Key.BACK);
        assertTrue(saved().contains("drag"));
        assertEquals(RUN_DRAG + DRAG_STEP, drag(), EPSILON);
    }

    /**
     * With the mouse front-end, the back key keeps leaving the scene whatever the interface does.
     */
    @Test
    void testMouseBackLeaves()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()), true, true);
        game.keepSettings(saves.getStore());
        game.start();
        frames(2);
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        tap(Key.F4);
        frames(2);
        assertTrue(DevelopmentBuild.getEditor(game).isInterfaceOpen());

        tap(Key.ESCAPE);

        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }
}
