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
package com.b3dgs.lionengine.showcase.meadow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedLineTable;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Characterization of the render commands of the background of Fox Hop (REQ-FLOOR-001, REQ-SPRITE-012, ADR-0301,
 * background-file.md, batch 4): every field of every command of the frame, line table of the planes included, folded
 * into a checksum for the scrolls and the times of the menu and of the play scene. The checksums were taken on the
 * background built in code, then kept when it was built from {@code meadow/background.json}: a change of the look of
 * the background fails here.
 */
final class BackdropFingerprintTest
{
    /** The scrolls of the play scene, in pixels. */
    private static final double[] SCROLLS =
    {
        0.0, 123.5, 4000.0
    };
    /** The times of the animation, in seconds. */
    private static final double[] TIMES =
    {
        0.0, 7.3
    };
    /** The checksums of the play scene: for each time, then each scroll. */
    private static final long[] PLAY =
    {
        578648593L,
        3230829083L,
        2186804932L,
        820484569L,
        2438137245L,
        310909167L
    };
    /** The checksums of the menu: for each time, then each scroll, the parade over the background. */
    private static final long[] MENU =
    {
        1415641097L,
        3552839233L,
        3316279503L,
        4189020817L,
        4055761430L,
        555724073L
    };

    /** The renderer. */
    private RecordingBackend renderer;
    /** The images. */
    private Assets assets;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    BackdropFingerprintTest()
    {
        super();
    }

    /**
     * Loads the images.
     */
    @BeforeEach
    void load()
    {
        renderer = new RecordingBackend();
        assets = new Assets(Assets.createResources(), renderer.getTextureStore());
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 64);
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Folds the commands of the last frame into a checksum.
     *
     * @return The checksum of every field of every command, line tables included.
     */
    private long fingerprint()
    {
        final CRC32 crc = new CRC32();
        final List<RecordedCommand> frame = renderer.getLastFrame();
        crc.update(frame.size());
        for (final RecordedCommand command : frame)
        {
            final RecordedLineTable table = command.getLineTable();
            final String text = command.getTexture() + " " + command.getSourceX() + " " + command.getSourceY() + " "
                                + command.getSourceWidth() + " " + command.getSourceHeight() + " "
                                + Float.floatToIntBits(command.getX()) + " " + Float.floatToIntBits(command.getY())
                                + " " + Float.floatToIntBits(command.getScaleX()) + " "
                                + Float.floatToIntBits(command.getScaleY()) + " "
                                + Float.floatToIntBits(command.getRotation()) + " "
                                + Float.floatToIntBits(command.getPivotX()) + " "
                                + Float.floatToIntBits(command.getPivotY()) + " " + command.getTint() + " "
                                + Float.floatToIntBits(command.getAlpha()) + " " + command.getLayer() + " "
                                + command.getBlend() + " " + command.getNormalMap() + " " + command.getIndexMap()
                                + " " + command.getLinePalette() + " " + command.getLineWidth() + " "
                                + command.getLineWrap() + " " + command.getViewport() + " "
                                + (table == null ? "none" : table.hashCode() + " " + table.getLineCount());
            crc.update(text.getBytes(StandardCharsets.UTF_8));
        }
        return crc.getValue();
    }

    /**
     * Draws the background as the play scene does, at each scroll and each time, and returns the checksums.
     *
     * @param parade {@code true} to draw the parade of the menu over it, as the menu does.
     * @return The checksums, for each time, then each scroll.
     */
    private long[] draw(boolean parade)
    {
        final long[] sums = new long[TIMES.length * SCROLLS.length];
        int i = 0;
        for (final double time : TIMES)
        {
            final Backdrop backdrop = new Backdrop(assets, commands);
            backdrop.advance(time);
            for (final double scroll : SCROLLS)
            {
                commands.clear();
                backdrop.render(scroll);
                if (parade)
                {
                    backdrop.renderParade(scroll);
                }
                renderer.present(commands);
                sums[i++] = fingerprint();
            }
        }
        return sums;
    }

    /**
     * The commands of the play scene are those recorded before the background was read from its file.
     */
    @Test
    void testPlay()
    {
        assertEquals(Arrays.toString(PLAY), Arrays.toString(draw(false)));
    }

    /**
     * The commands of the menu, the parade over the background, are those recorded before the background was read
     * from its file.
     */
    @Test
    void testMenu()
    {
        assertEquals(Arrays.toString(MENU), Arrays.toString(draw(true)));
    }
}
