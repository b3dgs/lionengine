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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the small pictures that fly, the marks they leave, and the light they take.
 */
final class EffectsTest
{
    /** A night. */
    private static final int NIGHT = 0xFF6070B0;

    /** Backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), backend);
    /** Numbers. */
    private final RandomSource random = new RandomSource(1L);
    /** Marks. */
    private final Stains stains = new Stains(art, random);
    /** Blood in the air. */
    private final Drops drops = new Drops(art, random, stains);
    /** What the blows throw beside the blood. */
    private final Sprays sprays = new Sprays(Troupe.createResources(), backend, art, random);
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(Troupe.WIDTH, Troupe.HEIGHT, 1024);
    /** Entry read. */
    private final RenderCommand entry = new RenderCommand();
    /** View. */
    private final View view = new View();

    /**
     * Creates the test.
     */
    EffectsTest()
    {
        super();
        view.set(320.0, 298.0, 49.0, NIGHT);
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        sprays.release();
        art.release();
    }

    /**
     * Advances the effects.
     *
     * @param seconds The time.
     */
    private void play(double seconds)
    {
        for (int i = 0; i < seconds / Fights.STEP; i++)
        {
            drops.update(Fights.STEP);
            sprays.update(Fights.STEP);
        }
    }

    /**
     * The drops fall and leave spots on the ground around the soldiers.
     */
    @Test
    void testBlood()
    {
        drops.bleed(40, 1.0, 1.2, 0.05, 2.0, 1.0);
        assertEquals(40, drops.getCount());
        assertEquals(0, stains.getMarks());

        play(2.0);

        assertEquals(0, drops.getCount());
        assertTrue(stains.getMarks() > 15 && stains.getMarks() < 40);
        stains.render(commands, view, 3);
        assertEquals(stains.getMarks(), commands.size());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, entry);
            assertEquals(298.0, entry.getY(), 10.0);
            assertEquals(3, entry.getLayer());
            assertEquals(NIGHT, entry.getTint());
        }
    }

    /**
     * Too many marks replace the oldest ones.
     */
    @Test
    void testMarks()
    {
        for (int i = 0; i < 300; i++)
        {
            stains.spot(i / 100.0, 0.0, false);
        }

        assertEquals(240, stains.getMarks());
        stains.render(commands, view, 0);
        commands.readEntry(0, entry);
        assertEquals(view.getColumn(0.6), entry.getX(), 1.0e-3);

        stains.clear();
        assertEquals(0, stains.getMarks());
    }

    /**
     * A pool grows, then stays.
     */
    @Test
    void testPool()
    {
        stains.pool(0.0, 1.0);
        double last = 0.0;
        for (int i = 0; i < 6; i++)
        {
            commands.clear();
            stains.render(commands, view, 0);
            commands.readEntry(0, entry);
            final double width = entry.getSourceY() * 2.0 + entry.getSourceX() / 96.0 + entry.getScaleX();
            assertTrue(width > last || i == 5);
            last = width;
            stains.update(1.0);
        }
        assertEquals(1, stains.getPools());
        assertEquals(view.getFactor(), entry.getScaleX(), 1.0e-6);
    }

    /**
     * A fast drop is a streak that turns along its way; a clot keeps its picture.
     */
    @Test
    void testStreaks()
    {
        final Drop drop = new Drop();
        assertFalse(drop.isFlying());
        drop.start(1, 0.0, 10.0, 0.0);
        drop.launch(3.0, 0.0);
        assertEquals(4, drop.getFrame());
        drop.render(commands, view, art.getSheet(Art.BLOOD), 1.0, 5);
        commands.readEntry(0, entry);
        assertEquals(0.0F, entry.getRotation());
        assertFalse(drop.update(Fights.STEP * 30));
        commands.clear();
        drop.render(commands, view, art.getSheet(Art.BLOOD), 1.0, 5);
        commands.readEntry(0, entry);
        assertTrue(entry.getRotation() < -60.0F);
        drop.launch(1.0, 0.0);
        assertEquals(1, drop.getFrame());

        drop.start(7, 0.0, 1.0, 0.0);
        drop.launch(3.0, 0.0);
        assertTrue(drop.isClot());
        assertEquals(7, drop.getFrame());
        drop.stop();
        assertFalse(drop.isFlying());
    }

    /**
     * The oldest drops leave their place when there are too many.
     */
    @Test
    void testDrops()
    {
        drops.bleed(300, 1.0, 1.2, 0.05, 2.0, 1.0);
        assertEquals(256, drops.getCount());

        drops.clear();
        assertEquals(0, drops.getCount());
    }

    /**
     * The splinters of a broken shield bounce, lie a while across the depth of the arena, then fade away.
     */
    @Test
    void testSplinters()
    {
        sprays.burst(SprayKind.CHIPS_RIGHT, 12, 0.0, 1.0);
        play(2.5);
        assertEquals(12, sprays.getCount(SprayKind.CHIPS_RIGHT));
        sprays.render(commands, view, 1.0, 5);
        final Set<Float> lines = new HashSet<>();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, entry);
            lines.add(entry.getY());
            assertTrue(entry.getAlpha() > 0.7F);
            assertEquals(5, entry.getLayer());
            assertEquals(NIGHT, entry.getTint());
        }
        assertEquals(3, lines.size());

        play(4.0);
        assertEquals(0, sprays.getCount(SprayKind.CHIPS_RIGHT));
    }

    /**
     * What gives its own light keeps its colors by night, on the layer over the others; the dust and the splashes take
     * the light of the hour, their middle on the ground.
     */
    @Test
    void testLight()
    {
        sprays.burst(SprayKind.SPLASH, 1, 0.0, 0.0);
        sprays.burst(SprayKind.GREAT_FLASH, 1, 0.0, 1.0);
        sprays.render(commands, view, 1.0, 5);

        assertEquals(2, commands.size());
        commands.readEntry(0, entry);
        assertEquals(CommandBuffer.NO_TINT, entry.getTint());
        assertEquals(6, entry.getLayer());
        commands.readEntry(1, entry);
        assertEquals(NIGHT, entry.getTint());
        assertEquals(5, entry.getLayer());
        assertEquals(298.0F, entry.getY());
        assertEquals(28.0F, entry.getPivotY());

        sprays.clear();
        assertEquals(0, sprays.getCount(SprayKind.SPLASH));
        assertEquals(0, sprays.getCount(SprayKind.GREAT_FLASH));
    }

    /**
     * Each army throws the splinters of its own shield.
     */
    @Test
    void testArmies()
    {
        assertEquals(SprayKind.CHIPS_LEFT, SprayKind.getChips(Side.LEFT));
        assertEquals(SprayKind.CHIPS_RIGHT, SprayKind.getChips(Side.RIGHT));
    }
}
