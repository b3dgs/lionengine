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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the tint of a {@link ParticleEmitter}: none by default, multiplied with the color and the opacity of the
 * particles alive, whatever the blend mode (REQ-PART-005, ADR-0508).
 */
final class ParticleTintTest
{
    /** Tolerance of the values written as {@code float}. */
    private static final float FLOAT_EPSILON = 1.0E-4F;

    /**
     * Returns the definition of particles that turn from orange to blue and lose half of their opacity.
     *
     * @param blend The blend mode.
     * @return The definition.
     */
    private static ParticleDefinition definition(BlendMode blend)
    {
        return new ParticleDefinitionBuilder().color(0xFF8000, 0x0000FF).opacity(1.0, 0.5).blend(blend).build();
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 8);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test.
     */
    ParticleTintTest()
    {
        super();
    }

    /**
     * Draws the only particle of an emitter and reads its entry.
     *
     * @param emitter The emitter.
     */
    private void draw(ParticleEmitter emitter)
    {
        commands.clear();
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);
    }

    /**
     * The tint multiplies the color of the living particles at the next drawing, whatever the blend mode; its alpha is
     * the one of the entry, beside the opacity of the particle, as for a sprite.
     *
     * @param blend The blend mode.
     */
    @ParameterizedTest
    @EnumSource(BlendMode.class)
    void testMultiplied(BlendMode blend)
    {
        try (ParticleEmitter emitter = new ParticleEmitter(definition(blend), 1, new RandomSource(1L), backend))
        {
            assertEquals(CommandBuffer.NO_TINT, emitter.getTint());
            emitter.burst(1);
            draw(emitter);
            assertEquals(0xFFFF8000, command.getTint());

            emitter.setTint(0x80804020);
            assertEquals(0x80804020, emitter.getTint());
            draw(emitter);
            assertEquals(0x80802000, command.getTint());
            assertEquals(1.0F, command.getAlpha(), FLOAT_EPSILON);
            assertEquals(blend, command.getBlend());

            emitter.update(0.5);
            draw(emitter);
            assertEquals(0x80401010, command.getTint());
            assertEquals(0.75F, command.getAlpha(), FLOAT_EPSILON);

            emitter.setTint(CommandBuffer.NO_TINT);
            draw(emitter);
            assertEquals(0xFF804080, command.getTint());
        }
    }

    /**
     * A tint without opacity draws nothing.
     */
    @Test
    void testTransparent()
    {
        final ParticleDefinition definition = definition(BlendMode.NORMAL);
        try (ParticleEmitter emitter = new ParticleEmitter(definition, 1, new RandomSource(1L), backend))
        {
            emitter.burst(1);
            emitter.setTint(0x00FFFFFF);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);

            assertEquals(0, commands.size());
            assertEquals(1, emitter.getCount());
        }
    }
}
