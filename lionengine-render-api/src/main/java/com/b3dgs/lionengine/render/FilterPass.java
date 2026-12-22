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
package com.b3dgs.lionengine.render;

import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * One pass of a custom filter made of several passes, run by GPU backends (ADR-0131, ADR-0135, REQ-FILTER-007,
 * REQ-FILTER-008).
 *
 * <p>
 * The passes of a filter ({@link CustomFilter#getPasses()}) run in their order: the first reads the input of the
 * filter (the logical frame for a scaling filter, the frame scaled to the presentation geometry for a post filter),
 * each next one reads the output of the previous pass, and every pass may also read the input of the filter, the
 * original frame. Each pass draws into an image of the size of its {@link #scale()}; the output of the last pass is
 * drawn to the output of the filter, the presentation geometry size, with nearest-neighbor sampling when its size
 * differs. A pass reads its source with linear filtering or nearest-neighbor sampling ({@link #linear()}), clamped to
 * the edges; the original frame is read with the sampling of the first pass. CPU backends never read shaders: a filter
 * of passes is skipped by them unless it also has a {@link CpuFilter}.
 * </p>
 *
 * <p>
 * The shaders of a pass are in one of two formats ({@link Format}), the same for every pass of a filter:
 * </p>
 * <ul>
 * <li>{@link Format#ENGINE}: the shader rules of {@link CustomFilter}, a fragment shader {@link #shader()} with an
 * optional vertex shader {@link #vertexShader()}, the standard uniforms ({@code u_source} being the source of the
 * pass), and the original frame in {@code uniform sampler2D u_original} with its size in pixels in
 * {@code uniform vec2 u_originalSize}; {@code (0, 0)} is the bottom-left corner of the images.</li>
 * <li>{@link Format#LIBRETRO}: one libretro GLSL file {@link #shader()} holding both stages, the vertex one under
 * {@code #if defined(VERTEX)} and the fragment one under {@code #elif defined(FRAGMENT)}, with the attributes,
 * uniforms and conventions of libretro; {@link #vertexShader()} is {@code null}.</li>
 * </ul>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param format The format of the shaders (never {@code null}).
 * @param shader The fragment shader of the {@link Format#ENGINE} format, the file of both stages of the
 *            {@link Format#LIBRETRO} format (never {@code null}).
 * @param vertexShader The vertex shader of the {@link Format#ENGINE} format, {@code null} for the vertex stage of the
 *            backend; always {@code null} for the {@link Format#LIBRETRO} format.
 * @param scale The size of the output of the pass (never {@code null}).
 * @param linear {@code true} to read the source of the pass with linear filtering, {@code false} for nearest-neighbor
 *            sampling.
 * @param frameCountModulo The modulo of the frame count the shaders read, {@code 0} for none (not negative).
 * @param alias The name under which the next pass reads the output of this one ({@link Format#LIBRETRO} uniforms
 *            {@code <alias>Texture}, {@code <alias>TextureSize}, {@code <alias>InputSize}), {@code null} for none; a
 *            name of the rules of {@link FilterParameter}.
 * @since 11.0.0
 */
public record FilterPass(Format format,
                         ResourceKey shader,
                         ResourceKey vertexShader,
                         PassScale scale,
                         boolean linear,
                         int frameCountModulo,
                         String alias)
{
    /** Error message of an invalid pass. */
    private static final String ERROR = "Invalid filter pass: ";
    /** Error message of invalid passes of a filter. */
    private static final String ERROR_PASSES = "Invalid filter passes: ";

    /**
     * Creates the usual pass of the {@link Format#ENGINE} format: a fragment shader with the vertex stage of the
     * backend, reading its source nearest-neighbor, with the whole frame count and without alias (ADR-0460).
     *
     * @param shader The fragment shader (never {@code null}).
     * @param scale The size of the output of the pass (never {@code null}).
     * @return The pass.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static FilterPass engine(ResourceKey shader, PassScale scale)
    {
        return new FilterPass(Format.ENGINE, shader, null, scale, false, 0, null);
    }

    /**
     * Returns the passes of a custom filter, checked as every backend checks them at the registration.
     *
     * @param filter The custom filter (never {@code null}).
     * @return The passes, empty for a filter of one pass made of its fragment shader (unmodifiable copy).
     * @throws IllegalArgumentException If {@code filter} is {@code null}, its passes are {@code null}, hold
     *             {@code null} or passes of two formats, or the filter has both passes and a fragment or vertex shader
     *             of its own.
     */
    public static List<FilterPass> check(CustomFilter filter)
    {
        if (filter == null)
        {
            throw new IllegalArgumentException("Filter must not be null");
        }
        final List<FilterPass> passes = filter.getPasses();
        if (passes == null)
        {
            throw new IllegalArgumentException(ERROR_PASSES + filter.getFilter());
        }
        for (int i = 0; i < passes.size(); i++)
        {
            if (passes.get(i) == null)
            {
                throw new IllegalArgumentException(ERROR_PASSES + passes);
            }
        }
        final List<FilterPass> copy = List.copyOf(passes);
        if (!copy.isEmpty())
        {
            final boolean shaders = filter.getFragmentShader() != null || filter.getVertexShader() != null;
            if (shaders || !isOneFormat(copy))
            {
                throw new IllegalArgumentException(ERROR_PASSES + filter.getFilter() + ' ' + copy);
            }
        }
        return copy;
    }

    /**
     * Tells whether every pass has the format of the first one.
     *
     * @param passes The passes, not empty.
     * @return {@code true} if they share one format.
     */
    private static boolean isOneFormat(List<FilterPass> passes)
    {
        final Format format = passes.get(0).format();
        for (int i = 1; i < passes.size(); i++)
        {
            if (passes.get(i).format() != format)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Creates a pass.
     *
     * @param format The format of the shaders (never {@code null}).
     * @param shader The fragment shader of the {@link Format#ENGINE} format, the file of both stages of the
     *            {@link Format#LIBRETRO} format (never {@code null}).
     * @param vertexShader The vertex shader of the {@link Format#ENGINE} format, {@code null} for the vertex stage of
     *            the backend; always {@code null} for the {@link Format#LIBRETRO} format.
     * @param scale The size of the output of the pass (never {@code null}).
     * @param linear {@code true} to read the source of the pass with linear filtering, {@code false} for
     *            nearest-neighbor sampling.
     * @param frameCountModulo The modulo of the frame count the shaders read, {@code 0} for none (not negative).
     * @param alias The name under which the next pass reads the output of this one, {@code null} for none.
     * @throws IllegalArgumentException If the format, the shader or the scale is {@code null}, a vertex shader is given
     *             with the {@link Format#LIBRETRO} format, the modulo is negative, or the alias is not a name of the
     *             rules of {@link FilterParameter}.
     */
    public FilterPass
    {
        final boolean missing = format == null || shader == null || scale == null;
        if (missing || format == Format.LIBRETRO && vertexShader != null || frameCountModulo < 0)
        {
            throw new IllegalArgumentException(ERROR + format + ' ' + shader + ' ' + vertexShader);
        }
        if (alias != null && !FilterParameter.isValidName(alias))
        {
            throw new IllegalArgumentException(ERROR + alias);
        }
    }

    /**
     * Format of the shaders of a pass.
     */
    public enum Format
    {
        /** The shader rules of {@link CustomFilter}: a fragment shader and an optional vertex shader. */
        ENGINE,
        /**
         * One libretro GLSL file holding both stages. The backend compiles it as the vertex stage after its header
         * (the version line, and on OpenGL ES the default precision of the fragment stage), {@code #define VERTEX}
         * and {@code #define PARAMETER_UNIFORM}, and as the fragment stage after its header, {@code #define FRAGMENT}
         * and {@code #define PARAMETER_UNIFORM}; the {@code #version} lines and the default precision statements of
         * the file are left out, their lines kept empty. Attributes: {@code VertexCoord} (the corners of the output,
         * from {@code (0, 0)} to {@code (1, 1)}, placed by {@code uniform mat4 MVPMatrix}), {@code TexCoord} (from
         * {@code (0, 0)} at the top-left corner of the images to {@code (1, 1)}), {@code COLOR} (opaque white), and
         * {@code OrigTexCoord} and the {@code TexCoord} of the previous pass equal to {@code TexCoord}. Uniforms:
         * {@code Texture}, {@code TextureSize} and {@code InputSize} (the source of the pass, its size in pixels),
         * {@code OutputSize} (the size of the output of the pass), {@code FrameCount} ({@code int}, reduced by the
         * modulo of the pass), {@code FrameDirection} ({@code int}, {@code 1}), {@code OrigTexture},
         * {@code OrigTextureSize} and {@code OrigInputSize} (the original frame, also named {@code PassPrev<n>} in the
         * pass {@code n} from {@code 1}), the previous pass named {@code PassPrev1}, {@code Pass<n-1>} and its alias
         * (with the suffixes {@code Texture}, {@code TextureSize} and {@code InputSize}), and one {@code float} per
         * parameter of the filter. No other pass, no previous frame and no lookup texture is an input.
         */
        LIBRETRO
    }
}
