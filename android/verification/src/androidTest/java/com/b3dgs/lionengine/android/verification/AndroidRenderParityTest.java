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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.hqx.HqxTable;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * GPU parity of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0144, ADR-0169): {@code HQ2X} and
 * {@code HQ3X}, drawn by the hqx shaders compiled as {@code #version 100} with their rules, give the pixels of the CPU
 * {@link Hqx} of {@code render-api} (REQ-FILTER-004); the tint and the alpha applied per frame give the colors of the CPU
 * bake of {@code graphics} (REQ-SPRITE-004, ADR-0056); the additive and multiply blend modes give the colors of their
 * formulas (REQ-SPRITE-014, ADR-0196); the drawn primitives of {@link Shapes} cover the pixels of their pixel-center
 * rule (REQ-SPRITE-015, ADR-0197); an effect after a layer inverts the frame drawn so far inside its viewport and
 * leaves the next layer untouched (REQ-FILTER-009, ADR-0209); a lighting after a layer multiplies the frame inside its
 * viewport by the light map of its formula, an ambient color and two point lights, and leaves the next layer unlit
 * (REQ-SPRITE-016, ADR-0209); an entry with a normal map is lit by the direction of its texels (REQ-SPRITE-017).
 * The surface is read back on the GL thread right after a present.
 * The same checks run on desktop OpenGL 2.1 (Mesa llvmpipe) in every Linux build in {@code DesktopRendererParityTest}
 * and {@code LwjglRenderWindowTest}.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidRenderParityTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Side of the pattern of the hqx tests. */
    private static final int PATTERN = 8;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;
    /** Colors of the parity test, opaque and translucent. */
    private static final int[] COLORS =
    {
        0xFFC08040, 0xFF20E0A0, 0x80FFFFFF, 0xC0102030
    };
    /** Tint of the parity test. */
    private static final int TINT = 0xC0FF8040;
    /** Alpha of the parity test. */
    private static final float ALPHA = 0.75F;
    /** Background of the blend test, the destination of each blended square. */
    private static final int DESTINATION = 0xFF406080;
    /** Modes of the blend test, one row of squares each. */
    private static final BlendMode[] MODES =
    {
        BlendMode.ADDITIVE, BlendMode.MULTIPLY
    };
    /** Sources of the blend test: white, mid-grey, half-transparent orange, and mid-grey at half the opacity. */
    private static final int[] SOURCES =
    {
        0xFFFFFFFF, 0xFF808080, 0x80FF8000, 0xFF808080
    };
    /** Alpha of each source of the blend test. */
    private static final float[] SOURCE_ALPHAS =
    {
        1.0F, 1.0F, 1.0F, 0.5F
    };

    /** Filled rectangle of the shape test: x, y, width, height. */
    private static final float[] FILLED =
    {
        2.0F, 2.0F, 10.0F, 6.0F
    };
    /** Rectangle outline of the shape test: x, y, width, height, line width. */
    private static final float[] OUTLINE =
    {
        14.25F, 2.4F, 12.5F, 9.2F, 2.0F
    };
    /** Filled circle of the shape test: x, y, radius. */
    private static final float[] DISC =
    {
        36.0F, 10.0F, 7.5F
    };
    /** Circle outline of the shape test: x, y, radius, line width. */
    private static final float[] RING =
    {
        52.5F, 30.5F, 9.0F, 2.5F
    };
    /** Lines of the shape test, diagonal, horizontal and vertical: x1, y1, x2, y2, width. */
    private static final float[][] LINES =
    {
        {
            2.3F, 30.2F, 30.1F, 44.7F, 2.0F
        },
        {
            4.0F, 18.5F, 30.0F, 18.5F, 1.0F
        },
        {
            36.5F, 22.0F, 36.5F, 46.0F, 3.0F
        }
    };
    /** Effect of the effect test, inverting the colors of the frame drawn so far (ADR-0209). */
    private static final OutputFilter INVERT = new OutputFilter("test:invert", FilterKind.POST);
    /** Fragment shader of {@link #INVERT}. */
    private static final ResourceKey INVERT_SHADER = new ResourceKey("shaders/invert.frag");
    /** Source of {@link #INVERT_SHADER}. */
    private static final String INVERT_SOURCE = """
                                                uniform sampler2D u_source;
                                                varying vec2 v_texCoord;
                                                void main()
                                                {
                                                    vec3 color = texture2D(u_source, v_texCoord).rgb;
                                                    gl_FragColor = vec4(vec3(1.0) - color, 1.0);
                                                }
                                                """;
    /** Viewport of the effect: left, top, width, height. */
    private static final int[] EFFECT_VIEWPORT =
    {
        16, 8, 32, 24
    };
    /** Color of the square drawn after the effect, inside its viewport. */
    private static final int OVER = 0xFFFFC020;
    /** Viewport of the lighting: left, top, width, height. */
    private static final int[] LIGHT_VIEWPORT =
    {
        8, 8, 48, 32
    };
    /** Ambient color of the lighting. */
    private static final int AMBIENT = 0x404040;
    /**
     * Lights of the lighting, relative to its viewport: x, y, radius, color, intensity; the second one of intensity 2.
     */
    private static final float[][] LIGHTS =
    {
        {
            12.5F, 12.5F, 10.0F, 0xFF8040, 1.0F
        },
        {
            36.5F, 20.5F, 8.0F, 0x604020, 2.0F
        }
    };
    /**
     * Normal map of the normal-map test, one texel per half of its entry: the left one facing right, the right one
     * facing left, both encoded {@code round((n + 1) * 127.5)} (ADR-0209).
     */
    private static final int[] NORMALS =
    {
        0xFFFF8080, 0xFF008080
    };
    /** Area of the entry of the normal-map test: left, top, width, height. */
    private static final int[] MAPPED_AREA =
    {
        16, 16, 32, 16
    };
    /**
     * Light of the normal-map test: x, y, radius, color, intensity, at the default height of half its radius, between
     * the left edge of the entry and its middle.
     */
    private static final float[] NORMAL_LIGHT =
    {
        24.5F, 24.5F, 20.0F, 0xC0A080, 1.0F
    };
    /** Color of each shape of the shape test: the filled rectangle, the outline, the disc, the ring, the lines. */
    private static final int[] SHAPE_COLORS =
    {
        0xFF00FF00, 0xFF00FFFF, 0xFFFFFF00, 0xFFFF00FF, 0xFFFF0000, 0xFFFFFFFF, 0xFF0000FF
    };
    /**
     * Distance of a pixel center to an edge of a diagonal line under which the GPU may cover it or not: 1/16 of a
     * pixel, the coarsest sub-pixel precision OpenGL ES 2.0 allows a rasterizer ({@code GL_SUBPIXEL_BITS} at least 4),
     * which snaps the vertices of the rotated entry.
     */
    private static final double TIE = 1.0 / 16.0;

    /**
     * Returns the pattern of the hqx tests: a white staircase, a red diagonal and a green dot, which hqx smooths, on
     * black.
     *
     * @return The pixels of the pattern, {@value #PATTERN} by {@value #PATTERN}.
     */
    static int[] pattern()
    {
        final int[] pixels = new int[PATTERN * PATTERN];
        for (int y = 0; y < PATTERN; y++)
        {
            for (int x = 0; x < PATTERN; x++)
            {
                final int color;
                if (x <= y / 2)
                {
                    color = 0xFFFFFFFF;
                }
                else if (x == PATTERN - 1 - y)
                {
                    color = 0xFFFF0000;
                }
                else
                {
                    color = x == 5 && y == 6 ? 0xFF00FF00 : 0xFF000000;
                }
                pixels[y * PATTERN + x] = color;
            }
        }
        return pixels;
    }

    /**
     * Returns the logical frame of the hqx tests: the pattern at the top-left corner of a black frame.
     *
     * @return The pixels of the frame.
     */
    static int[] frame()
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        final int[] pattern = pattern();
        for (int i = 0; i < frame.length; i++)
        {
            frame[i] = 0xFF000000;
        }
        for (int y = 0; y < PATTERN; y++)
        {
            System.arraycopy(pattern, y * PATTERN, frame, y * WIDTH, PATTERN);
        }
        return frame;
    }

    /**
     * Enlarges a frame with the CPU {@link Hqx}.
     *
     * @param source The frame.
     * @param width The frame width.
     * @param height The frame height.
     * @param scale The scale of hqx.
     * @return The enlarged frame.
     */
    static int[] enlarge(int[] source, int width, int height, int scale)
    {
        final int[] target = new int[scale * scale * width * height];
        new Hqx(scale, new HqxTable()).apply(source, width, height, target, scale * width, scale * height);
        return target;
    }

    /**
     * Returns the device pixel showing a pixel of the enlarged frame, sampled nearest-neighbor into the geometry.
     *
     * @param enlarged The x or y of the pixel in the enlarged frame.
     * @param origin The x or y of the geometry.
     * @param size The width or height of the geometry.
     * @param logical The width or height of the logical frame.
     * @param scale The scale of hqx.
     * @return The device pixel at the center of the enlarged pixel.
     */
    static int device(int enlarged, int origin, int size, int logical, int scale)
    {
        return origin + (int) Math.floor((enlarged + 0.5) * size / ((double) scale * logical));
    }

    /**
     * Bakes a tint and an alpha into a pixel, with the CPU formula of {@code graphics} (ADR-0056).
     *
     * @param argb The pixel.
     * @param tint The tint.
     * @param alpha The alpha.
     * @return The baked pixel.
     */
    static int baked(int argb, int tint, float alpha)
    {
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int value = (int) (((argb >>> shift) & 0xFF) * ((tint >>> shift) & 0xFF) / 255.0 + 0.5);
            result |= value << shift;
        }
        final int opacity = (int) ((argb >>> 24) * ((tint >>> 24) / 255.0) * alpha + 0.5);
        return result | opacity << 24;
    }

    /**
     * Combines a source with an opaque destination by a blend mode, with the formulas of ADR-0196: {@code d + s * a}
     * capped at 255 for {@link BlendMode#ADDITIVE}, {@code d * (1 - a + a * s / 255)} for {@link BlendMode#MULTIPLY},
     * each channel rounded half up, the result opaque.
     *
     * @param mode The blend mode, {@link BlendMode#ADDITIVE} or {@link BlendMode#MULTIPLY}.
     * @param destination The destination.
     * @param source The source.
     * @param alpha The alpha of the entry.
     * @return The combined pixel.
     */
    static int blended(BlendMode mode, int destination, int source, float alpha)
    {
        final double opacity = (source >>> 24) / 255.0 * alpha;
        int result = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int d = destination >>> shift & 0xFF;
            final int s = source >>> shift & 0xFF;
            final double value;
            if (mode == BlendMode.ADDITIVE)
            {
                value = d + s * opacity;
            }
            else
            {
                value = d * (1.0 - opacity + opacity * s / 255.0);
            }
            result |= Math.min(255, (int) (value + 0.5)) << shift;
        }
        return result;
    }

    /**
     * Tells whether a color read from the surface is the expected one within the tolerance.
     *
     * @param expected The expected color.
     * @param actual The color read.
     * @return {@code true} if each channel is within the tolerance.
     */
    static boolean isColor(int expected, int actual)
    {
        for (int shift = 0; shift < 24; shift += 8)
        {
            if (Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF)) > TOLERANCE)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Fills the frame of the hqx tests.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillPattern(TextureStore textures, CommandBuffer commands)
    {
        commands.add(textures.create(PATTERN, PATTERN, pattern()), 0, 0, PATTERN, PATTERN);
    }

    /**
     * Fills the frame of the color test: each color tinted and faded in the upper row, baked on the CPU in the lower
     * row, in squares of 8 pixels.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillColors(TextureStore textures, CommandBuffer commands)
    {
        for (int i = 0; i < COLORS.length; i++)
        {
            final int plain = textures.create(1, 1, new int[]
            {
                COLORS[i]
            });
            final int bake = textures.create(1, 1, new int[]
            {
                baked(COLORS[i], TINT, ALPHA)
            });
            final float x = 8.0F * i;
            commands.add(plain, 0, 0, 1, 1).position(x, 0.0F).scale(8.0F, 8.0F).tint(TINT).alpha(ALPHA);
            commands.add(bake, 0, 0, 1, 1).position(x, 8.0F).scale(8.0F, 8.0F);
        }
    }

    /**
     * Fills the frame of the blend test: the destination over the whole frame, then one row of squares of 8 pixels per
     * mode, one square per source, the rows 16 pixels apart.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillBlend(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            DESTINATION
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        for (int i = 0; i < SOURCES.length; i++)
        {
            final int source = textures.create(1, 1, new int[]
            {
                SOURCES[i]
            });
            for (int row = 0; row < MODES.length; row++)
            {
                commands.add(source, 0, 0, 1, 1)
                        .position(8.0F * i, 16.0F * row)
                        .scale(8.0F, 8.0F)
                        .alpha(SOURCE_ALPHAS[i])
                        .layer(1)
                        .blend(MODES[row]);
            }
        }
    }

    /**
     * Fills the frame of the shape test: each shape of its own color over the black frame.
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillShapes(TextureStore textures, CommandBuffer commands)
    {
        final Shapes shapes = new Shapes(textures);
        shapes.color(SHAPE_COLORS[0]).fillRectangle(commands, FILLED[0], FILLED[1], FILLED[2], FILLED[3]);
        shapes.color(SHAPE_COLORS[1]).width(OUTLINE[4]).rectangle(commands, OUTLINE[0], OUTLINE[1], OUTLINE[2],
                                                                    OUTLINE[3]);
        shapes.color(SHAPE_COLORS[2]).fillCircle(commands, DISC[0], DISC[1], DISC[2]);
        shapes.color(SHAPE_COLORS[3]).width(RING[3]).circle(commands, RING[0], RING[1], RING[2]);
        for (int i = 0; i < LINES.length; i++)
        {
            final float[] line = LINES[i];
            shapes.color(SHAPE_COLORS[4 + i]).width(line[4]).line(commands, line[0], line[1], line[2], line[3]);
        }
    }

    /**
     * Fills the frame of the effect test: the destination over the whole frame at layer 0, the effect after layer 0
     * in its viewport, then a square of {@link #OVER} at layer 1 in the middle of the viewport.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillEffect(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            DESTINATION
        });
        final int over = textures.create(1, 1, new int[]
        {
            OVER
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        commands.add(over, 0, 0, 1, 1).position(28.0F, 16.0F).scale(8.0F, 8.0F).layer(1);
        commands.setViewport(new Viewport(EFFECT_VIEWPORT[0], EFFECT_VIEWPORT[1], EFFECT_VIEWPORT[2],
                                          EFFECT_VIEWPORT[3]));
        commands.effect(0, INVERT);
        commands.resetViewport();
    }

    /**
     * Fills the frame of the lighting test: the destination over the whole frame at layer 0, the lighting after layer 0
     * in its viewport with its lights, then a square of {@link #OVER} at layer 1 inside the viewport.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillLighting(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            DESTINATION
        });
        final int over = textures.create(1, 1, new int[]
        {
            OVER
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        commands.add(over, 0, 0, 1, 1).position(28.0F, 16.0F).scale(8.0F, 8.0F).layer(1);
        commands.setViewport(new Viewport(LIGHT_VIEWPORT[0], LIGHT_VIEWPORT[1], LIGHT_VIEWPORT[2],
                                          LIGHT_VIEWPORT[3]));
        commands.lighting(0, AMBIENT);
        for (final float[] light : LIGHTS)
        {
            commands.light(light[0], light[1], light[2], (int) light[3], light[4]);
        }
        commands.resetViewport();
    }

    /**
     * Returns the color of a pixel of the frame of the lighting test by the formula of ADR-0209: the light map is the
     * ambient color plus each light {@code round(C * I * (1 - t) * (1 - t))} below a distance of one radius {@code t},
     * clamped to {@code 255}, and multiplies the destination, rounded half up; outside the viewport the destination is
     * unchanged.
     *
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return The color, opaque.
     */
    static int lit(int x, int y)
    {
        final int i = x - LIGHT_VIEWPORT[0];
        final int j = y - LIGHT_VIEWPORT[1];
        if (i < 0 || j < 0 || i >= LIGHT_VIEWPORT[2] || j >= LIGHT_VIEWPORT[3])
        {
            return DESTINATION;
        }
        int color = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8)
        {
            int light = AMBIENT >> shift & 0xFF;
            for (final float[] source : LIGHTS)
            {
                final double t = Math.hypot(i + 0.5 - source[0], j + 0.5 - source[1]) / source[2];
                if (t < 1.0)
                {
                    final double channel = ((int) source[3] >> shift & 0xFF) * (double) source[4];
                    light += (int) Math.floor(channel * (1.0 - t) * (1.0 - t) + 0.5);
                }
            }
            color |= ((DESTINATION >> shift & 0xFF) * Math.min(light, 255) + 127) / 255 << shift;
        }
        return color;
    }

    /**
     * Fills the frame of the normal-map test: the destination over the whole frame at layer 0, an entry of the
     * destination color with the normal map {@link #NORMALS} over {@link #MAPPED_AREA} at layer 0, then the lighting
     * after layer 0 over the whole frame with {@link #NORMAL_LIGHT}.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillNormals(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            DESTINATION
        });
        final int mapped = textures.create(2, 1, new int[]
        {
            DESTINATION, DESTINATION
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        commands.add(mapped, 0, 0, 2, 1)
                .position((float) MAPPED_AREA[0], (float) MAPPED_AREA[1])
                .scale(MAPPED_AREA[2] / 2.0F, (float) MAPPED_AREA[3])
                .normalMap(textures.create(2, 1, NORMALS));
        commands.lighting(0, AMBIENT);
        commands.light(NORMAL_LIGHT[0], NORMAL_LIGHT[1], NORMAL_LIGHT[2], (int) NORMAL_LIGHT[3], NORMAL_LIGHT[4]);
    }

    /**
     * Returns the color of a pixel of the frame of the normal-map test by the formula of ADR-0209: the light adds
     * {@code round(C * I * (1 - t) * (1 - t) * D)}, where {@code D} is {@code 1} outside the entry and, inside it,
     * {@code max(0, n . l / |l|)} for the normal {@code n} of its texel, decoded {@code 2c / 255 - 1} and normalized,
     * and the vector {@code l} from the pixel center to the light, the vertical axis pointing up, at the height of half
     * the radius.
     *
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return The color, opaque.
     */
    static int litNormal(int x, int y)
    {
        double diffuse = 1.0;
        if (x >= MAPPED_AREA[0] && y >= MAPPED_AREA[1] && x < MAPPED_AREA[0] + MAPPED_AREA[2]
            && y < MAPPED_AREA[1] + MAPPED_AREA[3])
        {
            final int texel = NORMALS[(x - MAPPED_AREA[0]) * 2 / MAPPED_AREA[2]];
            final double nx = 2.0 * (texel >> 16 & 0xFF) / 255.0 - 1.0;
            final double ny = 2.0 * (texel >> 8 & 0xFF) / 255.0 - 1.0;
            final double nz = 2.0 * (texel & 0xFF) / 255.0 - 1.0;
            final double dx = NORMAL_LIGHT[0] - (x + 0.5);
            final double dy = y + 0.5 - NORMAL_LIGHT[1];
            final double dz = NORMAL_LIGHT[2] * 0.5;
            final double dot = nx * dx + ny * dy + nz * dz;
            final double length = Math.sqrt(nx * nx + ny * ny + nz * nz) * Math.sqrt(dx * dx + dy * dy + dz * dz);
            diffuse = Math.max(0.0, dot / length);
        }
        final double t = Math.hypot(x + 0.5 - NORMAL_LIGHT[0], y + 0.5 - NORMAL_LIGHT[1]) / NORMAL_LIGHT[2];
        final double falloff = t < 1.0 ? (1.0 - t) * (1.0 - t) * NORMAL_LIGHT[4] * diffuse : 0.0;
        int color = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int channel = (int) NORMAL_LIGHT[3] >> shift & 0xFF;
            final int light = (AMBIENT >> shift & 0xFF) + (int) Math.floor(channel * falloff + 0.5);
            color |= ((DESTINATION >> shift & 0xFF) * Math.min(light, 255) + 127) / 255 << shift;
        }
        return color;
    }

    /**
     * Creates the resources holding the shader of {@link #INVERT}.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final MemoryProvider provider = new MemoryProvider();
        try (OutputStream output = provider.openWrite(INVERT_SHADER))
        {
            output.write(INVERT_SOURCE.getBytes(StandardCharsets.UTF_8));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return new Resources(provider);
    }

    /**
     * Reads the color of the surface at the center of a pixel of the logical frame.
     *
     * @param surface The surface.
     * @param width The surface width.
     * @param geometry The presentation geometry.
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return The color.
     */
    private static int read(int[] surface, int width, PresentationGeometry geometry, int x, int y)
    {
        final int px = geometry.x() + (int) ((x + 0.5) * geometry.scaleX());
        final int py = geometry.y() + (int) ((y + 0.5) * geometry.scaleY());
        return surface[py * width + px];
    }

    /**
     * Tells whether a pixel center lies in a half-open interval.
     * @param pixel The pixel.
     * @param start The start, included.
     * @param end The end, excluded.
     * @return {@code true} if inside.
     */
    static boolean inside(int pixel, double start, double end)
    {
        final double center = pixel + 0.5;
        return center >= start && center < end;
    }

    /**
     * Tells whether a pixel center lies in a filled rectangle.
     * @param i The column.
     * @param j The row.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @return {@code true} if covered.
     */
    static boolean inRectangle(int i, int j, double x, double y, double width, double height)
    {
        return inside(i, x, x + width) && inside(j, y, y + height);
    }

    /**
     * Tells whether a pixel center lies in a filled circle.
     * @param i The column.
     * @param j The row.
     * @param x The horizontal position of the center.
     * @param y The vertical position of the center.
     * @param radius The radius.
     * @return {@code true} if covered.
     */
    static boolean inCircle(int i, int j, double x, double y, double radius)
    {
        final double dx = i + 0.5 - x;
        final double dy = j + 0.5 - y;
        return radius > 0.0 && dx * dx + dy * dy < radius * radius;
    }

    /**
     * Returns where a pixel center lies along and across a line.
     * @param i The column.
     * @param j The row.
     * @param line The line: x1, y1, x2, y2, width.
     * @return The distance along the segment from its first point, the distance from the segment, the length.
     */
    static double[] locate(int i, int j, float[] line)
    {
        final double dx = (double) line[2] - line[0];
        final double dy = (double) line[3] - line[1];
        final double length = Math.hypot(dx, dy);
        final double px = i + 0.5 - line[0];
        final double py = j + 0.5 - line[1];
        return new double[]
        {
            (px * dx + py * dy) / length, Math.abs(py * dx - px * dy) / length, length
        };
    }

    /**
     * Returns the expected color of a pixel of the shape test by the pixel-center rule of {@link Shapes}.
     * @param i The column.
     * @param j The row.
     * @return The color, or {@code 0} for a pixel on an edge of a diagonal line, which the GPU may cover or not.
     */
    static int expectedShape(int i, int j)
    {
        int color = 0xFF000000;
        if (inRectangle(i, j, FILLED[0], FILLED[1], FILLED[2], FILLED[3]))
        {
            color = SHAPE_COLORS[0];
        }
        final double line = OUTLINE[4];
        if (inRectangle(i, j, OUTLINE[0], OUTLINE[1], OUTLINE[2], OUTLINE[3])
            && !inRectangle(i, j, OUTLINE[0] + line, OUTLINE[1] + line, OUTLINE[2] - 2 * line, OUTLINE[3] - 2 * line))
        {
            color = SHAPE_COLORS[1];
        }
        if (inCircle(i, j, DISC[0], DISC[1], DISC[2]))
        {
            color = SHAPE_COLORS[2];
        }
        if (inCircle(i, j, RING[0], RING[1], RING[2]) && !inCircle(i, j, RING[0], RING[1], RING[2] - RING[3]))
        {
            color = SHAPE_COLORS[3];
        }
        for (int k = 0; k < LINES.length; k++)
        {
            final double[] place = locate(i, j, LINES[k]);
            final double half = LINES[k][4] / 2.0;
            if (place[0] >= 0.0 && place[0] < place[2] && place[1] < half)
            {
                color = SHAPE_COLORS[4 + k];
            }
            final boolean end = Math.abs(place[0]) < TIE || Math.abs(place[0] - place[2]) < TIE;
            if (end || Math.abs(place[1] - half) < TIE)
            {
                color = 0;
            }
        }
        return color;
    }

    /**
     * Compares every logical pixel of the shape test, read at its center on the surface, with its expected color.
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @return The mismatches, at most ten, empty if none.
     */
    static List<String> compareShapes(int[] surface, int surfaceWidth, PresentationGeometry geometry)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int j = 0; j < HEIGHT && mismatches.size() < 10; j++)
        {
            for (int i = 0; i < WIDTH && mismatches.size() < 10; i++)
            {
                final int wanted = expectedShape(i, j);
                final int x = geometry.x() + (int) ((i + 0.5) * geometry.scaleX());
                final int y = geometry.y() + (int) ((j + 0.5) * geometry.scaleY());
                final int actual = surface[y * surfaceWidth + x];
                if (wanted != 0 && !isColor(wanted, actual))
                {
                    mismatches.add(i + "," + j + ": " + Integer.toHexString(actual) + " not "
                                   + Integer.toHexString(wanted));
                }
            }
        }
        return mismatches;
    }

    /**
     * Compares the squares of the blend test of a surface with the formulas of their modes.
     *
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @return The mismatches, empty if none.
     */
    static List<String> compareBlend(int[] surface, int surfaceWidth, PresentationGeometry geometry)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int row = 0; row < MODES.length; row++)
        {
            final int y = geometry.y() + (int) ((16 * row + 4) * geometry.scaleY());
            for (int i = 0; i < SOURCES.length; i++)
            {
                final int x = geometry.x() + (int) ((8 * i + 4) * geometry.scaleX());
                final int wanted = blended(MODES[row], DESTINATION, SOURCES[i], SOURCE_ALPHAS[i]);
                final int actual = surface[y * surfaceWidth + x];
                if (!isColor(wanted, actual))
                {
                    mismatches.add(MODES[row] + " " + i + ": " + Integer.toHexString(actual) + " not "
                                   + Integer.toHexString(wanted));
                }
            }
        }
        final int y = geometry.y() + (int) (12 * geometry.scaleY());
        final int x = geometry.x() + (int) (4 * geometry.scaleX());
        if (!isColor(DESTINATION, surface[y * surfaceWidth + x]))
        {
            mismatches.add("destination: " + Integer.toHexString(surface[y * surfaceWidth + x]));
        }
        return mismatches;
    }

    /**
     * Compares the enlarged pattern area of a surface with the CPU {@link Hqx}.
     *
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @param scale The scale of hqx.
     * @return The mismatches, at most ten, empty if none.
     */
    static List<String> compareHqx(int[] surface, int surfaceWidth, PresentationGeometry geometry, int scale)
    {
        final int[] expected = enlarge(frame(), WIDTH, HEIGHT, scale);
        final List<String> mismatches = new ArrayList<>();
        for (int y = 0; y < scale * (PATTERN + 2) && mismatches.size() < 10; y++)
        {
            for (int x = 0; x < scale * (PATTERN + 2) && mismatches.size() < 10; x++)
            {
                final int px = device(x, geometry.x(), geometry.width(), WIDTH, scale);
                final int py = device(y, geometry.y(), geometry.height(), HEIGHT, scale);
                final int wanted = expected[y * scale * WIDTH + x];
                final int actual = surface[py * surfaceWidth + px];
                if (!isColor(wanted, actual))
                {
                    mismatches.add(x + "," + y + ": " + Integer.toHexString(actual) + " not "
                                   + Integer.toHexString(wanted));
                }
            }
        }
        return mismatches;
    }

    /**
     * Creates a full-window request.
     *
     * @param filters The filters.
     * @return The request.
     */
    private static DisplayRequest request(List<OutputFilter> filters)
    {
        return new DisplayRequest(ScreenMode.FULL_WINDOW, null, null, ScalingPolicy.FIT, filters);
    }

    /**
     * Creates the test.
     */
    public AndroidRenderParityTest()
    {
        super();
    }

    /**
     * {@code HQ2X} is kept, and at a scale of at least 2 each pixel of the doubled pattern shows the color the CPU
     * {@link Hqx} gives it; the staircase and the diagonal are smoothed, so the result is not the frame doubled.
     */
    @Test
    public void testHq2x()
    {
        assertHqx(OutputFilter.HQ2X, Hqx.MIN_SCALE);
    }

    /**
     * {@code HQ3X} is kept, and at a scale of at least 3 each pixel of the tripled pattern shows the color the CPU
     * {@link Hqx} gives it.
     */
    @Test
    public void testHq3x()
    {
        assertHqx(OutputFilter.HQ3X, Hqx.MAX_SCALE);
    }

    /**
     * Presents the pattern with an hqx filter and compares the enlarged pattern with the CPU {@link Hqx}.
     *
     * @param filter The filter, {@code HQ2X} or {@code HQ3X}.
     * @param scale Its scale, which the presentation scale of the device must reach.
     */
    private static void assertHqx(OutputFilter filter, int scale)
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(List.of(filter)),
                                                 AndroidRenderParityTest::fillPattern);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(filter), game.result.effective().filters());
            final PresentationGeometry geometry = game.geometry;
            assertEquals(geometry.toString(), scale, Hqx.scaleOf(filter, geometry.scaleX(), geometry.scaleY()));
            assertEquals(List.of(), compareHqx(surface, game.surfaceWidth, geometry, scale));
        }
    }

    /**
     * Each color drawn tinted and faded by the GPU matches the same color baked on the CPU and drawn plain, both
     * blended over the black frame (REQ-SPRITE-004).
     */
    @Test
    public void testColorParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillColors);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int width = game.surfaceWidth;
            for (int i = 0; i < COLORS.length; i++)
            {
                final int x = geometry.x() + (int) ((8 * i + 4) * geometry.scaleX());
                final int tinted = surface[(geometry.y() + (int) (4 * geometry.scaleY())) * width + x];
                final int bake = surface[(geometry.y() + (int) (12 * geometry.scaleY())) * width + x];
                assertTrue(Integer.toHexString(tinted) + " not " + Integer.toHexString(bake), isColor(bake, tinted));
                assertNotEquals(Integer.toHexString(tinted), 0xFF000000, tinted);
            }
        }
    }

    /**
     * Each square drawn with the additive or the multiply blend mode over the destination shows the color of the
     * formula of its mode within the tolerance, and the destination between the rows is unchanged (REQ-SPRITE-014).
     */
    @Test
    public void testBlendParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillBlend);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(), compareBlend(surface, game.surfaceWidth, game.geometry));
        }
    }

    /**
     * The effect after layer 0 inverts the destination inside its viewport, keeps it outside, and the square of layer
     * 1 drawn after it keeps its color (REQ-FILTER-009).
     */
    @Test
    public void testEffectParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillEffect);
        final Resources resources = resources();
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(activity -> game.start(activity, resources, backend -> backend.register(new Invert())));
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int width = game.surfaceWidth;
            final int inverted = 0xFF000000 | ~DESTINATION & 0xFFFFFF;
            final int[][] expected =
            {
                {
                    EFFECT_VIEWPORT[0] + 2, EFFECT_VIEWPORT[1] + 2, inverted
                },
                {
                    EFFECT_VIEWPORT[0] + EFFECT_VIEWPORT[2] - 1, EFFECT_VIEWPORT[1] + EFFECT_VIEWPORT[3] - 1, inverted
                },
                {
                    EFFECT_VIEWPORT[0] - 1, EFFECT_VIEWPORT[1] + 2, DESTINATION
                },
                {
                    EFFECT_VIEWPORT[0] + 2, EFFECT_VIEWPORT[1] + EFFECT_VIEWPORT[3], DESTINATION
                },
                {
                    32, 20, OVER
                }
            };
            for (final int[] point : expected)
            {
                final int actual = read(surface, width, geometry, point[0], point[1]);
                assertTrue(point[0] + "," + point[1] + ": " + Integer.toHexString(actual) + " not "
                           + Integer.toHexString(point[2]), isColor(point[2], actual));
            }
        }
    }

    /**
     * The lighting after layer 0 multiplies the destination inside its viewport by its light map within the tolerance:
     * at the center of each light, at half the radius of the first one, beyond it where only the ambient color lights;
     * it keeps the destination outside the viewport, and the square of layer 1 drawn after it keeps its color
     * (REQ-SPRITE-016).
     */
    @Test
    public void testLightingParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(List.of()),
                                                 AndroidRenderParityTest::fillLighting);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int width = game.surfaceWidth;
            final int[][] points =
            {
                {
                    20, 20
                },
                {
                    25, 20
                },
                {
                    20, 32
                },
                {
                    44, 28
                },
                {
                    4, 20
                },
                {
                    20, 42
                }
            };
            for (final int[] point : points)
            {
                final int expected = lit(point[0], point[1]);
                final int actual = read(surface, width, geometry, point[0], point[1]);
                assertTrue(point[0] + "," + point[1] + ": " + Integer.toHexString(actual) + " not "
                           + Integer.toHexString(expected), isColor(expected, actual));
            }
            assertNotEquals(DESTINATION, lit(20, 20));
            assertNotEquals(DESTINATION, lit(20, 32));
            final int over = read(surface, width, geometry, 32, 20);
            assertTrue(Integer.toHexString(over), isColor(OVER, over));
        }
    }

    /**
     * The lighting after layer 0 lights the entry with a normal map by the direction of its texels within the
     * tolerance: the left half, facing right, lit left of the light and unlit right of it but for the ambient color;
     * the right half, facing left, lit; the destination around the entry, without normal map, lit as without normal
     * maps (REQ-SPRITE-017).
     */
    @Test
    public void testNormalMapParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(List.of()),
                                                 AndroidRenderParityTest::fillNormals);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int width = game.surfaceWidth;
            final int[][] points =
            {
                {
                    20, 24
                },
                {
                    28, 24
                },
                {
                    36, 24
                },
                {
                    30, 18
                },
                {
                    10, 24
                },
                {
                    24, 36
                }
            };
            for (final int[] point : points)
            {
                final int expected = litNormal(point[0], point[1]);
                final int actual = read(surface, width, geometry, point[0], point[1]);
                assertTrue(point[0] + "," + point[1] + ": " + Integer.toHexString(actual) + " not "
                           + Integer.toHexString(expected), isColor(expected, actual));
            }
            assertNotEquals(litNormal(20, 24), litNormal(28, 24));
            assertNotEquals(litNormal(28, 24), litNormal(36, 24));
        }
    }

    /**
     * Each drawn primitive covers the pixels of the pixel-center rule of {@link Shapes} with its color, and the other
     * pixels stay black, a pixel on an edge of the diagonal line excepted (REQ-SPRITE-015).
     */
    @Test
    public void testShapeParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillShapes);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(), compareShapes(surface, game.surfaceWidth, game.geometry));
        }
    }

    /**
     * The effect of the effect test, with its fragment shader, without CPU version.
     */
    private static final class Invert implements CustomFilter
    {
        /**
         * Creates the filter.
         */
        Invert()
        {
            super();
        }

        @Override
        public OutputFilter getFilter()
        {
            return INVERT;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return INVERT_SHADER;
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return null;
        }
    }
}
