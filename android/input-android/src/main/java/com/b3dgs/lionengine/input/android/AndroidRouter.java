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
package com.b3dgs.lionengine.input.android;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.CloseListener;

/**
 * Routing of the Android input, already read from its events, to the engine devices: the keys and touches to the
 * built-in device, the gamepad buttons, axes and hat to the gamepad slots, the focus loss to every device (which also
 * stops every rumble, the vibrator of the phone included), and the close request of the back key vetoed while a
 * state of the built-in device binds {@link Key#BACK} (REQ-IN-002, REQ-IN-005, REQ-IN-007, REQ-IN-016, ADR-0097,
 * ADR-0099, ADR-0122, ADR-0202, ADR-0472, ADR-0519).
 *
 * <p>
 * Key routing: the back key always goes to the built-in device as {@link Key#BACK}, whatever device sent it; a key from
 * a gamepad (its source has the gamepad class) goes to the slot of that gamepad by the gamepad table of {@link
 * AndroidCodes}, a trigger key to its trigger when that gamepad has no axis for it, any other key to the built-in
 * device by the keyboard table. A repeated key down is not a press: it only edits a text. A key with an engine code is
 * consumed, any other is passed on, so the system keeps its keys (volume, media).
 * </p>
 *
 * <p>
 * Threads: the routing methods from the main thread, the platform thread of the devices;
 * {@link #setState(InputState)}, {@link #addState(InputState)}, {@link #removeState(InputState)} and
 * {@link #onCloseRequested()} on the runtime thread (or the states before the loop starts). Plain Java, allocation-free
 * per event.
 * </p>
 */
final class AndroidRouter implements CloseListener
{
    /** Events of the built-in device: keys and touches. */
    private final DeviceEvents keys;
    /** Touch pointers of the built-in device. */
    private final AndroidTouches touches;
    /** Gamepad slots. */
    private final AndroidGamepads gamepads;
    /** Vibrator of the phone. */
    private final Motors phone;
    /** States the built-in device is attached to, empty when detached. */
    private final List<InputState> states = new CopyOnWriteArrayList<>();

    /**
     * Creates the routing.
     *
     * @param keys The events of the built-in device.
     * @param gamepads The gamepad slots.
     */
    AndroidRouter(DeviceEvents keys, AndroidGamepads gamepads)
    {
        this(keys, gamepads, Motors.NONE);
    }

    /**
     * Creates the routing with the vibrator of the phone.
     *
     * @param keys The events of the built-in device.
     * @param gamepads The gamepad slots.
     * @param phone The vibrator of the phone, driven by the built-in device.
     */
    AndroidRouter(DeviceEvents keys, AndroidGamepads gamepads, Motors phone)
    {
        this.keys = keys;
        this.gamepads = gamepads;
        this.phone = phone;
        touches = new AndroidTouches(keys);
    }

    /**
     * Routes a key down or up.
     *
     * @param keyCode The Android key code.
     * @param gamepad {@code true} if the source of the key has the gamepad class.
     * @param id The Android device id of the source.
     * @param down {@code true} for a key down, {@code false} for a key up.
     * @param repeat The repeat count of a key down, {@code 0} for the first one.
     * @return {@code true} if the key has an engine code (consumed), {@code false} to pass it on.
     */
    boolean key(int keyCode, boolean gamepad, int id, boolean down, int repeat)
    {
        final int trigger = gamepad ? AndroidCodes.trigger(keyCode) : AndroidCodes.NONE;
        return trigger == AndroidCodes.NONE ? button(keyCode, gamepad, id, down, repeat)
                                            : gamepads.triggerKey(id, trigger, down);
    }

    /**
     * Routes a key that is not the trigger of a gamepad.
     *
     * @param keyCode The Android key code.
     * @param gamepad {@code true} if the source of the key has the gamepad class.
     * @param id The Android device id of the source.
     * @param down {@code true} for a key down, {@code false} for a key up.
     * @param repeat The repeat count of a key down, {@code 0} for the first one.
     * @return {@code true} if the key has an engine code.
     */
    private boolean button(int keyCode, boolean gamepad, int id, boolean down, int repeat)
    {
        final boolean toGamepad = gamepad && AndroidCodes.key(keyCode) != Key.BACK;
        final int code = toGamepad ? AndroidCodes.button(keyCode) : AndroidCodes.key(keyCode);
        if (code != AndroidCodes.NONE && down && repeat > 0)
        {
            if (!toGamepad)
            {
                keys.repeat(code);
            }
        }
        else if (code != AndroidCodes.NONE)
        {
            if (toGamepad)
            {
                gamepads.button(id, code, down);
            }
            else if (down)
            {
                keys.press(code);
            }
            else
            {
                keys.release(code);
            }
        }
        return code != AndroidCodes.NONE;
    }

    /**
     * Routes a typed character to the built-in device, whatever the source of the key: the hardware keyboard gives the
     * character of a key down, a repeat included, once the layout and the modifiers are applied.
     *
     * @param codePoint The Unicode code point, ignored unless {@link TypedText#isTypable(int)} accepts it (a dead key
     *            or a key without character gives none).
     */
    void type(int codePoint)
    {
        if (TypedText.isTypable(codePoint))
        {
            keys.type(codePoint);
        }
    }

    /**
     * Routes a text the input method types to the built-in device: its characters, and the enter key for a line break.
     *
     * @param text The text.
     */
    void text(String text)
    {
        if (text.length() > 1 && text.indexOf('\n') < 0)
        {
            // A word chosen, or a text of the clipboard of the keyboard.
            keys.paste(text);
        }
        else
        {
            typeEach(text);
        }
    }

    /**
     * Types the characters of a text one by one.
     *
     * @param text The text.
     */
    private void typeEach(String text)
    {
        text.codePoints().forEach(codePoint ->
        {
            if (codePoint == '\n')
            {
                click(Key.ENTER);
            }
            else
            {
                type(codePoint);
            }
        });
    }

    /**
     * Routes the erasing of the input method to the built-in device, with a press of the backspace key for a game that
     * reads it.
     *
     * @param characters The number of characters.
     */
    void erase(int characters)
    {
        keys.erase(characters);
        click(Key.BACKSPACE);
    }

    /**
     * Presses and releases a key of the built-in device.
     *
     * @param key The key.
     */
    private void click(int key)
    {
        keys.press(key);
        keys.release(key);
    }

    /**
     * Returns the events of the built-in device.
     *
     * @return The events of the keys and touches.
     */
    DeviceEvents getKeys()
    {
        return keys;
    }

    /**
     * Returns the touch pointers of the built-in device.
     *
     * @return The touches.
     */
    AndroidTouches getTouches()
    {
        return touches;
    }

    /**
     * Returns the gamepad slots.
     *
     * @return The gamepads.
     */
    AndroidGamepads getGamepads()
    {
        return gamepads;
    }

    /**
     * Returns the vibrator of the phone.
     *
     * @return The vibrator, {@link Motors#NONE} if none.
     */
    Motors getPhone()
    {
        return phone;
    }

    /**
     * Gives the rumble back, when the window gains the focus.
     */
    void focusGained()
    {
        gamepads.setFocused(true);
    }

    /**
     * Releases what every device holds and stops every rumble, when the window loses the focus; the touch positions
     * are kept; the rumble requests are ignored until the focus comes back.
     */
    void focusLost()
    {
        gamepads.setFocused(false);
        phone.stop();
        keys.releaseAll();
        gamepads.releaseAll();
    }

    /**
     * Sets the only state the built-in device is attached to.
     *
     * @param attached The state, {@code null} when detached.
     */
    void setState(InputState attached)
    {
        states.clear();
        if (attached != null)
        {
            states.add(attached);
        }
    }

    /**
     * Adds a state the built-in device is attached to.
     *
     * @param attached The state (not {@code null}).
     */
    void addState(InputState attached)
    {
        if (!states.contains(attached))
        {
            states.add(attached);
        }
    }

    /**
     * Removes a state the built-in device was detached from.
     *
     * @param detached The state, or {@code null}.
     */
    void removeState(InputState detached)
    {
        states.remove(detached);
    }

    /**
     * Vetoes the close request of the back key while a state of the built-in device binds {@link Key#BACK}: the game
     * plays it as a key; otherwise the back key closes the game as without an adapter.
     *
     * @return {@code false} to veto the close, {@code true} to accept it.
     */
    @Override
    public boolean onCloseRequested()
    {
        boolean bound = false;
        for (int i = 0; i < states.size() && !bound; i++)
        {
            bound = !states.get(i).getBindings().getActions(Key.BACK).isEmpty();
        }
        return !bound;
    }
}
