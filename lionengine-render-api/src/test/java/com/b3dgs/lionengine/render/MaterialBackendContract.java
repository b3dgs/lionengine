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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Contract suite of the shaders of the entries, of the meshes and of the drawing into a texture of a
 * {@link RenderBackend} (ADR-0581, ADR-0582, ADR-0583, REQ-SPRITE-020, REQ-SPRITE-021, REQ-SPRITE-022).
 *
 * <p>
 * Published in the {@code render-api} test JAR: every backend that draws pixels binds it by extending this class and
 * creating a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels, which reads its shader files
 * in the resources of the suite. The pixels are read through the capture of the logical frame, within
 * {@value #TOLERANCE} per channel where a color is computed. A binding over a fake graphics library, which draws no
 * pixel, returns {@code false} from {@link #isDrawn()}: the checks of the pixels are then skipped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class MaterialBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Largest difference per channel of a computed color. */
    private static final int TOLERANCE = 2;
    /** Name of the parameter of the shaders. */
    private static final String AMOUNT = "amount";
    /** Color of the frame under the entries. */
    private static final int MARK = 0xFF204060;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque blue. */
    private static final int BLUE = 0xFF0000FF;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Colors of a texture of three by two texels, in row order. */
    private static final int[] TEXELS =
    {
        0xFF102030, 0xFF405060, 0xFF708090, 0xFFA0B0C0, 0xFFD0E0F0, 0xFF332211
    };

    /** File of {@link #MIXED}. */
    private static final ResourceKey MIXED_FILE = new ResourceKey("shaders/mixed.frag");
    /** File of {@link #MOVED}. */
    private static final ResourceKey MOVED_FILE = new ResourceKey("shaders/moved.frag");
    /** Mix of the picture with the second one, whose left half is read on the left half of the picture. */
    private static final CustomShader MIXED = shader(MIXED_FILE,
                                                     input -> mix(input.getColor(),
                                                                  input.getDetail(input.getX() / input.getWidth(),
                                                                                  input.getY() / input.getHeight()),
                                                                  input.getValue(0)),
                                                     List.of(new FilterParameter(AMOUNT, 0.0F, 0.0F, 1.0F)));
    /** Picture moved by one texel to the left. */
    private static final CustomShader MOVED = shader(MOVED_FILE,
                                                     input -> input.getTexel(input.getX() + 1.0F, input.getY()),
                                                     List.of());

    /**
     * Creates a shader.
     *
     * @param file The file of the fragment shader, {@code null} for none.
     * @param cpu The implementation of the CPU backends, {@code null} for none.
     * @param parameters The parameters.
     * @return The shader.
     */
    private static CustomShader shader(ResourceKey file, CpuShader cpu, List<FilterParameter> parameters)
    {
        return new CustomShader()
        {
            @Override
            public ResourceKey getFragmentShader()
            {
                return file;
            }

            @Override
            public CpuShader getCpuShader()
            {
                return cpu;
            }

            @Override
            public List<FilterParameter> getParameters()
            {
                return parameters;
            }
        };
    }

    /**
     * Mixes two colors, as {@code mix} of the shading language.
     *
     * @param first The first color.
     * @param second The second color.
     * @param part The part of the second one.
     * @return The color.
     */
    private static int mix(int first, int second, double part)
    {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8)
        {
            final double from = first >> shift & 0xFF;
            final double to = second >> shift & 0xFF;
            result |= (int) (from + (to - from) * part + 0.5) << shift;
        }
        return result;
    }

    /**
     * Returns the resources holding the files of the shaders.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final MemoryProvider provider = new MemoryProvider();
        write(provider, MIXED_FILE, """
                                    vec4 shade(vec2 pixel, vec4 color)
                                    {
                                        return mix(color, detail(pixel / pictureSize()), amount);
                                    }
                                    """);
        write(provider, MOVED_FILE, """
                                    vec4 shade(vec2 pixel, vec4 color)
                                    {
                                        return texel(pixel + vec2(1.0, 0.0));
                                    }
                                    """);
        return new Resources(provider);
    }

    /**
     * Writes a file.
     *
     * @param provider The provider.
     * @param key The file.
     * @param text Its text.
     */
    private static void write(MemoryProvider provider, ResourceKey key, String text)
    {
        try (OutputStream output = provider.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Creates a texture of one color.
     *
     * @param backend The backend.
     * @param argb The color.
     * @return The texture handle.
     */
    private static int texture(RenderBackend backend, int argb)
    {
        return backend.getTextureStore().create(1, 1, new int[]
        {
            argb
        });
    }

    /**
     * Creates a buffer that starts with the color {@link #MARK} on the whole frame.
     *
     * @param backend The backend.
     * @return The buffer.
     */
    private static CommandBuffer commands(RenderBackend backend)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        commands.add(texture(backend, MARK), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        return commands;
    }

    /**
     * Checks the color of a pixel within the tolerance.
     *
     * @param expected The expected color.
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     */
    private static void assertPixel(int expected, int[] frame, int x, int y)
    {
        final int actual = frame[y * WIDTH + x];
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int difference = (expected >> shift & 0xFF) - (actual >> shift & 0xFF);
            assertTrue(Math.abs(difference) <= TOLERANCE,
                       () -> x + "," + y + ": " + Integer.toHexString(actual) + " for " + Integer.toHexString(expected));
        }
    }

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @param resources The resources holding the shaders.
     * @return The backend.
     */
    protected abstract RenderBackend createBackend(Resources resources);

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew.
     *
     * @return {@code true} by default, {@code false} for a binding over a fake graphics library.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the test when the binding does
     * not draw pixels.
     *
     * @param backend The backend.
     * @param commands The commands.
     * @return The frame, {@link #WIDTH} times {@link #HEIGHT} values.
     */
    private int[] presentAndRead(RenderBackend backend, CommandBuffer commands)
    {
        backend.present(commands);
        Assumptions.assumeTrue(isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * A shader colors its own entries only, with the values and the second picture of the material each was added with;
     * the tint, the opacity and the blend mode apply to its result.
     */
    @Test
    void testShader()
    {
        final RenderBackend backend = createBackend(resources());
        backend.registerShader(MIXED);
        assertTrue(backend.prepareShader(MIXED));
        final int red = texture(backend, RED);
        final int detail = backend.getTextureStore().create(2, 1, new int[]
        {
            BLUE, WHITE
        });
        final Material material = new Material(MIXED);
        material.setDetail(detail);
        material.setValue(AMOUNT, 1.0F);
        final CommandBuffer commands = commands(backend);
        commands.add(red, 0, 0, 1, 1).scale(8.0F, 8.0F).material(material);
        material.setValue(AMOUNT, 0.5F);
        commands.add(red, 0, 0, 1, 1).position(10.0F, 0.0F).scale(8.0F, 8.0F).material(material);
        commands.add(red, 0, 0, 1, 1).position(20.0F, 0.0F).scale(8.0F, 8.0F);
        material.setValue(AMOUNT, 1.0F);
        commands.add(red, 0, 0, 1, 1)
                .position(30.0F, 0.0F)
                .scale(8.0F, 8.0F)
                .tint(0xFF808080)
                .alpha(0.5F)
                .material(material);
        commands.add(red, 0, 0, 1, 1)
                .position(40.0F, 0.0F)
                .scale(8.0F, 8.0F)
                .blend(BlendMode.ADDITIVE)
                .material(material);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(BLUE, frame, 0, 0);
        assertPixel(BLUE, frame, 3, 7);
        assertPixel(WHITE, frame, 4, 0);
        assertPixel(WHITE, frame, 7, 7);
        assertPixel(MARK, frame, 8, 0);
        assertPixel(0x800080, frame, 10, 4);
        assertPixel(0xFF8080, frame, 17, 4);
        assertPixel(RED, frame, 20, 4);
        assertPixel(RED, frame, 27, 4);
        assertPixel(mix(MARK, 0x000080, 0.5), frame, 30, 4);
        assertPixel(0x2040FF, frame, 40, 4);
        assertPixel(WHITE, frame, 47, 4);
    }

    /**
     * A shader reads the other texels of its source rectangle, transparent outside it even inside the texture, whatever
     * the flip of the entry.
     */
    @Test
    void testShaderTexels()
    {
        final RenderBackend backend = createBackend(resources());
        backend.registerShader(MOVED);
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final Material material = new Material(MOVED);
        final CommandBuffer commands = commands(backend);
        commands.add(texture, 0, 0, 2, 2).position(2.0F, 2.0F).material(material);
        commands.add(texture, 1, 0, 2, 2).position(12.0F, 2.0F).scale(-1.0F, 1.0F).material(material);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(TEXELS[1], frame, 2, 2);
        assertPixel(TEXELS[4], frame, 2, 3);
        assertPixel(MARK, frame, 3, 2);
        assertPixel(TEXELS[2], frame, 11, 2);
        assertPixel(MARK, frame, 10, 2);
    }

    /**
     * An entry whose shader cannot draw is drawn without it.
     */
    @Test
    void testShaderAbsent()
    {
        final RenderBackend backend = createBackend(resources());
        final CustomShader none = shader(null, null, List.of());
        assertFalse(backend.prepareShader(MOVED));
        assertThrows(IllegalArgumentException.class, () -> backend.prepareShader(null));
        assertThrows(IllegalArgumentException.class, () -> backend.registerShader(null));
        assertThrows(IllegalArgumentException.class, () -> backend.registerShader(none));
        final int red = texture(backend, RED);
        final CommandBuffer commands = commands(backend);
        commands.add(red, 0, 0, 1, 1).scale(8.0F, 8.0F).material(new Material(MOVED));

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(RED, frame, 0, 0);
        assertPixel(RED, frame, 7, 7);
        backend.registerShader(MOVED);
        assertThrows(IllegalArgumentException.class, () -> backend.registerShader(MOVED));
    }

    /**
     * A flat grid draws what the entry draws without it, at a scale of one and flipped, and its triangles share no
     * pixel once it is deformed: a transparent mesh has one color.
     */
    @Test
    void testMesh()
    {
        final RenderBackend backend = createBackend(resources());
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final Mesh flat = Mesh.grid(4, 3, 3, 2);
        final CommandBuffer expected = commands(backend);
        expected.add(texture, 0, 0, 3, 2).position(3.0F, 2.0F).scale(4.0F, 4.0F);
        expected.add(texture, 0, 0, 3, 2).position(40.0F, 20.0F).scale(-4.0F, 4.0F);
        final CommandBuffer meshes = commands(backend);
        meshes.add(texture, 0, 0, 3, 2).position(3.0F, 2.0F).scale(4.0F, 4.0F).mesh(flat, WrapMode.CLAMP);
        meshes.add(texture, 0, 0, 3, 2).position(40.0F, 20.0F).scale(-4.0F, 4.0F).mesh(flat, WrapMode.CLAMP);
        final int[] frame = presentAndRead(backend, expected);
        assertArrayEquals(frame, presentAndRead(backend, meshes));

        final Mesh bent = Mesh.grid(2, 2, 30, 30);
        bent.setPosition(4, 11.3, 18.7);
        final CommandBuffer transparent = commands(backend);
        transparent.add(texture(backend, WHITE), 0, 0, 1, 1).position(10.0F, 10.0F).alpha(0.5F).mesh(bent, WrapMode.CLAMP);
        final int[] deformed = presentAndRead(backend, transparent);
        for (int y = 10; y < 40; y++)
        {
            for (int x = 10; x < 40; x++)
            {
                assertPixel(mix(MARK, WHITE, 0.5), deformed, x, y);
            }
        }
        assertPixel(MARK, deformed, 9, 20);
        assertPixel(MARK, deformed, 40, 20);
        assertPixel(MARK, deformed, 20, 40);
    }

    /**
     * Beyond the source rectangle, a mesh repeats the picture or its side, never the rest of the texture; the colors of
     * its vertices are mixed over the triangles.
     */
    @Test
    void testMeshPicture()
    {
        final RenderBackend backend = createBackend(resources());
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final Mesh wide = Mesh.grid(1, 1, 6, 1);
        final CommandBuffer commands = commands(backend);
        commands.add(texture, 1, 0, 2, 1).mesh(wide, WrapMode.REPEAT);
        commands.add(texture, 1, 0, 2, 1).position(0.0F, 4.0F).mesh(wide, WrapMode.CLAMP);
        final Mesh colored = Mesh.grid(1, 1, 33, 8);
        colored.setColor(0, 0xFF000000);
        colored.setColor(2, 0xFF000000);
        commands.add(texture(backend, WHITE), 0, 0, 1, 1).position(0.0F, 8.0F).mesh(colored, WrapMode.CLAMP);

        final int[] frame = presentAndRead(backend, commands);

        for (int x = 0; x < 6; x++)
        {
            assertPixel(TEXELS[1 + x % 2], frame, x, 0);
            assertPixel(TEXELS[Math.min(1 + x, 2)], frame, x, 4);
        }
        assertPixel(MARK, frame, 6, 0);
        assertPixel(0x040404, frame, 0, 10);
        assertPixel(0x808080, frame, 16, 12);
        assertPixel(0xFBFBFB, frame, 32, 14);
    }

    /**
     * A mesh and a shader work together, clipped by the viewport.
     */
    @Test
    void testMeshShader()
    {
        final RenderBackend backend = createBackend(resources());
        backend.registerShader(MOVED);
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final CommandBuffer commands = commands(backend);
        commands.setViewport(new Viewport(4, 4, 3, 10));
        commands.add(texture, 0, 0, 3, 1).mesh(Mesh.grid(2, 1, 6, 2), WrapMode.REPEAT).material(new Material(MOVED));
        commands.resetViewport();

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(TEXELS[1], frame, 4, 4);
        assertPixel(TEXELS[2], frame, 5, 5);
        assertPixel(TEXELS[0], frame, 6, 4);
        assertPixel(MARK, frame, 7, 4);
        assertPixel(MARK, frame, 4, 6);
    }

    /**
     * An opaque mesh over an entry with a normal map is lit as a surface without normal.
     */
    @Test
    void testMeshHidesNormals()
    {
        final RenderBackend backend = createBackend(resources());
        final int white = texture(backend, WHITE);
        final int tilted = texture(backend, 0xFFFF8080);
        final CommandBuffer commands = commands(backend);
        commands.add(white, 0, 0, 1, 1).scale(WIDTH, HEIGHT).normalMap(tilted);
        commands.add(white, 0, 0, 1, 1).mesh(Mesh.grid(1, 1, 20, HEIGHT), WrapMode.CLAMP);
        commands.add(white, 0, 0, 1, 1).position(44.0F, 0.0F).scale(20.0F, HEIGHT);
        commands.lighting(0, 0x000000);
        commands.light(32.0F, 24.0F, 40.0F, 0xFFFFFF, 1.0F);

        final int[] frame = presentAndRead(backend, commands);

        for (int x = 0; x < 20; x++)
        {
            assertPixel(frame[24 * WIDTH + 63 - x], frame, x, 24);
        }
        assertFalse(Math.abs((frame[24 * WIDTH + 22] & 0xFF) - (frame[24 * WIDTH + 41] & 0xFF)) <= TOLERANCE);
    }

    /**
     * Commands drawn into a texture are its pixels, with the opacity they build on a transparent picture; the texture is
     * then drawn as another one.
     */
    @Test
    void testTarget()
    {
        final RenderBackend backend = createBackend(resources());
        final int target = backend.getTextureStore().createTarget(16, 8);
        assertFalse(backend.isDrawn(target));
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final CommandBuffer picture = new CommandBuffer(16, 8, 4);
        picture.add(texture, 0, 0, 3, 2).position(1.0F, 1.0F);
        picture.add(texture(backend, RED), 0, 0, 1, 1).position(8.0F, 0.0F).scale(4.0F, 8.0F).alpha(0.5F);
        picture.add(texture(backend, BLUE), 0, 0, 1, 1).position(8.0F, 4.0F).scale(4.0F, 4.0F).alpha(0.5F);
        backend.draw(target, picture);
        final CommandBuffer commands = commands(backend);
        commands.add(target, 0, 0, 16, 8).position(4.0F, 4.0F);
        commands.add(target, 0, 0, 16, 8).position(4.0F, 20.0F).alpha(0.5F);

        final int[] frame = presentAndRead(backend, commands);

        assertTrue(backend.isDrawn(target));
        assertPixel(MARK, frame, 4, 4);
        for (int i = 0; i < TEXELS.length; i++)
        {
            assertPixel(TEXELS[i], frame, 5 + i % 3, 5 + i / 3);
            assertPixel(mix(MARK, TEXELS[i], 0.5), frame, 5 + i % 3, 21 + i / 3);
        }
        assertPixel(mix(MARK, RED, 0.5), frame, 12, 4);
        assertPixel(mix(mix(MARK, RED, 0.5), BLUE, 0.5), frame, 12, 11);
        assertPixel(MARK, frame, 16, 11);
    }

    /**
     * A texture is drawn again from a transparent picture, or over what it shows; an entry can read the texture as it
     * was before the drawing. Shaders and meshes draw there too.
     */
    @Test
    void testTargetAgain()
    {
        final RenderBackend backend = createBackend(resources());
        backend.registerShader(MOVED);
        final int target = backend.getTextureStore().createTarget(8, 4);
        final int texture = backend.getTextureStore().create(3, 2, TEXELS.clone());
        final int red = texture(backend, RED);
        final CommandBuffer picture = new CommandBuffer(8, 4, 4);
        picture.add(red, 0, 0, 1, 1).scale(2.0F, 4.0F);
        backend.draw(target, picture);
        picture.clear();
        picture.add(target, 0, 0, 8, 4).position(4.0F, 0.0F);
        backend.drawOver(target, picture);
        picture.clear();
        picture.add(texture, 0, 0, 3, 1).position(0.0F, 3.0F).material(new Material(MOVED));
        picture.add(texture, 0, 1, 3, 1).position(0.0F, 0.0F).mesh(Mesh.grid(1, 1, 3, 1), WrapMode.CLAMP);
        backend.drawOver(target, picture);
        final CommandBuffer commands = commands(backend);
        commands.add(target, 0, 0, 8, 4);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(RED, frame, 0, 1);
        assertPixel(MARK, frame, 2, 1);
        assertPixel(RED, frame, 4, 1);
        assertPixel(RED, frame, 5, 2);
        assertPixel(MARK, frame, 6, 1);
        assertPixel(TEXELS[1], frame, 0, 3);
        assertPixel(TEXELS[2], frame, 1, 3);
        assertPixel(MARK, frame, 2, 3);
        assertPixel(TEXELS[3], frame, 0, 0);
        assertPixel(TEXELS[5], frame, 2, 0);

        picture.clear();
        picture.add(red, 0, 0, 1, 1).position(7.0F, 0.0F);
        backend.draw(target, picture);
        final int[] cleared = presentAndRead(backend, commands);
        assertPixel(MARK, cleared, 0, 1);
        assertPixel(RED, cleared, 7, 0);
    }

    /**
     * The blend modes apply inside a texture: a multiplication keeps its opacity, an addition adds to it.
     */
    @Test
    void testTargetBlend()
    {
        final RenderBackend backend = createBackend(resources());
        final int target = backend.getTextureStore().createTarget(3, 1);
        final int gray = texture(backend, 0xFF808080);
        final int white = texture(backend, WHITE);
        final CommandBuffer picture = new CommandBuffer(3, 1, 4);
        picture.add(white, 0, 0, 1, 1);
        picture.add(gray, 0, 0, 1, 1).scale(2.0F, 1.0F).blend(BlendMode.MULTIPLY);
        picture.add(white, 0, 0, 1, 1).position(2.0F, 0.0F).alpha(0.5F).blend(BlendMode.ADDITIVE);
        backend.draw(target, picture);
        final CommandBuffer commands = commands(backend);
        commands.add(target, 0, 0, 3, 1);

        final int[] frame = presentAndRead(backend, commands);

        assertPixel(0x808080, frame, 0, 0);
        assertPixel(MARK, frame, 1, 0);
        assertPixel(mix(MARK, WHITE, 0.5), frame, 2, 0);
    }

    /**
     * What cannot be drawn into a texture is refused, and so is a texture not made for it.
     */
    @Test
    void testTargetRefused()
    {
        final RenderBackend backend = createBackend(resources());
        final TextureStore store = backend.getTextureStore();
        final int target = store.createTarget(8, 4);
        final int texture = texture(backend, RED);
        final CommandBuffer commands = new CommandBuffer(8, 4, 1);
        assertThrows(IllegalArgumentException.class, () -> store.createTarget(0, 4));
        assertThrows(IllegalArgumentException.class, () -> backend.draw(texture, commands));
        assertThrows(IllegalArgumentException.class, () -> backend.draw(target, null));
        final CommandBuffer large = new CommandBuffer(9, 4, 1);
        assertThrows(IllegalArgumentException.class, () -> backend.drawOver(target, large));
        commands.lighting(0, 0x000000);
        assertThrows(IllegalArgumentException.class, () -> backend.draw(target, commands));
        assertFalse(backend.isDrawn(texture));
        store.release(target);
        commands.clear();
        assertThrows(IllegalArgumentException.class, () -> backend.draw(target, commands));
        assertFalse(backend.isDrawn(target));
        assertEquals(0, commands.size());
    }
}
