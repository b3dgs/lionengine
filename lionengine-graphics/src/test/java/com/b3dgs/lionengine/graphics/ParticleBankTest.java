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

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParticleBank}: the emitters read from their files, in their order, thrown at a place by index, the
 * fraction owed left to the caller, the counts, the close and the refusals.
 */
final class ParticleBankTest
{
    /** Seed of the random sources. */
    private static final long SEED = 42L;
    /** File of particles at rest that live one second. */
    private static final ResourceKey RED = new ResourceKey("particles/red.json");
    /** File of particles at rest that live two seconds. */
    private static final ResourceKey BLUE = new ResourceKey("particles/blue.json");
    /** File of no definition. */
    private static final ResourceKey MISSING = new ResourceKey("particles/missing.json");
    /** Image of the sheet. */
    private static final ResourceKey IMAGE = new ResourceKey("particles/cell.png");
    /** Sheet of one cell. */
    private static final ResourceKey SHEET = new ResourceKey("particles/cell-sheet");

    /**
     * Returns the text of a definition of particles at rest.
     *
     * @param color The color, {@code #RRGGBB}.
     * @param life The life, in seconds.
     * @return The bytes of the file.
     */
    private static byte[] definition(String color, int life)
    {
        final String text = "{\"format\": \"lionengine.particles\", \"version\": 1, \"speed\": 0, \"life\": " + life
                            + ", \"color\": {\"start\": \""
                            + color
                            + "\", \"end\": \""
                            + color
                            + "\"}}";
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /** The files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The resources. */
    private final Resources resources = new Resources(provider);
    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 64);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** The random source. */
    private final RandomSource random = new RandomSource(SEED);

    /**
     * Creates the test.
     */
    ParticleBankTest()
    {
        super();
    }

    /**
     * Writes the files.
     */
    @BeforeEach
    void prepare()
    {
        provider.put(RED, definition("#FF0000", 1));
        provider.put(BLUE, definition("#0000FF", 2));
        provider.put(IMAGE, PngWriter.rgba(4, 4, new int[4 * 4]).write());
    }

    /**
     * Creates a bank of a red emitter and a blue one.
     *
     * @return The bank.
     */
    private ParticleBank create()
    {
        final ParticleBank bank = new ParticleBank(resources, backend);
        bank.add(RED, 4, random, 3);
        bank.add(BLUE, 4, random, 1);
        return bank;
    }

    /**
     * Each emitter is the one of its file, its capacity and its layer, and they are drawn in their order.
     */
    @Test
    void testAddAndRender()
    {
        try (ParticleBank bank = new ParticleBank(resources, backend))
        {
            final ParticleEmitter red = bank.add(RED, 4, random, 3);
            final ParticleEmitter blue = bank.add(BLUE, 5, random, 1);
            assertSame(red, bank.get(0));
            assertSame(blue, bank.get(1));
            assertEquals(3, red.getLayer());
            assertEquals(5, blue.getCapacity());

            bank.burst(1, 2, 10.0, 20.0);
            bank.burst(0, 1, 1.0, 2.0);
            bank.render(commands, 2.0, 100.0, 50.0, 1.0);
            assertEquals(3, commands.size());
            commands.readEntry(0, command);
            assertEquals(0xFFFF0000, command.getTint());
            assertEquals(102.0F, command.getX());
            assertEquals(46.0F, command.getY());
            commands.readEntry(1, command);
            assertEquals(0xFF0000FF, command.getTint());
            assertEquals(120.0F, command.getX());
            assertEquals(10.0F, command.getY());
        }
    }

    /**
     * The emitters are updated together, counted together and cleared together, and what has no room is counted.
     */
    @Test
    void testUpdateCountClear()
    {
        try (ParticleBank bank = create())
        {
            bank.burst(0, 3, 0.0, 0.0);
            bank.burst(1, 6, 0.0, 0.0);
            assertEquals(7, bank.getCount());
            assertEquals(2L, bank.getDropped());
            bank.update(1.5);
            assertEquals(4, bank.getCount());
            assertEquals(0, bank.get(0).getCount());
            bank.clear();
            assertEquals(0, bank.getCount());
            assertEquals(2L, bank.getDropped());
        }
    }

    /**
     * The whole part of the particles owed is thrown at the place, the fraction is given back; without a whole one, the
     * emitter does not move.
     */
    @Test
    void testEmit()
    {
        try (ParticleBank bank = create())
        {
            assertEquals(0.75, bank.emit(0, 0.75, 5.0, 6.0));
            assertEquals(0, bank.getCount());
            assertEquals(0.0, bank.get(0).getX());
            assertEquals(0.25, bank.emit(0, 2.25, 5.0, 6.0));
            assertEquals(2, bank.get(0).getCount());
            assertEquals(5.0, bank.get(0).getX());
            assertEquals(6.0, bank.get(0).getY());
            assertEquals(0.0, bank.emit(1, 1.0, 0.0, 0.0));
            assertEquals(1, bank.get(1).getCount());
        }
    }

    /**
     * A bank of sheets needs no texture store and leaves the sheet to its owner.
     */
    @Test
    void testSheet()
    {
        final SheetGroup group = new SheetGroup(new ImageCache(resources, backend));
        final SpriteSheet sheet = group.add(SHEET, IMAGE, new SheetGrid(4, 4), 0.0, 0.0);
        final int texture = sheet.getImage().getTexture();
        try (ParticleBank bank = new ParticleBank(resources))
        {
            bank.add(RED, 4, random, 0, sheet);
            assertThrows(IllegalStateException.class, () -> bank.add(RED, 4, random, 0));
            bank.burst(0, 1, 0.0, 0.0);
            bank.render(commands, 1.0, 0.0, 0.0, 1.0);
            commands.readEntry(0, command);
            assertEquals(texture, command.getTexture());
        }
        assertTrue(backend.isAlive(texture));
        group.release();
    }

    /**
     * The close releases the texture of every emitter, once, and refuses every use but the getters.
     */
    @Test
    void testClose()
    {
        final ParticleBank bank = create();
        bank.burst(0, 1, 0.0, 0.0);
        bank.render(commands, 1.0, 0.0, 0.0, 1.0);
        commands.readEntry(0, command);
        final int texture = command.getTexture();
        assertTrue(backend.isAlive(texture));

        bank.close();
        bank.close();
        assertFalse(backend.isAlive(texture));
        assertEquals(0, bank.getCount());
        assertEquals(0L, bank.getDropped());
        final ParticleEmitter blue = bank.get(1);
        assertThrows(IllegalStateException.class, blue::clear);
        assertThrows(IllegalStateException.class, () -> bank.add(RED, 4, random, 0));
        assertThrows(IllegalStateException.class, () -> bank.burst(0, 1, 0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> bank.emit(0, 0.5, 0.0, 0.0));
        assertThrows(IllegalStateException.class, () -> bank.update(1.0));
        assertThrows(IllegalStateException.class, bank::clear);
        assertThrows(IllegalStateException.class, () -> bank.render(commands, 1.0, 0.0, 0.0, 1.0));
    }

    /**
     * A file that is missing adds no emitter, and wrong arguments are refused, by an empty bank too.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new ParticleBank(null));
        assertThrows(IllegalArgumentException.class, () -> new ParticleBank(null, backend));
        assertThrows(IllegalArgumentException.class, () -> new ParticleBank(resources, null));
        try (ParticleBank bank = new ParticleBank(resources, backend))
        {
            assertThrows(ResourceException.class, () -> bank.add(MISSING, 4, random, 0));
            assertThrows(IndexOutOfBoundsException.class, () -> bank.get(0));
            assertThrows(IndexOutOfBoundsException.class, () -> bank.burst(0, 1, 0.0, 0.0));
            assertThrows(IllegalArgumentException.class, () -> bank.update(-1.0));
            assertThrows(IllegalArgumentException.class, () -> bank.render(null, 1.0, 0.0, 0.0, 1.0));
        }
    }

    /**
     * A burst and an emission that are not valid are refused, and the emitter is left where it was.
     *
     * @param value The value that is not valid.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testThrowRefused(double value)
    {
        try (ParticleBank bank = create())
        {
            assertThrows(IllegalArgumentException.class, () -> bank.burst(0, -1, 1.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> bank.burst(0, 1, value, 1.0));
            assertThrows(IllegalArgumentException.class, () -> bank.emit(0, value, 1.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> bank.emit(0, -0.5, 1.0, 1.0));
            assertThrows(IllegalArgumentException.class, () -> bank.emit(0, 0.5, 1.0, value));
            assertEquals(0.0, bank.get(0).getX());
            assertEquals(0, bank.getCount());
        }
    }

    /**
     * A bank that throws, updates and draws allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        try (ParticleBank bank = create())
        {
            final double[] owed = new double[1];
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < 1000; i++)
                {
                    commands.clear();
                    owed[0] = bank.emit(0, owed[0] + 0.05, 1.0, 2.0);
                    bank.burst(1, 1, 1.0, 2.0);
                    bank.update(1.0 / 60.0);
                    bank.render(commands, 16.0, 160.0, 90.0, 0.5);
                }
            }, 1024L);

            assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        }
    }
}
