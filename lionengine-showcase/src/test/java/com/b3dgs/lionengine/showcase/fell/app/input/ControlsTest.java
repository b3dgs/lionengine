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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * Tests of {@link Controls} and {@link PlayerKeys}: the keys of both players, a player alone with either set, the
 * gamepads, the keys changed, and the buttons that pause, confirm and leave.
 */
final class ControlsTest
{
    /** The keys of both players. */
    private final KeySlots keys = PlayerKeys.create();
    /** The buttons of the crimson player. */
    private final KeySlots leftButtons = PadButtons.create();
    /** The buttons of the azure player. */
    private final KeySlots rightButtons = PadButtons.create();
    /** The input. */
    private final Controls controls = new Controls(keys, leftButtons, rightButtons);
    /** The state of the keyboard. */
    private final InputState state = controls.getInput().getState();
    /** The events of the gamepads. */
    private final InboxSpy inbox = new InboxSpy();
    /** An intent. */
    private final Intent intent = new Intent();

    /**
     * Presses a code for a step and reads a side.
     *
     * @param side The side.
     * @param codes The codes, held.
     */
    private void press(Side side, int... codes)
    {
        for (final int code : codes)
        {
            state.press(code);
        }
        controls.advance();
        intent.clear();
        controls.read(side, intent);
    }

    /**
     * Releases codes.
     *
     * @param codes The codes.
     */
    private void release(int... codes)
    {
        for (final int code : codes)
        {
            state.release(code);
        }
        controls.advance();
    }

    /**
     * Creates a gamepad slot, with motors, not connected.
     *
     * @param index The index of the device.
     * @return The gamepad.
     */
    private FakeDevice createPad(int index)
    {
        final FakeDevice pad = new FakeDevice(inbox, new InputState(new BindingsBuilder().build()), index, false);
        pad.setMotors(true);
        return pad;
    }

    /**
     * Each key of a side does its part, and nothing on the other side.
     *
     * @param side The side.
     */
    @ParameterizedTest
    @EnumSource(Side.class)
    void testKeys(Side side)
    {
        final int[] codes = new int[PlayerKeys.COUNT];
        for (int key = 0; key < codes.length; key++)
        {
            codes[key] = keys.get(PlayerKeys.getSlot(side, key));
        }

        press(side, codes[PlayerKeys.WALK_LEFT], codes[PlayerKeys.AIM_HIGH], codes[PlayerKeys.ATTACK]);
        assertEquals(-1.0, intent.getWalk());
        assertEquals(Zone.HIGH, intent.getAim());
        assertTrue(intent.isAttack());
        assertFalse(intent.isBlock());
        assertFalse(intent.isJump());
        press(side.getOther());
        assertEquals(0.0, intent.getWalk());
        assertEquals(Zone.MID, intent.getAim());
        assertFalse(intent.isAttack());
        release(codes);

        press(side, codes[PlayerKeys.WALK_RIGHT], codes[PlayerKeys.AIM_LOW], codes[PlayerKeys.BLOCK]);
        assertEquals(1.0, intent.getWalk());
        assertEquals(Zone.LOW, intent.getAim());
        assertTrue(intent.isBlock());
        press(side, codes[PlayerKeys.JUMP]);
        assertTrue(intent.isJump());
        assertTrue(intent.isBlock());
        press(side);
        assertFalse(intent.isJump());
    }

    /**
     * An attack asked for stays in the intent until it is cleared, so that a hit stop loses none.
     */
    @Test
    void testKept()
    {
        press(Side.LEFT, Key.F, Key.H);
        release(Key.F, Key.H);
        controls.read(Side.LEFT, intent);

        assertTrue(intent.isAttack());
        assertTrue(intent.isJump());
    }

    /**
     * A player alone may use the keys of the other side.
     */
    @Test
    void testAlone()
    {
        press(Side.LEFT, Key.RIGHT, Key.J);
        assertEquals(0.0, intent.getWalk());
        assertFalse(intent.isAttack());
        release(Key.RIGHT, Key.J);

        controls.setAlone(true);
        press(Side.LEFT, Key.RIGHT, Key.UP, Key.J, Key.K, Key.L);
        assertEquals(1.0, intent.getWalk());
        assertEquals(Zone.HIGH, intent.getAim());
        assertTrue(intent.isAttack());
        assertTrue(intent.isBlock());
        assertTrue(intent.isJump());
    }

    /**
     * Each gamepad plays its own soldier, with the stick, the pad, the buttons and the triggers.
     */
    @Test
    void testGamepads()
    {
        final List<FakeDevice> pads = List.of(createPad(1), createPad(2));
        controls.attachGamepads(List.copyOf(pads));
        for (final Side side : Side.values())
        {
            final FakeDevice pad = pads.get(side.ordinal());
            pad.connect();
            pad.axis(GamepadAxis.LEFT_X, 1.0);
            pad.axis(GamepadAxis.RIGHT_TRIGGER, 1.0);
            pad.press(GamepadButton.X);
            pad.press(GamepadButton.A);
            inbox.deliverAll();
            press(side);
            assertEquals(1.0, intent.getWalk(), 1.0E-6);
            assertTrue(intent.isAttack());
            assertTrue(intent.isJump());
            assertTrue(intent.isBlock());
            press(side.getOther());
            assertEquals(0.0, intent.getWalk());
            assertFalse(intent.isBlock());
            assertTrue(controls.getSeats().isConnected(side.ordinal()));

            pad.axis(GamepadAxis.LEFT_X, 0.0);
            pad.axis(GamepadAxis.LEFT_Y, -1.0);
            pad.axis(GamepadAxis.RIGHT_TRIGGER, 0.0);
            inbox.deliverAll();
            press(side);
            assertEquals(Zone.HIGH, intent.getAim());
            assertFalse(intent.isBlock());
            pad.axis(GamepadAxis.LEFT_Y, 0.0);
            pad.press(GamepadButton.DPAD_DOWN);
            pad.press(GamepadButton.B);
            inbox.deliverAll();
            press(side);
            assertEquals(Zone.LOW, intent.getAim());
            assertTrue(intent.isBlock());
            assertTrue(controls.wasBack());
            assertFalse(controls.wasLeave());
            pad.disconnect();
            inbox.deliverAll();
            controls.advance();
        }
    }

    /**
     * Attaches two gamepads and plugs them in.
     *
     * @return The gamepads.
     */
    private List<FakeDevice> plug()
    {
        final List<FakeDevice> pads = List.of(createPad(1), createPad(2));
        controls.attachGamepads(List.copyOf(pads));
        pads.forEach(FakeDevice::connect);
        inbox.deliverAll();
        return pads;
    }

    /**
     * Tells whether a side attacks when a button of a gamepad is pressed.
     *
     * @param pad The gamepad.
     * @param side The side.
     * @return {@code true} if it attacks.
     */
    private boolean isAttack(FakeDevice pad, Side side)
    {
        pad.press(GamepadButton.X);
        inbox.deliverAll();
        press(side);
        pad.release(GamepadButton.X);
        inbox.deliverAll();
        controls.advance();
        return intent.isAttack();
    }

    /**
     * Tells whether a side attacks when a key is pressed.
     *
     * @param key The key.
     * @param side The side.
     * @return {@code true} if it attacks.
     */
    private boolean isAttack(int key, Side side)
    {
        press(side, key);
        release(key);
        return intent.isAttack();
    }

    /**
     * One player on the keyboard, the other on the gamepad, whatever their sides: each device plays one soldier, and
     * the player of the keyboard has both sets of keys.
     *
     * @param side The side of the player of the keyboard.
     */
    @ParameterizedTest
    @EnumSource(Side.class)
    void testKeyboardAndGamepad(Side side)
    {
        final FakeDevice pad = plug().get(0);
        controls.setKeyboard(side);
        controls.setGamepad(side.getOther(), 0);

        assertTrue(isAttack(pad, side.getOther()));
        assertFalse(isAttack(pad, side));
        for (final int key : new int[] {Key.F, Key.J})
        {
            assertTrue(isAttack(key, side));
            assertFalse(isAttack(key, side.getOther()));
        }
        assertFalse(controls.hasGamepad(side));
        assertTrue(controls.hasGamepad(side.getOther()));

        controls.rumble(side, 0.5, 0.5, 0.1);
        assertEquals(0, pad.getRumbleCount());
        controls.rumble(side.getOther(), 0.5, 0.5, 0.1);
        assertEquals(1, pad.getRumbleCount());
    }

    /**
     * The keys of a player take the place of the gamepad it chose while that one is not plugged in.
     */
    @Test
    void testUnplugged()
    {
        final FakeDevice pad = plug().get(0);
        controls.setGamepad(Side.LEFT, 0);
        controls.advance();
        assertFalse(isAttack(Key.F, Side.LEFT));
        assertTrue(isAttack(Key.F, Side.RIGHT));

        pad.disconnect();
        inbox.deliverAll();
        controls.advance();
        assertTrue(controls.wasUnplugged(Side.LEFT));
        assertFalse(controls.wasUnplugged(Side.RIGHT));
        controls.advance();
        assertFalse(controls.wasUnplugged(Side.LEFT));
        assertTrue(isAttack(Key.F, Side.LEFT));
        assertFalse(isAttack(Key.F, Side.RIGHT));
    }

    /**
     * A player left on the default takes the other gamepad when the opponent chose the one of its rank.
     */
    @Test
    void testOtherGamepad()
    {
        final List<FakeDevice> pads = plug();
        controls.setGamepad(Side.RIGHT, 0);

        assertTrue(isAttack(pads.get(0), Side.RIGHT));
        assertFalse(isAttack(pads.get(0), Side.LEFT));
        assertTrue(isAttack(pads.get(1), Side.LEFT));
        assertFalse(isAttack(pads.get(1), Side.RIGHT));
        assertTrue(isAttack(Key.F, Side.LEFT));

        controls.setAuto(Side.RIGHT);
        assertTrue(isAttack(pads.get(0), Side.LEFT));
        assertTrue(isAttack(pads.get(1), Side.RIGHT));
    }

    /**
     * A player left on the default has any gamepad, besides its keys, when the opponent chose the keyboard: the only
     * one plugged in, whatever its slot, or both, and only the one in its hands rumbles.
     *
     * @param side The side of the player of the keyboard.
     */
    @ParameterizedTest
    @EnumSource(Side.class)
    void testAnyGamepadAgainstKeyboard(Side side)
    {
        final List<FakeDevice> pads = plug();
        final Side other = side.getOther();
        controls.setKeyboard(side);
        for (final FakeDevice pad : pads)
        {
            assertTrue(isAttack(pad, other));
            assertFalse(isAttack(pad, side));
        }
        controls.rumble(other, 0.5, 0.5, 0.1);
        assertEquals(0, pads.get(0).getRumbleCount());
        assertEquals(1, pads.get(1).getRumbleCount());
        assertTrue(isAttack(Key.F, Side.LEFT));
        assertFalse(isAttack(Key.F, Side.RIGHT));

        for (int slot = 0; slot < pads.size(); slot++)
        {
            pads.get(slot).disconnect();
            inbox.deliverAll();
            controls.advance();
            assertTrue(controls.wasUnplugged(other));
            assertFalse(controls.wasUnplugged(side));
            assertEquals(slot == 0, controls.hasGamepad(other));
        }
    }

    /**
     * A player alone has any gamepad, and only the one in its hands rumbles; one who chose the keyboard has none.
     */
    @Test
    void testAloneGamepads()
    {
        final List<FakeDevice> pads = plug();
        controls.setAlone(true);
        assertTrue(isAttack(pads.get(0), Side.LEFT));
        assertTrue(isAttack(pads.get(1), Side.LEFT));
        controls.rumble(Side.LEFT, 0.5, 0.5, 0.1);
        assertEquals(0, pads.get(0).getRumbleCount());
        assertEquals(1, pads.get(1).getRumbleCount());

        controls.setKeyboard(Side.LEFT);
        assertFalse(isAttack(pads.get(0), Side.LEFT));
        assertTrue(isAttack(Key.J, Side.LEFT));
    }

    /**
     * The buttons a player chose play its soldier on whatever gamepad it has, once taken; those left free attack and
     * block as before, and the other player keeps its own.
     */
    @Test
    void testButtonsChanged()
    {
        final List<FakeDevice> pads = plug();
        leftButtons.set(PadButtons.ATTACK, GamepadButton.RIGHT_SHOULDER);
        leftButtons.set(PadButtons.JUMP, GamepadButton.Y);
        controls.apply();
        for (int slot = 0; slot < pads.size(); slot++)
        {
            final FakeDevice pad = pads.get(slot);
            controls.setGamepad(Side.LEFT, slot);
            assertFalse(isAttack(pad, Side.LEFT), "X is free");
            pad.press(GamepadButton.RIGHT_SHOULDER);
            inbox.deliverAll();
            press(Side.LEFT);
            assertTrue(intent.isAttack());
            assertFalse(intent.isBlock());
            pad.release(GamepadButton.RIGHT_SHOULDER);
            pad.press(GamepadButton.Y);
            pad.axis(GamepadAxis.LEFT_TRIGGER, 1.0);
            inbox.deliverAll();
            press(Side.LEFT);
            assertFalse(intent.isAttack());
            assertTrue(intent.isJump());
            assertTrue(intent.isBlock());
            pad.release(GamepadButton.Y);
            pad.axis(GamepadAxis.LEFT_TRIGGER, 0.0);
            inbox.deliverAll();
            controls.advance();
            assertTrue(isAttack(pads.get(1 - slot), Side.RIGHT));
        }
    }

    /**
     * Either gamepad pauses, confirms and leaves, and the last device used is told until another one is.
     */
    @Test
    void testPadUsed()
    {
        final List<FakeDevice> pads = plug();
        controls.advance();
        assertFalse(controls.isPadUsed());
        for (final FakeDevice pad : pads)
        {
            pad.press(GamepadButton.START);
            pad.press(GamepadButton.A);
            pad.press(GamepadButton.BACK);
            inbox.deliverAll();
            controls.advance();
            assertTrue(controls.wasPause());
            assertTrue(controls.wasConfirm());
            assertTrue(controls.wasLeave());
            assertTrue(controls.wasBack());
            assertTrue(controls.isPadUsed());
            pad.release(GamepadButton.START);
            pad.release(GamepadButton.A);
            pad.release(GamepadButton.BACK);
            inbox.deliverAll();
            press(Side.LEFT, Key.F);
            assertFalse(controls.isPadUsed());
            release(Key.F);
        }
        pads.get(0).axis(GamepadAxis.LEFT_Y, 1.0);
        inbox.deliverAll();
        controls.advance();
        assertTrue(controls.isPadUsed());
        pads.forEach(FakeDevice::disconnect);
        inbox.deliverAll();
        controls.advance();
        assertFalse(controls.isPadUsed());
    }

    /**
     * Each soldier rumbles the gamepad of its player, unless the rumble is off; the pause stops both.
     */
    @Test
    void testRumble()
    {
        final List<FakeDevice> pads = List.of(createPad(1), createPad(2));
        controls.rumble(Side.RIGHT, 0.5, 0.5, 0.1);
        controls.stopRumble();
        controls.attachGamepads(List.copyOf(pads));
        pads.forEach(FakeDevice::connect);
        inbox.deliverAll();

        controls.rumble(Side.LEFT, 0.5, 0.25, 0.1);
        assertEquals(1, pads.get(0).getRumbleCount());
        assertEquals(0, pads.get(1).getRumbleCount());
        controls.rumble(Side.RIGHT, 0.5, 0.25, 0.1);
        assertEquals(1, pads.get(1).getRumbleCount());
        assertEquals(0.5, pads.get(1).getRumbleLow());

        controls.setRumble(false);
        assertFalse(controls.isRumble());
        controls.rumble(Side.LEFT, 0.5, 0.25, 0.1);
        controls.rumble(Side.RIGHT, 0.5, 0.25, 0.1);
        assertEquals(1, pads.get(0).getRumbleCount());
        assertEquals(1, pads.get(1).getRumbleCount());
        controls.setRumble(true);
        assertTrue(controls.isRumble());
    }

    /**
     * The built-in device of a phone rumbles the crimson player; without a gamepad slot nothing else is attached.
     */
    @Test
    void testBuiltIn()
    {
        final FakeDevice phone = createPad(1);
        controls.attachGamepads(List.of());
        controls.attachBuiltIn(phone);
        phone.connect();
        inbox.deliverAll();

        controls.rumble(Side.LEFT, 0.5, 0.25, 0.1);

        assertEquals(1, phone.getRumbleCount());
    }

    /**
     * A key changed plays once the bindings are taken again; given to a player, the pause key pauses no more.
     */
    @Test
    void testChange()
    {
        keys.set(PlayerKeys.getSlot(Side.LEFT, PlayerKeys.ATTACK), Key.P);
        press(Side.LEFT, Key.P);
        assertFalse(intent.isAttack());
        assertTrue(controls.wasPause());
        release(Key.P);

        controls.apply();
        press(Side.LEFT, Key.P);
        assertTrue(intent.isAttack());
        assertFalse(controls.wasPause());
    }

    /**
     * A key taken from the other player gives it the key it replaces: two players never share one.
     */
    @Test
    void testSwap()
    {
        keys.set(PlayerKeys.getSlot(Side.LEFT, PlayerKeys.BLOCK), Key.K);

        assertEquals(Key.K, keys.get(PlayerKeys.getSlot(Side.LEFT, PlayerKeys.BLOCK)));
        assertEquals(Key.G, keys.get(PlayerKeys.getSlot(Side.RIGHT, PlayerKeys.BLOCK)));
    }

    /**
     * The keys of a match that is no part of the fight: the pause, the way out, which is also the way back, and the
     * confirmation, by its key or a click.
     */
    @Test
    void testButtons()
    {
        press(Side.LEFT, Key.P);
        assertTrue(controls.wasPause());
        press(Side.LEFT, Key.ESCAPE);
        assertTrue(controls.wasLeave());
        assertTrue(controls.wasBack());
        assertFalse(controls.wasPause());
        press(Side.LEFT, Key.ENTER);
        assertTrue(controls.wasConfirm());
        assertFalse(controls.wasBack());
        press(Side.LEFT);
        assertFalse(controls.wasConfirm());
        press(Side.LEFT, PointerButton.LEFT);
        assertTrue(controls.wasConfirm());
        assertFalse(controls.isTouch());
    }

    /**
     * The game declares the actions of its default bindings, all different.
     */
    @Test
    void testActions()
    {
        assertEquals(2 * Actions.Seat.COUNT + 9, Controls.getActions().size());
        assertEquals(Controls.getActions().size(), Controls.getActions().stream().distinct().count());
        assertTrue(Controls.getActions().contains(Actions.SECOND.attack()));
    }

    /**
     * Reading a step allocates nothing.
     */
    @Test
    void testAllocation()
    {
        state.press(Key.D);
        final Runnable round = () ->
        {
            for (int i = 0; i < 1000; i++)
            {
                controls.advance();
                controls.read(Side.LEFT, intent);
                controls.read(Side.RIGHT, intent);
                controls.wasConfirm();
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
    }
}
