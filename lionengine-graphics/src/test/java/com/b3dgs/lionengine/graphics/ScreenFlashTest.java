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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ScreenFlash}: the opacity over time per curve, the hold at the end, the tint,
 * the entry drawn, the refused arguments, the release of the texture and no allocation (REQ-SPRITE-013, ADR-0142).
 */
final class ScreenFlashTest
{
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Handle of the texture of the flash: the first one of the backend. */
    private static final int TEXTURE = 1;
    /** Red. */
    private static final int RED = 0xFF0000;
    /** The backend. */
    private RecordingBackend backend;
    /** The commands. */
    private CommandBuffer commands;
    /** The flash. */
    private ScreenFlash flash;

    /**
     * Creates the test.
     */
    ScreenFlashTest()
    {
        super();
    }

    /**
     * Creates a flash over a recording backend.
     */
    @BeforeEach
    void prepare()
    {
        backend = new RecordingBackend();
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        flash = new ScreenFlash(backend);
    }

    /**
     * Closes the flash.
     */
    @AfterEach
    void close()
    {
        flash.close();
    }

    /**
     * The texture is one opaque white pixel, and nothing is drawn without an effect.
     */
    @Test
    void testTexture()
    {
        assertEquals(1, backend.getTextureWidth(TEXTURE));
        assertEquals(1, backend.getTextureHeight(TEXTURE));
        assertArrayEquals(new int[]
        {
            0xFFFFFFFF
        }, backend.getPixels(TEXTURE));
        assertFalse(flash.isActive());
        assertEquals(0.0, flash.getOpacity());

        flash.render(commands, WIDTH, HEIGHT, 5);

        assertEquals(0, commands.size());
    }

    /**
     * A flash goes from its peak to nothing along a linear curve, and is drawn over the frame, in its color.
     */
    @Test
    void testFlash()
    {
        flash.start(RED, 1.0, 0.8, 0.0, Easing.LINEAR);
        assertTrue(flash.isActive());
        assertEquals(0.8, flash.getOpacity());

        flash.update(0.25);
        flash.render(commands, WIDTH, HEIGHT, 11);

        assertEquals(0.6, flash.getOpacity(), 1e-12);
        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(TEXTURE, command.getTexture());
        assertEquals((float) WIDTH, command.getScaleX());
        assertEquals((float) HEIGHT, command.getScaleY());
        assertEquals(0xFFFF0000, command.getTint());
        assertEquals(0.6F, command.getAlpha(), 1e-6F);
        assertEquals(11, command.getLayer());
        assertEquals(0.0F, command.getX());
        assertEquals(0.0F, command.getY());
    }

    /**
     * The alpha byte of the color is ignored.
     */
    @Test
    void testAlphaIgnored()
    {
        flash.start(0x80123456, 1.0, 1.0, 1.0, Easing.LINEAR);
        flash.render(commands, WIDTH, HEIGHT, 0);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFF123456, command.getTint());
    }

    /**
     * The curves ease the change: slow then fast, fast then slow.
     */
    @Test
    void testCurves()
    {
        flash.start(RED, 1.0, 0.8, 0.0, Easing.QUAD_IN);
        flash.update(0.5);
        assertEquals(0.6, flash.getOpacity(), 1e-12);

        flash.start(RED, 1.0, 0.8, 0.0, Easing.QUAD_OUT);
        flash.update(0.5);
        assertEquals(0.2, flash.getOpacity(), 1e-12);

    }

    /**
     * The short forms change at a constant speed: a flash from its peak to nothing, a fade between two opacities.
     */
    @Test
    void testShortForms()
    {
        flash.flash(RED, 1.0, 0.8);
        assertEquals(0.8, flash.getOpacity());
        flash.update(0.25);
        assertEquals(0.6, flash.getOpacity(), 1e-12);
        flash.update(1.0);
        assertEquals(0.0, flash.getOpacity());

        flash.fade(0, 0.5, 0.2, 1.0);
        assertEquals(0.2, flash.getOpacity());
        flash.update(0.25);
        assertEquals(0.6, flash.getOpacity(), 1e-12);
        flash.update(0.25);
        assertEquals(1.0, flash.getOpacity());
        assertFalse(flash.isActive());
        assertThrows(IllegalArgumentException.class, () -> flash.flash(RED, 0.0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> flash.flash(RED, 1.0, 1.5));
        assertThrows(IllegalArgumentException.class, () -> flash.fade(RED, 1.0, 0.0, -1.0));
    }

    /**
     * A curve that leaves the range of the opacities or goes back is refused.
     *
     * @param curve The curve.
     */
    @ParameterizedTest
    @EnumSource(names = {"BACK_OUT", "BOUNCE_OUT"})
    void testNotMonotone(Easing curve)
    {
        assertThrows(IllegalArgumentException.class, () -> flash.start(RED, 1.0, 0.5, 0.0, curve));
        assertFalse(flash.isActive());
    }

    /**
     * A flash ends at its end opacity, nothing is drawn at zero, and a fade out keeps its end value.
     */
    @Test
    void testEnd()
    {
        flash.start(RED, 0.5, 0.8, 0.0, Easing.LINEAR);
        flash.update(0.4);
        assertTrue(flash.isActive());
        flash.update(0.5);

        assertFalse(flash.isActive());
        assertEquals(0.0, flash.getOpacity());
        flash.render(commands, WIDTH, HEIGHT, 0);
        assertEquals(0, commands.size());

        flash.start(0, 0.5, 0.0, 1.0, Easing.LINEAR);
        flash.update(10.0);
        flash.update(1.0);
        flash.render(commands, WIDTH, HEIGHT, 0);

        assertFalse(flash.isActive());
        assertEquals(1.0, flash.getOpacity());
        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(1.0F, command.getAlpha());
        assertEquals(0xFF000000, command.getTint());
    }

    /**
     * A time of zero changes nothing; clearing removes the effect.
     */
    @Test
    void testUpdateAndClear()
    {
        flash.start(RED, 1.0, 0.5, 0.0, Easing.LINEAR);
        flash.update(0.0);
        assertEquals(0.5, flash.getOpacity());
        assertTrue(flash.isActive());

        flash.clear();

        assertEquals(0.0, flash.getOpacity());
        assertFalse(flash.isActive());
        flash.update(1.0);
        assertEquals(0.0, flash.getOpacity());
    }

    /**
     * The arguments are refused and nothing is changed.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new ScreenFlash(null));
        assertThrows(IllegalArgumentException.class, () -> flash.start(RED, 0.0, 0.5, 0.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class,
                     () -> flash.start(RED, Double.NaN, 0.5, 0.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> flash.start(RED, 1.0, -0.1, 0.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> flash.start(RED, 1.0, 0.5, 1.1, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class,
                     () -> flash.start(RED, 1.0, Double.NaN, 0.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> flash.start(RED, 1.0, 0.5, 0.0, null));
        assertFalse(flash.isActive());
        assertThrows(IllegalArgumentException.class, () -> flash.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> flash.update(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> flash.render(null, WIDTH, HEIGHT, 0));
        assertThrows(IllegalArgumentException.class, () -> flash.render(commands, 0, HEIGHT, 0));
        assertThrows(IllegalArgumentException.class, () -> flash.render(commands, WIDTH, 0, 0));
    }

    /**
     * Closing releases the texture once and forbids any later use.
     */
    @Test
    void testClose()
    {
        assertTrue(backend.isAlive(TEXTURE));

        flash.close();
        flash.close();

        assertFalse(backend.isAlive(TEXTURE));
        assertThrows(IllegalStateException.class, () -> flash.start(RED, 1.0, 0.5, 0.0, Easing.LINEAR));
        assertThrows(IllegalStateException.class, () -> flash.update(0.1));
        assertThrows(IllegalStateException.class, () -> flash.clear());
        assertThrows(IllegalStateException.class, () -> flash.render(commands, WIDTH, HEIGHT, 0));
    }

    /**
     * Starting, advancing and drawing allocate nothing in steady state.
     */
    @Test
    void testNoAllocation()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                flash.start(RED, 0.5, 0.8, 0.0, Easing.QUAD_OUT);
                flash.update(0.016);
                flash.render(commands, WIDTH, HEIGHT, 3);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
