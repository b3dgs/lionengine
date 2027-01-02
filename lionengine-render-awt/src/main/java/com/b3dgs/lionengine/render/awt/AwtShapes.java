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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ShaderRegistry;
import com.b3dgs.lionengine.render.TargetCommands;

/**
 * Shaders of the entries (ADR-0581), meshes (ADR-0582) and drawing into a texture (ADR-0583) of the backend.
 */
final class AwtShapes
{
    /** Registered shaders. */
    private final ShaderRegistry registry = new ShaderRegistry();
    /** Check of the commands drawn into a texture. */
    private final TargetCommands targetCommands = new TargetCommands();
    /** Drawing of the triangles. */
    private final AwtTriangles triangles = new AwtTriangles();
    /** Entry drawn into a texture. */
    private final RenderCommand command = new RenderCommand();
    /** Premultiplied picture drawn on before it is copied to a texture, as large as the largest one. */
    private int[] work = new int[0];

    /**
     * Creates the shapes.
     */
    AwtShapes()
    {
        super();
    }

    /**
     * Registers a shader.
     *
     * @param shader The shader.
     * @throws IllegalArgumentException If the registry refuses it.
     */
    void register(CustomShader shader)
    {
        registry.add(shader);
    }

    /**
     * Tells whether a shader can draw here.
     *
     * @param shader The shader.
     * @return {@code true} if it is registered with a processor implementation.
     * @throws IllegalArgumentException If {@code shader} is {@code null}.
     */
    boolean prepare(CustomShader shader)
    {
        Checks.notNull(shader, "Shader");
        return getShader(shader) != null;
    }

    /**
     * Returns what runs a shader here.
     *
     * @param shader The shader, {@code null} for none.
     * @return Its processor implementation, {@code null} when it cannot draw.
     */
    private CpuShader getShader(CustomShader shader)
    {
        return shader != null && registry.contains(shader) ? shader.getCpuShader() : null;
    }

    /**
     * Tells whether an entry is drawn as triangles: with a mesh, with a shader that can draw or with a smooth texture
     * (ADR-0643), without line table.
     *
     * @param entry The entry.
     * @param textures The textures.
     * @return {@code true} if it is.
     */
    boolean takes(RenderCommand entry, AwtTextures textures)
    {
        final boolean shaped = entry.getMesh() != null || textures.getSmooth(entry.getTexture()) != null;
        return entry.getLineTable() == null && (shaped || getShader(entry.getShader()) != null);
    }

    /**
     * Draws an entry on the frame.
     *
     * @param entry The entry, its texture alive.
     * @param textures The textures.
     * @param frame The opaque pixels of the frame.
     * @param width The width of the frame in pixels.
     * @param height The height of the frame in pixels.
     */
    void draw(RenderCommand entry, AwtTextures textures, int[] frame, int width, int height)
    {
        final AwtShapeOutput output = AwtShapeBlend.onFrame(entry.getBlend());
        triangles.draw(entry, textures, getShader(entry.getShader()), output, frame, width, height);
    }

    /**
     * Removes the normals under a mesh.
     *
     * @param entry The entry, its texture alive.
     * @param textures The textures.
     * @param normals The normals of the frame, {@code null} when the entry writes none.
     * @param width The width of the frame in pixels.
     * @param height The height of the frame in pixels.
     */
    void hideNormals(RenderCommand entry, AwtTextures textures, int[] normals, int width, int height)
    {
        if (normals != null)
        {
            triangles.draw(entry, textures, null, AwtShapeBlend.onNormals(), normals, width, height);
        }
    }

    /**
     * Draws commands into a texture. The texture keeps its previous pixels until every entry is drawn, so that an entry
     * can read them.
     *
     * @param target The handle of the texture.
     * @param commands The commands.
     * @param textures The textures.
     * @param over {@code true} to keep the previous pixels under them.
     * @throws IllegalArgumentException If the texture or the commands are refused.
     */
    void draw(int target, CommandBuffer commands, AwtTextures textures, boolean over)
    {
        if (!textures.isTarget(target))
        {
            throw new IllegalArgumentException("Not a texture to draw into: " + target);
        }
        final int width = textures.getWidth(target);
        final int height = textures.getHeight(target);
        targetCommands.check(commands, width, height);
        final int[] pixels = textures.getPixels(target);
        if (work.length < pixels.length)
        {
            work = new int[pixels.length];
        }
        if (over)
        {
            for (int i = 0; i < pixels.length; i++)
            {
                work[i] = AwtShapeBlend.premultiply(pixels[i]);
            }
        }
        else
        {
            Arrays.fill(work, 0, pixels.length, 0);
        }
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            if (textures.isAlive(command.getTexture()))
            {
                final AwtShapeOutput output = AwtShapeBlend.onTarget(command.getBlend());
                triangles.draw(command, textures, getShader(command.getShader()), output, work, width, height);
            }
        }
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = AwtShapeBlend.straighten(work[i]);
        }
        textures.setDrawn(target);
    }
}
