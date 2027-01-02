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

import com.b3dgs.lionengine.render.FilterParameter;

/**
 * Sources of the shaders of the renderer, in the GLSL ES 1.00 feature set that compiles as {@code #version 100}
 * (OpenGL ES 2.0) and as {@code #version 120} (desktop OpenGL 2.1) (ADR-0033, ADR-0114, ADR-0124, ADR-0127,
 * ADR-0131).
 *
 * <p>
 * The bodies carry no header: each program is compiled with the header of the shading language version of its context,
 * {@link #vertexHeader(int)} or {@link #fragmentHeader(int)}, which adds the precision qualifier only for version 100.
 * </p>
 *
 * <p>
 * The sprite program draws the entries on the logical frame: positions in logical-frame pixels, Y down, turned into
 * clip coordinates by the uniform {@code u_frame} ({@code 2 / width}, {@code 2 / height}); the texel is multiplied by
 * the color of the vertex (tint and opacity). The present program draws a texture over the whole viewport: the
 * vertices are in clip coordinates and the texture coordinate {@code (0, 0)} is the bottom-left corner of the image.
 * A filter is a fragment shader, run with the present program's vertex shader, which passes {@code v_texCoord}, or
 * with its own vertex shader, compiled with {@link #filterVertexHeader(int)}. Both stages may declare the uniforms
 * {@link #SOURCE}, {@link #SOURCE_SIZE}, {@link #OUTPUT_SIZE}, {@link #TIME}, {@link #FRAME_COUNT}, {@link #ORIGINAL},
 * {@link #ORIGINAL_SIZE} and one {@code float} per parameter of the filter, named as the parameter (ADR-0131,
 * ADR-0135). The standard CRT post filter is such a
 * shader, {@link #CRT_FRAGMENT}, which also reads the logical frame size {@link #FRAME_SIZE} (ADR-0127) and the
 * parameters of {@link FilterParameter#standard(com.b3dgs.lionengine.render.OutputFilter)}; so are the standard
 * {@code HQ2X} and {@code HQ3X} scaling filters, {@link #hqxFragment(int)}, which also read their rules
 * {@link #RULES} (ADR-0169).
 * </p>
 */
final class GlShaders
{
    /** Shading language version of OpenGL ES 2.0: GLSL ES 1.00. */
    static final int ES_100 = 100;
    /** Shading language version of desktop OpenGL 2.1: GLSL 1.20. */
    static final int DESKTOP_120 = 120;
    /** Start of the version line of a header. */
    private static final String VERSION = "#version ";
    /**
     * Precision of the fragment shaders of version 100, and of the vertex shaders of the filters: the highest
     * precision of the fragment stage of the device, for the {@code float} and {@code int} types.
     */
    private static final String PRECISION = """
                                            #ifdef GL_FRAGMENT_PRECISION_HIGH
                                            precision highp float;
                                            precision highp int;
                                            #else
                                            precision mediump float;
                                            precision mediump int;
                                            #endif
                                            """;
    /**
     * Macro of the raster fragment shader: defined where the fragment stage computes with high precision, it makes
     * the fragment find its texel once (ADR-0248).
     */
    static final String RASTER_TEXEL = "RASTER_TEXEL";
    /** Line defining {@link #RASTER_TEXEL}. */
    static final String DEFINE_RASTER_TEXEL = "#define " + RASTER_TEXEL + "\n";
    /**
     * End of the header of the raster fragment shader under version 100: the precision of its samplers, the highest
     * of the fragment stage, as the slot read from an index map selects a column among up to 256 and the default
     * precision of a sampler, low, cannot tell them apart; and {@link #RASTER_TEXEL} where that precision is high
     * (ADR-0248).
     */
    private static final String RASTER_PRECISION = "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp sampler2D;\n"
                                                   + DEFINE_RASTER_TEXEL
                                                   + "#else\nprecision mediump sampler2D;\n#endif\n";

    /** Vertex attribute of the position. */
    static final String POSITION = "a_position";
    /** Vertex attribute of the texture coordinate. */
    static final String TEX_COORD = "a_texCoord";
    /** Vertex attribute of the color. */
    static final String COLOR = "a_color";
    /** Uniform of the sprite program: {@code 2 / width}, {@code 2 / height} of the logical frame. */
    static final String FRAME = "u_frame";
    /** Uniform of the sprite and present programs: the texture unit. */
    static final String TEXTURE = "u_texture";
    /**
     * Uniform of the programs that read a texture of the game: {@code 1} when its colors are premultiplied, those of a
     * smooth texture (ADR-0643), {@code 0} otherwise.
     */
    static final String PREMULTIPLIED_TEXTURE = "u_premultiplied";
    /** Uniform of a filter: the source texture unit. */
    static final String SOURCE = "u_source";
    /** Uniform of a filter: the source size in pixels. */
    static final String SOURCE_SIZE = "u_sourceSize";
    /** Uniform of a filter: the output size in pixels. */
    static final String OUTPUT_SIZE = "u_outputSize";
    /** Uniform of a filter: the presentation time in seconds. */
    static final String TIME = "u_time";
    /**
     * Uniform of a filter: the number of frames the backend presented before this one, {@code 0} at the first, an
     * {@code int} (ADR-0131).
     */
    static final String FRAME_COUNT = "u_frameCount";
    /** Uniform of a filter: the original frame, the input of the filter, on texture unit {@code 1} (ADR-0135). */
    static final String ORIGINAL = "u_original";
    /** Uniform of a filter: the size of the original frame in pixels (ADR-0135). */
    static final String ORIGINAL_SIZE = "u_originalSize";
    /**
     * Uniform of the {@code HQ2X} and {@code HQ3X} programs only: the texture of their rules, on texture unit {@code 2}
     * (ADR-0169).
     */
    static final String RULES = "u_rules";
    /**
     * Uniform of the CRT filter, whose scanlines follow its rows, and of the light program with normals, which reads
     * the normal image at its fragment coordinates: the logical frame size in pixels.
     */
    static final String FRAME_SIZE = "u_frameSize";
    /** Uniform of the normal program: the normal map of the entries of the batch, on texture unit {@code 1}. */
    static final String NORMAL_MAP = "u_normalMap";
    /**
     * Uniform of the normal program: {@code 1} when the entries of the batch have a normal map, {@code 2} when it is a
     * smooth one, whose colors are premultiplied (ADR-0643), {@code 0} if not.
     */
    static final String MAPPED = "u_mapped";
    /** Uniform of the raster program: the index map of the entries of the batch, on texture unit {@code 1}. */
    static final String INDEX_MAP = "u_indexMap";
    /** Uniform of the raster program: the line palette of the entries of the batch, on texture unit {@code 2}. */
    static final String PALETTE = "u_palette";
    /** Uniform of the raster program: the size of the texture of the entries of the batch, in texels. */
    static final String TEXTURE_SIZE = "u_size";
    /** Uniform of the raster program: one over the size of the texture of the entries of the batch. */
    static final String TEXEL = "u_texel";
    /**
     * Uniform of the vertex stage of the raster program: the scale from a texture coordinate of an entry to a
     * coordinate of its index map, the size of its texture over the size of the texture of the index map.
     */
    static final String MAP_SCALE = "u_mapScale";
    /**
     * Uniform of the vertex stage of the raster program: the place of the first texel of the texture of the entries
     * in the texture of the index map, its border less the origin of its rectangle, over the size of that texture.
     */
    static final String MAP_OFFSET = "u_mapOffset";
    /** Uniform of the fragment stage of the raster program: one over the size of the texture of the index map. */
    static final String MAP_TEXEL = "u_mapTexel";
    /** Uniform of the fragment stage of the raster program: the value of {@link #MAP_OFFSET}. */
    static final String MAP_ORIGIN = "u_mapOrigin";
    /**
     * Uniform of the raster program: the height of the logical frame in pixels, then one over the height of the
     * texture of the line palette, a power of two.
     */
    static final String LINE = "u_line";
    /** Uniform of the light program with normals: the normal image, on texture unit {@code 0}. */
    static final String NORMALS = "u_normals";
    /** Vertex attribute of the normal program: the texture coordinate in the normal map. */
    static final String NORMAL_COORD = "a_normalCoord";
    /**
     * Vertex attribute of the normal program: the matrix turning the {@code x} and {@code y} of a normal of the map
     * into the frame, {@code y} up, by rows: the flips of the entry, then its rotation.
     */
    static final String BASIS = "a_basis";
    /** Vertex attribute of the light program: the height of the light in radius units. */
    static final String HEIGHT = "a_height";
    /** Turn in radians, as a literal of the shaders. */
    private static final float TURN = 6.2831855F;
    /** Attributes of the sprite program, by index. */
    static final String[] SPRITE_ATTRIBUTES =
    {
        POSITION, TEX_COORD, COLOR
    };
    /** Attributes of the present program and the filters, by index. */
    static final String[] PRESENT_ATTRIBUTES =
    {
        POSITION, TEX_COORD
    };
    /** Start of the body of a shader. */
    private static final String MAIN = "void main()\n{\n";
    /** End of the body of a shader. */
    private static final String END = "}\n";
    /** Position and texture coordinate attributes of a vertex shader. */
    private static final String ATTRIBUTES = "attribute vec2 a_position;\nattribute vec2 a_texCoord;\n";
    /** Varying texture coordinate. */
    private static final String VARYING_TEX_COORD = "varying vec2 v_texCoord;\n";
    /** Varying color of the sprite program. */
    private static final String VARYING_COLOR = "varying vec4 v_color;\n";
    /** Color attribute and frame uniform of the vertex shaders of the sprite and raster programs. */
    private static final String SPRITE_INPUTS = "attribute vec4 a_color;\nuniform vec2 u_frame;\n";
    /** Start of the part of the raster fragment shader compiled where {@link #RASTER_TEXEL} is defined. */
    private static final String IF_RASTER_TEXEL = "#ifdef " + RASTER_TEXEL + '\n';
    /** Start of the other part of a conditional part of a shader. */
    private static final String OTHERWISE = "#else\n";
    /** End of a conditional part of a shader. */
    private static final String END_IF = "#endif\n";
    /** Varying coordinate of the index map of the raster program. */
    private static final String VARYING_MAP_COORD = "varying vec2 v_mapCoord;\n";
    /** Output of the sprite and raster programs: the color premultiplied by its alpha (ADR-0196). */
    private static final String PREMULTIPLIED = "    gl_FragColor = vec4(color.rgb * color.a, color.a);\n";
    /** Varyings of the light fragment shaders: the offset from the light and the light color. */
    private static final String LIGHT_VARYINGS = "varying vec2 v_offset;\nvarying vec3 v_color;\n";
    /** Distance from the light of a light fragment, in radius units, clamped to one. */
    private static final String LIGHT_DISTANCE = "    float t = min(length(v_offset), 1.0);\n";
    /** Varyings of the normal program. */
    private static final String NORMAL_VARYINGS = """
            varying float v_opacity;
            varying vec2 v_normalCoord;
            varying vec4 v_basis;
            """;
    /** Start of a block of a shader. */
    private static final String OPEN = "    {\n";
    /** End of a block of a shader. */
    private static final String CLOSE = "    }\n";
    /** Texture uniform of the sprite and present programs. */
    private static final String UNIFORM_TEXTURE = "uniform sampler2D u_texture;\n";
    /** Copy of the texture coordinate of a vertex shader. */
    private static final String COPY_TEX_COORD = "    v_texCoord = a_texCoord;\n";
    /** Copy of the color of a vertex shader. */
    private static final String COPY_COLOR = "    v_color = a_color;\n";
    /** Clip position of a vertex shader from a position in logical-frame pixels, Y down, by {@code u_frame}. */
    private static final String FRAME_POSITION = "    gl_Position = vec4(a_position.x * u_frame.x - 1.0, "
                                                 + "1.0 - a_position.y * u_frame.y, 0.0, 1.0);\n";
    /** Body of the vertex shader of the sprite program. */
    static final String SPRITE_VERTEX = ATTRIBUTES
                                        + SPRITE_INPUTS
                                        + VARYING_TEX_COORD
                                        + VARYING_COLOR
                                        + MAIN
                                        + COPY_TEX_COORD
                                        + COPY_COLOR
                                        + FRAME_POSITION
                                        + END;
    /**
     * Body of the fragment shader of the sprite program: the texture color times the tint and the opacity, its color
     * premultiplied by its alpha, so that each blend mode is one blend function (ADR-0196). The color of a smooth
     * texture is so already, and takes the opacity of the entry only (ADR-0643).
     */
    static final String SPRITE_FRAGMENT = UNIFORM_TEXTURE
                                          + "uniform float u_premultiplied;\n"
                                          + VARYING_TEX_COORD
                                          + VARYING_COLOR
                                          + MAIN
                                          + "    vec4 color = texture2D(u_texture, v_texCoord) * v_color;\n"
                                          + "    float alpha = mix(color.a, v_color.a, u_premultiplied);\n"
                                          + "    gl_FragColor = vec4(color.rgb * alpha, color.a);\n"
                                          + END;
    /**
     * Body of the vertex shader of the raster program (ADR-0245, ADR-0248): the sprite vertex, plus the coordinate of
     * the index map, for the fragment stages that read it without arithmetic.
     */
    static final String RASTER_VERTEX = ATTRIBUTES
                                        + SPRITE_INPUTS
                                        + "uniform vec2 u_mapScale;\nuniform vec2 u_mapOffset;\n"
                                        + VARYING_TEX_COORD
                                        + VARYING_COLOR
                                        + VARYING_MAP_COORD
                                        + MAIN
                                        + COPY_TEX_COORD
                                        + COPY_COLOR
                                        + "    v_mapCoord = a_texCoord * u_mapScale + u_mapOffset;\n"
                                        + FRAME_POSITION
                                        + END;
    /**
     * Body of the fragment shader of the raster program (ADR-0245, ADR-0248, REQ-RASTER-001), in two ways chosen by
     * {@link #RASTER_TEXEL}.
     *
     * <p>
     * With high precision, the fragment finds its texel once, and reads the texture of the entry and the index map at
     * the center of that texel: its color and its slot thus always come from the same texel, also for a pixel whose
     * center falls exactly between two texels, where two lookups rounded by the device could differ. With medium
     * precision only, which cannot compute the coordinate of a texel of a large texture, it reads both with the
     * coordinates the vertex stage gave, without arithmetic.
     * </p>
     *
     * <p>
     * In both, the slot read from the index map is the horizontal coordinate of its column in the line palette, and
     * the line of the fragment, counted from the top of the logical frame, its vertical coordinate, scaled by a power
     * of two. The column of the slot {@code 0} is transparent and the others opaque, so that the alpha of the palette
     * chooses between the color of the texel and its replacement; the alpha of the texel is kept, then the tint, the
     * opacity and the premultiplied output are those of the sprite program (ADR-0196).
     * </p>
     */
    static final String RASTER_FRAGMENT = UNIFORM_TEXTURE
                                          + "uniform sampler2D u_indexMap;\nuniform sampler2D u_palette;\n"
                                          + "uniform vec2 u_line;\n"
                                          + VARYING_TEX_COORD
                                          + VARYING_COLOR
                                          + IF_RASTER_TEXEL
                                          + "uniform vec2 u_size;\nuniform vec2 u_texel;\n"
                                          + "uniform vec2 u_mapTexel;\nuniform vec2 u_mapOrigin;\n"
                                          + OTHERWISE
                                          + VARYING_MAP_COORD
                                          + END_IF
                                          + MAIN
                                          + IF_RASTER_TEXEL
                                          + "    vec2 center = clamp(floor(v_texCoord * u_size), vec2(0.0), "
                                          + "u_size - 1.0) + 0.5;\n"
                                          + "    vec4 texel = texture2D(u_texture, center * u_texel);\n"
                                          + "    float slot = texture2D(u_indexMap, center * u_mapTexel + "
                                          + "u_mapOrigin).r;\n"
                                          + OTHERWISE
                                          + "    vec4 texel = texture2D(u_texture, v_texCoord);\n"
                                          + "    float slot = texture2D(u_indexMap, v_mapCoord).r;\n"
                                          + END_IF
                                          + "    float line = (u_line.x - gl_FragCoord.y) * u_line.y;\n"
                                          + "    vec4 replaced = texture2D(u_palette, vec2(slot, line));\n"
                                          + "    vec4 color = vec4(mix(texel.rgb, replaced.rgb, replaced.a), texel.a)"
                                          + " * v_color;\n"
                                          + PREMULTIPLIED
                                          + END;
    /** Body of the vertex shader of the present program and of the filters. */
    static final String PRESENT_VERTEX = ATTRIBUTES
                                         + VARYING_TEX_COORD
                                         + MAIN
                                         + COPY_TEX_COORD
                                         + "    gl_Position = vec4(a_position, 0.0, 1.0);\n"
                                         + END;
    /**
     * Body of the fragment shader of the standard CRT post filter (ADR-0127, ADR-0131), the same computation as the CPU
     * version of {@code render-awt}: the source, the output of the scaling at the geometry size, is read
     * nearest-neighbor through a barrel curvature ({@link FilterParameter#CRT_CURVATURE}), black outside it; each
     * logical row of the frame, counted from the top, is a scanline bright in its upper half and darker in its lower
     * half ({@link FilterParameter#CRT_SCANLINE}, a sine of the position in the row); a vignette darkens the corners
     * ({@link FilterParameter#CRT_VIGNETTE}); an aperture grille keeps one channel of each device column in turn, red,
     * green then blue from the left, and darkens the other two ({@link FilterParameter#CRT_MASK}). Opaque.
     */
    static final String CRT_FRAGMENT = "uniform sampler2D u_source;\nuniform vec2 u_outputSize;\n"
                                       + "uniform vec2 u_frameSize;\nuniform float scanline;\n"
                                       + "uniform float mask;\nuniform float curvature;\n"
                                       + "uniform float vignette;\n"
                                       + VARYING_TEX_COORD
                                       + MAIN
                                       + "    vec2 centered = v_texCoord * 2.0 - 1.0;\n"
                                       + "    centered *= 1.0 + curvature * centered.yx * centered.yx;\n"
                                       + "    vec2 uv = centered * 0.5 + 0.5;\n"
                                       + "    float row = fract((1.0 - uv.y) * u_frameSize.y);\n"
                                       + "    float scan = 1.0 - scanline * (0.5 - 0.5 * sin("
                                       + TURN
                                       + " * row));\n"
                                       + "    float shade = 1.0 - vignette * 0.5 * dot(centered, centered);\n"
                                       + "    float inside = step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y)"
                                       + " * step(uv.y, 1.0);\n"
                                       + "    float column = mod(floor(v_texCoord.x * u_outputSize.x), 3.0);\n"
                                       + "    vec3 phosphor = vec3(step(column, 0.5), step(0.5, column) * step(column,"
                                       + " 1.5), step(1.5, column));\n"
                                       + "    vec3 grille = mix(vec3(1.0 - mask), vec3(1.0), phosphor);\n"
                                       + "    float light = scan * shade * inside;\n"
                                       + "    gl_FragColor = vec4(texture2D(u_source, uv).rgb * light * grille, 1.0);\n"
                                       + END;
    /**
     * Body of the fragment shader of {@code HQ2X} and {@code HQ3X} after its scale constant (ADR-0168, ADR-0169), the
     * computation of {@code Hqx} of {@code render-api}: each output pixel is one of the {@code SCALE} by {@code SCALE}
     * pixels of a source pixel {@code w5}. The nine neighbours are read from the source texture at the texel centers,
     * clamped to its edges; each color is turned into YUV with the weights of hqx, truncated toward zero, and two
     * colors are distant above 48 in {@code Y}, 7 in {@code U} or 6 in {@code V}. The pattern of the distant
     * neighbours, the edge state of the side pairs and the output pixel within the block select a texel of the rules
     * ({@link #RULES}, 256 texels wide, one row per edge state and pixel): its red, green and blue bytes are three
     * slots {@code neighbour * 17 + weight}; the output is the sum of the weighted neighbours in bytes, divided by 16
     * and rounded down, as on the CPU. The neighbours above have a larger {@code t}, the texture coordinate {@code (0,
     * 0)} being the bottom-left corner. The divisions add half a unit before rounding down, so that a GPU whose
     * division is not exact gives the same integers. Opaque.
     */
    private static final String HQX_FRAGMENT = "uniform sampler2D u_source;\nuniform vec2 u_sourceSize;\n"
                                               + "uniform sampler2D u_rules;\n"
                                               + VARYING_TEX_COORD
                                               + "vec3 bytes(vec2 base, float neighbour)\n{\n"
                                               + "    float row = floor((neighbour + 0.5) / 3.0);\n"
                                               + "    vec2 offset = vec2(neighbour - row * 3.0 - 1.0, 1.0 - row);\n"
                                               + "    vec3 color = texture2D(u_source, (base + offset) / u_sourceSize)"
                                               + ".rgb;\n"
                                               + "    return floor(color * 255.0 + 0.5);\n}\n"
                                               + "vec3 yuv(vec3 rgb)\n{\n"
                                               + "    vec3 value = vec3(dot(rgb, vec3(0.299, 0.587, 0.114)),"
                                               + " dot(rgb, vec3(-0.169, -0.331, 0.5)),"
                                               + " dot(rgb, vec3(0.5, -0.419, -0.081)));\n"
                                               + "    return sign(value) * floor(abs(value));\n}\n"
                                               + "float distant(vec3 first, vec3 second)\n{\n"
                                               + "    vec3 difference = abs(first - second);\n"
                                               + "    return difference.x > 48.0 || difference.y > 7.0"
                                               + " || difference.z > 6.0 ? 1.0 : 0.0;\n}\n"
                                               + MAIN
                                               + "    vec2 base = floor(v_texCoord * u_sourceSize) + 0.5;\n"
                                               + "    vec3 w1 = yuv(bytes(base, 0.0));\n"
                                               + "    vec3 w2 = yuv(bytes(base, 1.0));\n"
                                               + "    vec3 w3 = yuv(bytes(base, 2.0));\n"
                                               + "    vec3 w4 = yuv(bytes(base, 3.0));\n"
                                               + "    vec3 w5 = yuv(bytes(base, 4.0));\n"
                                               + "    vec3 w6 = yuv(bytes(base, 5.0));\n"
                                               + "    vec3 w7 = yuv(bytes(base, 6.0));\n"
                                               + "    vec3 w8 = yuv(bytes(base, 7.0));\n"
                                               + "    vec3 w9 = yuv(bytes(base, 8.0));\n"
                                               + "    float pattern = distant(w5, w1) + 2.0 * distant(w5, w2)"
                                               + " + 4.0 * distant(w5, w3) + 8.0 * distant(w5, w4)"
                                               + " + 16.0 * distant(w5, w6) + 32.0 * distant(w5, w7)"
                                               + " + 64.0 * distant(w5, w8) + 128.0 * distant(w5, w9);\n"
                                               + "    float edges = distant(w2, w6) + 2.0 * distant(w6, w8)"
                                               + " + 4.0 * distant(w8, w4) + 8.0 * distant(w4, w2);\n"
                                               + "    vec2 cell = floor(fract(v_texCoord * u_sourceSize) * SCALE);\n"
                                               + "    float pixel = (SCALE - 1.0 - cell.y) * SCALE + cell.x;\n"
                                               + "    vec2 rule = vec2((pattern + 0.5) / 256.0,"
                                               + " (edges * SCALE * SCALE + pixel + 0.5) / (16.0 * SCALE * SCALE));\n"
                                               + "    vec3 slots = floor(texture2D(u_rules, rule).rgb * 255.0 + 0.5);\n"
                                               + "    vec3 neighbours = floor((slots + 0.5) / 17.0);\n"
                                               + "    vec3 weights = slots - neighbours * 17.0;\n"
                                               + "    vec3 sum = weights.x * bytes(base, neighbours.x)"
                                               + " + weights.y * bytes(base, neighbours.y)"
                                               + " + weights.z * bytes(base, neighbours.z);\n"
                                               + "    gl_FragColor = vec4(floor((sum + 0.5) / 16.0) / 255.0, 1.0);\n"
                                               + END;
    /** Vertex attribute of the offset of a light quad corner from the light, in radius units. */
    static final String OFFSET = "a_offset";
    /** Attributes of the light programs, by index. */
    static final String[] LIGHT_ATTRIBUTES =
    {
        POSITION, OFFSET, COLOR, HEIGHT
    };
    /** Attributes of the normal program, by index. */
    static final String[] NORMAL_ATTRIBUTES =
    {
        POSITION, TEX_COORD, COLOR, NORMAL_COORD, BASIS
    };
    /**
     * Body of the vertex shader of the light programs (ADR-0209): positions in logical-frame pixels, Y down, turned
     * into clip coordinates by {@code u_frame} as in the sprite program; the offset of the corner from the light in
     * radius units, the light color times its intensity, in {@code [0, 1]} per unit of intensity, and the height of the
     * light in radius units, passed to the fragment stage, so that its precision is enough far from the origin of the
     * frame.
     */
    static final String LIGHT_VERTEX = "attribute vec2 a_position;\nattribute vec2 a_offset;\nattribute vec3 a_color;\n"
                                       + "attribute float a_height;\nuniform vec2 u_frame;\n"
                                       + "varying vec2 v_offset;\nvarying vec3 v_color;\nvarying float v_height;\n"
                                       + MAIN
                                       + "    v_offset = a_offset;\n"
                                       + "    v_height = a_height;\n"
                                       + COPY_COLOR
                                       + FRAME_POSITION
                                       + END;
    /**
     * Body of the fragment shader of the light program (ADR-0209): the light color times its intensity times
     * {@code f(t) = (1 - t) * (1 - t)} below a distance of one radius {@code t}, {@code 0} beyond; added to the light
     * map by the blend function {@code (ONE, ONE)}, the target clamping each sum at {@code 1}.
     */
    static final String LIGHT_FRAGMENT = LIGHT_VARYINGS
                                         + MAIN
                                         + LIGHT_DISTANCE
                                         + "    gl_FragColor = vec4(v_color * ((1.0 - t) * (1.0 - t)), 1.0);\n"
                                         + END;
    /**
     * Body of the fragment shader of the light program with normals (ADR-0209, REQ-SPRITE-017): the light of
     * {@link #LIGHT_FRAGMENT} times the diffuse factor {@code max(0, n . normalize(l))} where the normal image, read
     * at the fragment coordinates, holds a normal {@code n} (alpha {@code 1}), with
     * {@code l = (x - p_x, p_y - y, h)} in radius units, {@code 1} where it holds none (alpha {@code 0}) or when the
     * light is at the fragment center.
     */
    static final String LIGHT_NORMAL_FRAGMENT = "uniform sampler2D u_normals;\nuniform vec2 u_frameSize;\n"
                                                + LIGHT_VARYINGS
                                                + "varying float v_height;\n"
                                                + MAIN
                                                + LIGHT_DISTANCE
                                                + "    float diffuse = 1.0;\n"
                                                + "    vec4 stored = texture2D(u_normals, "
                                                + "gl_FragCoord.xy / u_frameSize);\n"
                                                + "    vec3 l = vec3(-v_offset.x, v_offset.y, v_height);\n"
                                                + "    float span = length(l);\n"
                                                + "    if (stored.a > 0.5 && span > 0.0)\n"
                                                + OPEN
                                                + "        vec3 n = normalize(stored.rgb * 2.0 - 1.0);\n"
                                                + "        diffuse = max(dot(n, l) / span, 0.0);\n"
                                                + CLOSE
                                                + "    gl_FragColor = vec4(v_color * ((1.0 - t) * (1.0 - t) "
                                                + "* diffuse), 1.0);\n"
                                                + END;
    /**
     * Body of the vertex shader of the normal program (ADR-0209, REQ-SPRITE-017): the position and the texture
     * coordinate of the sprite program, the opacity of the entry (tint alpha times alpha), the texture coordinate in
     * the normal map and the matrix of the normals of the entry.
     */
    static final String NORMAL_VERTEX = ATTRIBUTES
                                        + "attribute vec4 a_color;\nattribute vec2 a_normalCoord;\n"
                                        + "attribute vec4 a_basis;\nuniform vec2 u_frame;\n"
                                        + VARYING_TEX_COORD
                                        + NORMAL_VARYINGS
                                        + MAIN
                                        + COPY_TEX_COORD
                                        + "    v_opacity = a_color.a;\n"
                                        + "    v_normalCoord = a_normalCoord;\n"
                                        + "    v_basis = a_basis;\n"
                                        + FRAME_POSITION
                                        + END;
    /**
     * Body of the fragment shader of the normal program (ADR-0209, REQ-SPRITE-017): a fragment whose texture alpha
     * times opacity is below one half is discarded; the others write the normal of the map,
     * {@code normalize(2 * c - 1)}, turned by the matrix of the entry and encoded {@code (n + 1) / 2}, opaque, or no
     * normal (all zero) when the batch has no normal map, the coordinate is outside the map or the normal is a zero
     * vector. Blending is off.
     */
    static final String NORMAL_FRAGMENT = UNIFORM_TEXTURE
                                          + "uniform sampler2D u_normalMap;\nuniform float u_mapped;\n"
                                          + VARYING_TEX_COORD
                                          + NORMAL_VARYINGS
                                          + MAIN
                                          + "    if (texture2D(u_texture, v_texCoord).a * v_opacity < 0.5)\n"
                                          + OPEN
                                          + "        discard;\n"
                                          + CLOSE
                                          + "    vec3 n = vec3(0.0);\n"
                                          + "    if (u_mapped > 0.5 && v_normalCoord.x <= 1.0 "
                                          + "&& v_normalCoord.y <= 1.0)\n"
                                          + OPEN
                                          + "        vec4 map = texture2D(u_normalMap, v_normalCoord);\n"
                                          + "        float over = mix(1.0, max(map.a, 0.00390625), "
                                          + "step(1.5, u_mapped));\n"
                                          + "        n = map.rgb / over * 2.0 - 1.0;\n"
                                          + CLOSE
                                          + "    float size = length(n);\n"
                                          + "    vec4 normal = vec4(0.0);\n"
                                          + "    if (size > 0.0)\n"
                                          + OPEN
                                          + "        n = n / size;\n"
                                          + "        vec2 turned = vec2(dot(v_basis.xy, n.xy), "
                                          + "dot(v_basis.zw, n.xy));\n"
                                          + "        normal = vec4((vec3(turned, n.z) + 1.0) * 0.5, 1.0);\n"
                                          + CLOSE
                                          + "    gl_FragColor = normal;\n"
                                          + END;
    /** Body of the fragment shader of the present program: the presented frame is opaque. */
    static final String PRESENT_FRAGMENT = UNIFORM_TEXTURE
                                           + VARYING_TEX_COORD
                                           + MAIN
                                           + "    gl_FragColor = vec4(texture2D(u_texture, v_texCoord).rgb, 1.0);\n"
                                           + END;

    /**
     * Tells whether the renderer compiles its shaders for a shading language version.
     *
     * @param version The version, as {@code GlContext.getShadingLanguageVersion()} gives it.
     * @return {@code true} for {@value #ES_100} and {@value #DESKTOP_120}.
     */
    static boolean isSupported(int version)
    {
        return version == ES_100 || version == DESKTOP_120;
    }

    /**
     * Returns the body of the fragment shader of {@code HQ2X} or {@code HQ3X}.
     *
     * @param scale The scale, {@code 2} or {@code 3}.
     * @return The body, without header.
     */
    static String hqxFragment(int scale)
    {
        return "const float SCALE = " + scale + ".0;\n" + HQX_FRAGMENT;
    }

    /**
     * Returns the header of a vertex shader: the version line.
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String vertexHeader(int version)
    {
        return VERSION + version + '\n';
    }

    /**
     * Returns the header of a fragment shader: the version line, then for version {@value #ES_100} the highest
     * fragment precision of the device; desktop GLSL 1.20 has no precision qualifier.
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String fragmentHeader(int version)
    {
        if (version == ES_100)
        {
            return vertexHeader(version) + PRECISION;
        }
        return vertexHeader(version);
    }

    /**
     * Returns the header of the fragment shader of the raster program: the header of a fragment shader, then for
     * version {@value #ES_100} the precision of its samplers and {@link #RASTER_TEXEL} where the fragment stage has
     * high precision; desktop GLSL 1.20 computes in single precision and always defines it (ADR-0248).
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String rasterFragmentHeader(int version)
    {
        if (version == ES_100)
        {
            return fragmentHeader(version) + RASTER_PRECISION;
        }
        return fragmentHeader(version) + DEFINE_RASTER_TEXEL;
    }

    /**
     * Returns the header of the vertex shader of a filter: the header of a fragment shader, so that under version
     * {@value #ES_100} both stages have the same default precision and may declare the same uniforms, which GLSL ES
     * 1.00 links only at the same precision (ADR-0131).
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String filterVertexHeader(int version)
    {
        return fragmentHeader(version);
    }

    /**
     * Private constructor.
     */
    private GlShaders()
    {
        throw new AssertionError();
    }
}
