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
package com.b3dgs.lionengine.showcase.fell.app.input;

import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GamepadSeats;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.ui.UiActions;

/**
 * The input of the game, as the scenes use it: what the player of each side asks its soldier, the buttons that pause,
 * confirm and leave, and the rumble (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * The keyboard plays both sides, each with its own keys ({@link PlayerKeys}), and two gamepads play the side their
 * player chose ({@link #setAuto(Side)}, {@link #setKeyboard(Side)}, {@link #setGamepad(Side, int)}, ADR-0521): the
 * left stick or the pad walks and aims, {@code START} pauses, and the buttons that attack, block and hop are those of
 * the player ({@link PadButtons}, ADR-0522). The keyboard and both gamepads play the menu. On a touch screen a
 * player alone has virtual buttons, hidden while a gamepad plays for it.
 * </p>
 *
 * <p>
 * An aim beyond half of its way, up or down, is high or low. Runtime thread only; reading the input of a step
 * allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Controls
{
    /** Part of the way of the aim from which it is high or low. */
    private static final double AIM_THRESHOLD = 0.5;
    /** The two sides. */
    private static final Side[] SIDES = Side.values();
    /** The seat of each side, for its keys and for its gamepad. */
    private static final Actions.Seat[] KEY_SETS =
    {
        Actions.FIRST, Actions.SECOND
    };

    /**
     * Returns the actions the game declares.
     *
     * @return The actions of its default bindings.
     */
    public static List<Action> getActions()
    {
        return Actions.createFirst(PlayerKeys.create()).getActions();
    }

    /** The keys of the two players, kept by the settings. */
    private final KeySlots keys;
    /** The buttons of the crimson player on a gamepad, kept by the settings. */
    private final KeySlots leftButtons;
    /** The buttons of the azure player on a gamepad, kept by the settings. */
    private final KeySlots rightButtons;
    /** Input of the keyboard, the pointer and, for the menu, both gamepads. */
    private final MenuInput input;
    /** The gamepads: each one plays a soldier through its own state. */
    private final GamepadSeats seats;
    /** Virtual buttons. */
    private final TouchPad touch;
    /** Who plays with what. */
    private final Seating seating;
    /** The gamepad slots, {@code null} where the platform has none. */
    private final InputDevice[] slots = new InputDevice[GamepadSeats.SEATS];
    /** The slots whose gamepad was plugged in at the last step. */
    private final boolean[] connected = new boolean[GamepadSeats.SEATS];
    /** The slots whose gamepad was unplugged at the last step. */
    private final boolean[] unplugged = new boolean[GamepadSeats.SEATS];
    /** The built-in device, {@code null} without one: it rumbles for the crimson player. */
    private InputDevice builtIn;
    /** The slot of the last gamepad used. */
    private int lastSlot;
    /** {@code true} while the last button pressed is one of a gamepad. */
    private boolean padUsed;
    /** {@code true} once the game is played on a touch screen. */
    private boolean touchScreen;
    /** {@code true} while one player alone fights, whom the virtual buttons are for. */
    private boolean alone;

    /**
     * Creates the input of the game.
     *
     * @param keys The keys of the two players ({@link PlayerKeys#create()}), kept: call {@link #apply()} after a
     *            change.
     * @param leftButtons The buttons of the crimson player ({@link PadButtons#create()}), kept as the keys.
     * @param rightButtons The buttons of the azure player, kept as the keys.
     */
    public Controls(KeySlots keys, KeySlots leftButtons, KeySlots rightButtons)
    {
        super();

        this.keys = keys;
        this.leftButtons = leftButtons;
        this.rightButtons = rightButtons;
        input = new MenuInput(Actions.createFirst(keys));
        final Bindings gamepad = Actions.createGamepad(leftButtons, rightButtons);
        seats = new GamepadSeats(new InputState(gamepad), gamepad);
        seating = new Seating(seats);
        touch = new TouchPad(input.getState());
    }

    /**
     * Takes the keys and the buttons of the players again, after a change.
     */
    public void apply()
    {
        input.setBindings(Actions.createFirst(keys));
        final Bindings gamepad = Actions.createGamepad(leftButtons, rightButtons);
        seats.getState(0).setBindings(gamepad);
        seats.setBindings(gamepad);
    }

    /**
     * Assigns the built-in device of the platform to the crimson player, whom it rumbles.
     *
     * @param device The device, the vibrator of the phone on Android.
     */
    public void attachBuiltIn(InputDevice device)
    {
        builtIn = device;
        input.getPlayer().assign(device);
    }

    /**
     * Attaches the gamepads: each one plays the menu and, for the player who has it, a soldier. A gamepad plugged in
     * later simply starts to play.
     *
     * @param devices The gamepad slots, in order; those after the second one are left unattached.
     */
    public void attachGamepads(List<InputDevice> devices)
    {
        seats.attach(devices);
        for (int slot = 0; slot < Math.min(slots.length, devices.size()); slot++)
        {
            slots[slot] = devices.get(slot);
            input.getPlayer().share(slots[slot]);
        }
    }

    /**
     * Gives a player its keys and the gamepad of its rank, the first one for the crimson player, or the other gamepad
     * when the opponent chose that one. A player alone, or whose opponent chose the keyboard, has any gamepad. This is
     * what both players have at first.
     *
     * @param side The side of the player.
     */
    public void setAuto(Side side)
    {
        seating.choose(side, Seating.AUTO);
    }

    /**
     * Gives a player the keyboard alone.
     *
     * @param side The side of the player.
     */
    public void setKeyboard(Side side)
    {
        seating.choose(side, Seating.KEYBOARD);
    }

    /**
     * Gives a player one gamepad alone; its keys play while that gamepad is not plugged in.
     *
     * @param side The side of the player.
     * @param slot The slot of the gamepad, {@code 0} or {@code 1}, not the one of the opponent.
     */
    public void setGamepad(Side side, int slot)
    {
        seating.choose(side, slot);
    }

    /**
     * Plays by touch: a player alone has virtual buttons.
     */
    public void enableTouch()
    {
        touchScreen = true;
    }

    /**
     * Tells whether the game is played on a touch screen, whose player taps rather than presses a key.
     *
     * @return {@code true} once {@link #enableTouch()} is called.
     */
    public boolean isTouch()
    {
        return touchScreen;
    }

    /**
     * Tells whether one player alone fights from now on, who may use the keys of both players and the virtual buttons.
     *
     * @param one {@code true} for a player against the computer, {@code false} otherwise and in the menu.
     */
    public void setAlone(boolean one)
    {
        alone = one;
        seating.setAlone(one);
        showButtons();
    }

    /**
     * Shows the virtual buttons to a player alone on a touch screen, while no gamepad plays for it.
     */
    private void showButtons()
    {
        touch.show(touchScreen && alone && !seating.isPadConnected(Side.LEFT));
    }

    /**
     * Advances the input by one step, before the scene.
     */
    public void advance()
    {
        showButtons();
        input.advance();
        seats.getState(0).advance();
        seats.advance();
        updateGamepads();
        touch.update(touchScreen, input.wasPressed(Actions.CLICK));
    }

    /**
     * Reads what the player of a side asks its soldier. An attack or a hop already asked for and not cleared since is
     * kept, so that none is lost while the fight holds still for a blow.
     *
     * @param side The side.
     * @param intent The intent of the side.
     */
    public void read(Side side, Intent intent)
    {
        intent.setWalk(0.0);
        intent.setBlock(false);
        double aim = 0.0;
        for (final Side set : SIDES)
        {
            if (seating.hasKeys(side, set))
            {
                aim = read(input.getState(), KEY_SETS[set.ordinal()], aim, intent);
            }
        }
        for (int slot = 0; slot < GamepadSeats.SEATS; slot++)
        {
            if (seating.hasPad(side, slot))
            {
                aim = read(seats.getState(slot), KEY_SETS[side.ordinal()], aim, intent);
            }
        }
        intent.setAim(getZone(aim));
    }

    /**
     * Adds what a seat asks for to an intent, the stronger of the two for the walk and for the aim.
     *
     * @param state The state of the seat.
     * @param seat The seat.
     * @param aim The aim of the seats read before.
     * @param intent The intent to fill.
     * @return The aim, from {@code -1} high to {@code 1} low.
     */
    private static double read(InputState state, Actions.Seat seat, double aim, Intent intent)
    {
        intent.setWalk(getStrongest(intent.getWalk(), state.getValue(seat.walk())));
        if (state.isDown(seat.block()))
        {
            intent.setBlock(true);
        }
        if (state.wasPressed(seat.attack()))
        {
            intent.setAttack(true);
        }
        if (state.wasPressed(seat.jump()))
        {
            intent.setJump(true);
        }
        return getStrongest(aim, state.getValue(seat.aim()));
    }

    /**
     * Returns the value of the larger magnitude.
     *
     * @param first The first value.
     * @param other The second value.
     * @return The first value, unless the second one is larger in magnitude.
     */
    private static double getStrongest(double first, double other)
    {
        return Math.abs(other) > Math.abs(first) ? other : first;
    }

    /**
     * Returns the zone aimed at.
     *
     * @param aim The aim, from {@code -1} high to {@code 1} low.
     * @return The zone.
     */
    private static Zone getZone(double aim)
    {
        final Zone zone;
        if (aim <= -AIM_THRESHOLD)
        {
            zone = Zone.HIGH;
        }
        else if (aim >= AIM_THRESHOLD)
        {
            zone = Zone.LOW;
        }
        else
        {
            zone = Zone.MID;
        }
        return zone;
    }

    /**
     * Takes the gamepads unplugged at this step, and the last device used.
     */
    private void updateGamepads()
    {
        boolean any = false;
        for (int slot = 0; slot < connected.length; slot++)
        {
            final boolean now = seats.isConnected(slot);
            unplugged[slot] = connected[slot] && !now;
            connected[slot] = now;
            any |= now;
            if (isUsed(seats.getState(slot)))
            {
                lastSlot = slot;
                padUsed = true;
            }
        }
        final int code = input.getState().getPressedCode();
        if (!any || InputCodes.isKey(code) || InputCodes.isPointer(code))
        {
            padUsed = false;
        }
    }

    /**
     * Tells whether a gamepad is used at this step.
     *
     * @param state The state of the gamepad.
     * @return {@code true} if a button was pressed or an axis pushed.
     */
    private static boolean isUsed(InputState state)
    {
        return state.getPressedCode() != InputState.NO_CODE || state.getPushedAxis() != InputState.NO_CODE;
    }

    /**
     * Tells whether the player used a gamepad last, to name its buttons rather than the keys.
     *
     * @return {@code true} from a button of a gamepad until a key, a click or a tap, or until no gamepad is plugged in.
     */
    public boolean isPadUsed()
    {
        return padUsed;
    }

    /**
     * Tells whether a gamepad plugged in plays for a player.
     *
     * @param side The side of the player.
     * @return {@code true} if one does, {@code false} if only the keys do.
     */
    public boolean hasGamepad(Side side)
    {
        return seating.isPadConnected(side);
    }

    /**
     * Tells whether a gamepad that plays for a player was unplugged at this step.
     *
     * @param side The side of the player.
     * @return {@code true} if one was.
     */
    public boolean wasUnplugged(Side side)
    {
        boolean lost = false;
        for (int slot = 0; slot < unplugged.length; slot++)
        {
            lost |= unplugged[slot] && seating.hasPad(side, slot);
        }
        return lost;
    }

    /**
     * Binds the button of a gamepad pressed at this step, while capturing, to a slot of buttons: {@code ESCAPE}, the
     * back key or the back button of a gamepad cancels; either ends the capture. Any other key or button is ignored.
     *
     * @param buttons The buttons of a player.
     * @param slot The slot captured.
     * @return {@code true} if the capture ended at this step.
     */
    public boolean captureButton(KeySlots buttons, int slot)
    {
        final int pressed = input.getState().getPressedCode();
        final int code = pressed == InputState.NO_CODE ? input.getState().getPushedAxis() : pressed;
        final boolean chosen = KeySlots.isButton(code);
        final boolean ended = chosen || code == Key.ESCAPE || code == Key.BACK || code == GamepadButton.BACK;
        if (chosen)
        {
            buttons.set(slot, code);
        }
        if (ended)
        {
            input.stopCapture();
        }
        return ended;
    }

    /**
     * Tells whether a gamepad asks at this step to give up the key being captured: {@code B} or its back button, which
     * are no key.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasCaptureCancelled()
    {
        final int code = input.getState().getPressedCode();
        return input.isCapturing() && (code == GamepadButton.B || code == GamepadButton.BACK);
    }

    /**
     * Tells whether the pause was pressed at this step: {@code P}, {@code START} or its virtual button.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasPause()
    {
        return input.wasPressed(Actions.PAUSE);
    }

    /**
     * Tells whether a player asked to leave a match going on at this step: {@code ESCAPE}, the back key of Android or
     * the back button of a gamepad, none of which plays.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasLeave()
    {
        return input.wasPressed(Actions.LEAVE);
    }

    /**
     * Tells whether the way back was pressed at this step: what {@link #wasLeave()} reads, or the button {@code B} of a
     * gamepad, which blocks while a match goes on.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasBack()
    {
        return input.wasPressed(Actions.BACK);
    }

    /**
     * Tells whether the confirmation was pressed at this step: {@code ENTER}, the button {@code A} of a gamepad, a
     * click, or a tap beside the virtual buttons.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasConfirm()
    {
        return input.wasPressed(Actions.CONFIRM) || touch.wasTapped();
    }

    /**
     * Shakes the devices of the player of a side; nothing when the player turned the rumble off or has none.
     *
     * @param side The side.
     * @param low The heavy motor, in {@code [0, 1]}.
     * @param high The light motor, in {@code [0, 1]}.
     * @param seconds The time, in seconds, positive.
     */
    public void rumble(Side side, double low, double high, double seconds)
    {
        if (isRumble())
        {
            for (int slot = 0; slot < slots.length; slot++)
            {
                if (seating.hasPad(side, slot) && (slot == lastSlot || !seating.isAnyPad(side)))
                {
                    rumble(slots[slot], low, high, seconds);
                }
            }
            if (side == Side.LEFT)
            {
                rumble(builtIn, low, high, seconds);
            }
        }
    }

    /**
     * Shakes a device that can.
     *
     * @param device The device, {@code null} for none.
     * @param low The heavy motor, in {@code [0, 1]}.
     * @param high The light motor, in {@code [0, 1]}.
     * @param seconds The time, in seconds, positive.
     */
    private static void rumble(InputDevice device, double low, double high, double seconds)
    {
        if (device != null && device.canRumble())
        {
            device.rumble(low, high, seconds);
        }
    }

    /**
     * Stops the devices of both players.
     */
    public void stopRumble()
    {
        input.getPlayer().stopRumble();
    }

    /**
     * Turns the rumble on or off, for both players.
     *
     * @param enabled {@code true} to rumble.
     */
    public void setRumble(boolean enabled)
    {
        input.getPlayer().setRumble(enabled);
    }

    /**
     * Tells whether the rumble is on.
     *
     * @return {@code true} if on.
     */
    public boolean isRumble()
    {
        return input.getPlayer().isRumbleEnabled();
    }

    /**
     * Turns the thumbs of the player by touch on or off, off during a pause.
     *
     * @param playing {@code true} while the match goes on.
     */
    public void setPlaying(boolean playing)
    {
        touch.setPlaying(playing);
    }

    /**
     * Draws the virtual controls, while one player fights by touch.
     *
     * @param game The game.
     * @param white A white image.
     * @param strings The texts of the game.
     * @param layer The layer of the controls, under the text and over another one of theirs.
     */
    public void renderTouch(ShowcaseGame game, Image white, GameStrings strings, int layer)
    {
        touch.render(game, white, strings, layer);
    }

    /**
     * Returns the actions that play the menu.
     *
     * @return The actions.
     */
    public static UiActions getMenuActions()
    {
        return new UiActions(Actions.UP,
                             Actions.DOWN,
                             Actions.LEFT,
                             Actions.RIGHT,
                             Actions.CONFIRM,
                             Actions.BACK,
                             Actions.CLICK);
    }

    /**
     * Returns the input of the keyboard, the pointer and, for the menu, both gamepads.
     *
     * @return The input.
     */
    public MenuInput getInput()
    {
        return input;
    }

    /**
     * Returns the gamepad seats, whose label tells the gamepads plugged in.
     *
     * @return The seats.
     */
    public GamepadSeats getSeats()
    {
        return seats;
    }
}
