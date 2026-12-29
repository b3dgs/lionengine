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

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Render backend of the AWT platform (ADR-0006, ADR-0022, ADR-0026, ADR-0033, ADR-0043, ADR-0046, ADR-0047, ADR-0127,
 * ADR-0131, ADR-0199, ADR-0209, ADR-0451, REQ-SPRITE-010, REQ-FE-003, REQ-FE-004, REQ-PLATFORM-001, REQ-FILTER-001,
 * REQ-FILTER-005, REQ-FILTER-009).
 *
 * <p>
 * Created for a platform that has the {@link AwtSurface} capability ({@code platform-awt}), then attached to it before
 * its start. Each {@link #present(CommandBuffer)} draws the entries on an image of the logical frame, cleared to opaque
 * black, with nearest-neighbor sampling; then it scales that image to the canvas with the presentation geometry of the
 * platform, in device pixels (ADR-0043), with the scaling filter of the effective chain, and fills the rest of the
 * canvas with black. A tinted entry
 * copies its source rectangle on the CPU; an entry whose texture is not alive draws nothing. An effect stage of the
 * buffer runs the {@link com.b3dgs.lionengine.render.CpuFilter} of its filter on the logical frame between the entries
 * of two layers, and is skipped when its filter has none (ADR-0209). Before the window is
 * shown, only the logical frame is drawn. A capture copies the logical frame, or draws it again as presented into
 * an image of the surface size ({@link #capture(FrameSource, int[])}). When the logical frame size of the platform
 * was switched since the last present ({@link Platform#setLogicalSize(com.b3dgs.lionengine.platform.LogicalSize)}),
 * the next present makes the image of the logical frame, its blending and stage buffers and the buffers of its filters
 * for the new size first, keeping the registered filters and the values of their parameters (ADR-0451). With a guard
 * band in the buffer ({@link CommandBuffer#getGuard()}, ADR-0452), the entries are drawn on an image wider by the
 * guard on each side, and only the logical frame is presented and captured; the image is made again when the guard
 * changes.
 * </p>
 *
 * <p>
 * Textures are images created from the pixel arrays at their first use or at {@code prepare}. Output filters
 * (ADR-0063, ADR-0169): {@link OutputFilter#NONE} and {@link OutputFilter#BILINEAR} drawn by Java2D,
 * {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X} drawn by the hqx scaler of {@code render-api} at a
 * presentation scale of 2 or more ({@code HQ3X} as {@code HQ2X} below 3, both as {@code NONE} below 2), and the post
 * filter {@link OutputFilter#CRT} and the registered custom filters with a CPU implementation, run on the CPU at the
 * size of the presentation geometry (ADR-0064, ADR-0127), each given the values of its parameters (ADR-0131); the
 * shaders of a custom filter are not used. Thread: the runtime thread of the platform.
 * </p>
 *
 * @since 11.0.0
 */
public final class AwtRenderBackend implements RenderBackend
{
    /** Number of buffers of the canvas, as the platform makes them. */
    private static final int BUFFERS = 2;
    /** Color of the surface outside the presented frame. */
    private static final Color BARS = new Color(AwtFrame.CLEAR, true);

    /** Platform, for its presentation geometry and its surface size. */
    private final Platform platform;
    /** Canvas of the surface. */
    private final Canvas canvas;
    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Shaders of the entries, meshes and drawing into a texture. */
    private final AwtShapes shapes = new AwtShapes();
    /** Logical frame, replaced when the logical frame size of the platform changes (ADR-0451). */
    private AwtFrame frame;
    /** Output filters and the presentation of the logical frame with the effective chain. */
    private final AwtFilters filters;
    /** Identity transform, to draw in device pixels. */
    private final AffineTransform identity = new AffineTransform();
    /** Capture of the presented frames. */
    private final AwtCapture capture;
    /** Surface width the buffers were made for, {@code -1} before the first present. */
    private int buffersWidth = -1;
    /** Surface height the buffers were made for. */
    private int buffersHeight = -1;
    /** Screen mode the buffers were made for, {@code null} before the first present. */
    private ScreenMode buffersMode;

    /**
     * Creates the backend of a platform.
     *
     * @param platform The platform it presents on, with the {@link AwtSurface} capability (never {@code null}).
     * @throws IllegalArgumentException If {@code platform} is {@code null} or has no {@link AwtSurface}.
     */
    public AwtRenderBackend(Platform platform)
    {
        Checks.notNull(platform, "Platform");
        final AwtSurface surface = platform.getCapability(AwtSurface.class);
        if (surface == null)
        {
            throw new IllegalArgumentException("Platform without AWT surface: " + platform);
        }
        this.platform = platform;
        canvas = surface.getCanvas();
        filters = new AwtFilters(platform.getLogicalWidth(), platform.getLogicalHeight());
        frame = new AwtFrame(platform.getLogicalWidth(), platform.getLogicalHeight(), filters, shapes);
        capture = new AwtCapture(canvas, filters, BARS);
    }

    /**
     * Draws the logical frame on the surface, in device pixels, until the buffer contents are kept.
     *
     * @param strategy The buffer strategy of the canvas.
     * @param geometry The presentation geometry.
     * @param chain The effective chain.
     */
    private void show(BufferStrategy strategy, PresentationGeometry geometry, List<OutputFilter> chain)
    {
        final BufferedImage image = frame.getImage();
        do
        {
            do
            {
                final Graphics2D graphics = (Graphics2D) strategy.getDrawGraphics();
                graphics.setTransform(identity);
                graphics.setColor(BARS);
                graphics.fillRect(0, 0, platform.getSurfaceWidth(), platform.getSurfaceHeight());
                filters.draw(graphics, image, geometry, chain);
                graphics.dispose();
            }
            while (strategy.contentsRestored());
            strategy.show();
        }
        while (strategy.contentsLost());
        Toolkit.getDefaultToolkit().sync();
    }

    @Override
    public TextureStore getTextureStore()
    {
        return textures;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The scaling filters {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} and
     * {@link OutputFilter#HQ3X}, the last two drawn by the hqx scaler of {@code render-api} (ADR-0169), the post filter
     * {@link OutputFilter#CRT} on the CPU (ADR-0127), and the registered custom filters that have a CPU implementation
     * (ADR-0064).
     * </p>
     */
    @Override
    public boolean isSupported(OutputFilter filter)
    {
        return filters.isSupported(filter);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend (ADR-0064, ADR-0131): a registered filter is supported when it has a
     * {@link com.b3dgs.lionengine.render.CpuFilter}, whatever its shaders; it receives the default of each parameter
     * at once.
     * </p>
     */
    @Override
    public void register(CustomFilter filter)
    {
        filters.register(filter);
    }

    @Override
    public void registerHqx(HqxRules rules)
    {
        filters.registerHqx(rules);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend: every filter it implements runs, with nothing to make ready.
     * </p>
     */
    @Override
    public boolean prepare(OutputFilter filter)
    {
        return isSupported(filter);
    }

    @Override
    public List<FilterParameter> getParameters(OutputFilter filter)
    {
        return filters.getValues(filter).getParameters();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend (ADR-0131): the value is given at once to the CPU implementation of the filter, the standard CRT
     * or the {@link com.b3dgs.lionengine.render.CpuFilter} of a registered custom filter, used from the next frame.
     * </p>
     */
    @Override
    public void setParameter(OutputFilter filter, String name, float value)
    {
        filters.setParameter(filter, name, value);
    }

    @Override
    public float getParameter(OutputFilter filter, String name)
    {
        return filters.getValues(filter).getValue(name);
    }

    @Override
    public void registerShader(CustomShader shader)
    {
        shapes.register(shader);
    }

    @Override
    public boolean prepareShader(CustomShader shader)
    {
        return shapes.prepare(shader);
    }

    @Override
    public void draw(int target, CommandBuffer commands)
    {
        shapes.draw(target, commands, textures, false);
    }

    @Override
    public void drawOver(int target, CommandBuffer commands)
    {
        shapes.draw(target, commands, textures, true);
    }

    @Override
    public boolean isDrawn(int target)
    {
        return textures.isDrawn(target);
    }

    @Override
    public void present(CommandBuffer commands)
    {
        Checks.notNull(commands, "Commands");
        final int width = platform.getLogicalWidth();
        final int height = platform.getLogicalHeight();
        final int guard = commands.getGuard();
        final boolean resized = !frame.hasSize(width, height);
        if (resized || !frame.hasGuard(guard))
        {
            frame.dispose();
            if (resized)
            {
                filters.resize(width, height);
            }
            frame = new AwtFrame(width, height, guard, filters, shapes);
        }
        frame.draw(commands, textures);
        final PresentationGeometry geometry = platform.getPresentationGeometry();
        final List<OutputFilter> chain = platform.getEffectiveResult().effective().filters();
        capture.presented(geometry, chain, platform.getSurfaceWidth(), platform.getSurfaceHeight());
        refreshBuffers();
        final BufferStrategy strategy = canvas.getBufferStrategy();
        if (strategy != null)
        {
            show(strategy, geometry, chain);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * {@link FrameSource#LOGICAL} copies the image of the logical frame. {@link FrameSource#SURFACE} draws the logical
     * frame again with the same bars, presentation geometry, effective chain and CPU filters as the last present, into
     * an image of the graphics configuration of the canvas, the kind of image its buffers are, or into an image in
     * memory when the canvas has none (never shown); the frame shown cannot be read back from the buffer strategy. The
     * image is kept while the surface size and the configuration stay the same.
     * </p>
     */
    @Override
    public void capture(FrameSource source, int[] target)
    {
        capture.capture(source, target, frame.getImage());
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A CPU backend: one draw call per entry whose texture was alive, the presentation on the surface not counted.
     * </p>
     */
    @Override
    public int getDrawCalls()
    {
        return frame.getDrawn();
    }

    /**
     * Makes the buffers of the canvas again when the surface size or the screen mode changed since they were made, on
     * the runtime thread that draws into them. Buffers kept across a change of screen mode can present nothing on some
     * systems (Windows, after leaving exclusive full screen), and making them on another thread while this one draws
     * races with the drawing.
     */
    private void refreshBuffers()
    {
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        final ScreenMode mode = platform.getEffectiveResult().effective().screenMode();
        final boolean changed = width != buffersWidth || height != buffersHeight || mode != buffersMode;
        if (changed && canvas.isDisplayable() && width > 0 && height > 0)
        {
            canvas.createBufferStrategy(BUFFERS);
            buffersWidth = width;
            buffersHeight = height;
            buffersMode = mode;
        }
    }
}
