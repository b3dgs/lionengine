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
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Presentation of the logical frame on the surface with the effective filter chain (ADR-0006, ADR-0043, ADR-0062,
 * ADR-0064, ADR-0114, ADR-0135, ADR-0169, ADR-0209, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-007, REQ-FILTER-009,
 * REQ-DISPLAY-007), and the effect and lighting stages of the render commands on the logical frame (REQ-SPRITE-016).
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
    /** Output of the effect stages, of the logical frame size. */
    private final GlTarget effect = new GlTarget();
    /** Lighting stages. */
    private final GlLights lights;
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
        lights = new GlLights(version);
    }

    /**
     * Starts a frame: sets the presentation time and the frame count the passes of its effect stages and of its chain
     * read, and the generation of the current context.
     *
     * @param current The generation of the current context.
     */
    void begin(int current)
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
    }

    /**
     * Runs an effect stage on the logical frame (ADR-0209, REQ-FILTER-009): the passes of its filter read the frame
     * and draw into the effect target of the logical size, with the values of the frame given by
     * {@link #begin(int)}; the result is then copied into the frame inside the viewport of the stage, clipped to the
     * frame, with the scissor test and without blending. A filter that is not supported, or a viewport outside the
     * frame, changes nothing. The frame stays bound, with the scissor test on and blending off when the effect ran.
     *
     * @param gl The binding.
     * @param frame The logical frame, drawn up to the stage.
     * @param stage The stage.
     * @return {@code true} if the effect ran and changed the state of the binding.
     */
    boolean effect(Gl gl, GlTarget frame, RenderStage stage)
    {
        final int width = frame.getWidth();
        final int height = frame.getHeight();
        final int left = Math.max(stage.getViewportX(), 0);
        final int top = Math.max(stage.getViewportY(), 0);
        final int right = Math.min(stage.getViewportX() + stage.getViewportWidth(), width);
        final int bottom = Math.min(stage.getViewportY() + stage.getViewportHeight(), height);
        final boolean visible = right > left && bottom > top;
        final boolean run = visible && filters.isSupported(stage.getFilter());
        if (run)
        {
            presenter.prepare(gl, values.current);
            effect.ensure(gl, width, height, values.current);
            gl.glDisable(GlValues.SCISSOR_TEST);
            gl.glDisable(GlValues.BLEND);
            filters.getFilter(stage.getFilter()).run(gl, presenter, frame, effect, values);
            frame.bind(gl);
            gl.glEnable(GlValues.SCISSOR_TEST);
            gl.glScissor(left, height - bottom, right - left, bottom - top);
            presenter.draw(gl, effect.getTexture(), GlValues.NEAREST);
        }
        return run;
    }

    /**
     * Copies the part of the logical frame inside the viewport of a line-scroll stage into the target of the effect
     * stages, for the stage to read it while it writes the frame (ADR-0245, ADR-0260): the lines of a line scroll
     * read nothing outside their viewport clipped to the frame, so the rest of the target is left as it is. The
     * target stays bound, the scissor test and blending off.
     *
     * @param gl The binding.
     * @param frame The logical frame, drawn up to the stage.
     * @param stage The stage, whose viewport meets the frame.
     * @return The texture name of the copy, its row {@code 0} the bottom of the frame.
     */
    int copy(Gl gl, GlTarget frame, RenderStage stage)
    {
        final int height = frame.getHeight();
        final int left = Math.max(stage.getViewportX(), 0);
        final int top = Math.max(stage.getViewportY(), 0);
        final int right = (int) Math.min((long) stage.getViewportX() + stage.getViewportWidth(), frame.getWidth());
        final int bottom = (int) Math.min((long) stage.getViewportY() + stage.getViewportHeight(), height);
        presenter.prepare(gl, values.current);
        effect.ensure(gl, frame.getWidth(), height, values.current);
        effect.bind(gl);
        gl.glEnable(GlValues.SCISSOR_TEST);
        gl.glScissor(left, height - bottom, right - left, bottom - top);
        gl.glDisable(GlValues.BLEND);
        presenter.draw(gl, frame.getTexture(), GlValues.NEAREST);
        gl.glDisable(GlValues.SCISSOR_TEST);
        return effect.getTexture();
    }

    /**
     * Copies the logical frame out of a target drawn with a guard band (ADR-0452) into a target of the logical size:
     * the target drawn on is drawn over the viewport of the logical target moved left by the guard, at its own size,
     * so that each pixel reads the texel of its column plus the guard, with nearest-neighbor sampling and without
     * blending. The logical target stays bound.
     *
     * @param gl The binding.
     * @param drawn The target drawn on, wider than the logical frame by twice the guard.
     * @param guard The columns of the guard band on each side (positive).
     * @param logical The target of the logical frame, made for the logical size here.
     * @param current The generation of the current context.
     */
    void crop(Gl gl, GlTarget drawn, int guard, GlTarget logical, int current)
    {
        final int logicalWidth = drawn.getWidth() - 2 * guard;
        presenter.prepare(gl, current);
        logical.ensure(gl, logicalWidth, drawn.getHeight(), current);
        logical.bind(gl);
        gl.glViewport(-guard, 0, drawn.getWidth(), drawn.getHeight());
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glDisable(GlValues.BLEND);
        presenter.draw(gl, drawn.getTexture(), GlValues.NEAREST);
    }

    /**
     * Runs a lighting stage on the logical frame (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017): the frame inside the
     * viewport of the stage, clipped to the frame, multiplied by its light map ({@link GlLights}), each light by the
     * diffuse factor of the normals when the frame has a normal image. A viewport outside the frame changes
     * nothing. The frame stays bound, with the scissor test and blending on when the lighting ran.
     *
     * @param gl The binding.
     * @param frame The logical frame, drawn up to the stage.
     * @param stage The stage.
     * @param normals The texture name of the normal image drawn up to the stage ({@link GlNormals}),
     *            {@link GlNormals#NONE} for none.
     * @return {@code true} if the lighting ran and changed the state of the binding.
     */
    boolean lighting(Gl gl, GlTarget frame, RenderStage stage, int normals)
    {
        presenter.prepare(gl, values.current);
        return lights.run(gl, presenter, frame, stage, values.current, normals);
    }

    /**
     * Clears the surface and draws the logical frame into the geometry with the chain; only clears for an empty
     * geometry. The values of the frame are those of the last {@link #begin(int)}.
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
