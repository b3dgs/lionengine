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
package com.b3dgs.lionengine.input;

import com.b3dgs.lionengine.Checks;

/**
 * Action state seen by the update steps, with per-step edges, analog values, pointer positions and device connections
 * (REQ-IN-001, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-006, REQ-IN-008, REQ-MP-001, ADR-0035, ADR-0040, ADR-0046,
 * ADR-0096, ADR-0098, ADR-0099, ADR-0111, ADR-0205, ADR-0465, ADR-0472).
 *
 * <p>
 * Raw input reaches it on the runtime thread: an adapter posts {@link com.b3dgs.lionengine.InboxEvent}s to the loop's
 * inbox, and their {@code deliver()} calls {@link #press(int)} and {@link #release(int)} with engine codes. These
 * calls change a pending state only. The loop's update callback calls {@link #advance()} once per update step, before
 * the scene update: the step then reads {@link #isDown(Action)}, {@link #wasPressed(Action)} and
 * {@link #wasReleased(Action)}, which stay constant until the next {@link #advance()}.
 * </p>
 *
 * <p>
 * Edges: an action is pressed when it goes from no held code to one held code, released when its last held code is
 * released. An edge belongs to exactly one step, the first {@link #advance()} after it arrived: when an iteration runs
 * no step it waits, when it runs several only the first sees it. A press and a release before the same step make
 * {@link #wasPressed(Action)} and {@link #wasReleased(Action)} both {@code true} in that step, {@link #isDown(Action)}
 * {@code false}: a short tap is never lost. A press of a held code (key repeat) and a release of a code that is not
 * held are ignored.
 * </p>
 *
 * <p>
 * Analog actions: {@link #setAxis(int, double)} sets the raw value of a gamepad axis; at each {@link #advance()} an
 * analog action takes the value of largest magnitude among its bindings (the first in binding order on a tie): a
 * button gives its sign while held and {@code 0} otherwise, an axis its value after the dead zone of its binding, times
 * its sign. A stick takes a radial dead zone over its two axes: when the magnitude of the stick is at most the dead
 * zone both axes give {@code 0}, above it the magnitude is rescaled from {@code [deadZone, 1]} to {@code [0, 1]} (and
 * capped at {@code 1}) in the direction of the stick; a trigger takes the dead zone on its own value. The step reads
 * {@link #getValue(Action)}, in {@code [-1, 1]}. A value is a level, not an edge: a press and a release of a button
 * before one step leave it at {@code 0}.
 * </p>
 *
 * <p>
 * Axes on digital actions (ADR-0472): a stick or a trigger bound to a digital action counts as one held code while it
 * is pushed to the half of its binding as far as its threshold, on its raw value without dead zone, and until it falls
 * under {@code 0.8} times the threshold; of several devices, the one that pushes it the furthest counts. The edges
 * follow the same rules as those of a button. The values an adapter merges between two deliveries are lost: a stick
 * pushed and let go within one of them gives no edge.
 * </p>
 *
 * <p>
 * Several devices (ADR-0465): the {@link InputDevice}s attached to one state, such as every gamepad slot of a single
 * player, are told apart by their index ({@link InputDevice#getIndex()}). A code is held while at least one of them
 * holds it: a press of a code another device already holds gives no edge, and its release gives one only when no
 * device holds it any more. An axis takes, among the devices, the value of largest magnitude after the dead zone, the
 * lowest index on a tie. Two devices of the same index on one state are not told apart. The direct calls {@link
 * #press(int)}, {@link #release(int)} and {@link #setAxis(int, double)} count as one more device.
 * </p>
 *
 * <p>
 * Controls of the game itself (ADR-0465), such as the buttons it draws on a touch screen: {@link #setHeld(Action,
 * boolean)} holds a digital action and {@link #setValue(Action, double)} gives the value of an analog one, beside its
 * bindings. They count as one more held code and one more binding, with the same edges and the same rule of the largest
 * magnitude, so that the game reads the action once, whatever the player uses. The rectangles a finger holds are given
 * to {@link #getTouchAreas()}, which holds their actions in the step of the touch (ADR-0472).
 * </p>
 *
 * <p>
 * Pointers: {@link #setPointer(int, double, double, boolean)} sets the position of a pointer ({@link #POINTERS} of
 * them, the mouse is pointer {@code 0}) in logical-frame pixels, origin at the top-left, Y down, converted by the
 * adapter's inbox event with the presentation geometry, and whether it is inside the presented frame. The step reads
 * {@link #getPointerX(int)}, {@link #getPointerY(int)} and {@link #isPointerInside(int)}, as they were at the last
 * {@link #advance()}. A pointer starts at {@code (0, 0)}, outside.
 * </p>
 *
 * <p>
 * Devices: {@link #connect(int)} and {@link #disconnect(int)} record the connection and disconnection of the device
 * of an index ({@link #DEVICES} of them), from the delivery of its inbox events; the step reads them as edges,
 * {@link #wasConnected(int)} and {@link #wasDisconnected(int)}, each seen by exactly one step like a press. A device
 * that loses the focus or disconnects releases its codes first, so the step also sees their released edges.
 * </p>
 *
 * <p>
 * Typed text (REQ-IN-008, ADR-0205): {@link #type(int)} adds a character the player typed, and the step reads the
 * characters of the step with {@link #getTypedText()}, each seen by exactly one step like a press. The text an input
 * method composes before it types it is {@link #getComposition()} (REQ-IN-018, ADR-0550). {@link #getTextEdits()}
 * gives the same characters in order with the moves of the caret, the selection and the clipboard, for a text field
 * (REQ-IN-021, ADR-0593).
 * </p>
 *
 * <p>
 * Key capture (ADR-0111): {@link #getPressedCode()} gives the code of the first button pressed in the current step,
 * bound to an action or not, so that a settings menu binds the key the player presses next; {@link #getPushedAxis()}
 * and {@link #getPushedSign()} give the stick or the trigger pushed in the step (ADR-0472).
 * </p>
 *
 * <p>
 * Recording (ADR-0024, ADR-0038): {@link #capture(ActionFrame)} copies the action states of the current step into a
 * frame of plain values; {@link #advance(ActionFrame)} advances to the next step from such a frame instead of the
 * devices, so that a replay, a remote player or a network input frame drives the same game code. Replaying the frames
 * recorded from a run gives the same action states, step by step.
 * </p>
 *
 * <p>
 * Runtime thread only; allocates nothing except in {@link #setBindings(Bindings)}. A {@link Player} owns one state
 * per local player.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputState
{
    /** Error start: action not declared in the bindings. */
    static final String ERROR_UNDECLARED = "Action not declared in the bindings: ";
    /** Error start: action not digital. */
    static final String ERROR_NOT_DIGITAL = "Action not digital: ";
    /** Error start: action not analog. */
    static final String ERROR_NOT_ANALOG = "Action not analog: ";
    /** Error start: pointer index out of range. */
    static final String ERROR_POINTER = "Pointer index out of range: ";
    /** Error start: device index out of range. */
    static final String ERROR_DEVICE = "Device index out of range: ";
    /** Error start: frame of other actions. */
    static final String ERROR_FRAME = "Frame of other actions than the bindings: ";

    /** Number of pointers: the mouse is pointer {@code 0}, touches are pointers {@code 0} and up. */
    public static final int POINTERS = 10;
    /** Number of device indices: a device index is in {@code [0, DEVICES)}. */
    public static final int DEVICES = 16;
    /** Code returned by {@link #getPressedCode()} when no button was pressed. */
    public static final int NO_CODE = -1;

    /** State bit: the action is down in the current step. */
    private static final int DOWN = ActionFrame.DOWN;
    /** State bit: the action was pressed in the current step. */
    private static final int PRESSED = ActionFrame.PRESSED;
    /** State bit: the action was released in the current step. */
    private static final int RELEASED = ActionFrame.RELEASED;
    /** State bits of the current step. */
    private static final int STEP_BITS = DOWN | PRESSED | RELEASED;
    /** Pending bit: the action was pressed since the last step. */
    private static final int PENDING_PRESSED = 1 << 3;
    /** Pending bit: the action was released since the last step. */
    private static final int PENDING_RELEASED = 1 << 4;
    /** Source of the codes and axes set without a device, after the device indices. */
    private static final int DIRECT = DEVICES;
    /** Name of the argument in the message of a check. */
    private static final String BINDINGS_NAME = "Bindings";

    /** Sources that hold each code, by code, one bit per source: a device index or {@link #DIRECT} (pending state). */
    private final int[] heldBy = new int[InputCodes.LIMIT];
    /** Current bindings. */
    private Bindings bindings;
    /** Number of held codes of each action, by id (pending state). */
    private int[] heldCount;
    /** State bits of each action, by id: {@link #DOWN}, {@link #PRESSED}, {@link #RELEASED} and the pending edges. */
    private int[] flags;
    /** Whether the game holds each digital action itself, by id (pending state). */
    private boolean[] gameHeld;
    /** Value the game gives each analog action itself, by id (pending state). */
    private double[] gameValues;
    /** Value of each analog action in the current step, by id. */
    private double[] values;
    /** Raw values of the axes, by source: a device index or {@link #DIRECT} (pending state). */
    private final AxisValues axes = new AxisValues(DIRECT + 1);
    /** Half axes held as codes of the digital actions. */
    private final AxisHolds axisHolds;
    /** Positions of the pointers, pending and of the current step. */
    private final PointerPositions positions = new PointerPositions();
    /** Areas of the touch screen that hold actions, {@code null} until the game asks for them. */
    private TouchAreas areas;
    /** Device indices connected since the last step, one bit per index. */
    private int pendingConnected;
    /** Device indices disconnected since the last step, one bit per index. */
    private int pendingDisconnected;
    /** First button code pressed since the last step, {@link #NO_CODE} if none (pending state). */
    private int pendingPressedCode = NO_CODE;
    /** First button code pressed in the current step, {@link #NO_CODE} if none. */
    private int pressedCode = NO_CODE;
    /** Characters typed, pending and of the current step. */
    private final TypedText typedText = new TypedText();
    /** Text an input method composes, pending and of the current step. */
    private final Composition composition = new Composition();
    /** What the player did to a text, pending and of the current step. */
    private final TextEdits textEdits = new TextEdits();
    /** Device indices connected in the current step, one bit per index. */
    private int connected;
    /** Device indices disconnected in the current step, one bit per index. */
    private int disconnected;

    /**
     * Creates a state with no code held and no action down.
     *
     * @param bindings The bindings (never {@code null}).
     * @throws IllegalArgumentException If {@code bindings} is {@code null}.
     */
    public InputState(Bindings bindings)
    {
        this.bindings = Checks.notNull(bindings, BINDINGS_NAME);
        heldCount = new int[bindings.getIdLimit()];
        flags = new int[bindings.getIdLimit()];
        values = new double[bindings.getIdLimit()];
        gameHeld = new boolean[bindings.getIdLimit()];
        gameValues = new double[bindings.getIdLimit()];
        axisHolds = new AxisHolds(axes, bindings);
    }

    /**
     * Returns the current bindings.
     *
     * @return The bindings.
     */
    public Bindings getBindings()
    {
        return bindings;
    }

    /**
     * Replaces the bindings (rebinding), keeping the held codes.
     *
     * <p>
     * The pending state of each action is derived again from the held codes. An action declared by both bindings (same
     * id and equal value) keeps its pending edges and its state in the current step, and gets a pressed or released
     * edge at the next step if the new codes change whether it is held. An action new to these bindings starts up in
     * the current step and gets a pressed edge at the next step if one of its codes is held. An analog action keeps its
     * value in the current step if declared by both bindings, starts at {@code 0} otherwise, and takes its new codes
     * at the next step. What the game holds itself ({@link #setHeld(Action, boolean)}, {@link #setValue(Action,
     * double)}) is kept for the actions declared by both. Allocates the per-action tables.
     * </p>
     *
     * @param bindings The new bindings (never {@code null}).
     * @throws IllegalArgumentException If {@code bindings} is {@code null}.
     */
    public void setBindings(Bindings bindings)
    {
        final Bindings next = Checks.notNull(bindings, BINDINGS_NAME);
        final int[] counts = countHeld(next);
        axisHolds.rebind(this.bindings, next, counts);
        if (areas != null)
        {
            areas.rebind(next, counts);
        }
        final int[] nextFlags = new int[counts.length];
        final double[] nextValues = new double[counts.length];
        final boolean[] nextGameHeld = new boolean[counts.length];
        final double[] nextGameValues = new double[counts.length];
        for (int id = 0; id < counts.length; id++)
        {
            final Action action = next.getAction(id);
            boolean wasHeld = false;
            if (action != null && this.bindings.contains(action))
            {
                wasHeld = heldCount[id] > 0;
                nextFlags[id] = flags[id];
                nextValues[id] = values[id];
                nextGameHeld[id] = gameHeld[id];
                nextGameValues[id] = gameValues[id];
                counts[id] += gameHeld[id] ? 1 : 0;
            }
            final boolean isHeld = counts[id] > 0;
            if (isHeld && !wasHeld)
            {
                nextFlags[id] |= PENDING_PRESSED;
            }
            else if (!isHeld && wasHeld)
            {
                nextFlags[id] |= PENDING_RELEASED;
            }
        }
        this.bindings = next;
        heldCount = counts;
        flags = nextFlags;
        values = nextValues;
        gameHeld = nextGameHeld;
        gameValues = nextGameValues;
    }

    /**
     * Returns the areas of the touch screen that hold actions while a finger is on them, created at the first call.
     *
     * @return The areas, the same at each call, none and off at the first one.
     */
    public TouchAreas getTouchAreas()
    {
        if (areas == null)
        {
            areas = new TouchAreas(this);
        }
        return areas;
    }

    /**
     * Holds or releases a digital action from the game itself, such as a control that {@link #getTouchAreas()} cannot
     * describe, beside the codes bound to it. Applied to the pending state, taken by the next {@link #advance()} with
     * its pressed or released edge: a control computed from the pointers of a step acts at the next step. The action
     * stays held until the call that releases it; the same call again does nothing. It is no code: {@link
     * #getPressedCode()} does not see it. Runtime thread.
     *
     * @param action A digital action of the bindings.
     * @param down {@code true} to hold the action, {@code false} to release it.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public void setHeld(Action action, boolean down)
    {
        final int id = checkDigital(action);
        if (gameHeld[id] != down)
        {
            gameHeld[id] = down;
            if (down)
            {
                hold(id);
            }
            else
            {
                free(id);
            }
        }
    }

    /**
     * Gives an analog action a value from the game itself, such as a stick drawn on a touch screen, beside its
     * bindings: the value of largest magnitude wins, this one on a tie. Applied to the pending state and taken by the
     * next {@link #advance()}; it stays until the next call, {@code 0} leaving the action to its bindings. Runtime
     * thread.
     *
     * @param action An analog action of the bindings.
     * @param value The value, clamped to {@code [-1, 1]}, without dead zone.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not analog, or
     *             the value is not a number.
     */
    public void setValue(Action action, double value)
    {
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Action value must be a number");
        }
        final int id = checkAnalog(action);
        gameValues[id] = Math.clamp(value, -1.0, 1.0);
    }

    /**
     * Applies the press of a code to the pending state. Runtime thread, from an inbox event.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public void press(int code)
    {
        press(DIRECT, code);
    }

    /**
     * Applies the press of a code by a source to the pending state: the code is held from its first source on.
     *
     * @param source The device index.
     * @param code The input code of a button.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    void press(int source, int code)
    {
        InputCodes.checkButton(code);
        final int sources = heldBy[code];
        heldBy[code] = sources | 1 << source;
        if (sources == 0)
        {
            if (pendingPressedCode == NO_CODE)
            {
                pendingPressedCode = code;
            }
            if (code == PointerButton.LEFT)
            {
                positions.setButton(true);
            }
            final int[] ids = bindings.getActionIds(code);
            for (int i = 0; i < ids.length; i++)
            {
                hold(ids[i]);
            }
        }
        editWith(code);
    }

    /**
     * Applies a repeat of a held key, which edits a text again ({@link TextEdits}) and is no press for the actions.
     * Runtime thread, from an inbox event.
     *
     * @param code The input code of a button, nothing done for one whose repeats edit no text.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public void repeat(int code)
    {
        InputCodes.checkButton(code);
        if (TextKeys.isRepeated(code))
        {
            editWith(code);
        }
    }

    /**
     * Applies a command to the text the player types ({@link TextEdits}). Runtime thread, from an inbox event.
     *
     * @param command The command, neither {@link TextEdit#TYPE}, {@link TextEdit#PASTE} nor {@link TextEdit#ERASE},
     *            which carry a value (never {@code null}).
     * @throws IllegalArgumentException If the command is {@code null} or carries a value.
     */
    public void edit(TextEdit command)
    {
        Checks.notNull(command, "Text edit");
        if (command == TextEdit.TYPE || command == TextEdit.PASTE || command == TextEdit.ERASE)
        {
            throw new IllegalArgumentException("Text edit with a value: " + command);
        }
        textEdits.add(command, false);
    }

    /**
     * Applies a text pasted: one entry of the edits ({@link TextEdits}), and its first characters as typed ones, as
     * many as the typed text has room for. Runtime thread, from an inbox event.
     *
     * @param text The text (never {@code null}).
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public void paste(String text)
    {
        Checks.notNull(text, "Pasted text");
        textEdits.paste(text);
        typedText.paste(text);
    }

    /**
     * Adds what a key pressed or repeated does to a text, unless an input method composes one: the key is its own.
     *
     * @param code The input code of a button.
     */
    private void editWith(int code)
    {
        final boolean word = isHeld(Key.CONTROL_LEFT, Key.CONTROL_RIGHT) || isHeld(Key.ALT_LEFT, Key.ALT_RIGHT);
        final TextEdit edit = TextKeys.get(code, word, isHeld(Key.SUPER_LEFT, Key.SUPER_RIGHT));
        if (edit != null && !composition.isPending())
        {
            textEdits.add(edit, isHeld(Key.SHIFT_LEFT, Key.SHIFT_RIGHT));
        }
    }

    /**
     * Tells whether one of two keys is held.
     *
     * @param left The input code of the left one.
     * @param right The input code of the right one.
     * @return {@code true} if a source holds one.
     */
    private boolean isHeld(int left, int right)
    {
        return (heldBy[left] | heldBy[right]) != 0;
    }

    /**
     * Applies the release of a code to the pending state. Runtime thread, from an inbox event.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public void release(int code)
    {
        release(DIRECT, code);
    }

    /**
     * Applies the release of a code by a source to the pending state: the code is held until its last source.
     *
     * @param source The device index.
     * @param code The input code of a button.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    void release(int source, int code)
    {
        InputCodes.checkButton(code);
        final int sources = heldBy[code];
        heldBy[code] = sources & ~(1 << source);
        if (sources != 0 && heldBy[code] == 0)
        {
            if (code == PointerButton.LEFT)
            {
                positions.setButton(false);
            }
            final int[] ids = bindings.getActionIds(code);
            for (int i = 0; i < ids.length; i++)
            {
                free(ids[i]);
            }
        }
    }

    /**
     * Counts one more held code of an action, pressed by the first one.
     *
     * @param id The action id.
     */
    void hold(int id)
    {
        if (heldCount[id] == 0)
        {
            flags[id] |= PENDING_PRESSED;
        }
        heldCount[id]++;
    }

    /**
     * Counts one held code less of an action, released by the last one.
     *
     * @param id The action id.
     */
    void free(int id)
    {
        heldCount[id]--;
        if (heldCount[id] == 0)
        {
            flags[id] |= PENDING_RELEASED;
        }
    }

    /**
     * Applies a typed character to the pending text. Runtime thread, from an inbox event.
     *
     * @param codePoint The Unicode code point typed, as {@link TypedText#isTypable(int)} accepts it.
     * @throws IllegalArgumentException If the code point is a control character, a surrogate half or out of range.
     */
    public void type(int codePoint)
    {
        if (!TypedText.isTypable(codePoint))
        {
            throw new IllegalArgumentException("Not a typable code point: " + codePoint);
        }
        typedText.add(codePoint);
        textEdits.add(TextEdit.TYPE, codePoint);
    }

    /**
     * Applies the erasing of characters to the pending text ({@link TypedText#getErasedCount()}). Runtime thread, from
     * an inbox event.
     *
     * @param characters The number of characters erased, from the last typed (one or more).
     * @throws IllegalArgumentException If the number is not positive.
     */
    public void erase(int characters)
    {
        typedText.erase(Checks.positive(characters, "Erased characters"));
        textEdits.add(TextEdit.ERASE, characters);
    }

    /**
     * Applies the text an input method composes to the pending state. Runtime thread, from an inbox event.
     *
     * @param text The text composed, empty if none (never {@code null}).
     * @param caret The index of the {@code char} the caret stands before, clamped to the text.
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    public void compose(String text, int caret)
    {
        composition.set(Checks.notNull(text, "Composed text"), caret);
    }

    /**
     * Applies the raw value of an axis to the pending state, clamped to {@code [-1, 1]} for a stick axis and to
     * {@code [0, 1]} for a trigger. Runtime thread, from an inbox event.
     *
     * @param axis The axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param value The raw value, before the dead zone.
     * @throws IllegalArgumentException If the code is not an axis, or the value is not a number.
     */
    public void setAxis(int axis, double value)
    {
        setAxis(DIRECT, axis, value);
    }

    /**
     * Applies the raw value of an axis of a source to the pending state, clamped to the range of the axis.
     *
     * @param source The device index.
     * @param axis The axis code.
     * @param value The raw value, before the dead zone.
     * @throws IllegalArgumentException If the code is not an axis, or the value is not a number.
     */
    void setAxis(int source, int axis, double value)
    {
        axes.set(source, axis, value);
        axisHolds.update(this, axis);
    }

    /**
     * Applies the position of a pointer to the pending state. Runtime thread, from an inbox event that converted it
     * from device pixels with the presentation geometry (ADR-0046).
     *
     * @param pointer The pointer index, in {@code [0, }{@link #POINTERS}{@code )}, {@code 0} for the mouse.
     * @param x The horizontal position in logical-frame pixels.
     * @param y The vertical position in logical-frame pixels, Y down.
     * @param inside {@code true} if the position is inside the presented frame.
     * @throws IllegalArgumentException If the index is out of range or a position is not finite.
     */
    public void setPointer(int pointer, double x, double y, boolean inside)
    {
        positions.set(pointer, x, y, inside);
        updateAreas();
    }

    /**
     * Holds and releases the actions of the touch areas from the pending positions of the pointers.
     */
    private void updateAreas()
    {
        if (areas != null)
        {
            areas.update(positions);
        }
    }

    /**
     * Applies the connection of the device of an index to the pending state. Runtime thread, from an inbox event.
     *
     * @param index The device index, in {@code [0, }{@link #DEVICES}{@code )}.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public void connect(int index)
    {
        checkDevice(index);
        pendingConnected |= 1 << index;
    }

    /**
     * Applies the disconnection of the device of an index to the pending state. Runtime thread, from an inbox event,
     * after the device released its codes.
     *
     * @param index The device index, in {@code [0, }{@link #DEVICES}{@code )}.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public void disconnect(int index)
    {
        checkDevice(index);
        pendingDisconnected |= 1 << index;
    }

    /**
     * Advances to the next update step: the pending state becomes the state of the step and the pending edges are
     * consumed; the analog values are computed and the pointer positions and device edges taken. Called once per
     * update step, before the scene update, by the loop's update callback (ADR-0040).
     */
    public void advance()
    {
        updateAreas();
        for (int id = 0; id < flags.length; id++)
        {
            final int pending = flags[id];
            int state = 0;
            if (heldCount[id] > 0)
            {
                state = DOWN;
            }
            if ((pending & PENDING_PRESSED) != 0)
            {
                state |= PRESSED;
            }
            if ((pending & PENDING_RELEASED) != 0)
            {
                state |= RELEASED;
            }
            flags[id] = state;
        }
        advanceAnalog();
        advanceDevices();
    }

    /**
     * Advances to the next update step from a recorded frame instead of the devices: each action takes the state and
     * value of the frame ({@link #isDown(Action)}, {@link #wasPressed(Action)}, {@link #wasReleased(Action)}, {@link
     * #getValue(Action)}), and the pending edges of the actions are consumed without being seen; the pointer positions,
     * device edges and typed characters are taken as by {@link #advance()}. The held codes are kept, so a later {@link
     * #advance()} derives the actions from the devices again. Used by a replay, and by {@code multiplayer} for the
     * input frames of a player (ADR-0024, ADR-0038). Allocates nothing.
     *
     * @param frame A frame of the same actions as the bindings (never {@code null}).
     * @throws IllegalArgumentException If the frame is {@code null} or declares other actions than the bindings.
     */
    public void advance(ActionFrame frame)
    {
        checkFrame(frame);
        updateAreas();
        for (int id = 0; id < flags.length; id++)
        {
            flags[id] = frame.getStates()[id];
            values[id] = frame.getValues()[id];
        }
        advanceDevices();
    }

    /**
     * Copies the action states of the current step into a frame: for each digital action whether it is down, pressed
     * and released, for each analog action its value. Allocates nothing.
     *
     * @param frame A frame of the same actions as the bindings (never {@code null}), overwritten.
     * @throws IllegalArgumentException If the frame is {@code null} or declares other actions than the bindings.
     */
    public void capture(ActionFrame frame)
    {
        checkFrame(frame);
        for (int id = 0; id < flags.length; id++)
        {
            frame.getStates()[id] = flags[id] & STEP_BITS;
            frame.getValues()[id] = values[id];
        }
    }

    /**
     * Returns the characters typed in the current step: the text a player enters, as code points (REQ-IN-008).
     *
     * @return The typed characters of the step, constant until the next {@link #advance()}, valid for the life of the
     *         state.
     */
    public TypedText getTypedText()
    {
        return typedText;
    }

    /**
     * Returns the text an input method composes in the current step and has not typed yet (REQ-IN-018).
     *
     * @return The composition, constant until the next {@link #advance()}, valid for the life of the state.
     */
    public Composition getComposition()
    {
        return composition;
    }

    /**
     * Returns what the player did to a text in the current step, in order, for a field with a caret (REQ-IN-021).
     *
     * @return The edits, constant until the next {@link #advance()}, valid for the life of the state.
     */
    public TextEdits getTextEdits()
    {
        return textEdits;
    }

    /**
     * Tells whether the device of an index was connected in the current step.
     *
     * @param index The device index, in {@code [0, }{@link #DEVICES}{@code )}.
     * @return {@code true} if its connection was delivered between the previous {@link #advance()} and the last one.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean wasConnected(int index)
    {
        checkDevice(index);
        return (connected & 1 << index) != 0;
    }

    /**
     * Tells whether the device of an index was disconnected in the current step.
     *
     * @param index The device index, in {@code [0, }{@link #DEVICES}{@code )}.
     * @return {@code true} if its disconnection was delivered between the previous {@link #advance()} and the last
     *         one.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean wasDisconnected(int index)
    {
        checkDevice(index);
        return (disconnected & 1 << index) != 0;
    }

    /**
     * Returns the code of the first button pressed in the current step, whether or not an action is bound to it: a
     * key, a pointer button or a gamepad button. A menu reads it to bind the key a player presses (key capture). Like
     * an edge, a press belongs to the first step after it arrived: the step that started a capture has already
     * seen the press that started it, so the next steps return only new presses. A press of a held code (key repeat) is
     * ignored; when several codes are pressed before one step, the first one delivered is returned.
     *
     * @return The code, such as {@link Key#SPACE}, or {@link #NO_CODE} if no button was pressed.
     */
    public int getPressedCode()
    {
        return pressedCode;
    }

    /**
     * Returns the first gamepad axis pushed in the current step, whether or not an action is bound to it: a stick or a
     * trigger whose raw value reached {@link Bindings#DEFAULT_THRESHOLD}. A menu reads it with {@link
     * #getPressedCode()} to bind what a player moves (key capture), and {@link #getPushedSign()} tells the half. Like a
     * press, a push belongs to the first step after it arrived, and an axis held there is not pushed again before it
     * was let go.
     *
     * @return The axis code, such as {@link GamepadAxis#RIGHT_TRIGGER}, or {@link #NO_CODE} if no axis was pushed.
     */
    public int getPushedAxis()
    {
        return axisHolds.getAxis();
    }

    /**
     * Returns the half of the axis pushed in the current step ({@link #getPushedAxis()}).
     *
     * @return {@code 1} for right, down and a trigger, {@code -1} for left and up, {@code 0} if no axis was pushed.
     */
    public int getPushedSign()
    {
        return axisHolds.getSign();
    }

    /**
     * Checks whether an action is down in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if at least one of its codes was held at the last {@link #advance()}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean isDown(Action action)
    {
        return (flags[checkDigital(action)] & DOWN) != 0;
    }

    /**
     * Checks whether an action was pressed in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if it was pressed between the previous {@link #advance()} and the last one.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean wasPressed(Action action)
    {
        return (flags[checkDigital(action)] & PRESSED) != 0;
    }

    /**
     * Checks whether an action was released in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if it was released between the previous {@link #advance()} and the last one.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean wasReleased(Action action)
    {
        return (flags[checkDigital(action)] & RELEASED) != 0;
    }

    /**
     * Returns the value of an analog action in the current step.
     *
     * @param action An analog action of the bindings.
     * @return The value in {@code [-1, 1]} at the last {@link #advance()}, {@code 0} before the first.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not analog.
     */
    public double getValue(Action action)
    {
        return values[checkAnalog(action)];
    }

    /**
     * Returns the horizontal position of a pointer in the current step.
     *
     * @param pointer The pointer index, in {@code [0, }{@link #POINTERS}{@code )}, {@code 0} for the mouse.
     * @return The position in logical-frame pixels at the last {@link #advance()}; outside {@code [0, logical width)}
     *         when the pointer is outside the presented frame.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public double getPointerX(int pointer)
    {
        return positions.getX(pointer);
    }

    /**
     * Returns the vertical position of a pointer in the current step.
     *
     * @param pointer The pointer index, in {@code [0, }{@link #POINTERS}{@code )}, {@code 0} for the mouse.
     * @return The position in logical-frame pixels, Y down, at the last {@link #advance()}; outside
     *         {@code [0, logical height)} when the pointer is outside the presented frame.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public double getPointerY(int pointer)
    {
        return positions.getY(pointer);
    }

    /**
     * Tells whether a pointer is inside the presented frame in the current step.
     *
     * @param pointer The pointer index, in {@code [0, }{@link #POINTERS}{@code )}, {@code 0} for the mouse.
     * @return {@code true} if it was inside at the last {@link #advance()}; {@code false} before its first position,
     *         when it left the surface or when its device was detached.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean isPointerInside(int pointer)
    {
        return positions.isInside(pointer);
    }

    /**
     * Returns the pointers, for the gestures of this package.
     *
     * @return The positions.
     */
    PointerPositions getPositions()
    {
        return positions;
    }

    /**
     * Takes the pointer positions, the device edges and the typed characters of the pending state.
     */
    private void advanceDevices()
    {
        typedText.advance();
        textEdits.advance();
        composition.advance();
        positions.advance();
        connected = pendingConnected;
        disconnected = pendingDisconnected;
        pendingConnected = 0;
        pendingDisconnected = 0;
        pressedCode = pendingPressedCode;
        pendingPressedCode = NO_CODE;
        axisHolds.advance();
        if (areas != null)
        {
            areas.advance();
        }
    }

    /**
     * Checks that a frame declares the actions of the bindings.
     *
     * @param frame The frame.
     * @throws IllegalArgumentException If {@code null} or of other actions.
     */
    private void checkFrame(ActionFrame frame)
    {
        if (frame == null || !frame.matches(bindings))
        {
            throw new IllegalArgumentException(ERROR_FRAME + frame);
        }
    }

    /**
     * Computes the value of each analog action from the pending state.
     */
    private void advanceAnalog()
    {
        for (int id = 0; id < values.length; id++)
        {
            final Action action = bindings.getAction(id);
            if (action != null && action.kind() == ActionKind.ANALOG)
            {
                values[id] = computeValue(id);
            }
        }
    }

    /**
     * Computes the value of an analog action: of the value the game gives, the one of the touch areas and its bindings,
     * the one of largest magnitude, the first on a tie.
     *
     * @param id The action id.
     * @return The value in {@code [-1, 1]}.
     */
    private double computeValue(int id)
    {
        final int[] codes = bindings.codesOf(id);
        final int[] signs = bindings.signsOf(id);
        final double[] limits = bindings.limitsOf(id);
        final double touched = areas == null ? 0.0 : areas.getValue(id);
        double best = Math.abs(touched) > Math.abs(gameValues[id]) ? touched : gameValues[id];
        for (int i = 0; i < codes.length; i++)
        {
            final int code = codes[i];
            double value = 0.0;
            if (InputCodes.isAxis(code))
            {
                value = signs[i] * axes.get(code, limits[i]);
            }
            else if (heldBy[code] != 0)
            {
                value = signs[i];
            }
            if (Math.abs(value) > Math.abs(best))
            {
                best = value;
            }
        }
        return best;
    }

    /**
     * Checks a pointer index.
     *
     * @param pointer The index.
     * @throws IllegalArgumentException If out of {@code [0, POINTERS)}.
     */
    static void checkPointer(int pointer)
    {
        if (pointer < 0 || pointer >= POINTERS)
        {
            throw new IllegalArgumentException(ERROR_POINTER + pointer);
        }
    }

    /**
     * Checks a device index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If out of {@code [0, DEVICES)}.
     */
    static void checkDevice(int index)
    {
        if (index < 0 || index >= DEVICES)
        {
            throw new IllegalArgumentException(ERROR_DEVICE + index);
        }
    }

    /**
     * Counts the held codes of each action of bindings.
     *
     * @param next The bindings.
     * @return The number of held codes per action id.
     */
    private int[] countHeld(Bindings next)
    {
        final int[] counts = new int[next.getIdLimit()];
        for (int code = 0; code < InputCodes.LIMIT; code++)
        {
            if (heldBy[code] != 0)
            {
                final int[] ids = next.getActionIds(code);
                for (int i = 0; i < ids.length; i++)
                {
                    counts[ids[i]]++;
                }
            }
        }
        return counts;
    }

    /**
     * Checks that an action is declared in the bindings.
     *
     * @param action The action.
     * @throws IllegalArgumentException If the action is {@code null} or not declared in the bindings.
     */
    void checkDeclared(Action action)
    {
        if (!bindings.contains(action))
        {
            throw new IllegalArgumentException(ERROR_UNDECLARED + action);
        }
    }

    /**
     * Checks that an action can be read as analog.
     *
     * @param action The action.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not analog.
     */
    int checkAnalog(Action action)
    {
        checkDeclared(action);
        if (action.kind() != ActionKind.ANALOG)
        {
            throw new IllegalArgumentException(ERROR_NOT_ANALOG + action);
        }
        return action.id();
    }

    /**
     * Checks that an action can be read as digital.
     *
     * @param action The action.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    private int checkDigital(Action action)
    {
        checkDeclared(action);
        if (action.kind() != ActionKind.DIGITAL)
        {
            throw new IllegalArgumentException(ERROR_NOT_DIGITAL + action);
        }
        return action.id();
    }
}
