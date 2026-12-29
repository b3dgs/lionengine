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

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.ShaderRegistry;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Programs of the shaders registered by the game, and those of the engine for the meshes (ADR-0581, ADR-0582), shared
 * by the passes that draw triangles. A program is compiled at its first use on a context; a shader the driver refuses
 * is told once to the log, and its entries are drawn without it.
 */
final class GlShapePrograms
{
    /** Resources the shaders are read from. */
    private final Resources resources;
    /** Shading language version. */
    private final int version;
    /** Log of the platform. */
    private final LogSink sink;
    /** Shaders registered. */
    private final ShaderRegistry registry = new ShaderRegistry();
    /** Programs of the shaders with a fragment shader. */
    private final Map<CustomShader, GlShapeProgram> programs = new IdentityHashMap<>();
    /** Program of a mesh without material. */
    private final GlShapeProgram plain;
    /** Program of a mesh in the normal image. */
    private final GlShapeProgram holes;

    /**
     * Creates the programs of the engine.
     *
     * @param resources The resources the shaders are read from.
     * @param context The context, for its shading language version and its log.
     */
    GlShapePrograms(Resources resources, GlContext context)
    {
        super();

        this.resources = resources;
        version = context.getShadingLanguageVersion();
        sink = context.getLogSink();
        plain = new GlShapeProgram(version, List.of(), GlShapeShaders.PLAIN, GlShapeShaders.COLORS);
        holes = new GlShapeProgram(version, List.of(), GlShapeShaders.PLAIN, GlShapeShaders.HOLES);
    }

    /**
     * Registers a shader and reads its file.
     *
     * @param shader The shader.
     * @throws IllegalArgumentException If the shader is refused or its file is too large; nothing is registered.
     */
    void register(CustomShader shader)
    {
        registry.check(shader);
        final ResourceKey file = shader.getFragmentShader();
        if (file != null)
        {
            final String source = GlFilters.read(resources, file);
            programs.put(shader,
                         new GlShapeProgram(version,
                                            List.copyOf(shader.getParameters()),
                                            source,
                                            GlShapeShaders.COLORS));
        }
        registry.add(shader);
    }

    /**
     * Tells whether a shader is registered with a file.
     *
     * @param shader The shader, {@code null} for none.
     * @return {@code true} if it has a program, made or not.
     */
    boolean contains(CustomShader shader)
    {
        return programs.containsKey(shader);
    }

    /**
     * Makes the program of a shader, once by context, and tells whether it can draw.
     *
     * @param gl The binding.
     * @param shader The shader, {@code null} for none.
     * @param current The generation of the current context.
     * @return {@code true} if it can draw.
     */
    boolean prepare(Gl gl, CustomShader shader, int current)
    {
        final GlShapeProgram program = programs.get(shader);
        if (program == null)
        {
            return false;
        }
        final String error = program.make(gl, current);
        if (!error.isEmpty())
        {
            sink.write(LogLevel.WARNING, "Shader " + shader.getFragmentShader() + " refused: " + error, null);
        }
        return program.isMade();
    }

    /**
     * Returns the program of a shader that can draw.
     *
     * @param shader The shader, prepared.
     * @return Its program.
     */
    GlShapeProgram get(CustomShader shader)
    {
        return programs.get(shader);
    }

    /**
     * Returns the program of a mesh without material.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @return The program, made.
     */
    GlShapeProgram getPlain(Gl gl, int current)
    {
        return made(gl, plain, current);
    }

    /**
     * Returns the program that removes the normals under a mesh.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @return The program, made.
     */
    GlShapeProgram getHoles(Gl gl, int current)
    {
        return made(gl, holes, current);
    }

    /**
     * Makes a program of the engine, once by context.
     *
     * @param gl The binding.
     * @param program The program.
     * @param current The generation of the current context.
     * @return The program.
     * @throws IllegalStateException If the driver refuses it, as for the other programs of the engine.
     */
    private static GlShapeProgram made(Gl gl, GlShapeProgram program, int current)
    {
        final String error = program.make(gl, current);
        if (!error.isEmpty())
        {
            throw new IllegalStateException(error);
        }
        return program;
    }
}
