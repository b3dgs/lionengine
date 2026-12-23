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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test {@link Theme}: the bands of the sky and their colors, anchored to the top of the frame or to the horizon, the
 * rows of the gradation by level line and their anchoring to the camera, the tints by group, the background and the
 * water it owns, and their release (REQ-RASTER-006, ADR-0439).
 */
final class ThemeTest
{
    /** A gradation of the middle source color from black at the level line 0 to white at the level line 32. */
    private static final String GRADATION = """
        "gradation": {"palette": "theme/palette.png", "band": 8,
                      "colors": [{"source": "#405060",
                                  "stops": [{"line": 0, "color": "#000000"}, {"line": 32, "color": "#FFFFFF"}]}]}
        """;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;

    /** The files. */
    private final ThemeFixture files = new ThemeFixture();
    /** The theme of the test, closed after it. */
    private Theme theme;

    /**
     * Creates the test.
     */
    ThemeTest()
    {
        super();
    }

    /**
     * Closes the theme.
     */
    @AfterEach
    void release()
    {
        if (theme != null)
        {
            theme.close();
        }
    }

    /**
     * Draws a frame of the theme.
     *
     * @return The entries, in presentation order.
     */
    private List<RecordedCommand> present()
    {
        files.commands.clear();
        theme.render(files.commands, 0.0, 0.0, ThemeFixture.WIDTH, ThemeFixture.HEIGHT);
        return files.present();
    }

    /**
     * Checks a band of the sky.
     *
     * @param band The entry of the band.
     * @param top The top line.
     * @param height The height.
     * @param argb The color.
     */
    static void assertBand(RecordedCommand band, int top, int height, int argb)
    {
        assertEquals(Theme.SKY_LAYER, band.getLayer());
        assertEquals(0.0F, band.getX());
        assertEquals((float) top, band.getY());
        assertEquals((float) ThemeFixture.WIDTH, band.getScaleX());
        assertEquals((float) height, band.getScaleY());
        assertEquals(argb, band.getTint(), Integer.toHexString(band.getTint()));
    }

    /**
     * The sky is drawn first, one band of the width of the frame per band of lines, each of the color interpolated on
     * its first line; the last band reaches the bottom of the frame; then the background.
     */
    @Test
    void testSky()
    {
        theme = files.create(ThemeFixture.FIRST, """
            "sky": {"band": 20, "stops": [{"line": 0, "color": "#000000"}, {"line": 40, "color": "#204080"}]},
            "background": "theme/hills.json"
            """);

        final List<RecordedCommand> frame = present();

        assertEquals(5, frame.size());
        assertBand(frame.get(0), 0, 20, OPAQUE);
        assertBand(frame.get(1), 20, 20, OPAQUE | 0x102040);
        assertBand(frame.get(2), 40, 8, OPAQUE | 0x204080);
        assertEquals(1, frame.get(3).getLayer());
        assertEquals(1.0F, frame.get(3).getAlpha());
    }

    /**
     * A sky anchored to the horizon counts its lines from the horizon of the background.
     */
    @Test
    void testSkyHorizon()
    {
        theme = files.create(ThemeFixture.FIRST, """
            "sky": {"anchor": "HORIZON", "band": 24,
                    "stops": [{"line": -100, "color": "#000000"}, {"line": -52, "color": "#3060C0"}]},
            "background": "theme/hills.json"
            """);

        final List<RecordedCommand> frame = present();

        assertBand(frame.get(0), 0, 24, OPAQUE);
        assertBand(frame.get(1), 24, 24, OPAQUE | 0x183060);
    }

    /**
     * At 4 bits, the color of every band is quantized: each component a multiple of 17.
     */
    @Test
    void testSkyColorDepth()
    {
        theme = files.create(ThemeFixture.FIRST, """
            "colorDepth": 4,
            "sky": {"stops": [{"line": 0, "color": "#000000"}, {"line": 47, "color": "#FF80C0"}]}
            """);

        final List<RecordedCommand> frame = present();

        assertEquals(ThemeFixture.HEIGHT, frame.size());
        for (final RecordedCommand band : frame)
        {
            final int tint = band.getTint();
            for (int shift = 0; shift <= 16; shift += 8)
            {
                assertEquals(0, (tint >>> shift & 0xFF) % 17, Integer.toHexString(tint));
            }
        }
        assertEquals(OPAQUE | 0xFF88BB, frame.get(ThemeFixture.HEIGHT - 1).getTint());
    }

    /**
     * The line palette holds the source colors, then one row per band of the gradation; the program takes the row of
     * the band of each level line from the camera line, the lines under the last band its row, so that the same colors
     * stay on the same level lines when the camera moves.
     */
    @Test
    void testGradation()
    {
        theme = files.create(ThemeFixture.FIRST, GRADATION);
        final LinePalette palette = theme.getLinePalette();
        final RasterPalette colors = palette.getPalette();
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);

        assertEquals(5, colors.getRowCount());
        assertEquals(ThemeFixture.MIDDLE, colors.getSource(1));
        assertEquals(0x000000, colors.getColor(1, 1));
        assertEquals(0x404040, colors.getColor(2, 1));
        assertEquals(0xFFFFFF, colors.getColor(5, 1));
        assertEquals(ThemeFixture.DARK, colors.getColor(3, 0));
        assertEquals(ThemeFixture.LIGHT, colors.getColor(3, 2));

        theme.apply(program, 10);
        assertEquals(10, program.getCameraY());
        assertEquals(2, program.getRow(0));
        assertEquals(2, program.getRow(5));
        assertEquals(3, program.getRow(6));
        assertEquals(5, program.getRow(29));
        assertEquals(5, program.getRow(ThemeFixture.HEIGHT - 1));
        assertTrue(palette.resolve(program));
        assertEquals(0x404040, palette.getColor(0, 1));
        assertEquals(0x808080, palette.getColor(6, 1));

        theme.apply(program, 18);
        assertEquals(3, program.getRow(0));
        assertEquals(4, program.getRow(6));
        palette.resolve(program);
        assertEquals(0x808080, palette.getColor(0, 1));

        program.clear();
        theme.apply(program, -8);
        assertEquals(LineProgram.NO_ROW, program.getRow(7));
        assertEquals(1, program.getRow(8));
    }

    /**
     * The tint of a group is the mask of its color and amount; a group the theme does not list has none.
     */
    @Test
    void testTints()
    {
        theme = files.create(ThemeFixture.FIRST, """
            "tints": [{"group": "enemies", "color": "#FF0000", "amount": 0.25}, {"group": "foreground", "color": "#00FF00"}]
            """);

        assertEquals(ColorTransform.NONE.withMask(0xFF0000, 0.25), theme.getTint("enemies"));
        assertEquals(ColorTransform.NONE.withMask(0x00FF00, 0.5), theme.getTint("foreground"));
        assertSame(ColorTransform.NONE, theme.getTint("background"));
        assertSame(ColorTransform.NONE, theme.getTint(null));
    }

    /**
     * A theme without sky, gradation or background draws nothing and writes nothing.
     */
    @Test
    void testEmpty()
    {
        theme = files.create(ThemeFixture.FIRST, "");
        final LineProgram program = new LineProgram(ThemeFixture.HEIGHT);

        assertTrue(present().isEmpty());
        theme.apply(program, 10);
        assertEquals(0, program.getCameraY());
        assertNull(theme.getLinePalette());
        assertNull(theme.getWater());
        assertNull(theme.getBackground());
        assertEquals(ThemeFixture.HEIGHT, theme.getLineCount());
    }

    /**
     * The theme advances its background and its time; it owns its water; the close releases the images, the line
     * palette and the texture of the sky, once, and the theme then refuses to be used.
     */
    @Test
    void testOwnership()
    {
        theme = files.create(ThemeFixture.FIRST, GRADATION + """
            , "sky": {"stops": [{"line": 0, "color": "#000000"}]},
            "background": "theme/hills.json",
            "water": "theme/pond.json"
            """);
        final int sky = present().get(0).getTexture();
        final int linePalette = theme.getLinePalette().getHandle();
        final Water water = theme.getWater();

        theme.update(0.5);
        theme.update(0.25);

        assertEquals(0.75, theme.getTime());
        assertEquals(200, water.getSurface());
        assertEquals(1, theme.getBackground().getDefinition().getParallaxCount());
        assertTrue(files.backend.isAlive(sky));
        assertNotNull(files.backend.getLinePalette(linePalette));
        assertEquals(1, files.cache.size());

        theme.close();
        theme.close();

        assertTrue(theme.isClosed());
        assertTrue(water.isClosed());
        assertFalse(files.backend.isAlive(sky));
        assertNull(files.backend.getLinePalette(linePalette));
        assertEquals(0, files.cache.size());
        final CommandBuffer commands = files.commands;
        assertThrows(IllegalStateException.class, () -> theme.render(commands, 0.0, 0.0, 1, 1));
        assertThrows(IllegalStateException.class, () -> theme.update(1.0));
        assertThrows(IllegalStateException.class, () -> theme.getTint("a"));
        assertThrows(IllegalStateException.class, theme::getLinePalette);
    }

    /**
     * A background whose image is missing fails the theme, and nothing stays loaded.
     */
    @Test
    void testMissingImage()
    {
        files.put(ThemeFixture.HILLS, """
            {"format": "lionengine.background", "version": 1,
             "parallax": [{"name": "hills", "image": "theme/none.png"}]}
            """);
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, "\"background\": \"theme/hills.json\"");

        assertThrows(ResourceException.class,
                     () -> new Theme(definition, files.cache, files.backend, ThemeFixture.HEIGHT));
        assertEquals(0, files.cache.size());
        assertFalse(files.backend.isAlive(1));
    }

    /**
     * A background whose image is corrupt fails the theme with the error of its decoder, and neither the texture of
     * the sky nor an image stays loaded.
     */
    @Test
    void testCorruptImage()
    {
        files.provider.put(new ResourceKey("theme/hills.png"), new byte[]
        {
            1, 2, 3
        });
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, "\"background\": \"theme/hills.json\"");

        assertThrows(ImageDecodingException.class,
                     () -> new Theme(definition, files.cache, files.backend, ThemeFixture.HEIGHT));
        assertEquals(0, files.cache.size());
        assertFalse(files.backend.isAlive(1));
    }

    /**
     * A background whose image exceeds the limit of the cache fails the theme, and the texture of the sky is released.
     */
    @Test
    void testCacheLimit()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, "\"background\": \"theme/hills.json\"");
        final ImageCache small = new ImageCache(files.resources, files.backend, 1L);

        assertThrows(IllegalStateException.class,
                     () -> new Theme(definition, small, files.backend, ThemeFixture.HEIGHT));
        assertEquals(0, small.size());
        assertFalse(files.backend.isAlive(1));
    }

    /**
     * The arguments are checked.
     */
    @Test
    void testArguments()
    {
        final ThemeDefinition definition = files.define(ThemeFixture.FIRST, "");
        final ImageCache cache = files.cache;
        final CommandBuffer commands = files.commands;

        assertThrows(IllegalArgumentException.class, () -> new Theme(null, cache, files.backend, 1));
        assertThrows(IllegalArgumentException.class, () -> new Theme(definition, null, files.backend, 1));
        assertThrows(IllegalArgumentException.class, () -> new Theme(definition, cache, null, 1));
        assertThrows(IllegalArgumentException.class, () -> new Theme(definition, cache, files.backend, 0));
        theme = new Theme(definition, cache, files.backend, ThemeFixture.HEIGHT);
        assertSame(definition, theme.getDefinition());
        assertThrows(IllegalArgumentException.class, () -> theme.render(null, 0.0, 0.0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> theme.render(commands, Double.NaN, 0.0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> theme.render(commands, 0.0, Double.NaN, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> theme.render(commands, 0.0, 0.0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> theme.render(commands, 0.0, 0.0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> theme.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> theme.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> theme.apply(null, 0));
    }
}
