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
package com.b3dgs.lionengine.render.awt;

import java.awt.BufferCapabilities;
import java.awt.Canvas;
import java.awt.Graphics;
import java.awt.GraphicsConfiguration;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;

/**
 * Buffer strategy given to {@code render-awt} instead of the one of the AWT window, so that a test reads a frame
 * where the renderer draws it and never from the screen (docs/testing.md): it draws into an accelerated image of the
 * graphics configuration of the window, of the surface size, the kind of image the buffer strategy of the window
 * draws into, and keeps a copy of each frame shown.
 *
 * <p>
 * The renderer gets it through {@link #attach(Platform)}, a view of the platform whose surface is a canvas that is
 * never shown and whose buffer strategy is this recorder. Threads: the renderer draws and shows on the runtime
 * thread; {@link #getShown()} may be read from another thread.
 * </p>
 */
final class FrameRecorder extends BufferStrategy
{
    /** Platform of the window, for its canvas and its surface size. */
    private final Platform platform;
    /** Image drawn into, {@code null} before the first frame. */
    private VolatileImage buffer;
    /** Copy of the last frame shown, {@code null} before the first one. */
    private volatile BufferedImage shown;

    /**
     * Creates the recorder.
     *
     * @param platform The platform of the window, with the {@link AwtSurface} capability.
     */
    FrameRecorder(Platform platform)
    {
        super();

        this.platform = platform;
    }

    /**
     * Returns a view of the platform whose {@link AwtSurface} capability gives a canvas drawn through this recorder;
     * every other call goes to the platform.
     *
     * @return The view, for the render backend.
     */
    Platform attach()
    {
        final AwtSurface surface = new RecordingSurface(this);
        return (Platform) Proxy.newProxyInstance(Platform.class.getClassLoader(), new Class<?>[]
        {
            Platform.class
        }, (proxy, method, arguments) ->
        {
            if ("getCapability".equals(method.getName()) && AwtSurface.class.equals(arguments[0]))
            {
                return surface;
            }
            try
            {
                return method.invoke(platform, arguments);
            }
            catch (final InvocationTargetException exception)
            {
                throw exception.getCause();
            }
        });
    }

    /**
     * Returns the last frame shown.
     *
     * @return The frame, of the surface size, {@code null} before the first one.
     */
    BufferedImage getShown()
    {
        return shown;
    }

    /**
     * Returns the graphics configuration of the window canvas.
     *
     * @return The configuration the window is drawn with.
     */
    private GraphicsConfiguration getConfiguration()
    {
        return platform.getCapability(AwtSurface.class).getCanvas().getGraphicsConfiguration();
    }

    @Override
    public BufferCapabilities getCapabilities()
    {
        return getConfiguration().getBufferCapabilities();
    }

    @Override
    public Graphics getDrawGraphics()
    {
        final GraphicsConfiguration configuration = getConfiguration();
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        if (buffer == null
            || buffer.getWidth() != width
            || buffer.getHeight() != height
            || buffer.validate(configuration) == VolatileImage.IMAGE_INCOMPATIBLE)
        {
            buffer = configuration.createCompatibleVolatileImage(width, height);
        }
        return buffer.createGraphics();
    }

    @Override
    public boolean contentsLost()
    {
        return buffer.contentsLost();
    }

    @Override
    public boolean contentsRestored()
    {
        return false;
    }

    @Override
    public void show()
    {
        shown = buffer.getSnapshot();
    }

    /**
     * Surface whose canvas is never shown and draws through a recorder.
     */
    private static final class RecordingSurface implements AwtSurface
    {
        /** Canvas of the surface. */
        private final Canvas canvas;

        /**
         * Creates the surface.
         *
         * @param strategy The buffer strategy of its canvas.
         */
        RecordingSurface(FrameRecorder strategy)
        {
            super();

            canvas = new RecordingCanvas(strategy);
        }

        @Override
        public Canvas getCanvas()
        {
            return canvas;
        }
    }

    /**
     * Canvas handed to {@code render-awt}, never shown: its buffer strategy is the recorder, and its graphics
     * configuration that of the window canvas, so that a capture of the surface draws into the kind of image the window
     * is drawn with. Not meant to be serialized: no {@code serialVersionUID} is declared (Sonar S4926).
     */
    @SuppressWarnings("serial")
    private static final class RecordingCanvas extends Canvas
    {
        /** Buffer strategy of the canvas. */
        private final transient FrameRecorder strategy;

        /**
         * Creates the canvas.
         *
         * @param strategy The buffer strategy of the canvas.
         */
        RecordingCanvas(FrameRecorder strategy)
        {
            super();

            this.strategy = strategy;
        }

        @Override
        public BufferStrategy getBufferStrategy()
        {
            return strategy;
        }

        @Override
        public GraphicsConfiguration getGraphicsConfiguration()
        {
            return strategy.getConfiguration();
        }
    }
}
