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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Render backend over OpenGL ES 2.0 or desktop OpenGL 2.1, for the platforms that give the {@link GlContext}
 * capability ({@code platform-android}, {@code platform-lwjgl}) (ADR-0006, ADR-0018, ADR-0026, ADR-0043, ADR-0046,
 * ADR-0047, ADR-0064, ADR-0114, ADR-0124, ADR-0127, ADR-0131, ADR-0144, ADR-0199, ADR-0209, ADR-0479, ADR-0490,
 * REQ-FE-002, REQ-FE-004, REQ-SPRITE-010, REQ-PLATFORM-002, REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003,
 * REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017).
 *
 * <p>
 * Created for a platform with a {@link GlContext}, then attached to it before its start. Each {@link
 * #present(CommandBuffer)} draws the entries on a render target of the logical frame, cleared to opaque black, with
 * nearest-neighbor sampling, as the AWT renderer does: by ascending layer then submission order, each entry clipped to
 * its viewport and offset by it, its pivot at its position, rotated counter-clockwise on screen, scaled, its colors
 * multiplied by the tint, and its opacity by the alpha of the tint and its alpha; an entry whose texture is not alive
 * draws nothing; an entry given a line table is drawn as strips of one pixel row, each line walked from its start
 * with its step (ADR-0256, ADR-0260). Between the entries of two layers, it runs the stages of the buffer (ADR-0209):
 * for a line scroll, the lines of the frame inside the viewport of the stage are shifted or replaced by other lines,
 * read from a copy of it (ADR-0245); for an effect, the
 * shader or the passes of the filter read the frame drawn so far, at the logical size, and their result replaces the
 * frame inside the viewport of the stage, an effect whose filter is not supported being skipped; for a lighting, the
 * frame inside the viewport is multiplied by a light map of its ambient color and its point lights, drawn into a render
 * target of the logical size (REQ-SPRITE-016), each light by the diffuse factor of the normals the entries with a
 * normal map drew before it into a normal target of the logical size, in a frame that has some (REQ-SPRITE-017). Then
 * it clears the surface to black and draws the frame into the presentation geometry of the platform, in device pixels,
 * through the effective filter chain. Without a context current on the calling thread, nothing is drawn. A capture
 * reads the logical frame or the back buffer before the platform swaps it ({@link #capture(FrameSource, int[])}).
 * When the logical frame size of the platform was switched since the last present (ADR-0451), the next present sizes
 * its passes for the new size first: the render targets of the frame, the normals and the lights are made again at
 * their next use, the CRT follows the rows of the new frame, and the registered filters and the values of their
 * parameters are kept. With a guard band in the buffer ({@link CommandBuffer#getGuard()}, ADR-0452), the
 * entries and the stages are drawn on a render target wider by the guard on each side, whose logical frame is then
 * copied into a render target of the logical size, the one presented and captured; the targets are sized again when
 * the guard changes.
 * </p>
 *
 * <p>
 * Textures are uploaded at their first use or at {@code prepare}, and uploaded again from the pixel arrays they keep
 * after a context loss, as are the programs, buffers and render targets (ADR-0047). Output filters: {@link
 * OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X} (the hqx
 * shaders and their rules at a presentation scale of at least 2, {@code HQ3X} as {@code HQ2X} below 3, both as {@code
 * NONE} below 2, ADR-0169), the post filter {@link OutputFilter#CRT} (scanlines on the rows of the logical frame, an
 * aperture grille, a curvature and a vignette, tuned by its parameters, ADR-0127, ADR-0131), and the registered custom
 * filters with a fragment shader, and optionally a vertex shader, read at the registration from the given resources.
 * The shaders of a filter may declare {@code uniform sampler2D u_source}, {@code uniform vec2 u_sourceSize}, {@code
 * uniform vec2 u_outputSize}, {@code uniform float u_time}, {@code uniform int u_frameCount} (frames presented before,
 * {@code 0} at the first) and one {@code uniform float} per parameter, named as the parameter; without its own vertex
 * shader, the fragment shader reads {@code varying vec2 v_texCoord} ({@code (0, 0)} is the bottom-left corner of the
 * source), and its own vertex shader reads {@code attribute vec2 a_position} (clip coordinates of the corners of the
 * output) and {@code attribute vec2 a_texCoord}. Every shader is compiled with the header of the shading language
 * version of the context ({@link GlContext#getShadingLanguageVersion()}): {@code #version 100} and the highest fragment
 * precision of the device for {@code float} and {@code int} on OpenGL ES 2.0, in both stages of a filter, {@code
 * #version 120} on desktop OpenGL 2.1, so a filter shader is written in the subset both accept (ADR-0033). Thread: the
 * runtime thread of the platform, where the context is current.
 * </p>
 *
 * @since 11.0.0
 */
public final class GlRenderBackend implements RenderBackend
{
    /** Platform, for its presentation geometry, its effective chain and its surface size. */
    private final Platform platform;
    /** Context of the platform. */
    private final GlContext context;
    /** Textures. */
    private final GlTextures textures;
    /** Sprite pass, on the logical frame. */
    private final GlSprites sprites;
    /** Output filters. */
    private final GlFilters filters;
    /** Presentation with the filter chain. */
    private final GlChain chain;
    /** Effect stages, run through the chain. */
    private final GlStages stages;
    /** Shaders of the entries, meshes and drawing into a texture. */
    private final GlShapes shapes;
    /** Capture of the presented frames. */
    private final GlCapture capture = new GlCapture();
    /** Draw calls of the last present. */
    private int drawCalls;
    /** Logical frame width the passes are sized for, followed at each present (ADR-0451). */
    private int logicalWidth;
    /** Logical frame height the passes are sized for. */
    private int logicalHeight;
    /** Columns of the guard band the passes are sized for, on each side of the logical frame (ADR-0452). */
    private int guard;
    /** Target of the logical frame of the last present, presented and captured. */
    private GlTarget shown;

    /**
     * Creates the backend of a platform for a game without shader files (ADR-0460): it draws everything and applies
     * the standard filters, which need none; the registration of a custom filter with a shader fails, its file being
     * missing.
     *
     * @param platform The platform it presents on, with the {@link GlContext} capability (never {@code null}).
     * @throws IllegalArgumentException If {@code platform} is {@code null}, has no {@link GlContext}, or its shading
     *             language version is neither {@code 100} nor {@code 120}.
     */
    public GlRenderBackend(Platform platform)
    {
        this(platform, GlFilters.withoutFiles());
    }

    /**
     * Creates the backend of a platform.
     *
     * @param platform The platform it presents on, with the {@link GlContext} capability (never {@code null}).
     * @param resources The resources holding the shaders of the custom filters (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the platform has no {@link GlContext}, or its
     *             shading language version is neither {@code 100} nor {@code 120}.
     */
    public GlRenderBackend(Platform platform, Resources resources)
    {
        Checks.notNull(platform, "Platform");
        Checks.notNull(resources, "Resources");
        final GlContext glContext = platform.getCapability(GlContext.class);
        if (glContext == null)
        {
            throw new IllegalArgumentException("Platform without GL context: " + platform);
        }
        final int version = glContext.getShadingLanguageVersion();
        if (!GlShaders.isSupported(version))
        {
            throw new IllegalArgumentException("Unsupported shading language version: " + version);
        }
        this.platform = platform;
        context = glContext;
        textures = new GlTextures(glContext);
        shapes = new GlShapes(resources, glContext, textures);
        final GlShapePrograms programs = shapes.getPrograms();
        sprites = new GlSprites(platform.getLogicalWidth(), platform.getLogicalHeight(), programs, glContext, false);
        filters = new GlFilters(resources, version, platform.getLogicalWidth(), platform.getLogicalHeight());
        chain = new GlChain(filters, version);
        stages = new GlStages(chain, programs, platform.getLogicalWidth(), platform.getLogicalHeight(), version);
        logicalWidth = platform.getLogicalWidth();
        logicalHeight = platform.getLogicalHeight();
    }

    /**
     * Follows a switch of the logical frame size of the platform since the last present (ADR-0451): the passes are
     * sized again, their targets made again at their next use; and the guard band of the buffer (ADR-0452), the
     * passes drawing on a target wider by the guard on each side.
     *
     * @param columns The columns of the guard band on each side of the logical frame, {@code 0} for none.
     */
    private void followLogicalSize(int columns)
    {
        final int width = platform.getLogicalWidth();
        final int height = platform.getLogicalHeight();
        final boolean resized = width != logicalWidth || height != logicalHeight;
        if (resized || columns != guard)
        {
            sprites.resize(width + 2 * columns, height);
            stages.resize(width + 2 * columns, height);
            if (resized)
            {
                filters.resize(width, height);
            }
            logicalWidth = width;
            logicalHeight = height;
            guard = columns;
        }
    }

    @Override
    public TextureStore getTextureStore()
    {
        return textures;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The scaling filters {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} and
     * {@link OutputFilter#HQ3X} (ADR-0169), the post filter {@link OutputFilter#CRT}, and the registered custom filters
     * that have a fragment shader or passes (ADR-0064, ADR-0127, ADR-0135).
     * </p>
     */
    @Override
    public boolean isSupported(OutputFilter filter)
    {
        return filters.isSupported(filter);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A GPU backend (ADR-0064, ADR-0131): a registered filter is supported when it has a fragment shader, read here
     * from the resources of the backend with its vertex shader if it has one; they are compiled at its first use, or
     * at {@link #prepare(OutputFilter)}.
     * </p>
     *
     * @throws com.b3dgs.lionengine.resources.ResourceException If a shader is missing or cannot be read.
     */
    @Override
    public void register(CustomFilter filter)
    {
        filters.register(filter);
    }

    @Override
    public void registerHqx(HqxRules rules)
    {
        filters.registerHqx(rules);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A GPU backend: the programs of the passes are compiled and linked in the context current on the calling thread,
     * where they stay ready until it is lost, those of {@link OutputFilter#HQ2X} too for {@link OutputFilter#HQ3X},
     * drawn as it below a scale of 3. The state of the context is kept.
     * </p>
     *
     * <p>
     * When the driver refuses a shader, its error is written to the log of the platform
     * ({@link GlContext#getLogSink()}) at {@link com.b3dgs.lionengine.LogLevel#WARNING}, with the filter, its pass when
     * it has several, and the stage: {@code Output filter game:glow refused by the graphics driver, pass 2: Fragment
     * shader not compiled: ...}, or {@code Vertex shader not compiled}, or {@code Program not linked}. The same error
     * of the same filter is written once, however often it is prepared (ADR-0490).
     * </p>
     */
    @Override
    public boolean prepare(OutputFilter filter)
    {
        final boolean supported = isSupported(filter);
        final int current = context.getGeneration();
        return supported && (current <= 0 || filters.prepare(context.getGl(), context.getLogSink(), filter, current));
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The values are given to the shaders at each pass of the filter, from the next presented frame.
     * </p>
     */
    @Override
    public List<FilterParameter> getParameters(OutputFilter filter)
    {
        return filters.getValues(filter).getParameters();
    }

    @Override
    public void setParameter(OutputFilter filter, String name, float value)
    {
        filters.getValues(filter).setValue(name, value);
    }

    @Override
    public float getParameter(OutputFilter filter, String name)
    {
        return filters.getValues(filter).getValue(name);
    }

    @Override
    public void registerShader(CustomShader shader)
    {
        shapes.getPrograms().register(shader);
    }

    @Override
    public boolean prepareShader(CustomShader shader)
    {
        return shapes.prepare(shader);
    }

    @Override
    public void draw(int target, CommandBuffer commands)
    {
        shapes.draw(target, commands, stages, false);
    }

    @Override
    public void drawOver(int target, CommandBuffer commands)
    {
        shapes.draw(target, commands, stages, true);
    }

    @Override
    public boolean isDrawn(int target)
    {
        return textures.isDrawn(target);
    }

    @Override
    public void present(CommandBuffer commands)
    {
        Checks.notNull(commands, "Commands");
        followLogicalSize(commands.getGuard());
        final int current = context.getGeneration();
        final int surfaceWidth = platform.getSurfaceWidth();
        final int surfaceHeight = platform.getSurfaceHeight();
        drawCalls = 0;
        if (current > 0)
        {
            final Gl gl = context.getGl();
            chain.begin(current);
            sprites.draw(gl, commands, textures, current, stages);
            shown = sprites.getFrame();
            if (guard > 0)
            {
                shown = chain.crop(gl, shown, guard, current);
            }
            chain.present(gl,
                          shown,
                          platform.getPresentationGeometry(),
                          platform.getEffectiveResult().effective().filters(),
                          surfaceWidth,
                          surfaceHeight,
                          current);
            drawCalls = sprites.getDrawCalls();
        }
        capture.presented(current, surfaceWidth, surfaceHeight);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A GPU backend: one {@code glDrawElements} per batch of quads, the batch being drawn at each change of texture,
     * blend mode or viewport and when it is full; the passes of the presentation, the draws of the stages and those of
     * the normal image are not counted; {@code 0} after a present without context.
     * </p>
     */
    @Override
    public int getDrawCalls()
    {
        return drawCalls;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads with {@code glReadPixels} in {@code GL_RGBA} and {@code GL_UNSIGNED_BYTE}: {@link FrameSource#LOGICAL} from
     * the render target of the logical frame, {@link FrameSource#SURFACE} from the back buffer, which the platform has
     * not swapped yet within the render callback; the rows are flipped and the alpha dropped. The read waits for the
     * GPU to finish the frame. The bytes are read into one direct buffer kept by the backend, grown to the largest size
     * read.
     * </p>
     */
    @Override
    public void capture(FrameSource source, int[] target)
    {
        capture.capture(context, shown == null ? sprites.getFrame() : shown, source, target);
    }
}
