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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link GlowExample} on the recording backend of {@code test-support} (REQ-DOC-001, REQ-SPRITE-014, ADR-0196).
 */
final class GlowExampleTest
{
    /**
     * The glow is white, nearly opaque at its center, fades toward its edge and is transparent in its corners.
     */
    @Test
    void testCreateGlow()
    {
        final int[] glow = GlowExample.createGlow();
        final int side = GlowExample.GLOW_SIDE;
        final int center = side / 2;

        assertEquals(side * side, glow.length);
        assertEquals(0xFFFFFF, glow[center * side + center] & 0xFFFFFF);
        assertTrue(glow[center * side + center] >>> 24 > 0xE0);
        assertTrue(glow[center * side + center + side / 4] >>> 24 < glow[center * side + center] >>> 24);
        assertTrue(glow[center * side + center + side / 4] >>> 24 > 0);
        assertEquals(0, glow[0] >>> 24);
        assertEquals(0, glow[side * side - 1] >>> 24);
        assertEquals(0, glow[center * side] >>> 24);
    }

    /**
     * The background is drawn first with the normal mode, then the glow is added over it, centered on the point, with
     * its tint; both textures are released.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        GlowExample.run(backend, 80.0F, 60.0F);
        final List<RecordedCommand> frame = backend.getLastFrame();

        assertEquals(2, frame.size());
        final RecordedCommand background = frame.get(0);
        assertEquals(BlendMode.NORMAL, background.getBlend());
        assertEquals(0, background.getLayer());
        assertEquals(GlowExample.WIDTH, background.getScaleX());
        assertEquals(GlowExample.HEIGHT, background.getScaleY());

        final RecordedCommand glow = frame.get(1);
        assertEquals(BlendMode.ADDITIVE, glow.getBlend());
        assertEquals(GlowExample.GLOW_LAYER, glow.getLayer());
        assertEquals(GlowExample.GLOW_TINT, glow.getTint());
        assertEquals(80.0F, glow.getX());
        assertEquals(60.0F, glow.getY());
        assertEquals(GlowExample.GLOW_SIDE / 2.0F, glow.getPivotX());
        assertEquals(GlowExample.GLOW_SIDE / 2.0F, glow.getPivotY());
        assertEquals(GlowExample.GLOW_SIDE, glow.getSourceWidth());

        assertFalse(backend.isAlive(background.getTexture()));
        assertFalse(backend.isAlive(glow.getTexture()));
    }
}
