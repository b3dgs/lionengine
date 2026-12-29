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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the material of a {@link Sprite}: each entry has the values the material has when the sprite is drawn, and
 * a sprite without material draws a plain entry (REQ-SPRITE-020, ADR-0581).
 */
final class SpriteMaterialTest
{
    /** Name of the parameter. */
    private static final String AMOUNT = "amount";
    /** Shader of the tests. */
    private static final CustomShader SHADER = new CustomShader()
    {
        @Override
        public CpuShader getCpuShader()
        {
            return ShaderInput::getColor;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return List.of(new FilterParameter(AMOUNT, 0.0F, 0.0F, 1.0F));
        }
    };

    /**
     * The sprite gives its material to each entry until it is taken back.
     */
    @Test
    void testMaterial()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(new MemoryProvider()), backend);
        final CommandBuffer commands = new CommandBuffer(16, 16, 4);
        final Sprite sprite = new Sprite(cache.add(new ResourceKey("material"), "picture", new PixelBuffer(2, 2)));
        final Material material = new Material(SHADER);

        assertNull(sprite.getMaterial());
        sprite.setMaterial(null);
        sprite.setMaterial(material);
        assertSame(material, sprite.getMaterial());
        sprite.render(commands);
        material.setValue(AMOUNT, 0.75F);
        sprite.render(commands);
        sprite.setMaterial(null);
        assertNull(sprite.getMaterial());
        sprite.render(commands);
        backend.present(commands);

        assertEquals(List.of(Float.valueOf(0.0F)), backend.getLastFrame().get(0).getMaterial().values());
        assertEquals(List.of(Float.valueOf(0.75F)), backend.getLastFrame().get(1).getMaterial().values());
        assertNull(backend.getLastFrame().get(2).getMaterial());
    }
}
