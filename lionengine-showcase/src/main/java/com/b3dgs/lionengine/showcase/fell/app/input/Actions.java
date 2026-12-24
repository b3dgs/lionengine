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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The actions of the game and what is bound to them.
 *
 * <p>
 * A soldier is played by five actions ({@link Seat}). The keyboard plays two of them on the first input state, the seat
 * {@link #FIRST} of the crimson player and the seat {@link #SECOND} of the azure one; a gamepad plays the seat
 * {@link #FIRST} of its own state, so that both gamepads have the same buttons. The menu keys are fixed.
 * </p>
 */
final class Actions
{
    /** The seat of the first player of an input state: its keys, the gamepad and the virtual buttons. */
    static final Seat FIRST = Seat.create(0, "");
    /** The seat of the second player on the keyboard. */
    static final Seat SECOND = Seat.create(Seat.COUNT, "2");
    /** Menu: previous option. */
    static final Action UP = Action.digital(2 * Seat.COUNT, "up");
    /** Menu: next option. */
    static final Action DOWN = Action.digital(UP.id() + 1, "down");
    /** Menu: previous value. */
    static final Action LEFT = Action.digital(DOWN.id() + 1, "left");
    /** Menu: next value. */
    static final Action RIGHT = Action.digital(LEFT.id() + 1, "right");
    /** Menu: activate the option; in a match: resume, or fight again. */
    static final Action CONFIRM = Action.digital(RIGHT.id() + 1, "confirm");
    /** Menu: the way back; during a pause or after a match: back to the menu. */
    static final Action BACK = Action.digital(CONFIRM.id() + 1, "back");
    /** In a match going on: pause; it holds no button that plays. */
    static final Action LEAVE = Action.digital(BACK.id() + 1, "leave");
    /** Pause or resume. */
    static final Action PAUSE = Action.digital(LEAVE.id() + 1, "pause");
    /** Button of the pointer. */
    static final Action CLICK = Action.digital(PAUSE.id() + 1, "click");

    /**
     * Builds the bindings of the keyboard, the pointer and the first gamepad.
     *
     * @param keys The keys of the two players.
     * @return The bindings.
     */
    static Bindings createFirst(KeySlots keys)
    {
        final BindingsBuilder builder = new BindingsBuilder();
        bindKeys(builder, FIRST, keys, Side.LEFT);
        bindKeys(builder, SECOND, keys, Side.RIGHT);
        bindGamepad(builder);
        builder.bind(UP, Key.UP, GamepadButton.DPAD_UP)
               .bind(DOWN, Key.DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, Key.LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT)
               .bindNegative(UP, GamepadAxis.LEFT_Y)
               .bind(DOWN, GamepadAxis.LEFT_Y)
               .bindNegative(LEFT, GamepadAxis.LEFT_X)
               .bind(RIGHT, GamepadAxis.LEFT_X)
               .bind(CONFIRM, Key.ENTER)
               .bind(BACK, Key.ESCAPE, Key.BACK)
               .bind(LEAVE, Key.ESCAPE, Key.BACK)
               .bind(CLICK, PointerButton.LEFT);
        if (!isUsed(keys, Key.P))
        {
            builder.bind(PAUSE, Key.P);
        }
        return builder.build();
    }

    /**
     * Builds the bindings of the second gamepad.
     *
     * @return The bindings.
     */
    static Bindings createSecond()
    {
        final BindingsBuilder builder = new BindingsBuilder();
        bindGamepad(builder);
        return builder.build();
    }

    /**
     * Binds the keys of a player to a seat.
     *
     * @param builder The builder.
     * @param seat The seat.
     * @param keys The keys of the two players.
     * @param side The side of the player.
     */
    private static void bindKeys(BindingsBuilder builder, Seat seat, KeySlots keys, Side side)
    {
        builder.bindNegative(seat.walk(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.WALK_LEFT)))
               .bind(seat.walk(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.WALK_RIGHT)))
               .bindNegative(seat.aim(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.AIM_HIGH)))
               .bind(seat.aim(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.AIM_LOW)))
               .bind(seat.attack(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.ATTACK)))
               .bind(seat.block(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.BLOCK)))
               .bind(seat.jump(), keys.get(PlayerKeys.getSlot(side, PlayerKeys.JUMP)));
    }

    /**
     * Binds a gamepad to the first seat of its state, and to the buttons that pause, confirm and leave.
     *
     * @param builder The builder.
     */
    private static void bindGamepad(BindingsBuilder builder)
    {
        builder.bind(FIRST.walk(), GamepadAxis.LEFT_X, GamepadButton.DPAD_RIGHT)
               .bindNegative(FIRST.walk(), GamepadButton.DPAD_LEFT)
               .bind(FIRST.aim(), GamepadAxis.LEFT_Y, GamepadButton.DPAD_DOWN)
               .bindNegative(FIRST.aim(), GamepadButton.DPAD_UP)
               .bind(FIRST.attack(), GamepadButton.X, GamepadButton.Y)
               .bind(FIRST.block(),
                     GamepadButton.B,
                     GamepadButton.RIGHT_SHOULDER,
                     GamepadAxis.RIGHT_TRIGGER,
                     GamepadAxis.LEFT_TRIGGER)
               .bind(FIRST.jump(), GamepadButton.A)
               .bind(CONFIRM, GamepadButton.A)
               .bind(BACK, GamepadButton.B, GamepadButton.BACK)
               .bind(LEAVE, GamepadButton.BACK)
               .bind(PAUSE, GamepadButton.START);
    }

    /**
     * Tells whether a player has a key.
     *
     * @param keys The keys of the two players.
     * @param code The key code.
     * @return {@code true} if a slot holds it.
     */
    private static boolean isUsed(KeySlots keys, int code)
    {
        boolean used = false;
        for (int slot = 0; slot < keys.size(); slot++)
        {
            used |= keys.get(slot) == code;
        }
        return used;
    }

    /**
     * Private constructor.
     */
    private Actions()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The actions that play a soldier.
     *
     * @param walk Walks: negative to the left, positive to the right.
     * @param aim Aims: negative high, positive low.
     * @param attack Attacks.
     * @param block Blocks while held.
     * @param jump Hops.
     */
    record Seat(Action walk, Action aim, Action attack, Action block, Action jump)
    {
        /** Number of actions of a seat. */
        static final int COUNT = 5;

        /**
         * Creates the actions of a seat.
         *
         * @param first The identifier of its first action.
         * @param suffix The end of the names of its actions.
         * @return The seat.
         */
        static Seat create(int first, String suffix)
        {
            final Action walk = Action.analog(first, "walk" + suffix);
            final Action aim = Action.analog(walk.id() + 1, "aim" + suffix);
            final Action attack = Action.digital(aim.id() + 1, "attack" + suffix);
            final Action block = Action.digital(attack.id() + 1, "block" + suffix);
            return new Seat(walk, aim, attack, block, Action.digital(block.id() + 1, "jump" + suffix));
        }
    }
}
