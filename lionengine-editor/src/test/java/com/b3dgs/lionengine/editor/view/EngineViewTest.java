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
package com.b3dgs.lionengine.editor.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the loop of a view (desktop-editor.md, "Views of the engine" and "Lifecycle and threads", ADR-0364): a scene
 * driven by a headless platform on a controllable clock, recorded by the recording backend; its steps, its frames, the
 * pause, one step and the time scales 1/2 and 1/4.
 */
final class EngineViewTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 32;
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** Frames of one second at 60 Hz. */
    private static final int SECOND = 60;

    /**
     * A scene that counts its steps and draws one entry at the column of its step count.
     */
    private static final class CountingScene implements ViewScene
    {
        /** Texture of the entry. */
        private final int texture;
        /** Steps run. */
        private int count;
        /** Times closed. */
        private int closed;

        /**
         * Creates the scene and its texture.
         *
         * @param backend The backend of the view.
         */
        CountingScene(RenderBackend backend)
        {
            texture = backend.getTextureStore().create(1, 1, new int[]
            {
                0xFFFF0000
            });
        }

        @Override
        public void update(double stepSeconds)
        {
            count++;
        }

        @Override
        public void render(CommandBuffer buffer, double alpha)
        {
            buffer.add(texture, 0, 0, 1, 1).position((float) count, 0.0F);
        }

        @Override
        public void close()
        {
            closed++;
        }
    }

    /** Clock of the loop, moved by the test. */
    private final ControllableClock clock = new ControllableClock();
    /** Backend recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Platform of the view. */
    private final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                                   HEIGHT,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Creates a view on the platform and starts it, then runs its first frame (no elapsed time).
     *
     * @return The view.
     */
    private EngineView start()
    {
        final EngineView view = new EngineView(backend, WIDTH, HEIGHT, CountingScene::new, clock, new Log());
        platform.attach(backend);
        platform.start(view.getLoop(), view.getLoop().getInbox());
        platform.iterate();
        return view;
    }

    /**
     * Runs frames of 60 Hz.
     *
     * @param frames The number of frames.
     */
    private void run(int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            clock.advance(FRAME_NANOS);
            platform.iterate();
        }
    }

    /**
     * Returns the column of the entry of the last frame.
     *
     * @return The column, the step count the scene rendered.
     */
    private int lastColumn()
    {
        return (int) backend.getLastFrame().get(0).getX();
    }

    /**
     * Test a running view: one step per frame of 60 Hz, one frame presented per iteration with the state of the scene,
     * each told to the frame listener.
     */
    @Test
    void testRuns()
    {
        final EngineView view = start();
        final List<RenderBackend> presented = new ArrayList<>();
        view.setFrameListener(presented::add);
        run(SECOND);

        assertEquals(SECOND, view.getSteps());
        assertEquals(SECOND + 1, backend.getFrameCount());
        assertEquals(SECOND, lastColumn());
        assertEquals(SECOND, presented.size());
        assertSame(backend, presented.get(0));
        assertFalse(view.isPaused());
        assertTrue(view.isActive());

        view.setFrameListener(null);
        run(1);
        assertEquals(SECOND, presented.size());
    }

    /**
     * Test the pause, one step and the resume: paused, the scene is not updated and its last state is drawn; one step
     * runs the update once, shown at the next frame; the resume catches up no paused time.
     */
    @Test
    void testPauseAndStep()
    {
        final EngineView view = start();
        run(SECOND);
        view.pause();
        assertTrue(view.isPaused());
        run(SECOND);
        assertEquals(SECOND, view.getSteps());
        assertEquals(SECOND, lastColumn());

        view.step();
        assertEquals(SECOND + 1, view.getSteps());
        run(SECOND);
        assertEquals(SECOND + 1, view.getSteps());
        assertEquals(SECOND + 1, lastColumn());
        assertTrue(view.isPaused());

        // The frame of the resume discards its elapsed time, as the loop does after a pause: no catch-up.
        view.play();
        assertFalse(view.isPaused());
        run(SECOND);
        assertEquals(2 * SECOND, view.getSteps());
    }

    /**
     * Test one step of a running view: the view pauses, the scene runs exactly one more step.
     */
    @Test
    void testStepWhileRunning()
    {
        final EngineView view = start();
        run(SECOND);
        view.step();
        assertTrue(view.isPaused());
        run(SECOND);
        assertEquals(SECOND + 1, view.getSteps());
    }

    /**
     * Test the time scales 1/2 and 1/4: half and a quarter of the steps of the same time.
     */
    @Test
    void testTimeScale()
    {
        final EngineView view = start();
        assertEquals(EngineView.SCALE_NORMAL, view.getTimeScale());
        view.setTimeScale(EngineView.SCALE_HALF);
        assertEquals(EngineView.SCALE_HALF, view.getTimeScale());
        run(SECOND);
        assertEquals(SECOND / 2, view.getSteps());

        view.setTimeScale(EngineView.SCALE_QUARTER);
        run(SECOND);
        assertEquals(SECOND / 2 + SECOND / 4, view.getSteps());

        view.setTimeScale(EngineView.SCALE_NORMAL);
        run(SECOND);
        assertEquals(SECOND / 2 + SECOND / 4 + SECOND, view.getSteps());

        assertThrows(IllegalArgumentException.class, () -> view.setTimeScale(2.0));
        assertEquals(EngineView.SCALE_NORMAL, view.getTimeScale());
    }

    /**
     * Test the close: the scene is closed once, the view is no longer active and refuses a step.
     */
    @Test
    void testClose()
    {
        final EngineView view = start();
        final CountingScene scene = (CountingScene) view.getScene();
        view.close();
        view.close();

        assertEquals(1, scene.closed);
        assertFalse(view.isActive());
        assertThrows(IllegalStateException.class, view::step);
    }

    /**
     * Test the arguments refused.
     */
    @Test
    void testArguments()
    {
        final Log log = new Log();
        final ViewSceneFactory factory = CountingScene::new;
        final ViewSceneFactory none = created -> null;
        assertThrows(IllegalArgumentException.class, () -> new EngineView(null, WIDTH, HEIGHT, factory, clock, log));
        assertThrows(IllegalArgumentException.class, () -> new EngineView(backend, WIDTH, HEIGHT, null, clock, log));
        assertThrows(IllegalArgumentException.class, () -> new EngineView(backend, WIDTH, HEIGHT, factory, null, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new EngineView(backend, WIDTH, HEIGHT, factory, clock, null));
        assertThrows(IllegalArgumentException.class, () -> new EngineView(backend, 0, HEIGHT, factory, clock, log));
        assertThrows(IllegalArgumentException.class, () -> new EngineView(backend, WIDTH, HEIGHT, none, clock, log));
    }
}
