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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link GameWiring} on the headless platform: the input states advanced before the scenes, a frame presented per
 * iteration, the background audio pause attached and removed, the refusals and no allocation per iteration (ADR-0040,
 * ADR-0151, REQ-SCENE-001).
 */
final class GameWiringTest
{
    /** Logical frame width. */
    private static final int WIDTH = 32;
    /** Logical frame height. */
    private static final int HEIGHT = 16;
    /** Command capacity. */
    private static final int CAPACITY = 4;
    /** Iterations of a round of the allocation test. */
    private static final int ITERATIONS = 1_000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Jump action of the input state. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);

    /** Time of the clock, in nanoseconds, moved by one step per frame. */
    private final long[] time = new long[1];
    /** Render backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Platform, not started. */
    private final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                                   HEIGHT,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());
    /** Wiring under test. */
    private final GameWiring wiring = new GameWiring(platform,
                                                     backend,
                                                     CAPACITY,
                                                     LoopConfig.DEFAULT,
                                                     () -> time[0],
                                                     new Log());

    /**
     * Creates the test.
     */
    GameWiringTest()
    {
        super();
    }

    /**
     * Runs one frame of one step.
     */
    private void frame()
    {
        time[0] += LoopConfig.DEFAULT.stepNanos();
        platform.iterate();
    }

    /**
     * The input states advance before the scenes update, the scene renders into the command buffer, which is cleared
     * and presented at each frame.
     */
    @Test
    void testFrames()
    {
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        wiring.addInput(input);
        final RecordingScene scene = new RecordingScene(wiring, input);
        wiring.start(scene);
        // The first iteration starts the clock: no step yet.
        frame();
        input.press(Key.SPACE);

        frame();
        frame();

        assertEquals(List.of("enter", "render", "update pressed", "render", "update held", "render"),
                     scene.getEvents());
        assertEquals(3, backend.getFrameCount());
        assertEquals(1, backend.getLastFrame().size());
        assertSame(scene, wiring.getScenes().getActive());
        assertSame(wiring.getLoop().getInbox(), wiring.getInbox());

        wiring.getLoop().stop();
        frame();
        wiring.close();

        assertEquals(LoopState.STOPPED, wiring.getLoop().getState());
        assertEquals("dispose", scene.getEvents().get(scene.getEvents().size() - 1));
        assertFalse(wiring.getScenes().hasActive());
    }

    /**
     * A removed input state is no longer advanced.
     */
    @Test
    void testRemoveInput()
    {
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        wiring.addInput(input);
        wiring.removeInput(input);
        wiring.removeInput(input);
        final RecordingScene scene = new RecordingScene(wiring, input);
        wiring.start(scene);
        input.press(Key.SPACE);

        frame();
        frame();

        assertEquals(List.of("enter", "render", "update released", "render"), scene.getEvents());
    }

    /**
     * The attached audio system is paused in the background until the wiring is closed.
     */
    @Test
    void testAudio()
    {
        final FakeAudioBackend audioBackend = new FakeAudioBackend(wiring.getInbox());
        final Audio audio = new Audio(audioBackend);
        wiring.attachAudio(audio);
        wiring.start(new RecordingScene(wiring, null));

        platform.post(PlatformEvent.Kind.BACKGROUND);
        frame();

        assertTrue(audio.isMasterPaused());

        platform.post(PlatformEvent.Kind.FOREGROUND);
        frame();

        assertFalse(audio.isMasterPaused());

        wiring.close();
        wiring.close();
        platform.post(PlatformEvent.Kind.BACKGROUND);
        frame();

        assertFalse(audio.isMasterPaused());
    }

    /**
     * Refusals: null arguments, a started platform, an input state added twice, two audio systems, a second start.
     */
    @Test
    void testRefusals()
    {
        final Log log = new Log();
        assertThrows(IllegalArgumentException.class, () -> new GameWiring(null, backend, CAPACITY, log));
        assertThrows(IllegalArgumentException.class, () -> new GameWiring(platform, null, CAPACITY, log));
        assertThrows(IllegalArgumentException.class, () -> new GameWiring(platform, backend, 0, log));
        assertThrows(IllegalArgumentException.class, () -> new GameWiring(platform, backend, CAPACITY, null));
        assertThrows(IllegalArgumentException.class, () -> wiring.addInput(null));
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        wiring.addInput(input);
        assertThrows(IllegalArgumentException.class, () -> wiring.addInput(input));
        assertThrows(IllegalArgumentException.class, () -> wiring.attachAudio(null));
        final Audio audio = new Audio(new FakeAudioBackend(wiring.getInbox()));
        wiring.attachAudio(audio);
        assertThrows(IllegalStateException.class, () -> wiring.attachAudio(audio));
        assertThrows(IllegalArgumentException.class, () -> wiring.start(null));
        final RecordingScene scene = new RecordingScene(wiring, null);
        wiring.start(scene);
        assertThrows(IllegalStateException.class, () -> wiring.start(scene));
        assertThrows(IllegalStateException.class, () -> new GameWiring(platform, backend, CAPACITY, log));
    }

    /**
     * An iteration of the wiring, its input advance, its scene update, render and present, allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        wiring.addInput(new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build()));
        wiring.start(new RecordingScene(wiring, null));
        frame();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        commands.add(1, 0, 0, 1, 1);
        // The recording backend copies each frame: its own allocation is the baseline.
        final long baseline = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                backend.present(commands);
            }
        }, ALLOCATION_TOLERANCE);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                frame();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < baseline + ALLOCATION_TOLERANCE, "Allocated " + allocated + ", baseline " + baseline);
    }

    /**
     * Scene recording its calls; it draws one entry per frame.
     */
    private static final class RecordingScene implements Scene
    {
        /** Events recorded while {@link #recording} is on. */
        private final List<String> events = new ArrayList<>();
        /** The wiring of the scene. */
        private final GameWiring wiring;
        /** The input state read at each step, {@code null} to record nothing per frame. */
        private final InputState input;

        /**
         * Creates the scene.
         *
         * @param wiring The wiring of the scene.
         * @param input The input state read at each step, {@code null} to record nothing per frame.
         */
        RecordingScene(GameWiring wiring, InputState input)
        {
            this.wiring = wiring;
            this.input = input;
        }

        /**
         * Returns the recorded events.
         *
         * @return The events.
         */
        List<String> getEvents()
        {
            return events;
        }

        @Override
        public void enter()
        {
            events.add("enter");
        }

        @Override
        public void update(double stepSeconds)
        {
            if (input != null)
            {
                events.add("update " + state());
            }
        }

        /**
         * Names the state of the jump action.
         *
         * @return The state.
         */
        private String state()
        {
            if (input.wasPressed(JUMP))
            {
                return "pressed";
            }
            return input.isDown(JUMP) ? "held" : "released";
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            wiring.getCommands().add(1, 0, 0, 1, 1);
            if (input != null)
            {
                events.add("render");
            }
        }

        @Override
        public void exit()
        {
            events.add("exit");
        }

        @Override
        public void dispose()
        {
            events.add("dispose");
        }
    }
}
