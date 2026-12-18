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
package com.b3dgs.lionengine.examples.raster;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeDefinition;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ThemeGenerateExample} on the files packaged with the examples: the file the generator makes is the same
 * at every call, read by the loader in 4 bits per component, its sky going from the top color to the horizon color, its
 * gradation changing the eight source colors of the tiles, no tint (REQ-RASTER-007, REQ-DOC-001, ADR-0441).
 */
final class ThemeGenerateExampleTest
{
    /** Distance between two levels of a component at 4 bits. */
    private static final int LEVEL = 17;
    /** Source colors of the palette of the tiles. */
    private static final int COLORS = 8;

    /**
     * Checks that every component of a color is a multiple of 17: a color of 4 bits per component.
     *
     * @param rgb The color.
     */
    private static void assertFourBits(int rgb)
    {
        for (int shift = 0; shift <= 16; shift += 8)
        {
            assertEquals(0, (rgb >>> shift & 0xFF) % LEVEL, Integer.toHexString(rgb));
        }
    }

    /**
     * Test the generated theme: deterministic, read by the loader, built into a theme that draws its sky.
     */
    @Test
    void testGenerate()
    {
        final Resources resources = RasterArt.createResources();
        final byte[] file = ThemeGenerateExample.generate(resources);
        final ResourceKey key = new ResourceKey("raster/theme/generated.json");
        final StreamProvider served = new StreamProvider();
        served.register(key, () -> new ByteArrayInputStream(file));
        final ThemeDefinition definition = ThemeLoader.load(new Resources(served,
                                                                          new ClassPathProvider(RasterArt.class
                                                                                  .getClassLoader(), RasterArt.ROOT)),
                                                            key);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(ThemeFadeExample.WIDTH, ThemeFadeExample.HEIGHT, 256);

        assertArrayEquals(file, ThemeGenerateExample.generate(resources));
        assertEquals(ThemeGenerateExample.DEPTH, definition.getColorDepth());
        assertEquals(ThemeGenerateExample.PALETTE, definition.getPaletteKey());
        try (Theme theme = new Theme(definition,
                                     new ImageCache(resources, backend),
                                     backend,
                                     ThemeFadeExample.HEIGHT))
        {
            theme.render(commands, 0.0, 0.0, ThemeFadeExample.WIDTH, ThemeFadeExample.HEIGHT);
            backend.present(commands);
            final List<RecordedCommand> sky = backend.getLastFrame()
                                                     .stream()
                                                     .filter(entry -> entry.getLayer() == Theme.SKY_LAYER)
                                                     .toList();

            assertEquals(0xFF224488, sky.get(0).getTint());
            assertNotEquals(sky.get(0).getTint(), sky.get(sky.size() - 1).getTint());
            assertFourBits(sky.get(sky.size() - 1).getTint());
            assertEquals(ColorTransform.NONE, theme.getTint("enemies"));
            assertEquals(COLORS, theme.getLinePalette().getPalette().getColorCount());
            for (int column = 0; column < COLORS; column++)
            {
                assertFourBits(theme.getLinePalette().getPalette().getColor(1, column));
            }
        }
    }
}
