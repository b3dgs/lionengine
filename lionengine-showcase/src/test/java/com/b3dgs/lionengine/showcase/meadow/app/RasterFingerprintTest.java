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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedLineTable;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Characterization of the water of Fox Hop (REQ-RASTER-001 to REQ-RASTER-004, ADR-0301, background-file.md, "Fox Hop"):
 * for cameras and times, the row of every line of the tiles, the colors of the line palettes of the tiles, the fox and
 * the monsters, the surface line, the shift of every line, and every field of every command and stage of the water,
 * folded into a checksum. The checksums were taken on the water built from constants, then kept when it was built from
 * {@code meadow/water.json}; they were taken again, the commands the same but for the numbers of their textures, when
 * the assets stopped loading the images of the background: a change of the look of the water fails here.
 */
final class RasterFingerprintTest
{
    /** The cameras: the world line shown by the top of the frame. */
    private static final int[] CAMERAS =
    {
        -10, 0, 100, 120, 130, 140
    };
    /** The times, in seconds: the rest, the high tide, the low tide, and others. */
    private static final double[] TIMES =
    {
        0.0, 1.5, 4.5, 7.3, 100.1
    };
    /** The checksums: for each camera, then each time. */
    private static final long[] SUMS =
    {
        3191521861L,
        3191521861L,
        3191521861L,
        3191521861L,
        3191521861L,
        509460244L,
        509460244L,
        509460244L,
        509460244L,
        509460244L,
        284331843L,
        1587969839L,
        2269483846L,
        1280401053L,
        238657106L,
        295149847L,
        1403377506L,
        3410149395L,
        1138908059L,
        1953498092L,
        3577583999L,
        3776054932L,
        425279656L,
        3431353647L,
        982067865L,
        2044483708L,
        3935409556L,
        3345737500L,
        1346654115L,
        3178158299L
    };

    /** The renderer. */
    private RecordingBackend renderer;
    /** The images. */
    private Assets assets;
    /** The effects. */
    private Raster raster;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    RasterFingerprintTest()
    {
        super();
    }

    /**
     * Loads the images and creates the effects.
     */
    @BeforeEach
    void load()
    {
        renderer = new RecordingBackend();
        assets = new Assets(Assets.createResources(), renderer.getTextureStore());
        raster = Raster.create(Assets.createResources(), assets, renderer.getTextureStore());
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 64);
    }

    /**
     * Releases the effects and the images.
     */
    @AfterEach
    void release()
    {
        raster.close();
        assets.release();
    }

    /**
     * Folds the last frame and the rows and shifts of the effects into a checksum.
     *
     * @param crc The checksum.
     */
    private void fold(CRC32 crc)
    {
        final StringBuilder text = new StringBuilder();
        text.append(raster.getWaterLine());
        for (int line = 0; line < Game.HEIGHT; line++)
        {
            text.append(' ')
                .append(raster.getRow(line))
                .append(':')
                .append(raster.getShift(line))
                .append(':')
                .append(raster.getFox().getRow(line))
                .append(':')
                .append(raster.getMonsters().getRow(line));
        }
        text.append(Arrays.toString(renderer.getLineColors(raster.getPalette().getHandle())))
            .append(Arrays.toString(renderer.getLineColors(raster.getFox().getPalette().getHandle())))
            .append(Arrays.toString(renderer.getLineColors(raster.getMonsters().getPalette().getHandle())));
        crc.update(text.toString().getBytes(StandardCharsets.UTF_8));
        final List<RecordedCommand> frame = renderer.getLastFrame();
        crc.update(frame.size());
        for (final RecordedCommand command : frame)
        {
            crc.update(describe(command).getBytes(StandardCharsets.UTF_8));
        }
        for (final RecordedStage stage : renderer.getStages(renderer.getFrameCount() - 1))
        {
            final RecordedLineTable table = stage.lineTable();
            final StringBuilder rows = new StringBuilder();
            rows.append(stage.kind()).append(' ').append(stage.layer());
            for (int line = 0; line < table.getLineCount(); line++)
            {
                rows.append(' ')
                    .append(table.getSourceRow(line))
                    .append(':')
                    .append(table.getStart(line))
                    .append(':')
                    .append(table.getStep(line));
            }
            crc.update(rows.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Describes every field of a command. The water draws a white pixel, where it stretched the white image of the
     * game when the checksums were recorded: the pixel is described as that image stretched to the same rectangle.
     *
     * @param command The command, a rectangle of the water.
     * @return The description.
     */
    private String describe(RecordedCommand command)
    {
        assertEquals(1, renderer.getTextureWidth(command.getTexture()));
        assertEquals(1, renderer.getTextureHeight(command.getTexture()));
        final Image white = assets.getWhite();
        final float scaleX = (float) ((double) command.getScaleX() / white.getWidth());
        final float scaleY = (float) ((double) command.getScaleY() / white.getHeight());
        return white.getTexture() + " " + white.getTextureX() + " " + white.getTextureY() + " "
               + white.getWidth() + " " + white.getHeight() + " "
               + Float.floatToIntBits(command.getX()) + " " + Float.floatToIntBits(command.getY()) + " "
               + Float.floatToIntBits(scaleX) + " " + Float.floatToIntBits(scaleY) + " "
               + Float.floatToIntBits(command.getRotation()) + " " + command.getTint() + " "
               + Float.floatToIntBits(command.getAlpha()) + " " + command.getLayer() + " " + command.getBlend() + " "
               + command.getIndexMap() + " " + command.getLinePalette();
    }

    /**
     * Resolves and draws the water at each camera and each time, and returns the checksums.
     *
     * @return The checksums, for each camera, then each time.
     */
    private long[] draw()
    {
        final long[] sums = new long[CAMERAS.length * TIMES.length];
        int i = 0;
        for (final int camera : CAMERAS)
        {
            for (final double time : TIMES)
            {
                commands.clear();
                raster.resolve(camera, time);
                raster.renderWater(commands);
                renderer.present(commands);
                final CRC32 crc = new CRC32();
                fold(crc);
                sums[i++] = crc.getValue();
            }
        }
        return sums;
    }

    /**
     * The rows, the shifts, the colors and the commands of the water are those recorded before the water was read from
     * its file.
     */
    @Test
    void testWater()
    {
        assertEquals(Arrays.toString(SUMS), Arrays.toString(draw()));
    }
}
