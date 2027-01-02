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
package com.b3dgs.lionengine.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of the shaders, the meshes and the textures drawn into of {@link RecordingBackend} (REQ-SPRITE-020,
 * REQ-SPRITE-021, REQ-SPRITE-022, ADR-0581, ADR-0582, ADR-0583).
 */
final class RecordingMaterialTest
{
    /** Shader of the tests. */
    private static final CustomShader SHADER = new CustomShader()
    {
        @Override
        public CpuShader getCpuShader()
        {
            return ShaderInput::getColor;
        }
    };

    /** Backend of the tests. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Commands of the tests. */
    private final CommandBuffer commands = new CommandBuffer(4, 3, 4);

    /**
     * A shader runs once registered, unless the test makes it refused.
     */
    @Test
    void testShader()
    {
        assertFalse(backend.prepareShader(SHADER));
        backend.registerShader(SHADER);
        assertTrue(backend.prepareShader(SHADER));
        backend.refuseShader(SHADER);
        assertFalse(backend.prepareShader(SHADER));
        assertThrows(IllegalArgumentException.class, () -> backend.registerShader(SHADER));
        assertThrows(IllegalArgumentException.class, () -> backend.refuseShader(null));
    }

    /**
     * The material and the mesh of an entry are recorded as they were at the present.
     */
    @Test
    void testRecorded()
    {
        final Mesh mesh = Mesh.grid(1, 1, 2, 2);
        final Material material = new Material(SHADER);
        material.setDetail(7);
        commands.add(1, 0, 0, 2, 2).mesh(mesh, WrapMode.REPEAT).material(material);
        commands.add(1, 0, 0, 2, 2);
        backend.present(commands);
        mesh.setPosition(0, 9.0, 9.0);
        final RecordedCommand entry = backend.getLastFrame().get(0);

        assertEquals(new RecordedMaterial(SHADER, 7, List.of()), entry.getMaterial());
        assertEquals(0.0F, entry.getMesh().getX(0));
        assertEquals(2, entry.getMesh().getTriangleCount());
        assertEquals(WrapMode.REPEAT, entry.getMeshWrap());
        assertNull(backend.getLastFrame().get(1).getMaterial());
        assertNull(backend.getLastFrame().get(1).getMesh());
    }

    /**
     * The sampling of a texture is the one of its creation, sharp unless told, until its release (ADR-0643,
     * REQ-SPRITE-025).
     */
    @Test
    void testSampling()
    {
        final TextureStore store = backend.getTextureStore();
        final int usual = store.create(1, 1, new int[1]);
        final int smooth = store.create(1, 1, new int[1], TextureSampling.SMOOTH);
        final int sharp = store.createTarget(1, 1, TextureSampling.SHARP);
        final int target = store.createTarget(1, 1, TextureSampling.SMOOTH);

        assertEquals(TextureSampling.SHARP, backend.getSampling(usual));
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(smooth));
        assertEquals(TextureSampling.SHARP, backend.getSampling(sharp));
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(target));
        assertThrows(IllegalArgumentException.class, () -> store.create(1, 1, new int[1], null));
        assertThrows(IllegalArgumentException.class, () -> store.createTarget(1, 1, null));
        store.release(smooth);
        assertThrows(IllegalArgumentException.class, () -> backend.getSampling(smooth));
    }

    /**
     * What is drawn into a texture replaces what it shows, or is added over it, and is not a frame.
     */
    @Test
    void testTarget()
    {
        final int target = backend.getTextureStore().createTarget(4, 3);
        final int plain = backend.getTextureStore().create(4, 3, new int[12]);
        assertFalse(backend.isDrawn(target));
        assertTrue(backend.getDrawing(target).isEmpty());

        commands.add(plain, 0, 0, 1, 1);
        backend.draw(target, commands);
        final RecordedCommand first = backend.getDrawing(target).get(0);
        assertTrue(backend.isDrawn(target));
        backend.drawOver(target, commands);
        assertEquals(2, backend.getDrawing(target).size());
        assertSame(first, backend.getDrawing(target).get(0));
        commands.clear();
        backend.draw(target, commands);
        assertTrue(backend.getDrawing(target).isEmpty());
        assertTrue(backend.isDrawn(target));
        assertEquals(0, backend.getFrameCount());

        assertThrows(IllegalArgumentException.class, () -> backend.draw(plain, commands));
        final CommandBuffer larger = new CommandBuffer(5, 3, 1);
        assertThrows(IllegalArgumentException.class, () -> backend.draw(target, larger));
        backend.getTextureStore().release(target);
        assertFalse(backend.isDrawn(target));
        assertThrows(IllegalArgumentException.class, () -> backend.draw(target, commands));
    }
}
