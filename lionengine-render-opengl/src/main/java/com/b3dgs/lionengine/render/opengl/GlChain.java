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
package com.b3dgs.lionengine.render.opengl;

import java.util.List;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Presentation of the logical frame on the surface with the effective filter chain (ADR-0006, ADR-0043, ADR-0062,
 * ADR-0064, ADR-0114, ADR-0135, ADR-0169, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-007, REQ-DISPLAY-007).
 *
 * <p>
 * The surface is cleared to opaque black, then the logical frame is drawn into the presentation geometry, in device
 * pixels from the top-left corner. A chain of standard filters draws it scaled with nearest-neighbor sampling, or
 * bilinear filtering for {@link OutputFilter#BILINEAR}. {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X} are
 * enlarged by the hqx program of the scale {@link Hqx#scaleOf(OutputFilter, double, double)} gives into a render
 * target, then sampled nearest-neighbor to the geometry; below a scale of 2 they are drawn as {@link OutputFilter#NONE}
 * (ADR-0169). A chain holding a custom filter, a post filter (the standard CRT, ADR-0127) or such an hqx filter runs on
 * the GPU as the CPU chain of the AWT renderer does (ADR-0064): the frame is scaled to the geometry size into a render
 * target, by the custom scaling filter, by hqx, or by the standard one; each post filter then runs on the result, the
 * output of one being the input of the next, in two render targets in turn; the result is drawn at the geometry
 * position without scaling. A custom filter or the CRT runs its passes ({@link GlPassFilter}, ADR-0135) from its input
 * to its output. The targets are made at the first frame of a geometry size and of a context. Each filter pass gets the
 * presentation time, in seconds since the first presentation, and the frame count, the number of frames presented
 * before, {@code 0} at the first, wrapping to {@code 0} after {@link Integer#MAX_VALUE} (ADR-0131), reduced by the
 * modulo of the pass. Thread: the thread of the context.
 * </p>
 */
final class GlChain
{
    /** Nanoseconds in a second. */
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    /**
     * Tells whether the scaling filter at the head of a chain runs as passes: a custom scaling filter, or
     * {@code HQ2X} or {@code HQ3X} at a presentation scale of at least 2 on both axes (ADR-0169); below, they are drawn
     * as {@code NONE}.
     *
     * @param head The first filter of the chain.
     * @param geometry The presentation geometry.
     * @return {@code true} if the head runs as passes.
     */
    private static boolean isScalingPass(OutputFilter head, PresentationGeometry geometry)
    {
        final boolean hqx = Hqx.scaleOf(head, geometry.scaleX(), geometry.scaleY()) > 0;
        return head.kind() == FilterKind.SCALING && (!head.isStandard() || hqx);
    }

    /**
     * Returns the filter whose passes draw the head of a chain: {@code HQ2X} for {@code HQ3X} below a scale of 3, the
     * head otherwise.
     *
     * @param head The first filter of the chain, run as passes.
     * @param geometry The presentation geometry.
     * @return The filter.
     */
    private static OutputFilter getScaling(OutputFilter head, PresentationGeometry geometry)
    {
        if (Hqx.scaleOf(head, geometry.scaleX(), geometry.scaleY()) == Hqx.MIN_SCALE)
        {
            return OutputFilter.HQ2X;
        }
        return head;
    }

    /**
     * Tells whether a chain needs the render targets: it holds a custom filter or a post filter, or {@code HQ2X} or
     * {@code HQ3X} at a scale of at least 2.
     *
     * @param chain The chain.
     * @param geometry The presentation geometry.
     * @return {@code true} if one of its filters runs as passes.
     */
    private static boolean hasPasses(List<OutputFilter> chain, PresentationGeometry geometry)
    {
        boolean passes = !chain.isEmpty() && isScalingPass(chain.get(0), geometry);
        for (int i = 0; i < chain.size() && !passes; i++)
        {
            final OutputFilter filter = chain.get(i);
            passes = !filter.isStandard() || filter.kind() == FilterKind.POST;
        }
        return passes;
    }

    /**
     * Returns the sampling of a standard scaling filter.
     *
     * @param filter The scaling filter, {@code null} for none.
     * @return {@link GlValues#LINEAR} for {@link OutputFilter#BILINEAR}, {@link GlValues#NEAREST} otherwise.
     */
    private static int sampling(OutputFilter filter)
    {
        return OutputFilter.BILINEAR.equals(filter) ? GlValues.LINEAR : GlValues.NEAREST;
    }

    /** Presenter of the textures. */
    private final GlPresenter presenter;
    /** First target of the geometry size. */
    private final GlTarget first = new GlTarget();
    /** Second target of the geometry size. */
    private final GlTarget second = new GlTarget();
    /** Filters of the backend. */
    private final GlFilters filters;
    /** Values of the passes: the clock of the frame and the sizes of each pass. */
    private final GlPassValues values = new GlPassValues();
    /** Time of the first presentation, in nanoseconds of {@link System#nanoTime()}. */
    private long start;
    /** Whether {@link #start} is set. */
    private boolean started;
    /** Frames presented before the current one. */
    private int frames;

    /**
     * Creates the presentation.
     *
     * @param filters The filters of the backend.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlChain(GlFilters filters, int version)
    {
        this.filters = filters;
        presenter = new GlPresenter(version);
    }

    /**
     * Clears the surface and draws the logical frame into the geometry with the chain; only clears for an empty
     * geometry.
     *
     * @param gl The binding.
     * @param frame The logical frame.
     * @param geometry The presentation geometry, in device pixels from the top-left corner of the surface.
     * @param chain The effective chain, filters this renderer implements.
     * @param surfaceWidth The surface width in device pixels.
     * @param surfaceHeight The surface height in device pixels.
     * @param current The generation of the current context.
     */
    void present(Gl gl,
                 GlTarget frame,
                 PresentationGeometry geometry,
                 List<OutputFilter> chain,
                 int surfaceWidth,
                 int surfaceHeight,
                 int current)
    {
        final long now = System.nanoTime();
        if (!started)
        {
            start = now;
            started = true;
        }
        values.time = (float) ((now - start) / NANOS_PER_SECOND);
        values.frames = frames;
        values.current = current;
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, 0);
        gl.glViewport(0, 0, surfaceWidth, surfaceHeight);
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glDisable(GlValues.BLEND);
        gl.glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        gl.glClear(GlValues.COLOR_BUFFER_BIT);
        if (geometry.width() > 0 && geometry.height() > 0)
        {
            presenter.prepare(gl, current);
            final int texture;
            final int filter;
            if (hasPasses(chain, geometry))
            {
                texture = run(gl, frame, geometry, chain, current);
                gl.glBindFramebuffer(GlValues.FRAMEBUFFER, 0);
                filter = GlValues.NEAREST;
            }
            else
            {
                texture = frame.getTexture();
                filter = sampling(chain.isEmpty() ? null : chain.get(0));
            }
            gl.glViewport(geometry.x(),
                          surfaceHeight - geometry.y() - geometry.height(),
                          geometry.width(),
                          geometry.height());
            presenter.draw(gl, texture, filter);
        }
        frames = frames == Integer.MAX_VALUE ? 0 : frames + 1;
    }

    /**
     * Runs a chain holding a custom filter, a post filter, or {@code HQ2X} or {@code HQ3X} enlarging the frame, into
     * the targets of the geometry size.
     *
     * @param gl The binding.
     * @param frame The logical frame.
     * @param geometry The presentation geometry.
     * @param chain The effective chain.
     * @param current The generation of the current context.
     * @return The texture of the result, of the geometry size.
     */
    private int run(Gl gl, GlTarget frame, PresentationGeometry geometry, List<OutputFilter> chain, int current)
    {
        final int width = geometry.width();
        final int height = geometry.height();
        first.ensure(gl, width, height, current);
        second.ensure(gl, width, height, current);
        final OutputFilter head = chain.get(0);
        final boolean scales = head.kind() == FilterKind.SCALING;
        if (isScalingPass(head, geometry))
        {
            filters.getFilter(getScaling(head, geometry)).run(gl, presenter, frame, first, values);
        }
        else
        {
            first.bind(gl);
            presenter.draw(gl, frame.getTexture(), sampling(scales ? head : null));
        }
        GlTarget source = first;
        GlTarget output = second;
        for (int i = scales ? 1 : 0; i < chain.size(); i++)
        {
            filters.getFilter(chain.get(i)).run(gl, presenter, source, output, values);
            final GlTarget swap = source;
            source = output;
            output = swap;
        }
        return source.getTexture();
    }
}
