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
package com.b3dgs.lionengine.graphics.effect;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParticleEffect}: the parts thrown at their time and place, the plays that share the pools, those
 * moved, stopped, ended and refused, the layers, the close, the refusals and no allocation (REQ-PART-015).
 */
final class ParticleEffectTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 64);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Returns a definition of particles at rest that live ten seconds.
     */
    private static ParticleDefinition still(double rate)
    {
        return new ParticleDefinitionBuilder().rate(rate)
                                              .speed(new ParticleRange(0.0, 0.0))
                                              .life(new ParticleRange(10.0, 10.0))
                                              .build();
    }

    /**
     * Returns a part of particles at rest.
     */
    private static ParticleEffectPart part(double rate, ParticleEffectTiming timing, double x, int layer)
    {
        return new ParticleEffectPart(still(rate), null, 100, timing, x, 0.0, layer);
    }

    /**
     * Creates an effect.
     */
    private ParticleEffect effect(int plays, ParticleEffectPart... parts)
    {
        return new ParticleEffect(new ParticleEffectDefinition(List.of(parts)), plays, new RandomSource(1L), backend);
    }

    /**
     * Updates an effect by steps of a sixtieth of a second.
     */
    private static void run(ParticleEffect effect, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            effect.update(STEP);
        }
    }

    /**
     * Renders an effect at one pixel per meter and returns the horizontal place of an entry.
     */
    private float place(ParticleEffect effect, int entry)
    {
        commands.clear();
        effect.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(entry, command);
        return command.getX();
    }

    /**
     * A burst without delay is thrown by the play, one with a delay by the step that reaches it, a rate during its
     * duration only, each at its place and on its layer; the play ends with its last part.
     */
    @Test
    void testParts()
    {
        try (ParticleEffect effect = effect(2,
                                            part(0.0, new ParticleEffectTiming(3, 0.0, 0.0), 0.0, 1),
                                            part(0.0, new ParticleEffectTiming(4, 0.5, 0.0), 2.0, 2),
                                            part(10.0, new ParticleEffectTiming(0, 0.5, 1.0), -2.0, 0)))
        {
            effect.setLayer(5);
            final int play = effect.play(100.0, 0.0);
            assertEquals(3, effect.getCount());
            run(effect, 29);
            assertEquals(3, effect.getCount());
            run(effect, 1);
            assertEquals(4, effect.getEmitter(1).getCount());
            assertEquals(0, effect.getEmitter(2).getCount());
            run(effect, 30);
            assertEquals(5, effect.getEmitter(2).getCount());
            assertTrue(effect.isPlaying(play));
            run(effect, 30);
            assertFalse(effect.isPlaying(play));
            assertEquals(0, effect.getPlaying());
            run(effect, 30);
            assertEquals(4, effect.getEmitter(1).getCount());
            assertEquals(10, effect.getEmitter(2).getCount());

            assertEquals(100.0F, place(effect, 0));
            assertEquals(6, command.getLayer());
            assertEquals(102.0F, place(effect, 3));
            assertEquals(7, command.getLayer());
            assertEquals(98.0F, place(effect, 7));
            assertEquals(5, command.getLayer());
            assertEquals(17, commands.size());
        }
    }

    /**
     * The number of particles of a duration does not depend on the step.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        7, 30, 60, 144
    })
    void testStep(int rate)
    {
        try (ParticleEffect effect = effect(1, part(20.0, new ParticleEffectTiming(5, 0.3, 1.1), 0.0, 0)))
        {
            effect.play(0.0, 0.0);
            for (int i = 0; i < 2 * rate; i++)
            {
                effect.update(1.0 / rate);
            }
            assertEquals(5 + 22, effect.getCount());
        }
    }

    /**
     * Plays go on together, each with its own time and its own fraction; one is moved, one stopped, and one more than
     * the effect holds is refused.
     */
    @Test
    void testPlays()
    {
        try (ParticleEffect effect = effect(2,
                                            part(30.0,
                                                 new ParticleEffectTiming(1, 0.0, ParticleEffectTiming.ENDLESS),
                                                 0.0,
                                                 0)))
        {
            final int first = effect.play(10.0, 0.0);
            final int second = effect.play(20.0, 0.0);
            assertNotEquals(first, second);
            assertEquals(ParticleEffect.NO_PLAY, effect.play(30.0, 0.0));
            assertFalse(effect.isPlaying(ParticleEffect.NO_PLAY));
            assertEquals(2, effect.getCount());

            run(effect, 60);
            assertEquals(2 + 60, effect.getCount());
            effect.stop(first);
            effect.stop(first);
            effect.move(first, 99.0, 0.0);
            effect.move(second, 25.0, 0.0);
            assertFalse(effect.isPlaying(first));
            assertTrue(effect.isPlaying(second));
            run(effect, 2);
            assertEquals(2 + 60 + 1, effect.getCount());
            assertEquals(25.0F, place(effect, 62));

            final int third = effect.play(40.0, 0.0);
            assertTrue(effect.isPlaying(third));
            assertFalse(effect.isPlaying(first));
            effect.clear();
            assertEquals(0, effect.getCount());
            assertEquals(0, effect.getPlaying());
            run(effect, 60);
            assertEquals(0, effect.getCount());
        }
    }

    /**
     * The scale of the rate of an emitter applies to its part; particles beyond the pool are dropped and counted.
     */
    @Test
    void testEmitter()
    {
        try (ParticleEffect effect = effect(1, part(40.0, new ParticleEffectTiming(90, 0.0, 1.0), 0.0, 0)))
        {
            effect.getEmitter(0).setRateScale(0.5);
            effect.play(0.0, 0.0);
            run(effect, 60);
            assertEquals(100, effect.getCount());
            assertEquals(10L, effect.getDropped());
        }
    }

    /**
     * The same seed, plays and steps give the same particles.
     */
    @Test
    void testDeterministic()
    {
        final ParticleDefinition moving = new ParticleDefinitionBuilder().rate(50.0).build();
        final ParticleEffectDefinition definition = new ParticleEffectDefinition(
            List.of(new ParticleEffectPart(moving, null, 50, new ParticleEffectTiming(3, 0.0, 0.5), 0.0, 0.0, 0),
                    new ParticleEffectPart(moving, null, 50, new ParticleEffectTiming(3, 0.1, 0.5), 0.0, 0.0, 0)));
        try (ParticleEffect one = new ParticleEffect(definition, 3, new RandomSource(9L), backend);
             ParticleEffect other = new ParticleEffect(definition, 3, new RandomSource(9L), backend))
        {
            for (int i = 0; i < 60; i++)
            {
                if (i % 15 == 0)
                {
                    assertEquals(one.play(i, 0.0), other.play(i, 0.0));
                }
                one.update(STEP);
                other.update(STEP);
            }
            assertTrue(one.getCount() > 10);
            for (int i = 0; i < one.getCount(); i++)
            {
                assertEquals(place(one, i), place(other, i));
            }
        }
    }

    /**
     * A close releases the white pixels and may be called again; the effect is then refused.
     */
    @Test
    void testClose()
    {
        final ParticleEffect effect = effect(1, part(0.0, new ParticleEffectTiming(1, 0.0, 0.0), 0.0, 0));
        final int play = effect.play(0.0, 0.0);
        assertFalse(effect.isPlaying(play));
        place(effect, 0);
        final int texture = command.getTexture();
        assertTrue(backend.isAlive(texture));

        effect.close();
        effect.close();

        assertFalse(backend.isAlive(texture));
        assertEquals(0, effect.getCount());
        assertThrows(IllegalStateException.class, () -> effect.play(0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> effect.move(1, 0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> effect.stop(1));
        assertThrows(IllegalStateException.class, () -> effect.update(STEP));
        assertThrows(IllegalStateException.class, () -> effect.setLayer(1));
        assertThrows(IllegalStateException.class, effect::clear);
        assertThrows(IllegalStateException.class, () -> effect.render(commands, 1.0, 0.0, 0.0, 1.0));
    }

    /**
     * The arguments out of their range are refused, and so is a part whose sheet is not given.
     */
    @Test
    void testRefusals()
    {
        final ParticleEffectPart part = part(0.0, new ParticleEffectTiming(1, 0.0, 0.0), 0.0, 0);
        assertThrows(IllegalArgumentException.class, () -> effect(0, part));
        final ParticleEffectPart image = new ParticleEffectPart(still(0.0),
                                                                new ResourceKey("sheet.json"),
                                                                1,
                                                                part.timing(),
                                                                0.0,
                                                                0.0,
                                                                0);
        assertThrows(IllegalArgumentException.class, () -> effect(1, image));
        try (ParticleEffect effect = effect(1, part))
        {
            assertThrows(IllegalArgumentException.class, () -> effect.play(Double.NaN, 0.0));
            assertThrows(IllegalArgumentException.class, () -> effect.move(1, 0.0, Double.NaN));
            assertThrows(IllegalArgumentException.class, () -> effect.update(-1.0));
            assertThrows(IndexOutOfBoundsException.class, () -> effect.getEmitter(1));
            assertDoesNotThrow(() -> effect.update(0.0));
            assertEquals(0, effect.getCount());
        }
    }

    /**
     * Playing, updating and drawing allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        try (ParticleEffect effect = effect(4,
                                            part(30.0, new ParticleEffectTiming(3, 0.0, 0.2), 0.0, 0),
                                            part(30.0, new ParticleEffectTiming(3, 0.1, 0.2), 0.0, 0)))
        {
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 300; i++)
                {
                    effect.play(i, 0.0);
                    effect.update(STEP);
                    commands.clear();
                    effect.render(commands, 1.0, 0.0, 0.0, 1.0);
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        }
    }
}
