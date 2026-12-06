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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderBackendContract;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Binding of the {@link RenderBackendContract} suite on the OpenGL renderer, over a fake binding (REQ-SPRITE-010,
 * REQ-SPRITE-014, REQ-SPRITE-015, REQ-FE-004, ADR-0064, ADR-0196, ADR-0197, ADR-0199): a GPU backend, which needs the
 * fragment shader of a custom filter. The fake draws no pixel, so the suite checks the rules of the capture and skips
 * the checks of the pixels; this class checks the blend function of each mode instead, and the binding of the suite on
 * desktop OpenGL ({@code platform-lwjgl}) and the parity tests compare the pixels.
 */
final class GlRenderBackendContractTest extends RenderBackendContract
{
    /** Blend factors of {@link BlendMode#NORMAL}: the source premultiplied, over the frame. */
    private static final int[] NORMAL =
    {
        GlValues.ONE, GlValues.ONE_MINUS_SRC_ALPHA, GlValues.ONE, GlValues.ONE_MINUS_SRC_ALPHA
    };
    /** Blend factors of {@link BlendMode#ADDITIVE}: the source added, the frame alpha kept. */
    private static final int[] ADDITIVE =
    {
        GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE
    };
    /** Blend factors of {@link BlendMode#MULTIPLY}: the frame times the source blended toward white, its alpha kept. */
    private static final int[] MULTIPLY =
    {
        GlValues.DST_COLOR, GlValues.ONE_MINUS_SRC_ALPHA, GlValues.ZERO, GlValues.ONE
    };

    @Override
    protected RenderBackend createBackend()
    {
        return new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, new FakeGlContext()), GlFixtures.resources());
    }

    @Override
    protected boolean isGpu()
    {
        return true;
    }

    /**
     * The fake binding draws no pixel: a capture reads zero bytes, made opaque.
     */
    @Override
    protected boolean isDrawn()
    {
        return false;
    }

    /**
     * Each blend mode draws with its blend function; entries of one texture and one viewport are drawn in one batch per
     * run of the same mode, a change of mode breaking the batch once, and each frame starts with the function of
     * {@link BlendMode#NORMAL} (ADR-0196).
     */
    @Test
    void testBlendFunctions()
    {
        final FakeGlContext context = new FakeGlContext();
        final GlRenderBackend backend = new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, context),
                                                            GlFixtures.resources());
        final int texture = backend.getTextureStore().create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        commands.add(texture, 0, 0, 1, 1);
        commands.add(texture, 0, 0, 1, 1).blend(BlendMode.NORMAL);
        commands.add(texture, 0, 0, 1, 1).blend(BlendMode.ADDITIVE);
        commands.add(texture, 0, 0, 1, 1).blend(BlendMode.ADDITIVE);
        commands.add(texture, 0, 0, 1, 1).blend(BlendMode.MULTIPLY);
        commands.add(texture, 0, 0, 1, 1).layer(-1).blend(BlendMode.MULTIPLY);

        backend.present(commands);

        final List<FakeGl.Draw> sprites = sprites(context.getFakeGl());
        assertEquals(4, sprites.size());
        assertDraw(sprites.get(0), MULTIPLY, 1);
        assertDraw(sprites.get(1), NORMAL, 2);
        assertDraw(sprites.get(2), ADDITIVE, 2);
        assertDraw(sprites.get(3), MULTIPLY, 1);

        context.getFakeGl().getDraws().clear();
        commands.clear();
        commands.add(texture, 0, 0, 1, 1);
        backend.present(commands);

        final List<FakeGl.Draw> next = sprites(context.getFakeGl());
        assertEquals(1, next.size());
        assertDraw(next.get(0), NORMAL, 1);
    }

    /**
     * The entries of drawn primitives share the texture of their {@link Shapes}: lines, rectangles and circles of one
     * blend mode and one viewport are drawn in one batch, a change of mode or an entry of another texture breaking it
     * (ADR-0197).
     */
    @Test
    void testShapesBatch()
    {
        final FakeGlContext context = new FakeGlContext();
        final GlRenderBackend backend = new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, context),
                                                            GlFixtures.resources());
        final int sprite = backend.getTextureStore().create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        try (Shapes shapes = new Shapes(backend.getTextureStore()))
        {
            shapes.color(0xFF00FF00);
            shapes.fillRectangle(commands, 1.0F, 1.0F, 10.0F, 10.0F);
            shapes.rectangle(commands, 20.0F, 1.0F, 10.0F, 10.0F);
            shapes.line(commands, 0.0F, 0.0F, 30.0F, 20.0F);
            shapes.fillCircle(commands, 50.0F, 50.0F, 5.0F);
            final int first = commands.size();
            commands.add(sprite, 0, 0, 1, 1);
            shapes.line(commands, 0.0F, 30.0F, 30.0F, 30.0F);
            shapes.blend(BlendMode.ADDITIVE).line(commands, 0.0F, 40.0F, 30.0F, 50.0F);

            backend.present(commands);

            final List<FakeGl.Draw> draws = sprites(context.getFakeGl());
            assertEquals(4, draws.size());
            assertDraw(draws.get(0), NORMAL, first);
            assertDraw(draws.get(1), NORMAL, 1);
            assertDraw(draws.get(2), NORMAL, 1);
            assertDraw(draws.get(3), ADDITIVE, 1);
        }
    }

    /**
     * Returns the draws of the sprite pass: indexed triangles.
     *
     * @param gl The binding.
     * @return The draws of the sprite pass, in order.
     */
    private static List<FakeGl.Draw> sprites(FakeGl gl)
    {
        return gl.getDraws().stream().filter(draw -> draw.mode() == GlValues.TRIANGLES).toList();
    }

    /**
     * Checks a draw of the sprite pass.
     *
     * @param draw The draw.
     * @param factors The blend factors expected.
     * @param quads The number of quads expected.
     */
    private static void assertDraw(FakeGl.Draw draw, int[] factors, int quads)
    {
        assertArrayEquals(factors, draw.factors());
        assertEquals(6 * quads, draw.count());
    }
}
