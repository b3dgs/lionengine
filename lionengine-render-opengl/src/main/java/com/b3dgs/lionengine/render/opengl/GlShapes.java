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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.TargetCommands;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Shaders of the entries (ADR-0581), meshes (ADR-0582) and drawing into a texture (ADR-0583) of the backend.
 */
final class GlShapes
{
    /** Context, for its generation and its log. */
    private final GlContext context;
    /** Textures. */
    private final GlTextures textures;
    /** Programs of the shaders and the meshes. */
    private final GlShapePrograms programs;
    /** Check of the commands drawn into a texture. */
    private final TargetCommands targetCommands = new TargetCommands();
    /** Drawing into the textures, {@code null} before the first one. */
    private GlTargets targets;

    /**
     * Creates the shapes.
     *
     * @param resources The resources holding the shaders.
     * @param context The context.
     * @param textures The textures.
     */
    GlShapes(Resources resources, GlContext context, GlTextures textures)
    {
        super();
        this.context = context;
        this.textures = textures;
        programs = new GlShapePrograms(resources, context.getShadingLanguageVersion());
    }

    /**
     * Returns the programs of the shaders and the meshes.
     *
     * @return The programs.
     */
    GlShapePrograms getPrograms()
    {
        return programs;
    }

    /**
     * Prepares a shader in the current context.
     *
     * @param shader The shader.
     * @return {@code true} if it can draw; without a context, if it is registered with a fragment shader.
     * @throws IllegalArgumentException If {@code shader} is {@code null}.
     */
    boolean prepare(CustomShader shader)
    {
        Checks.notNull(shader, "Shader");
        final int current = context.getGeneration();
        return current > 0 ? programs.prepare(context.getGl(), context.getLogSink(), shader, current)
                           : programs.contains(shader);
    }

    /**
     * Draws commands into a texture, nothing without a current context.
     *
     * @param target The handle of the texture.
     * @param commands The commands.
     * @param stages The stages of the backend, none of which runs here.
     * @param over {@code true} to keep the previous pixels under them.
     * @throws IllegalArgumentException If the texture or the commands are refused.
     */
    void draw(int target, CommandBuffer commands, GlStages stages, boolean over)
    {
        if (!textures.isTarget(target))
        {
            throw new IllegalArgumentException("Not a texture to draw into: " + target);
        }
        targetCommands.check(commands, textures.getWidth(target), textures.getHeight(target));
        final int current = context.getGeneration();
        if (current > 0)
        {
            if (targets == null)
            {
                targets = new GlTargets(textures, programs, context);
            }
            targets.draw(context.getGl(), target, commands, stages, current, over);
        }
    }
}
