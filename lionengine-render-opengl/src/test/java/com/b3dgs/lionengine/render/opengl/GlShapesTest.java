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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the shaders, the meshes and the textures drawn into of the OpenGL renderer, by the calls it makes: a shader
 * the driver refuses, the entries drawn in one call, and the loss of the context (REQ-SPRITE-020, REQ-SPRITE-021,
 * REQ-SPRITE-022, ADR-0581, ADR-0582, ADR-0583, ADR-0618).
 */
final class GlShapesTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Name of the parameter. */
    private static final String AMOUNT = "amount";
    /** File of the shader with a parameter. */
    private static final ResourceKey FADE = new ResourceKey("shaders/fade.frag");
    /** File of the shader without parameter. */
    private static final ResourceKey SAME = new ResourceKey("shaders/same.frag");
    /** Text of both. */
    private static final String TEXT = "vec4 shade(vec2 pixel, vec4 color) { return color; }";

    /** Context. */
    private final FakeGlContext context = new FakeGlContext();
    /** Calls recorded. */
    private final FakeGl gl = context.getFakeGl();
    /** Backend. */
    private final GlRenderBackend backend = new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, context),
                                                                resources());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    /** Texture. */
    private final int texture = backend.getTextureStore().create(2, 2, new int[4]);

    /**
     * Returns the resources holding the files.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FADE, TEXT.getBytes(StandardCharsets.UTF_8));
        provider.put(SAME, TEXT.getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Creates a shader and registers it.
     *
     * @param file The file, {@code null} for a shader of the CPU only.
     * @param parameters The parameters.
     * @return The shader.
     */
    private CustomShader register(ResourceKey file, FilterParameter... parameters)
    {
        final CustomShader shader = new CustomShader()
        {
            @Override
            public ResourceKey getFragmentShader()
            {
                return file;
            }

            @Override
            public CpuShader getCpuShader()
            {
                return ShaderInput::getColor;
            }

            @Override
            public List<FilterParameter> getParameters()
            {
                return List.of(parameters);
            }
        };
        backend.registerShader(shader);
        return shader;
    }

    /**
     * Adds an entry.
     *
     * @return The buffer.
     */
    private CommandBuffer add()
    {
        return commands.add(texture, 0, 0, 2, 2);
    }

    /**
     * Counts the draws of a present, without the one of the output.
     *
     * @return The draws made in the logical frame.
     */
    private long present()
    {
        gl.clearDraws();
        backend.present(commands);
        return gl.getDraws().stream().filter(draw -> draw.framebuffer() != 0).count();
    }

    /**
     * The entries of a shader without parameter are drawn at once, those of one with parameters each with its values,
     * and the sprites between them in their order.
     */
    @Test
    void testBatches()
    {
        final Material same = new Material(register(SAME));
        final Material fade = new Material(register(FADE, new FilterParameter(AMOUNT, 0.0F, 0.0F, 1.0F)));
        add().material(same);
        add().material(same);
        add().mesh(Mesh.grid(2, 2, 2, 2), WrapMode.CLAMP).material(same);
        assertEquals(1, present());
        assertEquals(3 * (2 + 2 + 8), gl.getDraws().get(0).count());

        commands.clear();
        add().material(fade);
        fade.setValue(AMOUNT, 0.75F);
        add().material(fade);
        assertEquals(2, present());
        final int program = gl.getDraws().get(1).program();
        assertEquals(0.0F, gl.getUniform(0, program, AMOUNT)[0]);
        assertEquals(0.75F, gl.getUniform(1, program, AMOUNT)[0]);

        commands.clear();
        add();
        add().material(same);
        add();
        assertEquals(3, present());
        final int plain = gl.getDraws().get(0).program();
        assertEquals(plain, gl.getDraws().get(2).program());
        assertNotEquals(plain, gl.getDraws().get(1).program());
    }

    /**
     * The entries of a shader with a raster are drawn by a program of their own, with the index map and the line
     * palette on the units of the raster program; those with the same raster are drawn at once, and a raster that does
     * not apply breaks no batch.
     */
    @Test
    void testRaster()
    {
        final TextureStore store = backend.getTextureStore();
        final int map = store.createIndexMap(0, 0, 2, 2, 3, new byte[4]);
        final int palette = store.createLinePalette(3, HEIGHT, new int[3 * HEIGHT]);
        final int other = store.createLinePalette(3, HEIGHT, new int[3 * HEIGHT]);
        final int absent = store.createLinePalette(2, HEIGHT, new int[2 * HEIGHT]);
        final Material same = new Material(register(SAME));
        add().raster(map, palette).material(same);
        add().raster(map, palette).material(same);
        add().raster(map, other).material(same);
        add().material(same);
        add().raster(map, absent).material(same);
        add().raster(map, other).mesh(Mesh.grid(1, 1, 2, 2), WrapMode.CLAMP);

        assertEquals(4, present());

        final List<FakeGl.Draw> draws = gl.getDraws();
        final int program = draws.get(0).program();
        assertEquals(12, draws.get(0).count());
        assertEquals(program, draws.get(1).program());
        assertNotEquals(program, draws.get(2).program());
        assertEquals(12, draws.get(2).count());
        assertEquals(draws.get(0).texture1(), draws.get(1).texture1());
        assertNotEquals(draws.get(0).texture2(), draws.get(1).texture2());
        assertEquals(draws.get(1).texture2(), draws.get(3).texture2());
        assertEquals(1.0F, gl.getUniform(program, GlShaders.INDEX_MAP)[0]);
        assertEquals(2.0F, gl.getUniform(program, GlShaders.PALETTE)[0]);
        assertEquals(3.0F, gl.getUniform(program, GlShapeShaders.DETAIL)[0]);
        assertEquals(HEIGHT, gl.getUniform(program, GlShaders.LINE)[0]);
        assertTrue(gl.getFragmentSource(program).startsWith(GlShaders.rasterFragmentHeader(GlShaders.ES_100)));
        assertFalse(gl.getFragmentSource(draws.get(2).program()).contains(GlShaders.INDEX_MAP));
    }

    /**
     * An entry whose shader is refused keeps its raster, on a mesh and on its rectangle; the error is told once.
     */
    @Test
    void testRefusedShaderRaster()
    {
        final TextureStore store = backend.getTextureStore();
        final int map = store.createIndexMap(0, 0, 2, 2, 3, new byte[4]);
        final int palette = store.createLinePalette(3, HEIGHT, new int[3 * HEIGHT]);
        add();
        present();
        final CustomShader shader = register(SAME);
        gl.setCompileError("bad shader");
        assertFalse(backend.prepareShader(shader));
        gl.setCompileError(null);
        commands.clear();
        add().raster(map, palette).material(new Material(shader));
        add().raster(map, palette).material(new Material(shader)).mesh(Mesh.grid(1, 1, 2, 2), WrapMode.CLAMP);

        assertEquals(2, present());

        for (int i = 0; i < 2; i++)
        {
            assertTrue(gl.getFragmentSource(gl.getDraws().get(i).program()).contains(GlShaders.INDEX_MAP));
        }
        assertEquals(1, context.getMessages().stream().filter(message -> message.contains("Shader")).count());
    }

    /**
     * A mesh of more triangles than a batch holds is drawn in several calls, none of its triangles lost.
     */
    @Test
    void testLargeMesh()
    {
        add().mesh(Mesh.grid(30, 20, 60, 40), WrapMode.REPEAT);

        assertEquals(3, present());
        assertEquals(1200 * Mesh.CORNERS,
                     gl.getDraws().stream().filter(draw -> draw.framebuffer() != 0).mapToInt(FakeGl.Draw::count).sum());
    }

    /**
     * An entry whose shader the driver refuses is drawn plain, the error being logged once per context; a shader of
     * the CPU only and one that is not registered are not run either.
     */
    @Test
    void testRefusedShader()
    {
        final CustomShader shader = register(SAME);
        add().material(new Material(shader));
        present();
        final int running = gl.getDraws().get(0).program();
        context.lose();
        backend.prepareShader(register(FADE));
        gl.setCompileError("bad shader");
        assertFalse(backend.prepareShader(shader));
        gl.setCompileError(null);
        assertEquals(1, present());
        assertEquals(1, present());
        assertNotEquals(0, running);
        assertEquals(List.of("WARNING: Shader " + SAME + " refused: Vertex shader not compiled: bad shader"),
                     context.getMessages().stream().filter(message -> message.contains("Shader")).toList());

        final CustomShader cpu = register(null);
        assertFalse(backend.prepareShader(cpu));
        final ResourceKey absent = new ResourceKey("shaders/absent.frag");
        assertThrows(ResourceException.class, () -> register(absent));
        context.lose();
        assertTrue(backend.prepareShader(shader));
    }

    /**
     * A shader is known before the context exists, and prepared with it.
     */
    @Test
    void testWithoutContext()
    {
        context.setCurrent(false);
        final CustomShader shader = register(SAME);
        assertTrue(backend.prepareShader(shader));
        assertFalse(backend.prepareShader(new CustomShader()
        {
            // Not registered.
        }));
        final int target = backend.getTextureStore().createTarget(8, 4);
        final CommandBuffer drawing = new CommandBuffer(8, 4, 1);
        backend.draw(target, drawing);
        assertFalse(backend.isDrawn(target));

        context.setCurrent(true);
        assertTrue(backend.prepareShader(shader));
        backend.draw(target, drawing);
        assertTrue(backend.isDrawn(target));
    }

    /**
     * A texture drawn into has its picture until the context is lost, and one the context cannot draw into is told.
     */
    @Test
    void testTarget()
    {
        final int target = backend.getTextureStore().createTarget(8, 4);
        final CommandBuffer drawing = new CommandBuffer(8, 4, 1);
        drawing.add(texture, 0, 0, 2, 2);
        assertFalse(backend.isDrawn(target));
        assertFalse(backend.isDrawn(texture));
        backend.draw(target, drawing);
        assertTrue(backend.isDrawn(target));
        assertEquals(2, gl.getDraws().size());
        gl.clearDraws();
        backend.drawOver(target, drawing);
        assertEquals(3, gl.getDraws().size());

        commands.add(target, 0, 0, 8, 4);
        assertEquals(1, present());
        context.lose();
        assertFalse(backend.isDrawn(target));
        backend.draw(target, drawing);
        assertTrue(backend.isDrawn(target));

        assertThrows(IllegalArgumentException.class, () -> backend.draw(texture, drawing));
        for (int side = 1; side < 6; side++)
        {
            final int other = backend.getTextureStore().createTarget(side, side);
            backend.draw(other, new CommandBuffer(side, side, 1));
            assertTrue(backend.isDrawn(other));
        }
        context.lose();
        gl.setFramebufferStatus(1);
        assertThrows(IllegalStateException.class, () -> backend.draw(target, drawing));
        backend.getTextureStore().release(target);
        assertFalse(backend.isDrawn(target));
    }
}
