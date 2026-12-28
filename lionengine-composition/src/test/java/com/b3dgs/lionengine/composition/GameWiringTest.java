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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneFlow;
import com.b3dgs.lionengine.runtime.SceneFlowBuilder;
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
    private final HeadlessPlatform platform = platform();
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
     * Creates a headless platform, not started.
     *
     * @return The platform.
     */
    private static HeadlessPlatform platform()
    {
        return new HeadlessPlatform(WIDTH,
                                    HEIGHT,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       null,
                                                       ScalingPolicy.FIT,
                                                       Collections.emptyList()),
                                    new Log().getSink());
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

        wiring.stop();
        frame();
        wiring.close();

        assertEquals(LoopState.STOPPED, wiring.getLoop().getState());
        assertEquals("exit", scene.getEvents().get(scene.getEvents().size() - 1));
        assertNull(wiring.getScenes().getActive());
    }

    /**
     * A scene flow drives the scenes of the wiring (ADR-0458, ADR-0487): started on its scene manager and its loop, then
     * the wiring started without a scene, it enters its scenes in the frames of the wiring and stops the loop. A start
     * without any scene, with a second one, or twice, is refused.
     */
    @Test
    void testSceneFlow()
    {
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        final RecordingScene scene = new RecordingScene(wiring, input);
        final SceneFlow<Object> flow = new SceneFlowBuilder<>().scene("game:level", context -> scene)
                                                               .start("game:level")
                                                               .exit("game:level", "quit")
                                                               .build();
        assertThrows(IllegalStateException.class, wiring::start);
        flow.start(null, wiring.getScenes(), wiring.getLoop());
        assertThrows(IllegalStateException.class, () -> wiring.start(scene));
        wiring.start();
        assertThrows(IllegalStateException.class, wiring::start);
        frame();
        assertSame(scene, wiring.getScenes().getActive());
        assertEquals(1, backend.getLastFrame().size());

        assertTrue(flow.trigger("quit"));
        frame();
        assertEquals(LoopState.STOPPED, wiring.getLoop().getState());
        assertEquals("exit", scene.getEvents().get(scene.getEvents().size() - 1));
        assertNull(wiring.getScenes().getActive());
        wiring.close();
    }

    /**
     * The close of a game whose loop never ended closes the inbox, before the scenes are left: a result that waits is
     * discarded, and a later one is refused.
     */
    @Test
    void testCloseInbox()
    {
        final RecordingScene scene = new RecordingScene(wiring, null);
        wiring.start(scene);
        frame();
        wiring.getInbox().post(new InboxEvent()
        {
            @Override
            public void deliver()
            {
                scene.getEvents().add("deliver");
            }

            @Override
            public void discard()
            {
                scene.getEvents().add("discard");
            }
        });

        wiring.close();
        wiring.close();

        assertEquals(List.of("enter", "discard", "exit"), scene.getEvents());
        assertTrue(wiring.getInbox().isClosed());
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
     * The command buffer follows a switch of the logical frame size of the platform at the next render, before the
     * scene renders into it (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeSwitch()
    {
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        final RecordingScene scene = new RecordingScene(wiring, input);
        wiring.start(scene);
        frame();
        final LogicalSize half = new LogicalSize(WIDTH / 2, HEIGHT / 2);

        assertEquals(WIDTH, backend.getLastFrame().get(0).getViewport().width());

        assertEquals(half, platform.setLogicalSize(half));
        frame();

        assertEquals(1, backend.getLastFrame().size());
        assertEquals(WIDTH / 2, backend.getLastFrame().get(0).getViewport().width());
        assertEquals(HEIGHT / 2, backend.getLastFrame().get(0).getViewport().height());
        frame();
        assertEquals(WIDTH / 2, backend.getLastFrame().get(0).getViewport().width());
    }

    /**
     * The loop hook is called before the input states advance, once the scenes updated and around each render, the
     * frame presented before its last call; what it draws once the scenes rendered is presented over them; a replaced
     * hook is no longer called (ADR-0153, ADR-0467, ADR-0542).
     */
    @Test
    void testLoopHook()
    {
        final InputState input = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        wiring.addInput(input);
        final RecordingScene scene = new RecordingScene(wiring, input);
        wiring.setLoopHook(new RecordingHook(scene.getEvents(), input, backend, wiring.getCommands()));
        wiring.start(scene);
        // The first iteration starts the clock: no step yet.
        frame();
        input.press(Key.SPACE);

        frame();
        final int drawnOver = backend.getLastFrame().size();
        wiring.setLoopHook(new LoopHook()
        {
            // Every call does nothing.
        });
        frame();

        assertEquals(List.of("before render 0",
                             "enter",
                             "render",
                             "before present 1 0.0",
                             "after render 1",
                             "before step released",
                             "update pressed",
                             "after step down",
                             "before render 1",
                             "render",
                             "before present 1 " + LoopConfig.DEFAULT.stepSeconds(),
                             "after render 2",
                             "update held",
                             "render"),
                     scene.getEvents());
        assertEquals(2, drawnOver);
        assertEquals(1, backend.getLastFrame().size());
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
        assertThrows(IllegalArgumentException.class, () -> wiring.setLoopHook(null));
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
     * An iteration of the wiring, its loop hook, its input advance, its scene update, render and present, allocates
     * nothing.
     *
     * <p>
     * The frames go to a backend that keeps none. The recording backend keeps every frame it presents, and the measure
     * runs as many rounds as the machine has time for while the JIT compiler settles: the frames kept had no bound,
     * and went over the 256 MB a 32-bit client JVM gives its heap by default (ADR-0394).
     * </p>
     */
    @Test
    void testNoAllocation()
    {
        final HeadlessPlatform quiet = platform();
        final DiscardingBackend discarding = new DiscardingBackend(backend);
        final GameWiring measured = new GameWiring(quiet,
                                                   discarding,
                                                   CAPACITY,
                                                   LoopConfig.DEFAULT,
                                                   () -> time[0],
                                                   new Log());
        measured.addInput(new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build()));
        measured.setLoopHook(new LoopHook()
        {
            // Every call does nothing.
        });
        measured.start(new RecordingScene(measured, null));
        time[0] += LoopConfig.DEFAULT.stepNanos();
        quiet.iterate();

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                time[0] += LoopConfig.DEFAULT.stepNanos();
                quiet.iterate();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated);
        // Every iteration presented its frame, and the recording backend kept none.
        assertTrue(discarding.getFrameCount() > ITERATIONS, "Frames " + discarding.getFrameCount());
        assertEquals(0, backend.getFrameCount());
    }

    /**
     * Backend that presents a frame without keeping it; everything else goes to the backend it wraps.
     */
    private static final class DiscardingBackend implements RenderBackend
    {
        /** The backend asked for everything but the frames. */
        private final RenderBackend backend;
        /** Number of frames presented. */
        private long frames;

        /**
         * Creates the backend.
         *
         * @param backend The backend asked for everything but the frames.
         */
        DiscardingBackend(RenderBackend backend)
        {
            this.backend = backend;
        }

        @Override
        public TextureStore getTextureStore()
        {
            return backend.getTextureStore();
        }

        @Override
        public boolean prepare(OutputFilter filter)
        {
            return backend.prepare(filter);
        }

        @Override
        public boolean isSupported(OutputFilter filter)
        {
            return backend.isSupported(filter);
        }

        @Override
        public void register(CustomFilter filter)
        {
            backend.register(filter);
        }

        @Override
        public void registerHqx(HqxRules rules)
        {
            backend.registerHqx(rules);
        }

        @Override
        public List<FilterParameter> getParameters(OutputFilter filter)
        {
            return backend.getParameters(filter);
        }

        @Override
        public void setParameter(OutputFilter filter, String name, float value)
        {
            backend.setParameter(filter, name, value);
        }

        @Override
        public float getParameter(OutputFilter filter, String name)
        {
            return backend.getParameter(filter, name);
        }

        @Override
        public void present(CommandBuffer commands)
        {
            frames++;
        }

        /**
         * Gets the number of frames presented.
         *
         * @return The number of frames.
         */
        long getFrameCount()
        {
            return frames;
        }
    }

    /**
     * Loop hook recording its calls with the state of the input before it advances and the presented frame count.
     */
    private static final class RecordingHook implements LoopHook
    {
        /** The events, shared with the scene. */
        private final List<String> events;
        /** The input state of the wiring. */
        private final InputState input;
        /** The render backend. */
        private final RecordingBackend backend;
        /** The command buffer of the frame. */
        private final CommandBuffer commands;

        /**
         * Creates the hook.
         *
         * @param events The events, shared with the scene.
         * @param input The input state of the wiring.
         * @param backend The render backend.
         * @param commands The command buffer of the frame.
         */
        RecordingHook(List<String> events, InputState input, RecordingBackend backend, CommandBuffer commands)
        {
            this.events = events;
            this.input = input;
            this.backend = backend;
            this.commands = commands;
        }

        @Override
        public void beforeStep()
        {
            events.add(input.isDown(JUMP) ? "before step down" : "before step released");
        }

        @Override
        public void afterStep()
        {
            events.add(input.isDown(JUMP) ? "after step down" : "after step released");
        }

        @Override
        public void beforeRender()
        {
            events.add("before render " + backend.getFrameCount());
        }

        @Override
        public void beforePresent(double alpha, double unscaledDeltaSeconds)
        {
            events.add("before present " + commands.size() + " " + unscaledDeltaSeconds);
            commands.add(1, 0, 0, 1, 1);
        }

        @Override
        public void afterRender()
        {
            events.add("after render " + backend.getFrameCount());
        }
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
    }
}
