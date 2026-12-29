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

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.FilterRegistry;
import com.b3dgs.lionengine.render.FilterValues;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Output filters of the OpenGL renderer: the standard filters it implements, the registered custom filters with a
 * fragment shader or passes, and the values of their parameters (ADR-0062, ADR-0064, ADR-0114, ADR-0127, ADR-0131,
 * ADR-0135, ADR-0144, REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-007,
 * REQ-FILTER-008).
 *
 * <p>
 * Implemented: {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} and {@link
 * OutputFilter#HQ3X} (the programs of {@link GlShaders#hqxFragment(int)} with their rules, one pass enlarging its
 * source two or three times, ADR-0169), {@link OutputFilter#CRT} (the program of {@link GlShaders#CRT_FRAGMENT}, given
 * the logical frame size and the values of its parameters), and every registered custom filter that has a fragment
 * shader, with its vertex shader if it has one, or passes ({@link CustomFilter#getPasses()}: a program per pass, of the
 * engine format or of the libretro format), of the kind it was registered with; each is a {@link GlPassFilter}. The
 * shader texts are read once, at the registration, from the resources of the backend. The values of the parameters of
 * the CRT and of every registered custom filter, whatever its implementations, are kept here and read by the programs
 * at each pass. Thread: the runtime thread.
 * </p>
 */
final class GlFilters
{
    /** Largest size of a shader file, in bytes: 1 MiB (ADR-0163). */
    static final int MAX_SHADER_SIZE = 1024 * 1024;
    /** Error of a shader file larger than {@link #MAX_SHADER_SIZE}. */
    private static final String ERROR_SIZE = "Shader larger than " + MAX_SHADER_SIZE + " bytes: ";

    /**
     * Creates resources without any file, for a game whose filters are the standard ones (ADR-0460).
     *
     * @return The resources, where every shader is missing.
     */
    static Resources withoutFiles()
    {
        return new Resources();
    }

    /**
     * Reads a shader file.
     *
     * @param resources The resources.
     * @param key The key of the file.
     * @return Its text.
     * @throws IllegalArgumentException If it is larger than {@value #MAX_SHADER_SIZE} bytes (ADR-0163).
     */
    static String read(Resources resources, ResourceKey key)
    {
        final byte[] bytes = resources.readBytes(key, MAX_SHADER_SIZE);
        if (bytes.length > MAX_SHADER_SIZE)
        {
            throw new IllegalArgumentException(ERROR_SIZE + key);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /** Resources holding the shaders. */
    private final Resources resources;
    /** Shading language version of the contexts. */
    private final int version;
    /** Registered custom filters, with the values of their parameters and of those of the CRT. */
    private final FilterRegistry registry = new FilterRegistry();
    /** GPU implementations of the CRT filter and of the registered custom filters, by registry id. */
    private final Map<String, GlPassFilter> programs = new HashMap<>();
    /** Program of the standard CRT, given the logical frame size. */
    private final GlFilterProgram crtProgram;

    /**
     * Creates the filters.
     *
     * @param resources The resources holding the shaders of the custom filters.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param frameWidth The logical frame width in pixels, whose columns the CRT filter knows.
     * @param frameHeight The logical frame height in pixels, whose rows the CRT scanlines follow.
     */
    GlFilters(Resources resources, int version, int frameWidth, int frameHeight)
    {
        this.resources = resources;
        this.version = version;
        final FilterValues crt = registry.getValues(OutputFilter.CRT);
        crtProgram = new GlFilterProgram(null, GlShaders.CRT_FRAGMENT, version, crt, frameWidth, frameHeight);
        programs.put(OutputFilter.CRT.id(), GlPassFilter.single(crtProgram));
    }

    /**
     * Follows a switch of the logical frame size (ADR-0451): the CRT follows the rows of the new frame; the registered
     * filters and the values of their parameters are kept.
     *
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     */
    void resize(int frameWidth, int frameHeight)
    {
        crtProgram.setFrameSize(frameWidth, frameHeight);
    }

    /**
     * Registers the rules of {@code HQ2X} and {@code HQ3X}, and makes their programs (ADR-0567).
     *
     * @param rules The rules.
     * @throws IllegalArgumentException If {@code rules} is {@code null}, or rules are already registered.
     */
    void registerHqx(HqxRules rules)
    {
        registry.addHqx(rules);
        programs.put(OutputFilter.HQ2X.id(),
                     GlPassFilter.scaled(GlFilterProgram.hqx(Hqx.MIN_SCALE, version, rules),
                                         PassScale.source(Hqx.MIN_SCALE)));
        programs.put(OutputFilter.HQ3X.id(),
                     GlPassFilter.scaled(GlFilterProgram.hqx(Hqx.MAX_SCALE, version, rules),
                                         PassScale.source(Hqx.MAX_SCALE)));
    }

    /**
     * Registers a custom filter, reading its fragment shader if it has one, and then its vertex shader if it has one,
     * or the shaders of its passes in their order. Nothing is registered when it fails.
     *
     * @param filter The custom filter.
     * @throws IllegalArgumentException If it is refused by {@link FilterRegistry#check(CustomFilter)}, or one of its
     *             shaders is larger than {@link #MAX_SHADER_SIZE}.
     * @throws ResourceException If one of its shaders is missing or cannot be read.
     */
    void register(CustomFilter filter)
    {
        final FilterValues parameters = registry.check(filter);
        final String id = filter.getFilter().id();
        final List<FilterPass> passes = FilterPass.check(filter);
        final ResourceKey shader = filter.getFragmentShader();
        if (!passes.isEmpty())
        {
            programs.put(id, GlPassFilter.of(programs(passes, parameters), passes));
        }
        else if (shader != null)
        {
            final ResourceKey vertex = filter.getVertexShader();
            final String fragmentSource = read(resources, shader);
            final String vertexSource = vertex == null ? null : read(resources, vertex);
            programs.put(id,
                         GlPassFilter.single(new GlFilterProgram(vertexSource, fragmentSource, version, parameters)));
        }
        registry.add(filter, parameters);
    }

    /**
     * Reads the shaders of passes and creates their programs.
     *
     * @param passes The passes, of one format.
     * @param parameters The values of the parameters of the filter.
     * @return The programs, by pass.
     * @throws ResourceException If one of the shaders is missing or cannot be read.
     */
    private GlPassProgram[] programs(List<FilterPass> passes, FilterValues parameters)
    {
        final GlPassProgram[] passPrograms = new GlPassProgram[passes.size()];
        for (int i = 0; i < passPrograms.length; i++)
        {
            final FilterPass pass = passes.get(i);
            final String text = read(resources, pass.shader());
            if (pass.format() == FilterPass.Format.LIBRETRO)
            {
                final String alias = i > 0 ? passes.get(i - 1).alias() : null;
                passPrograms[i] = new GlLibretroProgram(text, version, parameters, i + 1, alias);
            }
            else
            {
                final ResourceKey vertex = pass.vertexShader();
                final String vertexSource = vertex == null ? null : read(resources, vertex);
                passPrograms[i] = new GlFilterProgram(vertexSource, text, version, parameters);
            }
        }
        return passPrograms;
    }

    /**
     * Returns the values of the parameters of a filter.
     *
     * @param filter The filter.
     * @return The values of the CRT, or of the registered custom filter with the same identifier and kind;
     *         {@link FilterValues#NONE} for every other filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    FilterValues getValues(OutputFilter filter)
    {
        return registry.getValues(filter);
    }

    /**
     * Tells whether a filter is implemented.
     *
     * @param filter The filter.
     * @return {@code true} for every standard filter, {@code HQ2X} and {@code HQ3X} with their rules only, and for the
     *         registered custom filters, of the same kind, with a fragment shader or passes.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    boolean isSupported(OutputFilter filter)
    {
        final boolean registered = registry.isRegistered(filter);
        return registry.isStandardReady(filter) || registered && programs.containsKey(filter.id());
    }

    /**
     * Makes the programs of a filter in the current context (ADR-0479): those of {@code HQ2X} too for {@code HQ3X},
     * which it is drawn as below a scale of 3; none for {@code NONE} and {@code BILINEAR}, drawn by the presenter. The
     * error of the driver is written to the log, under the identifier of the filter it refuses (ADR-0490).
     *
     * @param gl The binding.
     * @param sink The log sink of the platform.
     * @param filter The filter, supported.
     * @param current The generation of the current context (positive).
     * @return {@code true} if the driver accepts every program.
     */
    boolean prepare(Gl gl, LogSink sink, OutputFilter filter, int current)
    {
        final GlPassFilter passes = getFilter(filter);
        final boolean smaller = !OutputFilter.HQ3X.equals(filter) || prepare(gl, sink, OutputFilter.HQ2X, current);
        return smaller && (passes == null || passes.prepare(gl, sink, filter.id(), current));
    }

    /**
     * Returns the GPU implementation of {@code HQ2X}, {@code HQ3X}, the CRT filter or a custom filter.
     *
     * @param filter The filter, supported.
     * @return The implementation, {@code null} for {@code NONE} and {@code BILINEAR}.
     */
    GlPassFilter getFilter(OutputFilter filter)
    {
        return programs.get(filter.id());
    }
}
