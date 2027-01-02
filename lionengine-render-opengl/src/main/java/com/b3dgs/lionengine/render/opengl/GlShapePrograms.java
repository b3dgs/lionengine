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
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ShaderRegistry;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Programs of the shaders registered by the game, and those of the engine for the meshes (ADR-0581, ADR-0582), shared
 * by the passes that draw triangles. Each has a second program for the entries with a raster (ADR-0618). A program is
 * compiled at its first use on a context; a shader the driver refuses is told once to the log, and its entries are
 * drawn without it.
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
    /** Programs of the same shaders for the entries with a raster. */
    private final Map<CustomShader, GlShapeProgram> rasterPrograms = new IdentityHashMap<>();
    /** Program of a mesh or of a smooth texture, without material. */
    private final GlShapeProgram plain;
    /** Program of a mesh with a raster, without material. */
    private final GlShapeProgram plainRaster;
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
        plain = create(List.of(), GlShapeShaders.PLAIN, false);
        plainRaster = create(List.of(), GlShapeShaders.PLAIN, true);
        holes = new GlShapeProgram(version, List.of(), GlShapeShaders.PLAIN, GlShapeShaders.HOLES, false);
    }

    /**
     * Creates a program that draws colors.
     *
     * @param parameters The parameters of the shader.
     * @param shade The source that defines the function {@code shade}.
     * @param rastered {@code true} to draw the entries with a raster.
     * @return The program, not compiled.
     */
    private GlShapeProgram create(List<FilterParameter> parameters, String shade, boolean rastered)
    {
        return new GlShapeProgram(version, parameters, shade, GlShapeShaders.COLORS, rastered);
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
            final List<FilterParameter> parameters = List.copyOf(shader.getParameters());
            programs.put(shader, create(parameters, source, false));
            rasterPrograms.put(shader, create(parameters, source, true));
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
     * Makes the two programs of a shader, once by context, and tells whether it can draw.
     *
     * @param gl The binding.
     * @param shader The shader, {@code null} for none.
     * @param current The generation of the current context.
     * @return {@code true} if it can draw the entries with and without a raster.
     */
    boolean prepare(Gl gl, CustomShader shader, int current)
    {
        return prepare(gl, shader, true, current);
    }

    /**
     * Makes a program of a shader, once by context, and tells whether it can draw. The program of the entries with a
     * raster is made only after the other one, so that a shader the driver refuses is told once.
     *
     * @param gl The binding.
     * @param shader The shader, {@code null} for none.
     * @param rastered {@code true} for the entries with a raster too.
     * @param current The generation of the current context.
     * @return {@code true} if it can draw.
     */
    private boolean prepare(Gl gl, CustomShader shader, boolean rastered, int current)
    {
        return prepare(gl, shader, programs.get(shader), current)
               && (!rastered || prepare(gl, shader, rasterPrograms.get(shader), current));
    }

    /**
     * Makes a program of a shader, once by context, and tells the log when the driver refuses it.
     *
     * @param gl The binding.
     * @param shader The shader.
     * @param program The program, {@code null} for none.
     * @param current The generation of the current context.
     * @return {@code true} if it can draw.
     */
    private boolean prepare(Gl gl, CustomShader shader, GlShapeProgram program, int current)
    {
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
     * Returns the program that draws the triangles of an entry: the one of its shader when it can draw, or the one of
     * the engine for a mesh or a smooth texture (ADR-0643); the one that reads its raster when it applies.
     *
     * @param gl The binding.
     * @param command The entry.
     * @param textures The textures and the raster resources.
     * @param current The generation of the current context.
     * @return The program, made; {@code null} for an entry drawn without triangles.
     */
    GlShapeProgram choose(Gl gl, RenderCommand command, GlTextures textures, int current)
    {
        final CustomShader shader = command.getShader();
        final boolean meshed = command.getMesh() != null || textures.isSmooth(command.getTexture());
        GlShapeProgram program = null;
        if (command.getLineTable() == null && (meshed || programs.containsKey(shader)))
        {
            final boolean rastered = textures.getRasters()
                                             .isUsable(gl, command.getIndexMap(), command.getLinePalette(), current);
            if (prepare(gl, shader, rastered, current))
            {
                program = rastered ? rasterPrograms.get(shader) : programs.get(shader);
            }
            else if (meshed)
            {
                program = made(gl, rastered ? plainRaster : plain, current);
            }
        }
        return program;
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
