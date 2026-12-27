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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParticleEmitter}: the pool and the dropped particles, the bursts and the rate with its carry, the
 * motion, the life, the order, the drawing through the scale and the offsets of a view with the interpolation, the
 * curves of the size, the color and the opacity, the frames of a sheet, the areas, the same particles for the same
 * seed, the refusals, the close and no allocation (REQ-PART-001 to REQ-PART-003, ADR-0211).
 */
final class ParticleEmitterTest
{
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Seed of the random source. */
    private static final long SEED = 42L;
    /** Tolerance of the positions read back from the commands. */
    private static final double EPSILON = 1.0E-5;
    /** Tolerance of the values written as {@code float}. */
    private static final float FLOAT_EPSILON = 1.0E-4F;
    /** Key of the sheet image: 4 cells of 8 by 4 pixels in a row. */
    private static final ResourceKey SPARKS = new ResourceKey("sprites/sparks.png");
    /** Id of the sheet. */
    private static final ResourceKey SPARKS_SHEET = new ResourceKey("sheets/sparks");

    /**
     * Returns a builder of particles that leave to the right at {@code 2} m/s and never die during a test.
     *
     * @return The builder.
     */
    private static ParticleDefinitionBuilder still()
    {
        return new ParticleDefinitionBuilder().direction(0.0, 0.0)
                                              .speed(ParticleRange.of(2.0))
                                              .life(ParticleRange.of(100.0));
    }

    /** The backend: texture store and recorder. */
    private RecordingBackend backend;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    ParticleEmitterTest()
    {
        super();
    }

    /**
     * Creates the backend and the commands.
     */
    @BeforeEach
    void prepare()
    {
        backend = new RecordingBackend();
        commands = new CommandBuffer(WIDTH, HEIGHT, 8);
    }

    /**
     * Checks that every texture created was released.
     */
    @AfterEach
    void check()
    {
        assertFalse(backend.isAlive(1));
    }

    /**
     * Creates an emitter of white squares.
     *
     * @param definition The definition.
     * @param capacity The capacity.
     * @return The emitter.
     */
    private ParticleEmitter create(ParticleDefinition definition, int capacity)
    {
        return new ParticleEmitter(definition, capacity, new RandomSource(SEED), backend);
    }

    /**
     * A burst adds its particles at the position of the emitter, an update moves them by their velocity, and they are
     * drawn through the scale and the offsets of a view: {@code x * scale + offsetX} and {@code offsetY - y * scale},
     * about the center of the white pixel, scaled to their size in pixels.
     */
    @Test
    void testBurstMoveAndDraw()
    {
        try (ParticleEmitter emitter = create(still().build(), 4))
        {
            emitter.setPosition(1.0, 2.0);
            emitter.burst(2);
            emitter.update(0.5);
            emitter.render(commands, 10.0, 5.0, 100.0, 1.0);

            assertEquals(2, emitter.getCount());
            assertEquals(2, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(25.0F, command.getX(), FLOAT_EPSILON);
            assertEquals(80.0F, command.getY(), FLOAT_EPSILON);
            assertEquals(2.5F, command.getScaleX(), FLOAT_EPSILON);
            assertEquals(2.5F, command.getScaleY(), FLOAT_EPSILON);
            assertEquals(0.5F, command.getPivotX());
            assertEquals(0.5F, command.getPivotY());
            assertEquals(1, command.getSourceWidth());
            assertEquals(1, command.getTexture());
            assertEquals(0xFFFFFFFF, command.getTint());
            assertEquals(1.0F, command.getAlpha());
            assertEquals(BlendMode.NORMAL, command.getBlend());
            assertEquals(0, command.getLayer());
        }
    }

    /**
     * The gravity is added to the velocity, the drag divides it, then the velocity moves the particle: semi-implicit
     * steps.
     */
    @Test
    void testGravityAndDrag()
    {
        final ParticleDefinition definition = still().gravity(1.0, -10.0).drag(1.0).build();
        try (ParticleEmitter emitter = create(definition, 1))
        {
            emitter.burst(1);
            emitter.update(0.1);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);

            final double slow = 1.0 / 1.1;
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals((float) ((2.0 + 0.1) * slow * 0.1), command.getX(), FLOAT_EPSILON);
            assertEquals((float) (1.0 * slow * 0.1), command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * A particle lives until the update that brings its age to its life, and the particles alive keep their order,
     * the oldest first, after a removal.
     */
    @Test
    void testLifeAndOrder()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().speed(ParticleRange.of(0.0))
                                                                             .life(ParticleRange.of(1.0))
                                                                             .build();
        try (ParticleEmitter emitter = create(definition, 3))
        {
            emitter.burst(1);
            emitter.update(0.5);
            emitter.setPosition(1.0, 0.0);
            emitter.burst(1);
            emitter.update(0.25);
            emitter.setPosition(2.0, 0.0);
            emitter.burst(1);
            emitter.update(0.25);

            assertEquals(2, emitter.getCount());
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(1.0F, command.getX());
            commands.readEntry(1, command);
            assertEquals(2.0F, command.getX());

            emitter.update(0.5);
            assertEquals(1, emitter.getCount());
            emitter.update(0.25);
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * The rate adds the whole particles of each update and carries the fraction left; stopping drops the fraction and
     * adds no more.
     */
    @Test
    void testRateAndCarry()
    {
        try (ParticleEmitter emitter = create(still().rate(10.0).build(), 16))
        {
            emitter.update(0.15);
            assertEquals(0, emitter.getCount());

            emitter.start();
            assertTrue(emitter.isEmitting());
            emitter.update(0.15);
            assertEquals(1, emitter.getCount());
            emitter.update(0.15);
            assertEquals(3, emitter.getCount());
            emitter.update(0.05);
            assertEquals(3, emitter.getCount());

            emitter.stop();
            assertFalse(emitter.isEmitting());
            emitter.start();
            emitter.update(0.05);
            assertEquals(3, emitter.getCount());
            emitter.stop();
            emitter.update(1.0);
            assertEquals(3, emitter.getCount());
        }
    }

    /**
     * A full pool drops and counts the particles asked for, by a burst or by the rate; a clear empties it.
     */
    @Test
    void testCapacityAndDropped()
    {
        try (ParticleEmitter emitter = create(still().rate(30.0).build(), 4))
        {
            emitter.burst(6);
            assertEquals(4, emitter.getCount());
            assertEquals(4, emitter.getCapacity());
            assertEquals(2L, emitter.getDropped());

            emitter.start();
            emitter.update(0.1);
            assertEquals(5L, emitter.getDropped());

            emitter.clear();
            assertEquals(0, emitter.getCount());
            assertTrue(emitter.isEmitting());
            emitter.burst(0);
            assertEquals(0, emitter.getCount());
        }
    }

    /**
     * The position and the rotation are interpolated between the last two updates; a new particle is drawn where it
     * appeared at any alpha.
     */
    @Test
    void testInterpolation()
    {
        final ParticleDefinition definition = still().rotation(ParticleRange.of(30.0), ParticleRange.of(90.0)).build();
        try (ParticleEmitter emitter = create(definition, 2))
        {
            emitter.burst(1);
            emitter.update(0.5);
            emitter.burst(1);
            emitter.render(commands, 1.0, 0.0, 0.0, 0.25);

            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(0.25F, command.getX(), FLOAT_EPSILON);
            assertEquals(41.25F, command.getRotation(), FLOAT_EPSILON);
            commands.readEntry(1, command);
            assertEquals(0.0F, command.getX());
            assertEquals(30.0F, command.getRotation());

            commands.clear();
            emitter.render(commands, 1.0, 0.0, 0.0, 0.0);
            commands.readEntry(0, command);
            assertEquals(0.0F, command.getX());
            assertEquals(30.0F, command.getRotation());
        }
    }

    /**
     * The size, the color and the opacity go from their start to their end along the curve, over the age divided by
     * the life; the blend mode of the definition and the layer of the emitter are written.
     */
    @Test
    void testCurves()
    {
        final ParticleDefinition definition = still().life(ParticleRange.of(1.0))
                                                     .size(ParticleRange.of(1.0), ParticleRange.of(3.0))
                                                     .color(0x000000, 0xFF0080)
                                                     .opacity(1.0, 0.0)
                                                     .blend(BlendMode.ADDITIVE)
                                                     .build();
        try (ParticleEmitter emitter = create(definition, 1))
        {
            emitter.setLayer(7);
            emitter.burst(1);
            emitter.update(0.5);
            emitter.render(commands, 4.0, 0.0, 0.0, 1.0);

            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(8.0F, command.getScaleX(), FLOAT_EPSILON);
            assertEquals(0xFF800040, command.getTint());
            assertEquals(0.5F, command.getAlpha(), FLOAT_EPSILON);
            assertEquals(BlendMode.ADDITIVE, command.getBlend());
            assertEquals(7, command.getLayer());
            assertEquals(7, emitter.getLayer());
        }
    }

    /**
     * A curve that leaves its range is kept within bounds: the opacity at most {@code 1}, and a size or an opacity of
     * {@code 0} or below adds no entry.
     */
    @Test
    void testClampAndHidden()
    {
        final ParticleDefinition over = still().life(ParticleRange.of(1.0))
                                               .opacity(0.0, 1.0)
                                               .color(0x000000, 0xFFFFFF)
                                               .easing(Easing.BACK_OUT)
                                               .build();
        try (ParticleEmitter emitter = create(over, 1))
        {
            emitter.burst(1);
            emitter.update(0.7);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(1.0F, command.getAlpha());
            assertEquals(0xFFFFFFFF, command.getTint());
        }
        commands.clear();
        final ParticleDefinition shrink = still().life(ParticleRange.of(1.0))
                                                 .size(ParticleRange.of(1.0), ParticleRange.of(0.0))
                                                 .easing(Easing.BACK_OUT)
                                                 .build();
        try (ParticleEmitter emitter = create(shrink, 1))
        {
            emitter.burst(1);
            emitter.update(0.7);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            assertEquals(0, commands.size());
        }
        final ParticleDefinition faded = still().opacity(0.0, 0.0).build();
        try (ParticleEmitter emitter = create(faded, 1))
        {
            emitter.burst(1);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            assertEquals(0, commands.size());
        }
    }

    /**
     * Particles of a sheet draw its cells: the frames in order over the life, or one frame drawn at random among
     * those of the definition and kept; the frame is scaled so that its width spans the size.
     */
    @Test
    void testSheetFrames()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(SPARKS, PngWriter.rgba(32, 4, new int[32 * 4]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), backend);
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(SPARKS_SHEET, SPARKS, new SheetGrid(8, 4), 4.0, 2.0);
        final ParticleDefinition life = still().life(ParticleRange.of(1.0))
                                               .frames(1, 3, ParticleFrames.LIFE)
                                               .size(ParticleRange.of(2.0), ParticleRange.of(2.0))
                                               .build();
        try (ParticleEmitter emitter = new ParticleEmitter(life, 1, new RandomSource(SEED), sheet))
        {
            emitter.burst(1);
            emitter.render(commands, 8.0, 0.0, 0.0, 1.0);
            emitter.update(0.4);
            emitter.render(commands, 8.0, 0.0, 0.0, 1.0);
            emitter.update(0.5);
            emitter.render(commands, 8.0, 0.0, 0.0, 1.0);

            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(8, command.getSourceX());
            commands.readEntry(1, command);
            assertEquals(16, command.getSourceX());
            commands.readEntry(2, command);
            assertEquals(24, command.getSourceX());
            commands.readEntry(0, command);
            assertEquals(8, command.getSourceWidth());
            assertEquals(4, command.getSourceHeight());
            assertEquals(2.0F, command.getScaleX());
            assertEquals(4.0F, command.getPivotX());
            assertEquals(2.0F, command.getPivotY());
            assertEquals(sheet.getImage().getTexture(), command.getTexture());
        }
        final ParticleDefinition beyond = still().frames(0, 4, ParticleFrames.LIFE).build();
        final RandomSource source = new RandomSource(SEED);
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(beyond, 1, source, sheet));
        commands.clear();
        final ParticleDefinition random = still().frames(1, 2, ParticleFrames.RANDOM).build();
        try (ParticleEmitter emitter = new ParticleEmitter(random, 8, new RandomSource(SEED), sheet))
        {
            emitter.burst(8);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            final int first = command.getSourceX();
            emitter.update(0.5);
            commands.clear();
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            commands.readEntry(0, command);
            assertEquals(first, command.getSourceX());
            boolean second = false;
            boolean third = false;
            for (int i = 0; i < commands.size(); i++)
            {
                commands.readEntry(i, command);
                final int x = command.getSourceX();
                assertTrue(x == 8 || x == 16, () -> "Cell " + x);
                second |= x == 8;
                third |= x == 16;
            }
            assertTrue(second && third);

            group.release();
            assertThrows(IllegalStateException.class, () -> emitter.render(commands, 1.0, 0.0, 0.0, 1.0));
        }
    }

    /**
     * New particles appear within the rectangle or the ellipse of the area, around the emitter.
     */
    @Test
    void testAreas()
    {
        final ParticleDefinition rectangle = still().area(ParticleArea.RECTANGLE, 4.0, 2.0).build();
        final ParticleDefinition circle = still().area(ParticleArea.CIRCLE, 4.0, 2.0).build();
        for (final ParticleDefinition definition : new ParticleDefinition[]
        {
            rectangle, circle
        })
        {
            commands.clear();
            try (ParticleEmitter emitter = create(definition, 64))
            {
                emitter.setPosition(10.0, 20.0);
                emitter.burst(64);
                emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
                final RenderCommand command = new RenderCommand();
                for (int i = 0; i < commands.size(); i++)
                {
                    commands.readEntry(i, command);
                    final double dx = (command.getX() - 10.0) / 2.0;
                    final double dy = (-command.getY() - 20.0) / 1.0;
                    assertTrue(Math.abs(dx) <= 1.0 + EPSILON && Math.abs(dy) <= 1.0 + EPSILON);
                    if (definition == circle)
                    {
                        assertTrue(dx * dx + dy * dy <= 1.0 + EPSILON);
                    }
                }
            }
        }
    }

    /**
     * The same seed and the same calls give the same particles; another seed gives others.
     */
    @Test
    void testSameSeedSameParticles()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().area(ParticleArea.CIRCLE, 1.0, 1.0)
                                                                             .speed(new ParticleRange(1.0, 3.0))
                                                                             .life(new ParticleRange(0.5, 2.0))
                                                                             .rate(20.0)
                                                                             .build();
        final CommandBuffer other = new CommandBuffer(WIDTH, HEIGHT, 8);
        final CommandBuffer third = new CommandBuffer(WIDTH, HEIGHT, 8);
        try (ParticleEmitter first = create(definition, 32);
             ParticleEmitter second = create(definition, 32);
             ParticleEmitter different = new ParticleEmitter(definition, 32, new RandomSource(SEED + 1L), backend))
        {
            final ParticleEmitter[] emitters =
            {
                first, second, different
            };
            for (final ParticleEmitter emitter : emitters)
            {
                emitter.start();
                emitter.burst(5);
                for (int step = 0; step < 30; step++)
                {
                    emitter.update(1.0 / 60.0);
                }
            }
            first.render(commands, 16.0, 0.0, 0.0, 0.5);
            second.render(other, 16.0, 0.0, 0.0, 0.5);
            different.render(third, 16.0, 0.0, 0.0, 0.5);

            assertEquals(commands.size(), other.size());
            final RenderCommand command = new RenderCommand();
            final RenderCommand otherCommand = new RenderCommand();
            for (int i = 0; i < commands.size(); i++)
            {
                commands.readEntry(i, command);
                other.readEntry(i, otherCommand);
                assertEquals(command.getX(), otherCommand.getX());
                assertEquals(command.getY(), otherCommand.getY());
            }
            commands.readEntry(0, command);
            third.readEntry(0, otherCommand);
            assertNotEquals(command.getX(), otherCommand.getX());
        }
        assertFalse(backend.isAlive(2));
        assertFalse(backend.isAlive(3));
    }

    /**
     * The direction and the spread set the angle of the velocity: up at 90 degrees, Y up in the world, Y down on the
     * screen.
     */
    @Test
    void testDirection()
    {
        final ParticleDefinition definition = still().direction(90.0, 0.0).build();
        try (ParticleEmitter emitter = create(definition, 1))
        {
            emitter.burst(1);
            emitter.update(1.0);
            emitter.render(commands, 1.0, 0.0, 50.0, 1.0);

            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(0.0F, command.getX(), FLOAT_EPSILON);
            assertEquals(48.0F, command.getY(), FLOAT_EPSILON);
        }
    }

    /**
     * Invalid arguments are refused with {@link IllegalArgumentException}.
     */
    @Test
    void testRefusals()
    {
        final ParticleDefinition definition = still().build();
        final RandomSource random = new RandomSource(SEED);
        final SpriteSheet sheet = null;
        final ParticleDefinition framed = still().frames(0, 1, ParticleFrames.LIFE).build();
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(null, 1, random, backend));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(definition, 0, random, backend));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(definition, 1, null, backend));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(definition, 1, random, sheet));
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(framed, 1, random, backend));
        try (ParticleEmitter emitter = create(definition, 1))
        {
            assertThrows(IllegalArgumentException.class, () -> emitter.setPosition(Double.NaN, 0.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.setPosition(0.0, Double.POSITIVE_INFINITY));
            assertThrows(IllegalArgumentException.class, () -> emitter.burst(-1));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(null, 1.0, 0.0, 0.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, 0.0, 0.0, 0.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, Double.NaN, 0.0, 0.0, 1.0));
            assertThrows(IllegalArgumentException.class,
                         () -> emitter.render(commands, Double.POSITIVE_INFINITY, 0.0, 0.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, 1.0, Double.NaN, 0.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, 1.0, 0.0, Double.NaN, 1.0));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, 1.0, 0.0, 0.0, 1.5));
            assertThrows(IllegalArgumentException.class, () -> emitter.render(commands, 1.0, 0.0, 0.0, Double.NaN));
            assertEquals(0.0, emitter.getX());
            assertEquals(0.0, emitter.getY());
            assertSame(definition, emitter.getDefinition());
        }
    }

    /**
     * An update of a negative, infinite or {@code NaN} step is refused.
     *
     * @param seconds The step.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testUpdateRefused(double seconds)
    {
        try (ParticleEmitter emitter = create(still().build(), 1))
        {
            assertThrows(IllegalArgumentException.class, () -> emitter.update(seconds));
        }
    }

    /**
     * The close releases the texture of the white pixel once; every other call is then refused.
     */
    @Test
    void testClose()
    {
        final ParticleEmitter emitter = create(still().build(), 1);
        emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
        assertTrue(backend.isAlive(1));
        emitter.burst(1);
        emitter.close();
        emitter.close();

        assertFalse(backend.isAlive(1));
        assertEquals(0, emitter.getCount());
        assertThrows(IllegalStateException.class, () -> emitter.burst(1));
        assertThrows(IllegalStateException.class, () -> emitter.update(0.1));
        assertThrows(IllegalStateException.class, () -> emitter.render(commands, 1.0, 0.0, 0.0, 1.0));
        assertThrows(IllegalStateException.class, emitter::start);
        assertThrows(IllegalStateException.class, emitter::stop);
        assertThrows(IllegalStateException.class, emitter::clear);
        assertThrows(IllegalStateException.class, () -> emitter.setLayer(1));
        assertThrows(IllegalStateException.class, () -> emitter.setTint(0xFF000000));
        assertThrows(IllegalStateException.class, () -> emitter.setGround(0.0));
        assertThrows(IllegalStateException.class, () -> emitter.setPosition(1.0, 1.0));
    }

    /**
     * Bursts, updates at the rate, removals and drawing allocate nothing once the command buffer has grown.
     */
    @Test
    void testNoAllocation()
    {
        final ParticleDefinition definition = new ParticleDefinitionBuilder().area(ParticleArea.CIRCLE, 1.0, 1.0)
                                                                             .speed(new ParticleRange(1.0, 3.0))
                                                                             .life(new ParticleRange(0.1, 0.5))
                                                                             .rate(120.0)
                                                                             .rotation(ParticleRange.of(0.0),
                                                                                       new ParticleRange(-90.0, 90.0))
                                                                             .easing(Easing.SINE_IN_OUT)
                                                                             .build();
        try (ParticleEmitter emitter = create(definition, 64))
        {
            emitter.start();
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    emitter.burst(3);
                    emitter.update(1.0 / 60.0);
                    emitter.render(commands, 16.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }

    /**
     * A new definition is used from the next update: the new rate, the carried fraction and the capacity are kept and
     * the particles alive keep their values.
     */
    @Test
    void testSetDefinitionRate()
    {
        final ParticleDefinition slow = still().rate(10.0).build();
        final ParticleDefinition fast = still().rate(40.0).build();
        try (ParticleEmitter emitter = create(slow, 16))
        {
            emitter.start();
            emitter.update(0.25);
            assertEquals(2, emitter.getCount());
            emitter.setDefinition(fast);
            emitter.update(0.0625);

            assertSame(fast, emitter.getDefinition());
            assertEquals(16, emitter.getCapacity());
            assertEquals(5, emitter.getCount());
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);
            assertEquals(5, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(2, command);
            assertEquals(0.0F, command.getX(), FLOAT_EPSILON);
        }
    }

    /**
     * The living particles keep the values drawn for them: a new speed and a new life concern the next ones only.
     */
    @Test
    void testSetDefinitionKeepsLiving()
    {
        final ParticleDefinition other = still().speed(ParticleRange.of(10.0)).life(ParticleRange.of(0.1)).build();
        try (ParticleEmitter emitter = create(still().build(), 4))
        {
            emitter.burst(1);
            emitter.update(0.5);
            emitter.setDefinition(other);
            emitter.update(0.5);
            emitter.burst(1);
            emitter.update(0.25);
            emitter.render(commands, 1.0, 0.0, 0.0, 1.0);

            assertEquals(1, emitter.getCount());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(2.5F, command.getX(), FLOAT_EPSILON);
        }
    }

    /**
     * A new definition with other frames is refused and changes nothing, as a null one and a closed emitter.
     */
    @Test
    void testSetDefinitionRefused()
    {
        final ParticleDefinition definition = still().build();
        final ParticleDefinition framed = still().frames(0, 1, ParticleFrames.LIFE).build();
        final ParticleEmitter emitter = create(definition, 1);
        assertThrows(IllegalArgumentException.class, () -> emitter.setDefinition(null));
        assertThrows(IllegalArgumentException.class, () -> emitter.setDefinition(framed));
        assertSame(definition, emitter.getDefinition());
        emitter.close();
        assertThrows(IllegalStateException.class, () -> emitter.setDefinition(definition));
    }

    /**
     * Giving a new definition allocates nothing.
     */
    @Test
    void testSetDefinitionNoAllocation()
    {
        final ParticleDefinition first = still().rate(30.0).build();
        final ParticleDefinition second = still().rate(60.0).build();
        try (ParticleEmitter emitter = create(first, 64))
        {
            emitter.start();
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    emitter.setDefinition(i % 2 == 0 ? second : first);
                    emitter.update(1.0 / 60.0);
                    emitter.render(commands, 16.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
