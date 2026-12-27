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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of a {@link ParticlePainter} and of the values a {@link ParticleEmitter} gives it: called for the particles
 * that are not hidden, the oldest first, at the places of their images, and the refusals.
 */
final class ParticlePainterTest
{
    /** Seed of the random sources. */
    private static final long SEED = 42L;
    /** Capacity of the emitters. */
    private static final int CAPACITY = 64;

    /**
     * Returns a builder of particles thrown around, of every size, speed and life.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder thrown()
    {
        return new ParticleDefinitionBuilder().area(ParticleArea.CIRCLE, 2.0, 1.0)
                                              .speed(new ParticleRange(1.0, 2.0))
                                              .life(new ParticleRange(1.0, 4.0))
                                              .gravity(0.0, -10.0)
                                              .size(new ParticleRange(0.1, 0.5), ParticleRange.of(1.0));
    }

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, CAPACITY);
    /** The commands of the painter. */
    private final CommandBuffer painted = new CommandBuffer(320, 180, CAPACITY);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test.
     */
    ParticlePainterTest()
    {
        super();
    }

    /**
     * Creates an emitter of white squares at the origin.
     *
     * @param definition The definition.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition)
    {
        return new ParticleEmitter(definition, CAPACITY, new RandomSource(SEED), backend);
    }

    /**
     * The painter gets the particles the emitter draws itself, in their order, at the same places, but none hidden.
     *
     * @param factor The interpolation of the frame.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 0.25, 1.0
    })
    void testPlaces(double factor)
    {
        try (ParticleEmitter emitter = create(thrown().build()))
        {
            emitter.setFloor((x, fromY, toY) -> x < 0.0 && fromY >= -1.0 && toY <= -1.0 ? -1.0
                                                                                       : ParticleEmitter.NO_GROUND);
            emitter.setFloorGap(new ParticleRange(0.5, 50.0));
            emitter.burst(CAPACITY);
            for (int i = 0; i < 40; i++)
            {
                emitter.update(1.0 / 60.0);
            }
            emitter.render(commands, 16.0, 160.0, 90.0, factor);
            emitter.render(painted, 16.0, 160.0, 90.0, factor, (buffer, source, index, x, y) ->
            {
                assertSame(emitter, source);
                assertTrue(source.getParticleWay(index) >= 0.0);
                buffer.add(1, index, 0, 1, 1).position((float) x, (float) y);
            });

            assertEquals(commands.size(), painted.size());
            assertTrue(commands.size() > CAPACITY / 4 && commands.size() < CAPACITY, () -> "Shown " + commands.size());
            int previous = -1;
            for (int i = 0; i < commands.size(); i++)
            {
                commands.readEntry(i, command);
                final float x = command.getX();
                final float y = command.getY();
                painted.readEntry(i, command);
                assertEquals(x, command.getX());
                assertEquals(y, command.getY());
                assertTrue(command.getSourceX() > previous);
                previous = command.getSourceX();
            }
        }
    }

    /**
     * The painter draws alone: neither a clear tint nor an opacity of nothing takes a particle from it.
     */
    @Test
    void testTintAndOpacity()
    {
        try (ParticleEmitter emitter = create(thrown().opacity(0.0, 0.0).build()))
        {
            emitter.setTint(0);
            emitter.burst(3);
            emitter.render(painted, 1.0, 0.0, 0.0, 1.0, (buffer, source, index, x, y) -> buffer.add(1, 0, 0, 1, 1));
            assertEquals(3, painted.size());
        }
    }

    /**
     * The values of a particle are those of its birth and of the last update, at its index.
     */
    @Test
    void testValues()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0))
                                                                             .life(ParticleRange.of(4.0))
                                                                             .gravity(1.0, -10.0)
                                                                             .size(ParticleRange.of(0.25),
                                                                                   ParticleRange.of(8.0))
                                                                             .build();
        try (ParticleEmitter emitter = create(definition))
        {
            emitter.burst(1);
            emitter.update(1.0);
            emitter.burst(1);
            emitter.update(1.0);
            assertEquals(2.0, emitter.getParticleVelocityX(0), 1.0E-9);
            assertEquals(-20.0, emitter.getParticleVelocityY(0), 1.0E-9);
            assertEquals(1.0, emitter.getParticleVelocityX(1), 1.0E-9);
            assertEquals(-10.0, emitter.getParticleVelocityY(1), 1.0E-9);
            assertEquals(0.25, emitter.getParticleSize(0));
            assertEquals(0.5, emitter.getParticleShare(0));
            assertEquals(0.25, emitter.getParticleShare(1));
            assertEquals(Double.POSITIVE_INFINITY, emitter.getParticleWay(0));
        }
    }

    /**
     * An index of no particle is refused by every value.
     *
     * @param index The index.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testIndexRefused(int index)
    {
        try (ParticleEmitter emitter = create(thrown().build()))
        {
            emitter.burst(1);
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getParticleVelocityX(index));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getParticleVelocityY(index));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getParticleSize(index));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getParticleShare(index));
            assertThrows(IndexOutOfBoundsException.class, () -> emitter.getParticleWay(index));
        }
    }

    /**
     * An emitter that a painter always draws asks its store for no texture; the first render without a painter makes
     * the one of the white pixel, once, and the close releases it.
     */
    @Test
    void testTextureOnDemand()
    {
        try (ParticleEmitter emitter = create(thrown().build()))
        {
            emitter.burst(3);
            emitter.update(0.1);
            emitter.render(painted, 1.0, 0.0, 0.0, 1.0, (buffer, source, index, x, y) -> buffer.add(1, 0, 0, 1, 1));
            assertFalse(backend.isAlive(1));
        }
        final int first = backend.create(1, 1, new int[1]);
        assertEquals(1, first);

        try (ParticleEmitter emitter = create(thrown().build()))
        {
            emitter.burst(3);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            commands.readEntry(commands.size() - 1, command);
            assertEquals(first + 1, command.getTexture());
            assertTrue(backend.isAlive(first + 1));
            assertFalse(backend.isAlive(first + 2));
        }
        assertTrue(backend.isAlive(first));
        assertFalse(backend.isAlive(first + 1));
    }

    /**
     * No painter, a frame that is not valid and a closed emitter are refused.
     */
    @Test
    void testRefused()
    {
        final ParticleEmitter emitter = create(thrown().build());
        final ParticlePainter painter = (buffer, source, index, x, y) -> buffer.add(1, 0, 0, 1, 1);
        assertThrows(IllegalArgumentException.class, () -> emitter.render(painted, 1.0, 0.0, 0.0, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> emitter.render(null, 1.0, 0.0, 0.0, 1.0, painter));
        assertThrows(IllegalArgumentException.class, () -> emitter.render(painted, 0.0, 0.0, 0.0, 1.0, painter));
        assertThrows(IllegalArgumentException.class, () -> emitter.render(painted, 1.0, Double.NaN, 0.0, 1.0, painter));
        assertThrows(IllegalArgumentException.class, () -> emitter.render(painted, 1.0, 0.0, 0.0, 2.0, painter));
        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.render(painted, 1.0, 0.0, 0.0, 1.0, painter));
    }
}
