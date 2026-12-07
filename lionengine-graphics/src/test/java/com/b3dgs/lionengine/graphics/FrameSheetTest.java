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

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test a frame sheet of {@link SpriteSheet} added to a {@link SheetGroup}: its getters, the grid values it leaves at
 * {@code 0}, the refusals of the group, of the grid font and of the particles (ADR-0237, REQ-ATLAS-003).
 */
final class FrameSheetTest
{
    /** Key of the image, 20 by 10 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("sprites/frames.png");
    /** Id of the sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/frames");
    /** The frames: a full one, a trimmed one, an empty one. */
    private static final SheetFrames FRAMES = new SheetFrames(8, 6, List.of(new SheetFrame(0, 0, 8, 6),
                                                                            new SheetFrame(12, 4, 3, 5, 2, 1),
                                                                            new SheetFrame(0, 0, 0, 0)));

    /** The cache of each test. */
    private ImageCache cache;
    /** The group of each test. */
    private SheetGroup group;

    /**
     * Creates the cache and the group of each test.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(20, 10, new int[20 * 10]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
    }

    /**
     * A frame sheet gives the frame size as its cell size, the rectangle and offset of each frame, and {@code 0} for
     * the values of a grid.
     */
    @Test
    void testGetters()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, FRAMES);

        assertFalse(sheet.isGrid());
        assertSame(sheet, group.get(SHEET));
        assertEquals(8, sheet.getCellWidth());
        assertEquals(6, sheet.getCellHeight());
        assertEquals(3, sheet.getCellCount());
        assertEquals(0, sheet.getColumns());
        assertEquals(0, sheet.getRows());
        assertEquals(0, sheet.getMargin());
        assertEquals(0, sheet.getSpacing());
        assertEquals(4.0, sheet.getPivotX());
        assertEquals(3.0, sheet.getPivotY());
        assertEquals(List.of(), sheet.getAnimationNames());
        assertEquals(List.of(), sheet.getTemplateNames());

        assertEquals(12, sheet.getCellX(1));
        assertEquals(4, sheet.getCellY(1));
        assertEquals(3, sheet.getCellWidth(1));
        assertEquals(5, sheet.getCellHeight(1));
        assertEquals(2, sheet.getCellOffsetX(1));
        assertEquals(1, sheet.getCellOffsetY(1));
        assertEquals(8, sheet.getCellWidth(0));
        assertEquals(0, sheet.getCellOffsetX(0));
        assertEquals(0, sheet.getCellWidth(2));
        assertEquals(0, sheet.getCellHeight(2));
    }

    /**
     * A grid sheet gives its cell size and no offset for every cell.
     */
    @Test
    void testGridCells()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, new SheetGrid(5, 5));

        assertTrue(sheet.isGrid());
        assertEquals(8, sheet.getCellCount());
        for (int i = 0; i < sheet.getCellCount(); i++)
        {
            assertEquals(5, sheet.getCellWidth(i));
            assertEquals(5, sheet.getCellHeight(i));
            assertEquals(0, sheet.getCellOffsetX(i));
            assertEquals(0, sheet.getCellOffsetY(i));
        }
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellWidth(8));
    }

    /**
     * A pivot given with the frames is kept; one that is not finite is refused.
     */
    @Test
    void testPivot()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, FRAMES, -1.0, 7.5);
        final ResourceKey other = new ResourceKey("sheets/other");

        assertEquals(-1.0, sheet.getPivotX());
        assertEquals(7.5, sheet.getPivotY());
        assertThrows(IllegalArgumentException.class, () -> group.add(other, IMAGE, FRAMES, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> group.add(other, IMAGE, FRAMES, 0.0, Double.POSITIVE_INFINITY));
        assertFalse(group.has(other));
    }

    /**
     * A cell outside the frames is refused by every per-cell getter.
     */
    @Test
    void testCellOutside()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, FRAMES);

        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellX(3));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellY(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellWidth(3));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellHeight(3));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellOffsetX(3));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellOffsetY(-1));
    }

    /**
     * A frame outside the image is refused with its index; nothing is added and the image is released.
     */
    @Test
    void testFrameOutsideImage()
    {
        final SheetFrames wide = new SheetFrames(8, 6, List.of(new SheetFrame(0, 0, 1, 1),
                                                               new SheetFrame(15, 0, 6, 6)));
        final SheetFrames high = new SheetFrames(8, 6, List.of(new SheetFrame(0, 5, 2, 6)));

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> group.add(SHEET, IMAGE, wide));
        assertTrue(exception.getMessage().startsWith("Sheet frame outside its image: sheets/frames: 1, "),
                   exception::getMessage);
        assertThrows(IllegalArgumentException.class, () -> group.add(SHEET, IMAGE, high));
        assertFalse(group.has(SHEET));
        assertEquals(0, cache.size());
        assertEquals(1, group.add(SHEET, IMAGE, new SheetFrames(8, 6, List.of(new SheetFrame(12, 4, 8, 6))))
                                .getCellCount());
    }

    /**
     * An id already in the group and a released group are refused.
     */
    @Test
    void testRefusals()
    {
        group.add(SHEET, IMAGE, FRAMES);

        assertThrows(IllegalStateException.class, () -> group.add(SHEET, IMAGE, FRAMES));
        assertEquals(1, cache.size());
        group.release();
        final ResourceKey other = new ResourceKey("sheets/other");
        assertThrows(IllegalStateException.class, () -> group.add(other, IMAGE, FRAMES));
        assertThrows(IllegalStateException.class, () -> group.add(other, IMAGE, FRAMES, 0.0, 0.0));
        assertEquals(0, cache.size());
    }

    /**
     * The grid font refuses a frame sheet, which a proportional font reads like any image.
     */
    @Test
    void testFontRefusesFrameSheet()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, FRAMES);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new BitmapFont(sheet, "AB", 8));
        assertEquals("Frame sheet not a font grid: sheets/frames", exception.getMessage());
        final BitmapFont proportional = new BitmapFont(sheet, 6, " A", new int[]
        {
            0, 0, 0, 0, 0, 0, 3, 12, 4, 3, 5, 0, 1, 4
        }, new int[0]);
        assertEquals(6, proportional.getLineHeight());
    }

    /**
     * The particles of a frame sheet take their frames among its cells.
     */
    @Test
    void testParticleFrames()
    {
        final SpriteSheet sheet = group.add(SHEET, IMAGE, FRAMES);
        final ParticleDefinition inside = new ParticleDefinitionBuilder().frames(0, 2, ParticleFrames.RANDOM).build();
        final ParticleDefinition outside = new ParticleDefinitionBuilder().frames(0, 3, ParticleFrames.RANDOM).build();
        final RandomSource random = new RandomSource(1L);

        try (ParticleEmitter emitter = new ParticleEmitter(inside, 1, random, sheet))
        {
            assertEquals(1, emitter.getCapacity());
        }
        assertThrows(IllegalArgumentException.class, () -> new ParticleEmitter(outside, 1, random, sheet));
    }
}
