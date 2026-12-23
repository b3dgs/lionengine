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

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.PassScale;

/**
 * GPU implementation of a filter: its passes, run from an input render target to an output render target (ADR-0064,
 * ADR-0114, ADR-0127, ADR-0131, ADR-0135, REQ-FILTER-003, REQ-FILTER-007, REQ-FILTER-008).
 *
 * <p>
 * The input is the original frame of the filter: the logical frame for a scaling filter, the frame scaled to the
 * presentation geometry for a post filter; the output has the geometry size. Each pass draws into a render target of
 * the size of its scale, computed from the size of its source and the size of the output; the last pass draws straight
 * into the output when its size is the output size, otherwise into its own target, which is then drawn to the output
 * with nearest-neighbor sampling. Each pass reads its source on texture unit {@code 0} with its sampling and the
 * original frame on texture unit {@code 1} with the sampling of the first pass, both clamped to their edges. A filter
 * of one fragment shader is one pass of the engine format, of the output size, reading its source nearest-neighbor.
 * </p>
 *
 * <p>
 * The images of the engine format have their row {@code 0} at the bottom, as drawn with clip coordinates. The images of
 * the libretro format have their row {@code 0} at the top, as in libretro: the input is first copied upside down into
 * a target of its size, the original frame of the passes; each pass draws its quad unflipped, and the last one draws
 * into the output upside down, which shows the image upright. The targets are made at the first frame of a size and of
 * a context; a frame allocates nothing. Thread: the thread of the context.
 * </p>
 */
final class GlPassFilter
{
    /** Start of the message of a filter the driver refuses, before its identifier. */
    private static final String FILTER = "Output filter ";
    /** Middle of the message of a filter the driver refuses, after its identifier. */
    private static final String REFUSED = " refused by the graphics driver";
    /** Pass in the message of a filter of several passes, before its number. */
    private static final String PASS = ", pass ";
    /** Separator before the error of the driver. */
    private static final String SEPARATOR = ": ";

    /**
     * Creates the implementation of a filter of one pass of the engine format, of the output size, reading its source
     * nearest-neighbor.
     *
     * @param program The program of the pass.
     * @return The implementation.
     */
    static GlPassFilter single(GlFilterProgram program)
    {
        return new GlPassFilter(new GlPassProgram[]
        {
            program
        }, new PassScale[]
        {
            PassScale.OUTPUT_SIZE
        }, new boolean[1], new int[1], false);
    }

    /**
     * Creates the implementation of a filter of one pass of the engine format, of a scale of its own, reading its
     * source nearest-neighbor; its result is drawn to the output nearest-neighbor when its size is not the output
     * size.
     *
     * @param program The program of the pass.
     * @param scale The scale of the pass.
     * @return The implementation.
     */
    static GlPassFilter scaled(GlFilterProgram program, PassScale scale)
    {
        return new GlPassFilter(new GlPassProgram[]
        {
            program
        }, new PassScale[]
        {
            scale
        }, new boolean[1], new int[1], false);
    }

    /**
     * Creates the implementation of a filter of passes.
     *
     * @param programs The programs, by pass, as many as the passes.
     * @param passes The passes, not empty, of one format.
     * @return The implementation.
     */
    static GlPassFilter of(GlPassProgram[] programs, List<FilterPass> passes)
    {
        final int count = passes.size();
        final PassScale[] scales = new PassScale[count];
        final boolean[] linear = new boolean[count];
        final int[] modulos = new int[count];
        for (int i = 0; i < count; i++)
        {
            final FilterPass pass = passes.get(i);
            scales[i] = pass.scale();
            linear[i] = pass.linear();
            modulos[i] = pass.frameCountModulo();
        }
        final boolean libretro = passes.get(0).format() == FilterPass.Format.LIBRETRO;
        return new GlPassFilter(programs, scales, linear, modulos, libretro);
    }

    /** Programs, by pass. */
    private final GlPassProgram[] programs;
    /** Scales, by pass. */
    private final PassScale[] scales;
    /** Sampling of the source, by pass: {@link GlValues#NEAREST} or {@link GlValues#LINEAR}. */
    private final int[] samplings;
    /** Modulo of the frame count, by pass, {@code 0} for none. */
    private final int[] modulos;
    /** Targets of the passes that do not draw into the output, by pass. */
    private final GlTarget[] targets;
    /** Original frame of the libretro format: the input upside down. */
    private final GlTarget flipped = new GlTarget();
    /** Whether the passes are of the libretro format. */
    private final boolean libretro;
    /** Last message written to the log for this filter, empty before the first one. */
    private String reported = "";

    /**
     * Creates the implementation of a filter.
     *
     * @param programs The programs, by pass.
     * @param scales The scales, by pass.
     * @param linear Whether each pass reads its source with linear filtering, by pass.
     * @param modulos The modulo of the frame count, by pass, {@code 0} for none.
     * @param libretro {@code true} if the passes are of the libretro format.
     */
    private GlPassFilter(GlPassProgram[] programs,
                         PassScale[] scales,
                         boolean[] linear,
                         int[] modulos,
                         boolean libretro)
    {
        this.programs = programs.clone();
        this.scales = scales;
        this.modulos = modulos;
        this.libretro = libretro;
        samplings = new int[linear.length];
        targets = new GlTarget[linear.length];
        for (int i = 0; i < linear.length; i++)
        {
            samplings[i] = linear[i] ? GlValues.LINEAR : GlValues.NEAREST;
            targets[i] = new GlTarget();
        }
    }

    /**
     * Returns the original frame of the passes: the input, or for the libretro format the input copied upside down.
     *
     * @param gl The binding.
     * @param presenter The presenter.
     * @param input The input of the filter.
     * @param current The generation of the current context.
     * @return The original frame.
     */
    private GlTarget original(Gl gl, GlPresenter presenter, GlTarget input, int current)
    {
        if (libretro)
        {
            flipped.ensure(gl, input.getWidth(), input.getHeight(), current);
            flipped.bind(gl);
            presenter.drawFlipped(gl, input.getTexture(), GlValues.NEAREST);
            return flipped;
        }
        return input;
    }

    /**
     * Draws the result of the last pass to the output when it is in its own target, nearest-neighbor, upside down for
     * the libretro format.
     *
     * @param gl The binding.
     * @param presenter The presenter.
     * @param result The target of the last pass.
     * @param output The output of the filter.
     */
    private void finish(Gl gl, GlPresenter presenter, GlTarget result, GlTarget output)
    {
        if (result != output)
        {
            output.bind(gl);
            if (libretro)
            {
                presenter.drawFlipped(gl, result.getTexture(), GlValues.NEAREST);
            }
            else
            {
                presenter.draw(gl, result.getTexture(), GlValues.NEAREST);
            }
        }
    }

    /**
     * Writes the error of the driver to the log, at {@link LogLevel#WARNING}, unless it is the last one written for
     * this filter: a filter prepared again and again is told once (ADR-0490).
     *
     * @param sink The log sink of the platform.
     * @param id The identifier of the filter.
     * @param pass The number of the pass, from {@code 1}, given when the filter has several.
     * @param error The error, with the stage and the log of the driver.
     */
    private void report(LogSink sink, String id, int pass, String error)
    {
        final String place = programs.length > 1 ? PASS + pass : "";
        final String message = FILTER + id + REFUSED + place + SEPARATOR + error.trim();
        if (!message.equals(reported))
        {
            reported = message;
            sink.write(LogLevel.WARNING, message, null);
        }
    }

    /**
     * Makes the programs of the passes in the current context, up to the first one the driver refuses (ADR-0479),
     * whose error is written to the log (ADR-0490).
     *
     * @param gl The binding.
     * @param sink The log sink of the platform.
     * @param id The identifier of the filter, for the log.
     * @param current The generation of the current context (positive).
     * @return {@code true} if every program is made.
     */
    boolean prepare(Gl gl, LogSink sink, String id, int current)
    {
        boolean made = true;
        for (int i = 0; i < programs.length && made; i++)
        {
            final String error = programs[i].make(gl, current);
            made = error.isEmpty();
            if (!made)
            {
                report(sink, id, i + 1, error);
            }
        }
        return made;
    }

    /**
     * Runs the passes.
     *
     * @param gl The binding.
     * @param presenter The presenter, prepared in the current context.
     * @param input The input of the filter, its original frame.
     * @param output The output of the filter, of the geometry size, another target than the input.
     * @param values The values of the frame: context generation, time and frame count; the sizes are set here.
     * @throws IllegalStateException If a shader does not compile, a program does not link, or a framebuffer is not
     *             complete.
     */
    void run(Gl gl, GlPresenter presenter, GlTarget input, GlTarget output, GlPassValues values)
    {
        final GlTarget original = original(gl, presenter, input, values.current);
        values.originalWidth = original.getWidth();
        values.originalHeight = original.getHeight();
        GlTarget source = original;
        final int last = programs.length - 1;
        for (int i = 0; i <= last; i++)
        {
            final int width = scales[i].width(source.getWidth(), output.getWidth());
            final int height = scales[i].height(source.getHeight(), output.getHeight());
            final boolean direct = i == last && width == output.getWidth() && height == output.getHeight();
            final GlTarget target = direct ? output : targets[i];
            target.ensure(gl, width, height, values.current);
            target.bind(gl);
            values.sourceWidth = source.getWidth();
            values.sourceHeight = source.getHeight();
            values.outputWidth = width;
            values.outputHeight = height;
            values.frameCount = modulos[i] > 0 ? values.frames % modulos[i] : values.frames;
            programs[i].use(gl, values);
            GlPresenter.bind(gl, GlValues.TEXTURE1, original.getTexture(), samplings[0]);
            GlPresenter.bind(gl, GlValues.TEXTURE0, source.getTexture(), samplings[i]);
            if (libretro)
            {
                presenter.drawLibretro(gl, direct);
            }
            else
            {
                presenter.drawPass(gl);
            }
            source = target;
        }
        finish(gl, presenter, source, output);
    }
}
