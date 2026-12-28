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
package com.b3dgs.lionengine.multiplayer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test the input frames: the quantization of the analog values and its round trips, the bytes of the wire layout,
 * the round trip of the action states through a frame, the readers and their refusals, and the operations of the
 * missing, late and release rules (REQ-MP-009, ADR-0038 section 6, ADR-0118).
 */
final class InputFrameTest
{
    /** Half a quantization step. */
    private static final double HALF_STEP = 0.5 / InputFrame.SCALE;

    /**
     * Creates a layout of digital then analog actions.
     *
     * @param digital The digital actions, ids from {@code 0}.
     * @param analog The analog actions, ids after the digital ones.
     * @return The actions.
     */
    private static List<Action> layout(int digital, int analog)
    {
        final List<Action> actions = new ArrayList<>();
        for (int i = 0; i < digital; i++)
        {
            actions.add(new Action(i, "d" + i, ActionKind.DIGITAL));
        }
        for (int i = 0; i < analog; i++)
        {
            actions.add(new Action(digital + i, "a" + i, ActionKind.ANALOG));
        }
        return actions;
    }

    /**
     * Returns the wire bytes of a frame.
     *
     * @param frame The frame.
     * @return The bytes.
     */
    private static byte[] bytes(InputFrame frame)
    {
        final byte[] bytes = new byte[frame.getSize()];
        frame.writeTo(bytes, 0);
        return bytes;
    }

    /**
     * Every quantized value comes back from its decoded value, and every value is within half a step of its decoded
     * quantization, symmetric around {@code 0}.
     */
    @Test
    void testQuantizeRoundTrip()
    {
        for (int q = -InputFrame.SCALE; q <= InputFrame.SCALE; q++)
        {
            assertEquals(q, InputFrame.quantize(InputFrame.dequantize(q)));
        }
        for (int i = -10_000; i <= 10_000; i++)
        {
            final double value = i / 10_000.0;
            final int q = InputFrame.quantize(value);
            assertTrue(Math.abs(InputFrame.dequantize(q) - value) <= HALF_STEP, () -> "value " + value);
            assertEquals(-q, InputFrame.quantize(-value));
        }
        assertEquals(InputFrame.SCALE, InputFrame.quantize(1.0));
        assertEquals(-InputFrame.SCALE, InputFrame.quantize(-1.0));
        assertEquals(0, InputFrame.quantize(-0.0));
        assertEquals(0, InputFrame.quantize(HALF_STEP * 0.99));
        assertEquals(1, InputFrame.quantize(HALF_STEP * 1.01));
        assertEquals(1.0, InputFrame.dequantize(InputFrame.SCALE));
    }

    /**
     * A value out of {@code [-1, 1]} or not a number, and a quantized value out of {@code [-32767, 32767]}, are
     * refused.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, 1.000_001, -1.000_001, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testQuantizeRefused(double value)
    {
        assertThrows(IllegalArgumentException.class, () -> InputFrame.quantize(value));
        assertThrows(IllegalArgumentException.class, () -> InputFrame.dequantize(InputFrame.SCALE + 1));
        assertThrows(IllegalArgumentException.class, () -> InputFrame.dequantize(-InputFrame.SCALE - 1));
    }

    /**
     * The size of a frame is 3 bits per digital action rounded up to a byte, plus 2 bytes per analog action.
     */
    @Test
    void testSize()
    {
        assertEquals(0, new InputFrame(List.of()).getSize());
        assertEquals(1, new InputFrame(layout(1, 0)).getSize());
        assertEquals(1, new InputFrame(layout(2, 0)).getSize());
        assertEquals(2, new InputFrame(layout(3, 0)).getSize());
        assertEquals(3, new InputFrame(layout(8, 0)).getSize());
        assertEquals(4, new InputFrame(layout(0, 2)).getSize());
        assertEquals(6, new InputFrame(TestInputs.ACTIONS).getSize());
        assertEquals(24 + 32, new InputFrame(layout(64, 16)).getSize());
    }

    /**
     * The bytes of a frame follow the wire layout: the 3 bits of each digital action from the lowest bit, then each
     * analog value on two bytes, high byte first.
     */
    @Test
    void testBytes()
    {
        final List<Action> actions = layout(3, 2);
        final ActionFrame source = new ActionFrame(actions);
        source.setDigital(actions.get(0), true, false, false);
        source.setDigital(actions.get(1), false, true, false);
        source.setDigital(actions.get(2), false, true, true);
        source.setValue(actions.get(3), InputFrame.dequantize(1));
        source.setValue(actions.get(4), InputFrame.dequantize(-2));
        final InputFrame frame = new InputFrame(actions);
        frame.set(7, source);

        assertArrayEquals(new byte[]
        {
            (byte) 0b1001_0001, 0b0000_0001, 0, 1, (byte) 0xFF, (byte) 0xFE
        }, bytes(frame));
        assertEquals(7, frame.getTick());
        assertTrue(frame.getLayout().isValid(bytes(frame), 0));
    }

    /**
     * The action states of a step go through a frame: every combination of the three digital bits is kept, an analog
     * value comes back quantized, and the actions an action frame declares beyond the layout are left unchanged.
     */
    @Test
    void testSetDecode()
    {
        final List<Action> actions = layout(8, 3);
        final List<Action> wider = new ArrayList<>(actions);
        final Action extra = new Action(20, "extra", ActionKind.DIGITAL);
        wider.add(extra);
        final ActionFrame source = new ActionFrame(wider);
        for (int i = 0; i < 8; i++)
        {
            source.setDigital(actions.get(i), (i & 1) != 0, (i & 2) != 0, (i & 4) != 0);
        }
        final double[] values =
        {
            0.123_456_789, -0.987_654_321, 1.0
        };
        for (int i = 0; i < values.length; i++)
        {
            source.setValue(actions.get(8 + i), values[i]);
        }
        source.setDigital(extra, true, true, false);
        final InputFrame frame = new InputFrame(actions);
        frame.set(3, source);
        final ActionFrame target = new ActionFrame(wider);
        target.setDigital(extra, false, false, true);
        frame.decode(target);

        for (int i = 0; i < 8; i++)
        {
            final Action action = actions.get(i);
            assertEquals(source.isDown(action), target.isDown(action));
            assertEquals(source.wasPressed(action), target.wasPressed(action));
            assertEquals(source.wasReleased(action), target.wasReleased(action));
            assertEquals(source.isDown(action), frame.isDown(action));
            assertEquals(source.wasPressed(action), frame.wasPressed(action));
            assertEquals(source.wasReleased(action), frame.wasReleased(action));
        }
        for (int i = 0; i < values.length; i++)
        {
            final Action action = actions.get(8 + i);
            final double decoded = InputFrame.dequantize(InputFrame.quantize(values[i]));
            assertEquals(decoded, target.getValue(action));
            assertEquals(decoded, frame.getValue(action));
            assertEquals(InputFrame.quantize(values[i]), frame.getQuantized(action));
        }
        assertTrue(target.wasReleased(extra));
        assertFalse(target.isDown(extra));
    }

    /**
     * The readers refuse an action that is {@code null}, not declared or of the other kind.
     */
    @Test
    void testReadersRefused()
    {
        final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
        final Action stranger = new Action(9, "stranger", ActionKind.DIGITAL);
        final Action renamed = new Action(0, "leap", ActionKind.DIGITAL);

        assertThrows(IllegalArgumentException.class, () -> frame.isDown(null));
        assertThrows(IllegalArgumentException.class, () -> frame.isDown(stranger));
        assertThrows(IllegalArgumentException.class, () -> frame.wasPressed(renamed));
        assertThrows(IllegalArgumentException.class, () -> frame.wasReleased(TestInputs.STEER));
        assertThrows(IllegalArgumentException.class, () -> frame.getValue(TestInputs.JUMP));
        assertThrows(IllegalArgumentException.class, () -> frame.getQuantized(stranger));
        assertFalse(frame.isDown(TestInputs.JUMP));
        assertEquals(0.0, frame.getValue(TestInputs.STEER));
        assertEquals(InputFrame.NO_TICK, frame.getTick());
    }

    /**
     * Setting a frame refuses a tick below {@link InputFrame#NO_TICK} and an action frame that is {@code null} or
     * lacks an action of the layout, leaving the frame unchanged; decoding refuses the same frames.
     */
    @Test
    void testSetRefused()
    {
        final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
        final ActionFrame full = new ActionFrame(TestInputs.ACTIONS);
        full.setDigital(TestInputs.JUMP, true, true, false);
        frame.set(4, full);
        final ActionFrame partial = new ActionFrame(List.of(TestInputs.JUMP, TestInputs.FIRE));
        final byte[] before = bytes(frame);

        assertThrows(IllegalArgumentException.class, () -> frame.set(-2, full));
        assertThrows(IllegalArgumentException.class, () -> frame.set(5, null));
        assertThrows(IllegalArgumentException.class, () -> frame.set(5, partial));
        assertThrows(IllegalArgumentException.class, () -> frame.decode(null));
        assertThrows(IllegalArgumentException.class, () -> frame.decode(partial));
        assertArrayEquals(before, bytes(frame));
        assertEquals(4, frame.getTick());
        frame.set(InputFrame.NO_TICK, full);
        assertEquals(InputFrame.NO_TICK, frame.getTick());
    }

    /**
     * A layout with {@code null}, a repeated id or name, or too many actions of a kind is refused.
     */
    @Test
    void testLayoutRefused()
    {
        final List<Action> repeatedId = List.of(TestInputs.JUMP, new Action(0, "other", ActionKind.DIGITAL));
        final List<Action> repeatedName = List.of(TestInputs.JUMP, new Action(5, "jump", ActionKind.ANALOG));
        final List<Action> withNull = Arrays.asList(TestInputs.JUMP, null);

        assertThrows(IllegalArgumentException.class, () -> new InputFrame((List<Action>) null));
        assertThrows(IllegalArgumentException.class, () -> new InputFrame(withNull));
        assertThrows(IllegalArgumentException.class, () -> new InputFrame(repeatedId));
        assertThrows(IllegalArgumentException.class, () -> new InputFrame(repeatedName));
        final List<Action> digital = layout(65, 0);
        assertThrows(IllegalArgumentException.class, () -> new InputFrame(digital));
        final List<Action> analog = layout(0, 17);
        assertThrows(IllegalArgumentException.class, () -> new InputFrame(analog));
        assertEquals(80, new InputFrame(layout(64, 16)).getActions().size());
    }

    /**
     * A frame copies another of the same actions, tick included, and refuses one of other actions; equality covers the
     * tick, the actions and the states.
     */
    @Test
    void testCopyEquals()
    {
        final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
        final ActionFrame source = new ActionFrame(TestInputs.ACTIONS);
        source.setValue(TestInputs.STEER, 0.5);
        frame.set(12, source);
        final InputFrame copy = new InputFrame(TestInputs.ACTIONS);
        copy.copy(frame);
        final InputFrame other = new InputFrame(layout(2, 0));

        assertEquals(frame, copy);
        assertEquals(frame.hashCode(), copy.hashCode());
        assertEquals(frame, frame);
        assertThrows(IllegalArgumentException.class, () -> copy.copy(other));
        assertThrows(IllegalArgumentException.class, () -> copy.copy(null));
        copy.set(13, source);
        assertNotEquals(frame, copy);
        copy.set(12, new ActionFrame(TestInputs.ACTIONS));
        assertNotEquals(frame, copy);
        assertNotEquals(new InputFrame(layout(1, 0)), new InputFrame(layout(0, 1)));
        final Object text = "frame";
        assertNotEquals(frame, text);
        assertTrue(frame.toString().contains("tick=12"));
        assertEquals(TestInputs.ACTIONS, frame.getActions());
    }

    /**
     * The rule operations: holding keeps the {@code down} bits and the analog values without edges, merging adds the
     * edges only, releasing turns each action down into a released edge and every value into {@code 0}.
     */
    @Test
    void testRuleOperations()
    {
        final ActionFrame source = new ActionFrame(TestInputs.ACTIONS);
        source.setDigital(TestInputs.JUMP, true, true, false);
        source.setDigital(TestInputs.FIRE, false, false, true);
        source.setDigital(TestInputs.RIGHT, true, false, false);
        source.setValue(TestInputs.STEER, -0.25);
        final InputFrame frame = new InputFrame(TestInputs.ACTIONS);
        frame.set(20, source);
        final InputFrame other = new InputFrame(TestInputs.ACTIONS);

        other.hold(frame, 21);
        assertEquals(21, other.getTick());
        assertTrue(other.isDown(TestInputs.JUMP));
        assertFalse(other.wasPressed(TestInputs.JUMP));
        assertFalse(other.wasReleased(TestInputs.FIRE));
        assertTrue(other.isDown(TestInputs.RIGHT));
        assertEquals(InputFrame.quantize(-0.25), other.getQuantized(TestInputs.STEER));

        other.reset(22);
        other.mergeEdges(frame);
        assertFalse(other.isDown(TestInputs.JUMP));
        assertTrue(other.wasPressed(TestInputs.JUMP));
        assertTrue(other.wasReleased(TestInputs.FIRE));
        assertFalse(other.isDown(TestInputs.RIGHT));
        assertEquals(0, other.getQuantized(TestInputs.STEER));

        other.release(frame, 23);
        assertEquals(23, other.getTick());
        assertTrue(other.wasReleased(TestInputs.JUMP));
        assertFalse(other.wasReleased(TestInputs.FIRE));
        assertTrue(other.wasReleased(TestInputs.RIGHT));
        assertFalse(other.isDown(TestInputs.RIGHT));
        assertFalse(other.wasPressed(TestInputs.JUMP));
        assertEquals(0, other.getQuantized(TestInputs.STEER));

        final byte[] bytes = bytes(frame);
        other.load(30, bytes, 0);
        assertEquals(frame.getQuantized(TestInputs.STEER), other.getQuantized(TestInputs.STEER));
        assertEquals(30, other.getTick());
    }

    /**
     * Received bytes are valid only with zero padding bits and analog values above {@code -32768}.
     */
    @Test
    void testValidity()
    {
        final InputLayout layout = new InputLayout(TestInputs.ACTIONS);
        final byte[] bytes = new byte[layout.getSize() + 1];

        assertTrue(layout.isValid(bytes, 1));
        bytes[2] = (byte) 0b0000_0010;
        assertFalse(layout.isValid(bytes, 1));
        bytes[2] = (byte) 0b0000_0001;
        assertTrue(layout.isValid(bytes, 1));
        bytes[3] = (byte) 0x80;
        assertFalse(layout.isValid(bytes, 1));
        bytes[4] = 1;
        assertTrue(layout.isValid(bytes, 1));
    }

    /**
     * A frame written in a message comes back; bytes that are missing or invalid change nothing and fail the reader.
     */
    @Test
    void testMessage()
    {
        final InputFrame frame = new InputFrame(layout(3, 1));
        frame.load(4, new byte[]
        {
            (byte) 0b0100_1011, 0, 1, 2
        }, 0);
        final NetWriter writer = new NetWriter(16);
        frame.write(writer);
        assertEquals(frame.getSize(), writer.getSize());
        final NetReader reader = new NetReader(16);
        reader.load(writer);
        final InputFrame read = new InputFrame(layout(3, 1));
        read.read(4, reader);
        assertEquals(frame, read);

        read.read(5, reader);
        assertTrue(reader.hasFailed());
        assertEquals(frame, read);
        reader.load(new byte[]
        {
            0, (byte) 0x80, 0, 0
        }, 0, 4);
        read.read(5, reader);
        assertTrue(reader.hasFailed());
        assertEquals(frame, read);
        assertThrows(IllegalArgumentException.class, () -> read.read(-2, reader));
    }

    /**
     * The edges and the release refuse a frame of other actions.
     */
    @Test
    void testOtherActionsRefused()
    {
        final InputFrame frame = new InputFrame(layout(1, 0));
        final InputFrame other = new InputFrame(layout(2, 0));
        assertThrows(IllegalArgumentException.class, () -> frame.mergeEdges(other));
        assertThrows(IllegalArgumentException.class, () -> frame.mergeEdges(null));
        assertThrows(IllegalArgumentException.class, () -> frame.release(other, 0));
        assertThrows(IllegalArgumentException.class, () -> frame.release(frame, 0));
    }
}
