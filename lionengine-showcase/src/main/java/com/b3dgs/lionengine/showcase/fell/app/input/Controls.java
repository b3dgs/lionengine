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
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.GamepadSeats;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.ui.UiActions;

/**
 * The input of the game, as the scenes use it: what the player of each side asks its soldier, the buttons that pause,
 * confirm and leave, and the rumble (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * The keyboard plays both sides, each with its own keys ({@link PlayerKeys}); a player alone may use either set. The
 * first gamepad plays the crimson soldier and the menu, the second one the azure soldier ({@link GamepadSeats}): the
 * left stick or the pad walks and aims, {@code X} or {@code Y} attacks, {@code B}, the right shoulder or a trigger
 * blocks, {@code A} hops and {@code START} pauses. On a touch screen a player alone has virtual buttons, hidden while
 * the first gamepad is connected.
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
    /** The second gamepad, by slot. */
    private static final int SECOND = 1;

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
    /** Input of the keyboard, the pointer and the first gamepad. */
    private final MenuInput input;
    /** The gamepad seats: the first gamepad plays through {@link #input}, the second one through its own state. */
    private final GamepadSeats seats;
    /** Virtual buttons. */
    private final TouchPad touch;
    /** The second gamepad, {@code null} without one: it rumbles for the azure player. */
    private InputDevice secondDevice;
    /** {@code true} once the game is played on a touch screen. */
    private boolean touchScreen;
    /** {@code true} while one player alone fights, whom the virtual buttons are for. */
    private boolean alone;

    /**
     * Creates the input of the game.
     *
     * @param keys The keys of the two players ({@link PlayerKeys#create()}), kept: call {@link #apply()} after a
     *            change.
     */
    public Controls(KeySlots keys)
    {
        super();

        this.keys = keys;
        input = new MenuInput(Actions.createFirst(keys));
        seats = new GamepadSeats(input.getState(), Actions.createSecond());
        touch = new TouchPad(input.getState());
    }

    /**
     * Takes the keys of the players again, after a change.
     */
    public void apply()
    {
        input.setBindings(Actions.createFirst(keys));
    }

    /**
     * Assigns the built-in device of the platform to the crimson player, whom it rumbles.
     *
     * @param device The device, the vibrator of the phone on Android.
     */
    public void attachBuiltIn(InputDevice device)
    {
        input.getPlayer().assign(device);
    }

    /**
     * Gives the first gamepad to the crimson player and the second one to the azure player; a gamepad plugged in later
     * simply starts to play.
     *
     * @param slots The gamepad slots, in order.
     */
    public void attachGamepads(List<InputDevice> slots)
    {
        if (!slots.isEmpty())
        {
            input.getPlayer().assign(slots.get(0));
        }
        if (slots.size() > SECOND)
        {
            secondDevice = slots.get(SECOND);
        }
        seats.attach(slots);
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
        showButtons();
    }

    /**
     * Shows the virtual buttons to a player alone on a touch screen, while no gamepad is connected.
     */
    private void showButtons()
    {
        touch.show(touchScreen && alone && !input.getPlayer().isGamepadConnected());
    }

    /**
     * Advances the input by one step, before the scene.
     */
    public void advance()
    {
        showButtons();
        input.advance();
        seats.advance();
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
        final InputState first = input.getState();
        if (side == Side.LEFT)
        {
            read(first, Actions.FIRST, first, alone ? Actions.SECOND : Actions.FIRST, intent);
        }
        else
        {
            read(first, Actions.SECOND, seats.getState(SECOND), Actions.FIRST, intent);
        }
    }

    /**
     * Reads a soldier from two seats at once, the stronger of the two for the walk and for the aim.
     *
     * @param one The first state.
     * @param oneSeat The seat of the first state.
     * @param other The second state.
     * @param otherSeat The seat of the second state.
     * @param intent The intent to fill.
     */
    private static void read(InputState one, Actions.Seat oneSeat, InputState other, Actions.Seat otherSeat,
                             Intent intent)
    {
        intent.setWalk(getStrongest(one.getValue(oneSeat.walk()), other.getValue(otherSeat.walk())));
        intent.setAim(getZone(getStrongest(one.getValue(oneSeat.aim()), other.getValue(otherSeat.aim()))));
        intent.setBlock(one.isDown(oneSeat.block()) || other.isDown(otherSeat.block()));
        if (one.wasPressed(oneSeat.attack()) || other.wasPressed(otherSeat.attack()))
        {
            intent.setAttack(true);
        }
        if (one.wasPressed(oneSeat.jump()) || other.wasPressed(otherSeat.jump()))
        {
            intent.setJump(true);
        }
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
     * Tells whether an action was pressed at this step by either player.
     *
     * @param action The action, of both states.
     * @return {@code true} if pressed.
     */
    private boolean wasPressed(Action action)
    {
        return input.wasPressed(action) || seats.getState(SECOND).wasPressed(action);
    }

    /**
     * Tells whether the pause was pressed at this step: {@code P}, {@code START} or its virtual button.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasPause()
    {
        return wasPressed(Actions.PAUSE);
    }

    /**
     * Tells whether a player asked to leave a match going on at this step: {@code ESCAPE}, the back key of Android or
     * the back button of a gamepad, none of which plays.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasLeave()
    {
        return wasPressed(Actions.LEAVE);
    }

    /**
     * Tells whether the way back was pressed at this step: what {@link #wasLeave()} reads, or the button {@code B} of a
     * gamepad, which blocks while a match goes on.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasBack()
    {
        return wasPressed(Actions.BACK);
    }

    /**
     * Tells whether the confirmation was pressed at this step: {@code ENTER}, the button {@code A} of a gamepad, a
     * click, or a tap beside the virtual buttons.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasConfirm()
    {
        return wasPressed(Actions.CONFIRM) || touch.wasTapped();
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
        if (side == Side.LEFT)
        {
            input.getPlayer().rumble(low, high, seconds);
        }
        else if (secondDevice != null && isRumble() && secondDevice.canRumble())
        {
            secondDevice.rumble(low, high, seconds);
        }
    }

    /**
     * Stops the devices of both players.
     */
    public void stopRumble()
    {
        input.getPlayer().stopRumble();
        if (secondDevice != null)
        {
            secondDevice.stopRumble();
        }
    }

    /**
     * Turns the rumble on or off, for both players.
     *
     * @param enabled {@code true} to rumble.
     */
    public void setRumble(boolean enabled)
    {
        input.getPlayer().setRumble(enabled);
        if (!enabled)
        {
            stopRumble();
        }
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
     * Draws the virtual buttons while they are shown.
     *
     * @param commands The render commands.
     * @param white A white image.
     * @param text The text drawer of the game.
     * @param strings The texts of the game, for the labels.
     * @param layer The layer to draw on, under the text; the layer under it is drawn on too.
     */
    public void renderTouch(CommandBuffer commands, Image white, GameText text, GameStrings strings, int layer)
    {
        touch.render(commands, white, text, strings, layer);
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
     * Returns the input of the keyboard, the pointer and the first gamepad.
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
