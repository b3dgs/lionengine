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
package com.b3dgs.lionengine.multiplayer.lockstep;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepRig.Machine;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepRig.World;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Test {@link LockstepServer} and {@link LockstepClient} over simulated networks (REQ-MP-016, REQ-MP-017, ADR-0562).
 */
final class LockstepTest
{
    /** Network of a player far away: 40 ms each way, late and lost packets. */
    private static final NetworkConditions FAR = new NetworkConditions(0.04, 0.01, 0.1, 0.05, 0.05, 7L);
    /** Input delay that hides it. */
    private static final int DELAY = 12;
    /** Configuration of the tests on a perfect network. */
    private static final LockstepConfig CONFIG = new LockstepConfig(LockstepRig.ACTIONS);

    /**
     * Checks that every machine ran the same world, as far as each one went.
     *
     * @param rig The machines.
     * @param steps The least number of steps.
     */
    private static void assertSame(LockstepRig rig, int steps)
    {
        final List<Long> first = rig.machines.get(0).world.hashes;
        for (final Machine machine : rig.machines)
        {
            final List<Long> hashes = machine.world.hashes;
            final int common = Math.min(first.size(), hashes.size());
            assertTrue(common >= steps, common + " steps");
            assertEquals(first.subList(0, common), hashes.subList(0, common));
            assertEquals(LockstepClient.NO_STEP, machine.lockstep.getDivergence());
        }
        assertEquals(LockstepClient.NO_STEP, rig.server.getDivergence());
    }

    /**
     * Three machines on bad networks run the same world, and no press is lost even where the match waited.
     */
    @Test
    void testSame()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG.withInputDelay(DELAY)))
        {
            rig.join(NetworkConditions.PERFECT);
            rig.join(FAR);
            rig.join(FAR.withSeed(8L).withLatency(0.06, 0.02));
            final LockstepMatch match = rig.server.start(42L, "map");
            final int[] pressed = new int[3];
            for (int step = 0; step < 1200; step++)
            {
                for (int i = 0; i < 3; i++)
                {
                    final Machine machine = rig.machines.get(i);
                    machine.input.setValue(LockstepRig.MOVE, Math.sin(step * (i + 1) * 0.1));
                    if (machine.lockstep.getMatch() != null && step % (7 + i) == 0)
                    {
                        // Pressed and released between two steps of the loop.
                        machine.input.press(Key.SPACE);
                        machine.input.release(Key.SPACE);
                        pressed[i] += 1;
                    }
                }
                rig.step();
            }
            rig.run(DELAY * 2);

            assertSame(rig, 1100);
            assertEquals(match, rig.machines.get(1).lockstep.getMatch());
            assertEquals(1, rig.machines.get(1).lockstep.getSlot());
            for (final Machine machine : rig.machines)
            {
                // Two presses in one step while the match waited count once.
                assertTrue(machine.world.shots[0] <= pressed[0] && machine.world.shots[0] > pressed[0] * 9 / 10,
                           machine.world.shots[0] + " of " + pressed[0]);
                assertArrayEquals(rig.machines.get(0).world.shots, machine.world.shots);
            }
        }
    }

    /**
     * On a good network the match never waits after its start, and an input applies after the delay.
     */
    @Test
    void testDelay()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(NetworkConditions.PERFECT);
            rig.server.start(1L, "");
            rig.run(20);
            final int stalls = one.stalls;
            one.input.press(Key.SPACE);
            rig.run(CONFIG.getInputDelay());
            assertEquals(0, two.world.shots[0]);
            assertTrue(one.lockstep.getStep() > CONFIG.getInputDelay());
            rig.step();
            assertEquals(1, one.world.shots[0]);
            assertEquals(1, two.world.shots[0]);
            assertTrue(two.lockstep.getInput(0).isDown(LockstepRig.FIRE));
            rig.run(300);
            assertEquals(stalls, one.stalls);
            assertEquals(1, one.world.shots[0]);
            assertSame(rig, 300);
        }
    }

    /**
     * The match waits for a machine that does not answer, and says so; what is pressed meanwhile is kept.
     */
    @Test
    void testWait()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(NetworkConditions.PERFECT);
            rig.server.start(1L, "");
            rig.run(20);
            two.setFrozen(true);
            rig.run(20);
            final int step = one.lockstep.getStep();
            one.input.press(Key.SPACE);
            rig.step();
            one.input.release(Key.SPACE);
            rig.run(10);
            assertEquals(step, one.lockstep.getStep());
            assertTrue(one.lockstep.isWaitingFor(1));
            assertFalse(one.lockstep.isWaitingFor(0));
            assertTrue(rig.server.isWaitingFor(1));

            two.setFrozen(false);
            rig.run(20);
            assertEquals(1, two.world.shots[0]);
            assertEquals(1, two.world.releases[0]);
            assertSame(rig, 30);
        }
    }

    /**
     * A player leaves at the same step everywhere, its actions released, by its will or because it is silent.
     */
    @Test
    void testLeave()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(NetworkConditions.PERFECT);
            final Machine three = rig.join(NetworkConditions.PERFECT);
            final Machine four = rig.join(NetworkConditions.PERFECT);
            rig.server.start(1L, "");
            two.input.press(Key.SPACE);
            rig.run(20);
            assertTrue(one.lockstep.isPresent(1));
            two.session.disconnect();
            rig.run(10);
            assertFalse(one.lockstep.isPresent(1));
            assertEquals(1, one.world.releases[1]);
            assertEquals(ConnectionState.DISCONNECTED, two.session.getState());
            assertFalse(two.lockstep.advance(null));

            four.setFrozen(true);
            rig.run(200);
            assertFalse(one.lockstep.isPresent(3));
            assertTrue(one.lockstep.isPresent(2));
            final int step = one.lockstep.getStep();
            assertTrue(step > 60, "step " + step);
            rig.machines.remove(two);
            rig.machines.remove(four);
            assertSame(rig, 60);
            assertEquals(one.world.releases[1], three.world.releases[1]);

            one.session.disconnect();
            three.session.disconnect();
            rig.run(5);
            final int end = rig.server.getMatch().number();
            rig.run(5);
            assertEquals(end, rig.server.getMatch().number());
        }
    }

    /**
     * The commands apply in order, on every machine at the same step; those above the size of a step wait.
     */
    @Test
    void testCommands()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(FAR);
            assertThrows(IllegalStateException.class, () -> one.lockstep.addCommand(new byte[1], 0, 1));
            rig.server.start(1L, "");
            rig.run(30);
            for (int i = 1; i <= 4; i++)
            {
                final byte[] data = new byte[LockstepConfig.MAX_COMMAND_BYTES];
                data[0] = (byte) i;
                one.lockstep.addCommand(data, 0, i == 1 ? 1 : data.length);
                data[0] = 0;
            }
            two.lockstep.addCommand(new byte[]
            {
                0, 9
            }, 1, 1);
            rig.run(100);
            assertEquals(5, one.world.commands.size());
            assertEquals(List.of("0:1", "0:2", "0:3", "0:4"),
                         one.world.commands.stream().filter(command -> command.startsWith("0")).toList());
            assertTrue(two.world.commands.contains("1:9"));
            assertEquals(one.world.commands, two.world.commands);
            assertSame(rig, 60);
            final byte[] data = new byte[LockstepConfig.MAX_COMMAND_BYTES + 1];
            assertThrows(IllegalArgumentException.class, () -> one.lockstep.addCommand(data, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> one.lockstep.addCommand(data, 0, data.length));
            assertThrows(IllegalArgumentException.class, () -> one.lockstep.addCommand(null, 0, 1));
            assertThrows(IndexOutOfBoundsException.class, () -> one.lockstep.addCommand(data, data.length, 1));
        }
    }

    /**
     * Two worlds that differ are found, with the first step where they did.
     */
    @Test
    void testDivergence()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(NetworkConditions.PERFECT);
            rig.server.start(1L, "");
            rig.run(30);
            two.world.positions[0] += 1.0e-15;
            final int step = two.lockstep.getStep() + 1;
            rig.run(30);

            assertEquals(step, rig.server.getDivergence());
            assertEquals(step, one.lockstep.getDivergence());
            assertEquals(step, two.lockstep.getDivergence());
        }
    }

    /**
     * A session plays several matches, and a player who comes during one waits for the next.
     */
    @Test
    void testMatches()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG))
        {
            assertThrows(IllegalArgumentException.class, () -> rig.server.start(1L, ""));
            assertNull(rig.server.getMatch());
            final Machine one = rig.join(NetworkConditions.PERFECT);
            assertEquals(-1, one.lockstep.getSlot());
            assertEquals(LockstepClient.NO_STEP, one.lockstep.getStep());
            assertThrows(IllegalStateException.class, () -> one.lockstep.endStep(1L));
            rig.server.start(1L, "first");
            rig.run(50);
            assertTrue(one.lockstep.getStep() > 40);
            final Machine two = rig.join(NetworkConditions.PERFECT);
            rig.run(20);
            assertNull(two.lockstep.getMatch());

            final LockstepMatch match = rig.server.start(2L, "second");
            rig.run(50);
            assertEquals(2, match.number());
            assertEquals(match, one.lockstep.getMatch());
            assertEquals(match, two.lockstep.getMatch());
            assertEquals("second", two.lockstep.getMatch().setup());
            assertSame(rig, 40);
        }
    }

    /**
     * The recording of a match runs again without network.
     */
    @Test
    void testRecord()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG.withInputDelay(DELAY)))
        {
            final Machine one = rig.join(NetworkConditions.PERFECT);
            final Machine two = rig.join(FAR);
            two.setRecorded();
            rig.server.start(5L, "map");
            for (int step = 0; step < 300; step++)
            {
                one.input.setValue(LockstepRig.MOVE, Math.cos(step * 0.2));
                if (step == 100)
                {
                    one.input.press(Key.SPACE);
                    one.lockstep.addCommand(new byte[]
                    {
                        3
                    }, 0, 1);
                }
                rig.step();
            }

            final Replay replay = Replay.decode(two.recorder.toReplay().encode());
            final ReplayPlayback playback = new ReplayPlayback(replay);
            final World world = new World(replay.getInfo().seed(), 2);
            final InputState[] inputs = new InputState[2];
            for (int i = 0; i < 2; i++)
            {
                inputs[i] = new InputState(new BindingsBuilder().declare(LockstepRig.FIRE)
                                                                .declare(LockstepRig.MOVE)
                                                                .build());
            }
            while (playback.hasNext())
            {
                playback.next();
                for (int i = 0; i < playback.getCommandCount(); i++)
                {
                    world.commands.add(playback.getCommandPlayer(i) + ":" + playback.getCommand(i)[0]);
                }
                for (int i = 0; i < 2; i++)
                {
                    playback.advance(i, inputs[i]);
                    world.move(i, inputs[i]);
                }
                assertTrue(playback.check(world.end()));
            }
            assertEquals(1, world.shots[0]);
            assertEquals(List.of("0:3"), world.commands);
            assertEquals(two.world.hashes, world.hashes);
        }
    }

    /**
     * A match allocates nothing in its steps.
     */
    @Test
    void testAllocation()
    {
        try (LockstepRig rig = new LockstepRig(CONFIG.withInputDelay(DELAY)))
        {
            rig.join(NetworkConditions.PERFECT);
            rig.join(new NetworkConditions(0.03, 0.01, 0.05, 0.0, 0.0, 3L));
            rig.server.start(1L, "");
            rig.run(60);
            rig.forgetHashes();
            final long allocated = AllocationMeasure.steadyState(() -> rig.run(600), 1024L);
            assertTrue(allocated < 1024L, allocated + " bytes");
        }
    }

    /**
     * The configurations are checked, and two that differ do not meet.
     */
    @Test
    void testConfig()
    {
        assertEquals(LockstepConfig.DEFAULT_INPUT_DELAY, CONFIG.getInputDelay());
        assertEquals(LockstepRig.ACTIONS, CONFIG.getActions());
        assertThrows(IllegalArgumentException.class, () -> CONFIG.withInputDelay(0));
        assertThrows(IllegalArgumentException.class, () -> CONFIG.withInputDelay(LockstepConfig.MAX_INPUT_DELAY + 1));
        assertThrows(IllegalArgumentException.class, () -> new LockstepConfig(null));
        try (LockstepRig rig = new LockstepRig(CONFIG);
             LockstepRig delayed = new LockstepRig(CONFIG.withInputDelay(5));
             LockstepRig other = new LockstepRig(new LockstepConfig(List.of(LockstepRig.FIRE))))
        {
            final int hash = rig.session.getConfig().getContentHash();
            assertNotEquals(hash, delayed.session.getConfig().getContentHash());
            assertNotEquals(hash, other.session.getConfig().getContentHash());
        }
    }

    /**
     * A match checks its values.
     */
    @Test
    void testMatch()
    {
        final List<Integer> players = List.of(Integer.valueOf(3), Integer.valueOf(5));
        final LockstepMatch match = new LockstepMatch(1, 2L, "", players);
        assertEquals(1, match.slotOf(5));
        assertEquals(-1, match.slotOf(4));
        final String setup = "s".repeat(LockstepMatch.MAX_SETUP_LENGTH + 1);
        final List<Integer> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new LockstepMatch(1, 2L, setup, players));
        assertThrows(IllegalArgumentException.class, () -> new LockstepMatch(1, 2L, "", none));
        assertThrows(IllegalArgumentException.class, () -> new LockstepMatch(0, 2L, "", players));
    }
}
