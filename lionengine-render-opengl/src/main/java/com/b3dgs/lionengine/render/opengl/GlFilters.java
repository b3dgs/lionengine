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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.FilterValues;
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
 * Implemented: {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} (its stand-in
 * {@code Scale2x}, the program of {@link GlShaders#SCALE2X_FRAGMENT}, one pass doubling its source, ADR-0144),
 * {@link OutputFilter#CRT} (the program of {@link GlShaders#CRT_FRAGMENT}, given the logical frame size and the values
 * of its parameters), and every registered
 * custom filter that has a fragment shader, with its vertex shader if it has one, or passes
 * ({@link CustomFilter#getPasses()}: a program per pass, of the engine format or of the libretro format), of the kind
 * it was registered with; each is a {@link GlPassFilter}. The shader texts are read once, at the registration, from the
 * resources of the backend. The values of the parameters
 * of the CRT and of every registered custom filter, whatever its implementations, are kept here and read by the
 * programs at each pass. Thread: the runtime thread.
 * </p>
 */
final class GlFilters
{
    /** Size of the read buffer. */
    private static final int BUFFER_SIZE = 4096;

    /** Resources holding the shaders. */
    private final Resources resources;
    /** Shading language version of the contexts. */
    private final int version;
    /** Registered custom filters by registry id. */
    private final Map<String, CustomFilter> custom = new HashMap<>();
    /** GPU implementations of the CRT filter and of the registered custom filters, by registry id. */
    private final Map<String, GlPassFilter> programs = new HashMap<>();
    /** Values of the parameters of the CRT and of the registered custom filters, by identifier and kind. */
    private final Map<OutputFilter, FilterValues> values = new HashMap<>();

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
        final FilterValues crt = new FilterValues(FilterParameter.standard(OutputFilter.CRT));
        values.put(OutputFilter.CRT, crt);
        programs.put(OutputFilter.CRT.id(),
                     GlPassFilter.single(new GlFilterProgram(null,
                                                             GlShaders.CRT_FRAGMENT,
                                                             version,
                                                             crt,
                                                             frameWidth,
                                                             frameHeight)));
        programs.put(OutputFilter.HQ2X.id(),
                     GlPassFilter.scaled(new GlFilterProgram(null,
                                                             GlShaders.SCALE2X_FRAGMENT,
                                                             version,
                                                             FilterValues.NONE),
                                         PassScale.source(2.0F)));
    }

    /**
     * Registers a custom filter, reading its fragment shader if it has one, and then its vertex shader if it has one,
     * or the shaders of its passes in their order. Nothing is registered when it fails.
     *
     * @param filter The custom filter.
     * @throws IllegalArgumentException If {@code filter} or its identifier is {@code null}, the identifier is a
     *             standard one, a filter with the same identifier is already registered, its parameters are
     *             {@code null}, hold {@code null} or two of the same name, or its passes are refused
     *             ({@link FilterPass#check(CustomFilter)}).
     * @throws ResourceException If one of its shaders is missing or cannot be read.
     */
    void register(CustomFilter filter)
    {
        final OutputFilter id = filter == null ? null : filter.getFilter();
        if (id == null || id.isStandard() || custom.containsKey(id.id()))
        {
            throw new IllegalArgumentException("Invalid custom filter: " + id);
        }
        final FilterValues parameters = new FilterValues(filter.getParameters());
        final List<FilterPass> passes = FilterPass.check(filter);
        final ResourceKey shader = filter.getFragmentShader();
        if (!passes.isEmpty())
        {
            programs.put(id.id(), GlPassFilter.of(programs(passes, parameters), passes));
        }
        else if (shader != null)
        {
            final ResourceKey vertex = filter.getVertexShader();
            final String fragmentSource = read(shader);
            final String vertexSource = vertex == null ? null : read(vertex);
            programs.put(id.id(),
                         GlPassFilter.single(new GlFilterProgram(vertexSource, fragmentSource, version, parameters)));
        }
        custom.put(id.id(), filter);
        values.put(id, parameters);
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
            final String text = read(pass.shader());
            if (pass.format() == FilterPass.Format.LIBRETRO)
            {
                final String alias = i > 0 ? passes.get(i - 1).alias() : null;
                passPrograms[i] = new GlLibretroProgram(text, version, parameters, i + 1, alias);
            }
            else
            {
                final ResourceKey vertex = pass.vertexShader();
                final String vertexSource = vertex == null ? null : read(vertex);
                passPrograms[i] = new GlFilterProgram(vertexSource, text, version, parameters);
            }
        }
        return passPrograms;
    }

    /**
     * Returns the values of the parameters of a filter.
     *
     * @param filter The filter (not {@code null}).
     * @return The values of the CRT, or of the registered custom filter with the same identifier and kind;
     *         {@link FilterValues#NONE} for every other filter.
     */
    FilterValues getValues(OutputFilter filter)
    {
        return values.getOrDefault(filter, FilterValues.NONE);
    }

    /**
     * Reads a shader as UTF-8 text.
     *
     * @param key The shader key.
     * @return The text.
     * @throws ResourceException If the shader is missing or cannot be read.
     */
    private String read(ResourceKey key)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream input = resources.open(key))
        {
            final byte[] buffer = new byte[BUFFER_SIZE];
            int count = input.read(buffer);
            while (count >= 0)
            {
                output.write(buffer, 0, count);
                count = input.read(buffer);
            }
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }

    /**
     * Tells whether a filter is implemented.
     *
     * @param filter The filter (not {@code null}).
     * @return {@code true} for {@code NONE}, {@code BILINEAR}, {@code HQ2X}, {@code CRT} and the registered custom
     *         filters, of the same kind, with a fragment shader or passes.
     */
    boolean isSupported(OutputFilter filter)
    {
        if (filter.isStandard())
        {
            return OutputFilter.NONE.equals(filter)
                   || OutputFilter.BILINEAR.equals(filter)
                   || OutputFilter.HQ2X.equals(filter)
                   || OutputFilter.CRT.equals(filter);
        }
        final CustomFilter registered = custom.get(filter.id());
        return registered != null && filter.equals(registered.getFilter()) && programs.containsKey(filter.id());
    }

    /**
     * Returns the GPU implementation of the {@code HQ2X} stand-in, of the CRT filter or of a custom filter.
     *
     * @param filter The filter, supported.
     * @return The implementation.
     */
    GlPassFilter getFilter(OutputFilter filter)
    {
        return programs.get(filter.id());
    }
}
