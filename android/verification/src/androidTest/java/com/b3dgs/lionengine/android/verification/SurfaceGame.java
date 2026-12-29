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
package com.b3dgs.lionengine.android.verification;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import android.os.SystemClock;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.hqx.HqxTable;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Game of the device tests of the display and of the GPU parity (ADR-0144): a fixed frame presented by the Android
 * platform with {@link GlRenderBackend}, the display requests of the test applied on the GL thread, the effective
 * result, the geometry and the surface size kept after each frame, the results posted to a display listener, and the
 * whole surface captured on demand through the renderer (ADR-0199).
 */
final class SurfaceGame
{
    /** Waiting limit in milliseconds. */
    static final long TIMEOUT = 20_000L;
    /** Polling period in milliseconds. */
    private static final long POLL = 50L;

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the limit.
     */
    static boolean waitFor(Condition condition)
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT;
        while (!condition.holds() && SystemClock.uptimeMillis() < end)
        {
            SystemClock.sleep(POLL);
        }
        return condition.holds();
    }

    /** Frames rendered. */
    final AtomicInteger frames = new AtomicInteger();
    /** Results posted to the display listener, in order. */
    final List<EffectiveResult> posted = new CopyOnWriteArrayList<>();
    /** Logical frame width. */
    private final int width;
    /** Logical frame height. */
    private final int height;
    /** Initial request. */
    private final DisplayRequest request;
    /** Content of the frame. */
    private final Content content;
    /** Effective result seen by the render callback. */
    volatile EffectiveResult result;
    /** Geometry seen by the render callback. */
    volatile PresentationGeometry geometry;
    /** Surface width seen by the render callback. */
    volatile int surfaceWidth;
    /** Surface height seen by the render callback. */
    volatile int surfaceHeight;
    /** Platform, created on the main thread. */
    volatile AndroidPlatform platform;
    /** Request to apply on the GL thread, {@code null} if none. */
    private volatile DisplayRequest next;
    /** Run on the GL thread before each present, {@code null} for commands that never change; set before the start. */
    volatile Runnable beforePresent;
    /** Whether the next frame is captured. */
    private volatile boolean capture;
    /** Surface captured, ARGB from the top-left corner, {@code null} until read. */
    private volatile int[] snapshot;
    /** Commands of the frame. */
    private CommandBuffer commands;
    /** Renderer. */
    private GlRenderBackend backend;

    /**
     * Creates the game.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param request The initial request.
     * @param content The content of the frame.
     */
    SurfaceGame(int width, int height, DisplayRequest request, Content content)
    {
        this.width = width;
        this.height = height;
        this.request = request;
        this.content = content;
    }

    /**
     * Creates the platform on an activity and starts the loop, on the main thread.
     *
     * @param activity The activity.
     */
    void start(GameActivity activity)
    {
        start(activity, new Resources(), backend ->
        {
            // Nothing to register.
        });
    }

    /**
     * Creates the platform on an activity, sets the renderer up and starts the loop, on the main thread.
     *
     * @param activity The activity.
     * @param resources The resources of the renderer, holding the shaders of the custom filters.
     * @param setup The setup of the renderer, before the content is filled.
     */
    void start(GameActivity activity, Resources resources, Setup setup)
    {
        final AndroidLogSink sink = new AndroidLogSink();
        platform = new AndroidPlatform(activity, width, height, request, sink);
        backend = new GlRenderBackend(platform, resources);
        backend.registerHqx(new HqxTable());
        setup.apply(backend);
        platform.attach(backend);
        platform.addDisplayListener(posted::add);
        commands = new CommandBuffer(width, height, 16);
        content.fill(backend.getTextureStore(), commands);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(sink), step ->
        {
            // Nothing moves.
        }, (alpha, delta) -> render());
        platform.start(loop, loop.getInbox());
    }

    /**
     * Applies a request at the next frame, from the test thread.
     *
     * @param applied The request.
     */
    void apply(DisplayRequest applied)
    {
        next = applied;
    }

    /**
     * Captures the whole surface at the next frame, from the test thread.
     *
     * @return The surface, ARGB from the top-left corner, {@code null} if no frame came before the limit.
     */
    int[] capture()
    {
        snapshot = null;
        capture = true;
        waitFor(() -> snapshot != null);
        return snapshot;
    }

    /**
     * Applies the request of the test, presents the frame, keeps the display state and captures the surface when
     * asked, on the GL thread.
     */
    private void render()
    {
        final DisplayRequest applied = next;
        if (applied != null)
        {
            next = null;
            platform.apply(applied);
        }
        final Runnable refresh = beforePresent;
        if (refresh != null)
        {
            refresh.run();
        }
        backend.present(commands);
        result = platform.getEffectiveResult();
        geometry = platform.getPresentationGeometry();
        surfaceWidth = platform.getSurfaceWidth();
        surfaceHeight = platform.getSurfaceHeight();
        if (capture)
        {
            capture = false;
            // Published once filled: the test thread reads the array as soon as it sees it.
            final int[] pixels = new int[surfaceWidth * surfaceHeight];
            backend.capture(FrameSource.SURFACE, pixels);
            snapshot = pixels;
        }
        frames.incrementAndGet();
    }

    /**
     * Content of the frame, made once on the main thread before the start.
     */
    @FunctionalInterface
    interface Content
    {
        /**
         * Creates the textures and the commands of the frame.
         *
         * @param textures The texture store.
         * @param commands The commands, kept for every frame.
         */
        void fill(TextureStore textures, CommandBuffer commands);
    }

    /**
     * Setup of the renderer, on the main thread before the start.
     */
    @FunctionalInterface
    interface Setup
    {
        /**
         * Sets the renderer up.
         *
         * @param backend The renderer.
         */
        void apply(GlRenderBackend backend);
    }

    /**
     * Condition to wait for.
     */
    @FunctionalInterface
    interface Condition
    {
        /**
         * Tells whether the condition holds.
         *
         * @return {@code true} if it holds.
         */
        boolean holds();
    }
}
