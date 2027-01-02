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

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Drawing of commands into the textures of the game (ADR-0583, REQ-SPRITE-022).
 *
 * <p>
 * The entries are drawn on a working picture of the size of the texture, whose colors are premultiplied and whose
 * first row is the bottom one, as a frame; the result is then written in the texture as an image of the game is: alpha
 * apart, first row at the top; the colors of a smooth texture stay premultiplied, as its own are, and its reduced
 * images are made again (ADR-0643). The texture is so drawn by every program as any other, and an entry can read the
 * texture it is drawn into, which holds its previous pixels until the end.
 * </p>
 */
final class GlTargets
{
    /** Working pictures kept: textures of a few sizes redrawn at each frame make none again. */
    private static final int KEPT = 4;
    /** Fragment shader of the write into the texture: the color divided by its alpha, unless the texture is smooth. */
    private static final String RESOLVE = """
            uniform sampler2D u_texture;
            uniform float u_premultiplied;
            varying vec2 v_texCoord;
            void main()
            {
                vec4 color = texture2D(u_texture, v_texCoord);
                vec3 straight = color.a > 0.0 ? color.rgb / color.a : vec3(0.0);
                gl_FragColor = vec4(u_premultiplied > 0.5 ? color.rgb : straight, color.a);
            }
            """;

    /** Textures. */
    private final GlTextures textures;
    /** Drawing of the entries. */
    private final GlSprites sprites;
    /** Drawing of the write into the texture. */
    private final GlPresenter presenter;
    /** Vertex shader of the write. */
    private final String vertex;
    /** Fragment shader of the write. */
    private final String fragment;
    /** Working pictures. */
    private final GlTarget[] works = new GlTarget[KEPT];
    /** Entry that lays the previous pixels of a texture. */
    private final CommandBuffer previous = new CommandBuffer(1, 1, 1);
    /** Names given by the binding. */
    private final int[] names = new int[1];
    /** Working picture replaced next. */
    private int replaced;
    /** Generation of the context the objects were made for. */
    private int generation;
    /** Program of the write. */
    private int program;
    /** Location of the texture of the write. */
    private int textureLocation;
    /** Location of the uniform of the smooth textures. */
    private int premultipliedLocation;
    /** Whether the program of the write holds that the texture is smooth. */
    private boolean premultiplied;
    /** Framebuffer the texture is attached to. */
    private int framebuffer;

    /**
     * Creates the drawing.
     *
     * @param textures The textures.
     * @param programs The programs of the shaders and the meshes.
     * @param context The context, for its shading language version and its log.
     */
    GlTargets(GlTextures textures, GlShapePrograms programs, GlContext context)
    {
        super();

        final int version = context.getShadingLanguageVersion();
        this.textures = textures;
        sprites = new GlSprites(1, 1, programs, context, true);
        presenter = new GlPresenter(version);
        vertex = GlShaders.vertexHeader(version) + GlShaders.PRESENT_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + RESOLVE;
        for (int i = 0; i < KEPT; i++)
        {
            works[i] = new GlTarget();
        }
    }

    /**
     * Draws commands into a texture. A texture larger than the context can hold is left undrawn.
     *
     * @param gl The binding.
     * @param target The handle of the texture, checked by the caller.
     * @param commands The commands, checked by the caller.
     * @param stages The stages of the backend, without any to run.
     * @param current The generation of the current context.
     * @param over {@code true} to draw over the previous pixels.
     */
    void draw(Gl gl, int target, CommandBuffer commands, GlStages stages, int current, boolean over)
    {
        if (textures.bind(gl, target, current))
        {
            final int width = textures.getWidth(target);
            final int height = textures.getHeight(target);
            final GlTarget work = getWork(gl, width, height, current);
            sprites.setTarget(work, width, height);
            if (over)
            {
                previous.resize(width, height);
                previous.add(target, 0, 0, width, height);
                sprites.draw(gl, previous, textures, current, stages);
            }
            sprites.setKept(over);
            sprites.draw(gl, commands, textures, current, stages);
            sprites.setKept(false);
            resolve(gl, work, target, current);
            textures.setDrawn(target, current);
        }
    }

    /**
     * Returns a working picture of a size.
     *
     * @param gl The binding.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param current The generation of the current context.
     * @return The picture, its previous pixels undefined.
     */
    private GlTarget getWork(Gl gl, int width, int height, int current)
    {
        GlTarget found = null;
        for (int i = 0; i < KEPT && found == null; i++)
        {
            if (works[i].getWidth() == width && works[i].getHeight() == height)
            {
                found = works[i];
            }
        }
        if (found == null)
        {
            found = works[replaced];
            replaced = (replaced + 1) % KEPT;
        }
        found.ensure(gl, width, height, current);
        return found;
    }

    /**
     * Writes a working picture in a texture.
     *
     * @param gl The binding.
     * @param work The working picture.
     * @param target The handle of the texture.
     * @param current The generation of the current context.
     */
    private void resolve(Gl gl, GlTarget work, int target, int current)
    {
        presenter.prepare(gl, current);
        prepare(gl, current);
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, framebuffer);
        gl.glFramebufferTexture2D(GlValues.FRAMEBUFFER,
                                  GlValues.COLOR_ATTACHMENT0,
                                  GlValues.TEXTURE_2D,
                                  textures.getName(target),
                                  0);
        final int status = gl.glCheckFramebufferStatus(GlValues.FRAMEBUFFER);
        if (status != GlValues.FRAMEBUFFER_COMPLETE)
        {
            throw new IllegalStateException("Texture not drawable by the context: " + status);
        }
        gl.glViewport(0, 0, work.getWidth(), work.getHeight());
        gl.glUseProgram(program);
        gl.glUniform1i(textureLocation, 0);
        if (textures.isSmooth(target) != premultiplied)
        {
            premultiplied = !premultiplied;
            gl.glUniform1f(premultipliedLocation, premultiplied ? 1.0F : 0.0F);
        }
        presenter.drawQuadFlipped(gl, work.getTexture(), GlValues.NEAREST);
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, 0);
        textures.reduce(gl, target);
    }

    /**
     * Makes the program and the framebuffer of the write, once by context.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    private void prepare(Gl gl, int current)
    {
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.PRESENT_ATTRIBUTES);
            textureLocation = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
            premultipliedLocation = gl.glGetUniformLocation(program, GlShaders.PREMULTIPLIED_TEXTURE);
            premultiplied = false;
            gl.glGenFramebuffers(1, names, 0);
            framebuffer = names[0];
            generation = current;
        }
    }
}
