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
package com.b3dgs.lionengine.ui;

import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeClipboard;
import com.b3dgs.lionengine.platform.FakeTextEntry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * A page of a text field {@code name} of {@value #MAX_LENGTH} characters and a button {@code ok}, in a column at
 * {@code (10, 20)} 100 pixels wide, rows of 12 pixels 2 pixels apart, driven through an {@link InputState} by the enter
 * and escape keys, the arrows, the first two buttons of a gamepad and a mouse. The font has glyphs of 8 by 8 pixels
 * advancing 6 pixels and the padding is 2 pixels: without a label, 16 characters fit in the 96 pixels of the text.
 */
final class TextFieldFixture implements AutoCloseable
{
    /** Most characters of the field. */
    static final int MAX_LENGTH = 16;
    /** Left edge of the column. */
    static final int LEFT = 10;
    /** Top edge of the column. */
    static final int TOP = 20;
    /** Width of the column. */
    static final int WIDTH = 100;
    /** Height of a row. */
    static final int ROW = 12;
    /** Left edge of the text of the field without a label. */
    static final int TEXT_X = LEFT + UiTheme.DEFAULT_PADDING;
    /** A vertical position over the button. */
    static final int OK_Y = TOP + ROW + 6;
    /** Duration of a step, in seconds. */
    static final double STEP = 1.0 / 64.0;

    /** Up. */
    private static final Action UP = new Action(0, "up", ActionKind.DIGITAL);
    /** Down. */
    private static final Action DOWN = new Action(1, "down", ActionKind.DIGITAL);
    /** Confirm. */
    private static final Action CONFIRM = new Action(2, "confirm", ActionKind.DIGITAL);
    /** Back. */
    private static final Action BACK = new Action(3, "back", ActionKind.DIGITAL);
    /** The primary button. */
    private static final Action CLICK = new Action(4, "click", ActionKind.DIGITAL);
    /** The actions. */
    private static final UiActions ACTIONS = new UiActions(UP, DOWN, null, null, CONFIRM, BACK, CLICK);

    /** The backend, cache and font. */
    private final UiFixture ui = new UiFixture();
    /** The screen. */
    private final UiScreen screen = ui.createScreen();
    /** The page. */
    private final Page page = new Page(screen);
    /** The field. */
    private final TextField field;
    /** The button. */
    private final Button ok = new Button("ok", "OK");
    /** The input of the player. */
    private final InputState state;
    /** The input of the screen. */
    private final UiInput input = new UiInput();
    /** The calls of the listener. */
    private final Recorder recorder = new Recorder();
    /** The text entry. */
    private final FakeTextEntry entry = new FakeTextEntry();
    /** The clipboard. */
    private final FakeClipboard clipboard = new FakeClipboard();
    /** The vertical position of the pointer. */
    private double pointerY = TOP + 6;

    /**
     * Creates the page, open and focused on the field.
     *
     * @param label The label of the field.
     */
    TextFieldFixture(String label)
    {
        super();

        state = new InputState(new BindingsBuilder().bind(UP, Key.UP)
                                                    .bind(DOWN, Key.DOWN)
                                                    .bind(CONFIRM, Key.ENTER)
                                                    .bind(CONFIRM, GamepadButton.A)
                                                    .bind(BACK, Key.ESCAPE)
                                                    .bind(BACK, GamepadButton.B)
                                                    .bind(CLICK, PointerButton.LEFT)
                                                    .build());
        field = new TextField("name", label, MAX_LENGTH);
        page.add(field);
        page.add(ok);
        page.column(LEFT, TOP, WIDTH, ROW, 2);
        screen.setPlatform(createPlatform());
        screen.setListener(recorder);
        screen.open(page);
    }

    /**
     * Creates a platform with the text entry and the clipboard.
     *
     * @return The platform.
     */
    private HeadlessPlatform createPlatform()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                               180,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.INTEGER,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        platform.setCapability(TextEntry.class, entry);
        platform.setCapability(Clipboard.class, clipboard);
        return platform;
    }

    /**
     * Updates the input and the screen by one step.
     */
    void step()
    {
        state.advance();
        ACTIONS.fill(state, input, true);
        screen.update(input, STEP);
    }

    /**
     * Presses a button for one step, then releases it for another.
     *
     * @param code The code.
     */
    void tap(int code)
    {
        state.press(code);
        step();
        state.release(code);
        step();
    }

    /**
     * Presses the primary button over the field.
     *
     * @param x The horizontal position.
     */
    void press(double x)
    {
        pointerY = TOP + 6;
        state.setPointer(0, x, pointerY, true);
        state.press(PointerButton.LEFT);
        step();
    }

    /**
     * Releases the primary button.
     */
    void release()
    {
        state.release(PointerButton.LEFT);
        step();
    }

    /**
     * Moves the pointer at the same height.
     *
     * @param x The horizontal position.
     */
    void move(double x)
    {
        move(x, pointerY);
    }

    /**
     * Moves the pointer.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    void move(double x, double y)
    {
        pointerY = y;
        state.setPointer(0, x, y, true);
        step();
    }

    /**
     * Returns the calls of the listener since the last read.
     *
     * @return The calls, in order.
     */
    List<String> take()
    {
        return recorder.take();
    }

    /**
     * Returns the backend, the cache and the font.
     *
     * @return The fixture of the module.
     */
    UiFixture getUi()
    {
        return ui;
    }

    /**
     * Returns the screen.
     *
     * @return The screen.
     */
    UiScreen getScreen()
    {
        return screen;
    }

    /**
     * Returns the page.
     *
     * @return The page.
     */
    Page getPage()
    {
        return page;
    }

    /**
     * Returns the field.
     *
     * @return The field.
     */
    TextField getField()
    {
        return field;
    }

    /**
     * Returns the button.
     *
     * @return The button.
     */
    Button getOk()
    {
        return ok;
    }

    /**
     * Returns the input of the player.
     *
     * @return The state.
     */
    InputState getState()
    {
        return state;
    }

    /**
     * Returns the input of the screen.
     *
     * @return The input.
     */
    UiInput getInput()
    {
        return input;
    }

    /**
     * Returns the text entry of the platform.
     *
     * @return The entry.
     */
    FakeTextEntry getEntry()
    {
        return entry;
    }

    /**
     * Returns the clipboard of the platform.
     *
     * @return The clipboard.
     */
    FakeClipboard getClipboard()
    {
        return clipboard;
    }

    @Override
    public void close()
    {
        screen.close();
        ui.close();
    }
}
