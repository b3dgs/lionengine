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
import java.util.Map;

import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Output filters of the OpenGL renderer: the standard filters it implements and the registered custom filters with a
 * fragment shader (ADR-0062, ADR-0064, ADR-0114, ADR-0127, REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003).
 *
 * <p>
 * Implemented: {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#CRT} (the program of
 * {@link GlShaders#CRT_FRAGMENT}, given the logical frame size), and every registered custom filter that has a fragment
 * shader, of the kind it was registered with. The shader text is read once, at the registration, from the resources of
 * the backend. {@link OutputFilter#HQ2X} is not implemented yet: the platform replaces it with bilinear and reports it
 * (ADR-0006). Thread: the runtime thread.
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
    /** Programs of the CRT filter and of the registered custom filters with a fragment shader, by registry id. */
    private final Map<String, GlFilterProgram> programs = new HashMap<>();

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
        programs.put(OutputFilter.CRT.id(),
                     new GlFilterProgram(GlShaders.CRT_FRAGMENT, version, frameWidth, frameHeight));
    }

    /**
     * Registers a custom filter, reading its fragment shader if it has one.
     *
     * @param filter The custom filter.
     * @throws IllegalArgumentException If {@code filter} or its identifier is {@code null}, the identifier is a
     *             standard one, or a filter with the same identifier is already registered.
     * @throws ResourceException If its fragment shader is missing or cannot be read.
     */
    void register(CustomFilter filter)
    {
        final OutputFilter id = filter == null ? null : filter.getFilter();
        if (id == null || id.isStandard() || custom.containsKey(id.id()))
        {
            throw new IllegalArgumentException("Invalid custom filter: " + id);
        }
        final ResourceKey shader = filter.getFragmentShader();
        if (shader != null)
        {
            programs.put(id.id(), new GlFilterProgram(read(shader), version));
        }
        custom.put(id.id(), filter);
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
     * @return {@code true} for {@code NONE}, {@code BILINEAR} and the registered custom filters, of the same kind, with
     *         a fragment shader.
     */
    boolean isSupported(OutputFilter filter)
    {
        if (filter.isStandard())
        {
            return OutputFilter.NONE.equals(filter)
                   || OutputFilter.BILINEAR.equals(filter)
                   || OutputFilter.CRT.equals(filter);
        }
        final CustomFilter registered = custom.get(filter.id());
        return registered != null && filter.equals(registered.getFilter()) && programs.containsKey(filter.id());
    }

    /**
     * Returns the program of the CRT filter or of a custom filter.
     *
     * @param filter The filter, supported.
     * @return The program.
     */
    GlFilterProgram getProgram(OutputFilter filter)
    {
        return programs.get(filter.id());
    }
}
