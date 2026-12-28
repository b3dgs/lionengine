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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test the rules of the server frame buffer of one player: the frame of each tick applied at its tick, a missing frame
 * repeating the held states without edges, the edges of a late frame added to the next frame applied, repeated frames
 * ignored, frames too far ahead dropped and counted, and the release of a player that leaves (REQ-MP-009, ADR-0038
 * section 6, ADR-0118).
 */
final class PlayerInputTest
{
    /** The layout of the tests. */
    private static final InputLayout LAYOUT = new InputLayout(TestInputs.ACTIONS);

    /** The input of the player. */
    private final PlayerInput player = new PlayerInput(3, LAYOUT, LAYOUT.createBindings());
    /** The message received. */
    private final InputMessage message = new InputMessage(LAYOUT);
    /** The frames of the client, by tick. */
    private final InputFrame[] client = new InputFrame[400];
    /** The view delay of the frames of the client, by tick. */
    private final int[] views = new int[client.length];
    /** The source of a frame of the client. */
    private final ActionFrame source = new ActionFrame(TestInputs.ACTIONS);

    /**
     * Creates the test: every frame of the client at rest.
     */
    PlayerInputTest()
    {
        for (int i = 0; i < client.length; i++)
        {
            client[i] = new InputFrame(LAYOUT);
            client[i].reset(i);
            views[i] = ViewDelay.NONE;
        }
    }

    /**
     * Sets the frame of the client for a tick.
     *
     * @param tick The tick.
     * @param down {@code true} if jump is down.
     * @param pressed {@code true} if jump was pressed.
     * @param released {@code true} if jump was released.
     * @param steer The steering value.
     */
    private void frame(int tick, boolean down, boolean pressed, boolean released, double steer)
    {
        source.clear();
        source.setDigital(TestInputs.JUMP, down, pressed, released);
        source.setValue(TestInputs.STEER, steer);
        client[tick].set(tick, source);
    }

    /**
     * Receives the frames of the client from a tick to a tick, at a server tick.
     *
     * @param from The first tick sent.
     * @param to The newest tick sent.
     * @param tick The server tick about to run.
     */
    private void receive(int from, int to, int tick)
    {
        final int count = to - from + 1;
        for (int i = 0; i < count; i++)
        {
            client[from + i].writeTo(message.getFrames(), i * LAYOUT.getSize());
            message.getViews()[i] = views[from + i];
        }
        message.set(InputMessage.NONE, to, count);
        player.take(message, tick);
    }

    /**
     * Returns the state of the player.
     *
     * @return The state.
     */
    private InputState state()
    {
        return player.getState();
    }

    /**
     * Frames arriving before their tick are applied at their tick, exactly, and acknowledged by the newest tick.
     */
    @Test
    void testOnTime()
    {
        frame(10, true, true, false, 0.5);
        frame(11, true, false, false, 0.25);
        frame(12, false, false, true, -1.0);
        receive(10, 12, 9);

        assertEquals(12, player.getNewest());
        for (int tick = 10; tick <= 12; tick++)
        {
            player.apply(tick);
            assertEquals(client[tick], player.getApplied());
        }
        assertFalse(state().isDown(TestInputs.JUMP));
        assertTrue(state().wasReleased(TestInputs.JUMP));
        assertEquals(-1.0, state().getValue(TestInputs.STEER));
        assertEquals(0, player.getMissing());
        assertEquals(0, player.getLate());
    }

    /**
     * A frame missing at its tick repeats the {@code down} states and analog values of the previous frame, without
     * edges; before the first frame the player is at rest and nothing counts as missing.
     */
    @Test
    void testMissing()
    {
        player.apply(5);
        assertEquals(0, player.getMissing());
        assertEquals(5, player.getApplied().getTick());

        frame(10, true, true, false, 0.5);
        receive(10, 10, 10);
        player.apply(10);
        player.apply(11);

        assertEquals(11, player.getApplied().getTick());
        assertTrue(state().isDown(TestInputs.JUMP));
        assertFalse(state().wasPressed(TestInputs.JUMP));
        assertEquals(InputFrame.dequantize(InputFrame.quantize(0.5)), state().getValue(TestInputs.STEER));
        assertEquals(1, player.getMissing());
    }

    /**
     * The edges of a frame arriving after its tick are added to the next frame applied, and its held states replace
     * those a missing frame repeats: a tap lost at its tick is seen once, one tick later.
     */
    @Test
    void testLate()
    {
        frame(20, false, true, true, 0.0);
        frame(21, false, false, false, 0.75);
        receive(19, 19, 19);
        player.apply(19);
        player.apply(20);
        assertFalse(state().wasPressed(TestInputs.JUMP));

        receive(19, 21, 21);
        assertEquals(1, player.getLate());
        player.apply(21);
        assertTrue(state().wasPressed(TestInputs.JUMP));
        assertTrue(state().wasReleased(TestInputs.JUMP));
        assertFalse(state().isDown(TestInputs.JUMP));
        assertEquals(InputFrame.dequantize(InputFrame.quantize(0.75)), state().getValue(TestInputs.STEER));

        player.apply(22);
        assertFalse(state().wasPressed(TestInputs.JUMP));
        assertEquals(1, player.getMissing() - 1);
    }

    /**
     * When the frame of the tick is missing too, the newest late frame gives the held states: a release that came late
     * leaves the action up, with its released edge.
     */
    @Test
    void testLateHeld()
    {
        frame(30, true, true, false, 0.5);
        frame(31, false, false, true, 0.0);
        receive(30, 30, 30);
        player.apply(30);
        player.apply(31);
        assertTrue(state().isDown(TestInputs.JUMP));

        receive(30, 31, 32);
        player.apply(32);
        assertFalse(state().isDown(TestInputs.JUMP));
        assertTrue(state().wasReleased(TestInputs.JUMP));
        assertEquals(0.0, state().getValue(TestInputs.STEER));
        assertEquals(2, player.getMissing());
    }

    /**
     * A frame received again is ignored: its late edges are not added twice.
     */
    @Test
    void testRepeated()
    {
        frame(40, false, true, true, 0.0);
        receive(39, 39, 39);
        player.apply(39);
        player.apply(40);
        receive(39, 40, 41);
        receive(39, 40, 41);
        receive(40, 40, 41);
        player.apply(41);
        assertTrue(state().wasPressed(TestInputs.JUMP));
        player.apply(42);
        assertFalse(state().wasPressed(TestInputs.JUMP));
        assertEquals(1, player.getLate());
    }

    /**
     * The buffer holds 64 ticks after the last tick applied: the frame of the tick about to run plus 63 is buffered,
     * the next ones are dropped and counted each time they arrive, and not acknowledged.
     */
    @Test
    void testAhead()
    {
        frame(100 + PlayerInput.BUFFER - 1, true, true, false, 0.0);
        receive(100, 100 + InputMessage.MAX_FRAMES - 1, 100);
        receive(100 + InputMessage.MAX_FRAMES, 100 + PlayerInput.BUFFER - 1, 100);
        assertEquals(100 + PlayerInput.BUFFER - 1, player.getNewest());
        assertEquals(0, player.getDropped());

        receive(100 + PlayerInput.BUFFER - 2, 100 + PlayerInput.BUFFER + 1, 100);
        assertEquals(2, player.getDropped());
        assertEquals(100 + PlayerInput.BUFFER - 1, player.getNewest());
        receive(100 + PlayerInput.BUFFER, 100 + PlayerInput.BUFFER, 100);
        assertEquals(3, player.getDropped());

        for (int tick = 100; tick < 100 + PlayerInput.BUFFER; tick++)
        {
            player.apply(tick);
        }
        assertTrue(state().wasPressed(TestInputs.JUMP));
        assertEquals(0, player.getMissing());
        receive(100 + PlayerInput.BUFFER, 100 + PlayerInput.BUFFER + 1, 100 + PlayerInput.BUFFER);
        assertEquals(100 + PlayerInput.BUFFER + 1, player.getNewest());
        assertEquals(3, player.getDropped());
    }

    /**
     * The input lead is the smallest margin of the frames taken since it was taken last (frame tick less the tick about
     * to run when taken): repeats and frames dropped as too far ahead do not count, a late frame counts negative, and
     * none is reported when no frame was taken (REQ-MP-010, ADR-0125).
     */
    @Test
    void testLead()
    {
        assertEquals(SnapshotMessage.NO_LEAD, player.takeLead());
        receive(10, 14, 9);
        receive(15, 15, 10);
        assertEquals(1, player.takeLead());
        assertEquals(SnapshotMessage.NO_LEAD, player.takeLead());

        receive(10, 15, 10);
        assertEquals(SnapshotMessage.NO_LEAD, player.takeLead());
        receive(16, 16, 20);
        receive(17, 17 + InputMessage.MAX_FRAMES - 1, 17);
        assertEquals(-4, player.takeLead());

        receive(17 + InputMessage.MAX_FRAMES, 17 + InputMessage.MAX_FRAMES, 17 + InputMessage.MAX_FRAMES - 3);
        assertEquals(3, player.takeLead());
        final int ahead = 18 + InputMessage.MAX_FRAMES + PlayerInput.BUFFER;
        receive(ahead, ahead, ahead - PlayerInput.BUFFER);
        assertEquals(SnapshotMessage.NO_LEAD, player.takeLead());
        assertEquals(1, player.getDropped());
    }

    /**
     * A player that leaves gets a last frame releasing every action down, with every value at {@code 0}.
     */
    @Test
    void testRelease()
    {
        frame(50, true, true, false, 0.5);
        receive(50, 50, 50);
        player.apply(50);
        assertFalse(player.isReleased());

        player.release(51);
        assertTrue(player.isReleased());
        assertEquals(51, player.getApplied().getTick());
        assertFalse(state().isDown(TestInputs.JUMP));
        assertTrue(state().wasReleased(TestInputs.JUMP));
        assertFalse(state().wasReleased(TestInputs.FIRE));
        assertEquals(0.0, state().getValue(TestInputs.STEER));
        assertEquals(3, player.getPlayerId());
    }

    /**
     * The view of a tick is the one of its frame; a missing frame keeps the delay of the previous one; a tick receiving
     * late frames has the view of the newest of them, and the next missing frame keeps its delay; a frame without view
     * gives none.
     */
    @Test
    void testView()
    {
        assertEquals(ServerWorld.NO_VIEW, player.getView());
        views[10] = ViewDelay.encode(10, 4.5);
        views[12] = ViewDelay.encode(12, 5.0);
        views[14] = ViewDelay.encode(14, 1.0);
        receive(10, 10, 9);
        player.apply(10);
        assertEquals(4.5, player.getView());
        player.apply(11);
        assertEquals(5.5, player.getView());
        player.apply(12);
        assertEquals(6.5, player.getView());
        receive(11, 14, 13);
        player.apply(13);
        assertEquals(5.0, player.getView());
        player.apply(14);
        assertEquals(1.0, player.getView());
        views[15] = ViewDelay.MAX;
        receive(15, 16, 15);
        player.apply(15);
        assertEquals(0.0, player.getView());
        player.apply(16);
        assertEquals(ServerWorld.NO_VIEW, player.getView());
    }
}
