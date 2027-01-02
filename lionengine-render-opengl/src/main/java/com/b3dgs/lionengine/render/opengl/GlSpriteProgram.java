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

/**
 * Program of the sprites, whose batches are quads of one texture; made again in each context.
 */
final class GlSpriteProgram
{
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Generation of the context the program was made in, {@code 0} before. */
    private int generation;
    /** Program. */
    private int program;
    /** Location of the frame uniform. */
    private int frameLocation;
    /** Location of the texture uniform. */
    private int textureLocation;
    /** Location of the uniform of the premultiplied textures. */
    private int premultipliedLocation;
    /** Whether the program holds that the texture is premultiplied. */
    private boolean premultiplied;

    /**
     * Returns the program for a shading language, made at its first use.
     *
     * @param version The shading language version.
     * @return The program.
     */
    static GlSpriteProgram of(int version)
    {
        return new GlSpriteProgram(version);
    }

    /**
     * Creates the program, made at its first use.
     *
     * @param version The shading language version.
     */
    private GlSpriteProgram(int version)
    {
        super();

        vertex = GlShaders.vertexHeader(version) + GlShaders.SPRITE_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.SPRITE_FRAGMENT;
    }

    /**
     * Makes the program unless the context has it.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @return {@code true} if the context is a new one, {@code false} if nothing was made.
     */
    boolean make(Gl gl, int current)
    {
        final boolean fresh = generation != current;
        if (fresh)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.SPRITE_ATTRIBUTES);
            generation = current;
            frameLocation = gl.glGetUniformLocation(program, GlShaders.FRAME);
            textureLocation = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
            premultipliedLocation = gl.glGetUniformLocation(program, GlShaders.PREMULTIPLIED_TEXTURE);
            premultiplied = false;
        }
        return fresh;
    }

    /**
     * Uses the program with the values it already has.
     *
     * @param gl The binding.
     */
    void use(Gl gl)
    {
        gl.glUseProgram(program);
    }

    /**
     * Tells the program in use whether the colors of the texture of the next quads are premultiplied, as those of a
     * smooth texture are (ADR-0643).
     *
     * @param gl The binding.
     * @param value {@code true} if they are.
     */
    void setPremultiplied(Gl gl, boolean value)
    {
        if (value != premultiplied)
        {
            gl.glUniform1f(premultipliedLocation, value ? 1.0F : 0.0F);
            premultiplied = value;
        }
    }

    /**
     * Uses the program for a frame.
     *
     * @param gl The binding.
     * @param width The width of the frame in pixels.
     * @param height The height of the frame in pixels.
     */
    void begin(Gl gl, int width, int height)
    {
        gl.glUseProgram(program);
        gl.glUniform2f(frameLocation, (float) (2.0 / width), (float) (2.0 / height));
        gl.glUniform1i(textureLocation, 0);
    }
}
