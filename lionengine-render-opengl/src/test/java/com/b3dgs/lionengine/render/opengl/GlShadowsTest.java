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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the calls that draw the shadows of the OpenGL renderer over the fake binding: the lights without shadow keep
 * their batches, a light that has some is drawn alone after them, their batches, and a lost context (REQ-SPRITE-023,
 * ADR-0603). The pixels are checked by the shadow contract on a desktop context.
 */
final class GlShadowsTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Blend factors that add a light. */
    private static final int[] ADDED =
    {
        GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE
    };

    /** Context. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding. */
    private final FakeGl gl = context.getFakeGl();
    /** Platform. */
    private final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
    /** Backend. */
    private final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
    /** A thin wall, 4 pixels wide. */
    private final Occluder wall = new Occluder();

    /**
     * Attaches the backend and makes the wall.
     */
    @BeforeEach
    void prepare()
    {
        platform.attach(backend);
        wall.addLine(-2.0, 0.0, 2.0, 0.0);
    }

    /**
     * Presents the commands.
     *
     * @return The draws of the frame.
     */
    private List<FakeGl.Draw> present()
    {
        final int before = gl.getDraws().size();
        backend.present(commands);
        return List.copyOf(gl.getDraws().subList(before, gl.getDraws().size()));
    }

    /**
     * Adds three lights in line.
     */
    private void lights()
    {
        commands.light(8.0F, 8.0F, 6.0F, 0xFFFFFF, 1.0F);
        commands.light(24.0F, 8.0F, 6.0F, 0xFFFFFF, 1.0F);
        commands.light(40.0F, 8.0F, 6.0F, 0xFFFFFF, 1.0F);
    }

    /**
     * A stage whose occluders stop none of its lights draws them in one batch by the same program as without occluder,
     * and no shadow program is made.
     */
    @Test
    void testNone()
    {
        commands.lighting(0, 0);
        lights();
        final List<FakeGl.Draw> plain = present();

        commands.occluder(wall, 24.0F, 40.0F);
        final List<FakeGl.Draw> frame = present();

        assertEquals(18, frame.get(0).count());
        assertEquals(plain.get(0).program(), frame.get(0).program());
        assertArrayEquals(ADDED, frame.get(0).factors());
        assertArrayEquals(plain.get(0).vertices(), frame.get(0).vertices());
        assertEquals(plain.size(), frame.size());
    }

    /**
     * The light that a wall stops is drawn alone after its shadow, which fills the alpha inside the pixels of the
     * light, blended by that alpha and setting it back; the lights before and after it are added as usual, inside the
     * viewport.
     */
    @Test
    void testDraws()
    {
        commands.setViewport(new Viewport(2, 4, 60, 40));
        commands.lighting(0, 0);
        lights();
        commands.occluder(wall, 24.0F, 11.0F);

        final List<FakeGl.Draw> draws = present();

        final int[] viewport =
        {
            2, HEIGHT - 44, 60, 40
        };
        // The light in the middle, at (26, 12) on the frame.
        final int[] light =
        {
            20, HEIGHT - 18, 12, 12
        };
        assertEquals(6, draws.get(0).count());
        assertArrayEquals(ADDED, draws.get(0).factors());
        assertArrayEquals(viewport, draws.get(0).scissor());
        final FakeGl.Draw shadow = draws.get(1);
        assertTrue(gl.getFragmentSource(shadow.program()).contains(GlShadowShaders.LIGHT));
        assertEquals(draws.get(0).framebuffer(), shadow.framebuffer());
        assertEquals(0, shadow.count() % 3);
        assertTrue(shadow.blend());
        assertArrayEquals(new int[]
        {
            GlValues.ZERO, GlValues.ONE, GlValues.ONE, GlValues.ONE
        }, shadow.factors());
        assertArrayEquals(light, shadow.scissor());
        final FakeGl.Draw stopped = draws.get(2);
        assertEquals(6, stopped.count());
        assertEquals(draws.get(0).program(), stopped.program());
        assertArrayEquals(new int[]
        {
            GlValues.ONE_MINUS_DST_ALPHA, GlValues.ONE, GlValues.ZERO, GlValues.ZERO
        }, stopped.factors());
        assertArrayEquals(light, stopped.scissor());
        final FakeGl.Draw last = draws.get(3);
        assertEquals(6, last.count());
        assertArrayEquals(ADDED, last.factors());
        assertArrayEquals(viewport, last.scissor());
        assertEquals(GlValues.TRIANGLE_STRIP, draws.get(4).mode());
        assertEquals(6, draws.size());
    }

    /**
     * More shadows than a batch holds are drawn in several calls before their light.
     */
    @Test
    void testBatches()
    {
        commands.lighting(0, 0);
        commands.light(24.0F, 24.0F, 20.0F, 0xFFFFFF, 1.0F);
        for (int i = 0; i < 4 * GlShadows.BATCH_SHADOWS; i++)
        {
            commands.occluder(wall, 24.0F, 26.0F + i * 0.01F);
        }

        int vertices = 0;
        int calls = 0;
        for (final FakeGl.Draw draw : present())
        {
            if (gl.getFragmentSource(draw.program()).contains(GlShadowShaders.LIGHT))
            {
                calls++;
                vertices += draw.count();
            }
        }

        assertTrue(calls > 1, "Calls: " + calls);
        assertTrue(vertices >= 4 * GlShadows.BATCH_SHADOWS * 3, "Vertices: " + vertices);
    }

    /**
     * The program of the shadows is made again in a new context.
     */
    @Test
    void testContextLoss()
    {
        commands.lighting(0, 0);
        commands.light(24.0F, 24.0F, 20.0F, 0xFFFFFF, 1.0F);
        commands.occluder(wall, 24.0F, 30.0F);
        final int program = present().get(0).program();

        assertEquals(program, present().get(0).program());
        context.lose();
        final int restored = present().get(0).program();

        assertNotEquals(program, restored);
        assertTrue(gl.getFragmentSource(restored).contains(GlShadowShaders.LIGHT));
        assertFalse(gl.getFragmentSource(present().get(1).program()).contains(GlShadowShaders.LIGHT));
    }
}
