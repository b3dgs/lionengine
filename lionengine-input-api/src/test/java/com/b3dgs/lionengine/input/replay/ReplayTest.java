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
package com.b3dgs.lionengine.input.replay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Test {@link ReplayRecorder}, {@link Replay} and {@link ReplayPlayback} (REQ-DET-004, ADR-0560).
 */
final class ReplayTest
{
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Analog action, with a gap in the ids. */
    private static final Action MOVE = Action.analog(3, "move");
    /** The actions. */
    private static final List<Action> ACTIONS = List.of(MOVE, JUMP);
    /** The information of the tests. */
    private static final ReplayInfo INFO = new ReplayInfo("demo:game", "1.2", "level \u00e9", 42L, 0.02, 2, ACTIONS);
    /** Offset of the first byte of the steps of an empty replay: the count of the steps is just before the CRC32. */
    private static final int STEPS_FROM_END = 5;

    /**
     * Fills a frame with values of a step.
     *
     * @param frame The frame.
     * @param random The source of the values.
     */
    private static void fill(ActionFrame frame, RandomSource random)
    {
        if (random.nextInt(4) == 0)
        {
            frame.setDigital(JUMP, random.nextBoolean(), random.nextBoolean(), random.nextBoolean());
        }
        if (random.nextInt(4) == 0)
        {
            frame.setValue(MOVE, random.nextDouble(-1.0, 1.0));
        }
    }

    /**
     * Builds a file with a valid checksum over the first bytes of an empty replay and other steps.
     *
     * @param count The number of steps told.
     * @param body The bytes of the steps.
     * @return The file.
     */
    private static byte[] forge(int count, int... body)
    {
        final byte[] empty = new ReplayRecorder(INFO).toReplay().encode();
        final int head = empty.length - STEPS_FROM_END;
        final byte[] data = Arrays.copyOf(empty, head + 1 + body.length + Integer.BYTES);
        data[head] = (byte) count;
        for (int i = 0; i < body.length; i++)
        {
            data[head + 1 + i] = (byte) body[i];
        }
        final CRC32 crc = new CRC32();
        crc.update(data, 0, data.length - Integer.BYTES);
        ByteBuffer.wrap(data).putInt(data.length - Integer.BYTES, (int) crc.getValue());
        return data;
    }

    /**
     * Refuses a forged file.
     *
     * @param count The number of steps told.
     * @param body The bytes of the steps.
     */
    private static void assertRefused(int count, int... body)
    {
        final byte[] data = forge(count, body);

        assertThrows(IllegalArgumentException.class, () -> Replay.decode(data));
    }

    /**
     * Every step comes back as it was recorded, through the file: frames, commands and hashes.
     */
    @Test
    void testRoundTrip()
    {
        final int steps = 2000;
        final RandomSource random = new RandomSource(7L);
        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        final ActionFrame[][] frames = new ActionFrame[steps][2];
        final ActionFrame[] now = INFO.createFrames();
        for (int step = 0; step < steps; step++)
        {
            for (int player = 0; player < 2; player++)
            {
                // Long stretches without a change in the middle of the run.
                if (step < 500 || step > 1000)
                {
                    fill(now[player], random);
                }
                frames[step][player] = new ActionFrame(ACTIONS);
                frames[step][player].copy(now[player]);
                recorder.capture(player, now[player]);
            }
            if (step % 97 == 0)
            {
                recorder.addCommand(1, new byte[]{9, 1, 2, 9}, 1, 2);
                recorder.addCommand(0, new byte[step], 0, step);
            }
            if (step % 60 == 0)
            {
                recorder.endStep(step * 31L);
            }
            else
            {
                recorder.endStep();
            }
        }
        assertEquals(steps, recorder.getSteps());

        final byte[] file = recorder.toReplay().encode();
        final Replay replay = Replay.decode(file);

        assertEquals(INFO, replay.getInfo());
        assertEquals(steps, replay.getSteps());
        assertArrayEquals(file, replay.encode());
        final ReplayPlayback playback = new ReplayPlayback(replay);
        assertEquals(ReplayPlayback.NO_STEP, playback.getStep());
        for (int step = 0; step < steps; step++)
        {
            playback.next();
            assertEquals(step, playback.getStep());
            assertEquals(frames[step][0], playback.getFrame(0));
            assertEquals(frames[step][1], playback.getFrame(1));
            assertEquals(step % 60 == 0, playback.hasHash());
            assertTrue(playback.check(step * 31L));
            assertEquals(step % 97 == 0 ? 2 : 0, playback.getCommandCount());
            if (step % 97 == 0)
            {
                assertEquals(1, playback.getCommandPlayer(0));
                assertArrayEquals(new byte[]{1, 2}, playback.getCommand(0));
                assertEquals(0, playback.getCommandPlayer(1));
                assertEquals(step, playback.getCommand(1).length);
            }
        }
        assertFalse(playback.hasNext());
        assertThrows(IllegalStateException.class, playback::next);
        assertEquals(ReplayPlayback.NO_STEP, playback.getDivergence());
    }

    /**
     * The inputs of a state drive another one the same way.
     */
    @Test
    void testStates()
    {
        final Bindings bindings = new BindingsBuilder().bind(JUMP, Key.SPACE).bind(MOVE, Key.D).build();
        final InputState live = new InputState(bindings);
        final ReplayRecorder recorder = new ReplayRecorder(new ReplayInfo("a:b", "", "", 0L, 0.1, 1, ACTIONS));
        live.press(Key.SPACE);
        live.press(Key.D);
        for (int step = 0; step < 3; step++)
        {
            live.advance();
            recorder.capture(0, live);
            recorder.endStep();
        }

        final ReplayPlayback playback = new ReplayPlayback(recorder.toReplay());
        final InputState played = new InputState(bindings);
        playback.next();
        playback.advance(0, played);
        assertTrue(played.wasPressed(JUMP));
        assertEquals(1.0, played.getValue(MOVE));
        playback.next();
        playback.advance(0, played);
        assertFalse(played.wasPressed(JUMP));
        assertTrue(played.isDown(JUMP));
    }

    /**
     * Steps without a change take no room, and a replay taken in the middle does not disturb the recorder.
     */
    @Test
    void testQuietSteps()
    {
        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        final int empty = recorder.toReplay().encode().length;
        for (int step = 0; step < 100_000; step++)
        {
            recorder.endStep();
        }
        final Replay first = recorder.toReplay();
        recorder.endStep();

        assertTrue(first.encode().length <= empty + 8);
        assertEquals(100_000, first.getSteps());
        assertEquals(100_001, Replay.decode(recorder.toReplay().encode()).getSteps());
    }

    /**
     * The first step whose hash differs is kept.
     */
    @Test
    void testDivergence()
    {
        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        recorder.endStep(1L);
        recorder.endStep(2L);
        recorder.endStep();
        recorder.endStep(4L);
        final ReplayPlayback playback = new ReplayPlayback(recorder.toReplay());

        playback.next();
        assertTrue(playback.check(1L));
        playback.next();
        assertFalse(playback.check(3L));
        playback.next();
        assertTrue(playback.check(5L));
        playback.next();
        assertFalse(playback.check(5L));
        assertEquals(1, playback.getDivergence());
    }

    /**
     * A full recorder keeps the steps that fit and leaves the others out.
     */
    @Test
    void testFull()
    {
        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        final byte[] command = new byte[ReplayRecorder.MAX_COMMAND_BYTES];
        int steps = 0;
        while (!recorder.isFull())
        {
            recorder.addCommand(0, command, 0, command.length);
            recorder.endStep();
            steps++;
        }
        recorder.addCommand(0, command, 0, command.length);
        recorder.endStep();

        assertEquals(steps - 1, recorder.getSteps());
        final byte[] file = recorder.toReplay().encode();
        assertTrue(file.length < ReplayRecorder.MAX_BYTES + 200);
        assertEquals(steps - 1, Replay.decode(file).getSteps());
    }

    /**
     * What is not a whole replay of this format is refused.
     */
    @Test
    void testRefusedFiles()
    {
        final byte[] file = new ReplayRecorder(INFO).toReplay().encode();
        assertThrows(IllegalArgumentException.class, () -> Replay.decode(null));
        for (int length = 0; length < file.length; length++)
        {
            final byte[] cut = Arrays.copyOf(file, length);
            assertThrows(IllegalArgumentException.class, () -> Replay.decode(cut));
        }
        for (int i = 0; i < file.length; i++)
        {
            final byte[] altered = file.clone();
            altered[i] ^= 1;
            assertThrows(IllegalArgumentException.class, () -> Replay.decode(altered));
        }
    }

    /**
     * Steps that no recorder writes are refused, even with a valid checksum.
     */
    @Test
    void testRefusedSteps()
    {
        assertEquals(3, Replay.decode(forge(3, 0, 3)).getSteps());
        assertRefused(1);
        assertRefused(2, 0, 3);
        assertRefused(0, 0);
        assertRefused(1, 8);
        assertRefused(1, 0, 0);
        assertRefused(1, 0, 0x80, 0x80, 0x80, 0x80, 0x80, 1);
        assertRefused(1, ReplayFormat.INPUTS, 3, 0);
        assertRefused(1, ReplayFormat.INPUTS, 1, 1, 8, 0);
        assertRefused(1, ReplayFormat.INPUTS, 1, 0, 0x7F, 0xF0, 0, 0, 0, 0, 0, 0, 0);
        assertRefused(1, ReplayFormat.COMMANDS, 1, 2, 0);
        assertRefused(1, ReplayFormat.COMMANDS, 1, 0, 5, 1);
        assertRefused(1, ReplayFormat.HASH, 1, 2, 3);
    }

    /**
     * Arguments out of their range are refused.
     */
    @Test
    void testRefusedArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new ReplayInfo(" ", "", "", 0L, 1.0, 1, ACTIONS));
        assertThrows(IllegalArgumentException.class, () -> new ReplayInfo("a", "", "", 0L, 0.0, 1, ACTIONS));
        assertThrows(IllegalArgumentException.class, () -> new ReplayInfo("a", "", "", 0L, 1.0, 0, ACTIONS));
        assertThrows(IllegalArgumentException.class, () -> new ReplayInfo("a", "", "", 0L, 1.0, 65, ACTIONS));
        final List<Action> twice = List.of(JUMP, JUMP);
        assertThrows(IllegalArgumentException.class, () -> new ReplayInfo("a", "", "", 0L, 1.0, 1, twice));

        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        final ActionFrame frame = new ActionFrame(ACTIONS);
        final byte[] large = new byte[ReplayRecorder.MAX_COMMAND_BYTES + 1];
        assertThrows(IllegalArgumentException.class, () -> recorder.capture(2, frame));
        assertThrows(IllegalArgumentException.class, () -> recorder.capture(-1, frame));
        assertThrows(IllegalArgumentException.class, () -> recorder.addCommand(0, large, 0, large.length));
        assertThrows(IllegalArgumentException.class, () -> recorder.addCommand(0, large, 0, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> recorder.addCommand(0, large, large.length, 1));
    }

    /**
     * Recording and playing steps that change allocates nothing but the growth of the recording.
     */
    @Test
    void testAllocation()
    {
        final long tolerance = 1024L;
        final ReplayRecorder recorder = new ReplayRecorder(INFO);
        final ActionFrame frame = new ActionFrame(ACTIONS);
        // Grows the array past what the measure writes.
        recorder.addCommand(0, new byte[ReplayRecorder.MAX_COMMAND_BYTES], 0, ReplayRecorder.MAX_COMMAND_BYTES);
        recorder.endStep();
        for (int i = 0; i < 20; i++)
        {
            recorder.addCommand(0, new byte[ReplayRecorder.MAX_COMMAND_BYTES], 0, ReplayRecorder.MAX_COMMAND_BYTES);
            recorder.endStep();
        }
        assertTrue(AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 100; i++)
            {
                frame.setValue(MOVE, i / 100.0);
                recorder.capture(0, frame);
                recorder.endStep(i);
            }
        }, tolerance) < tolerance);

        final ReplayRecorder long1 = new ReplayRecorder(INFO);
        for (int i = 0; i < 200_000; i++)
        {
            frame.setValue(MOVE, i % 100 / 100.0);
            long1.capture(0, frame);
            long1.endStep();
        }
        final ReplayPlayback playback = new ReplayPlayback(long1.toReplay());
        assertTrue(AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                playback.next();
            }
        }, tolerance) < tolerance);
    }
}
