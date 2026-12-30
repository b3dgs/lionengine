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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.Canvas;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;
import com.b3dgs.lionengine.examples.audio.BeepExample;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.take.TakeEncoder;
import com.b3dgs.lionengine.testsupport.take.TakeFormat;
import com.b3dgs.lionengine.testsupport.take.TakeRecorder;

/**
 * Records a take of a game played without a window, as the recorder of a trailer does: the game is stepped at a fixed
 * rate, each step drawn by the AWT renderer into an image in memory, captured and given to a {@link TakeRecorder} with
 * the sound a {@link SoftwareMixer} mixed for that step and a mark of what happened (REQ-TEST-001, REQ-DOC-001).
 */
final class TakeRecordingTest
{
    /** Steps of the game per second. */
    private static final int RATE = 60;
    /** Sound frames per second. */
    private static final int SOUND_RATE = 48_000;
    /** Steps played before the take starts. */
    private static final int FIRST = 5;
    /** Steps recorded. */
    private static final int STEPS = 30;
    /** Length of the header of a WAV file. */
    private static final int HEADER = 44;

    /**
     * An encoder that writes the frames as they come, in place of the {@code ffmpeg} of a real take.
     */
    private static final class RawEncoder implements TakeEncoder
    {
        @Override
        public OutputStream start(TakeFormat format, Path video) throws IOException
        {
            return Files.newOutputStream(video);
        }

        @Override
        public void end()
        {
            // Nothing to wait for.
        }
    }

    /**
     * Reads a pixel of a frame of the take.
     *
     * @param frames The frames.
     * @param frame The frame.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The pixel, as {@code 0xAARRGGBB}.
     */
    private static int pixel(ByteBuffer frames, int frame, int x, int y)
    {
        final int pixels = MovingRectangleDesktop.WIDTH * MovingRectangleDesktop.HEIGHT;
        return frames.getInt((frame * pixels + y * MovingRectangleDesktop.WIDTH + x) * TakeFormat.PIXEL_BYTES);
    }

    /**
     * Thirty steps of the moving square with a beep: the video holds thirty frames in which the square moves, the sound
     * half a second that is not silent, the marks the start of the beep.
     *
     * @param folder The folder of the take.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testTake(@TempDir Path folder) throws IOException
    {
        final HeadlessPlatform platform = new HeadlessPlatform(MovingRectangleDesktop.WIDTH,
                                                               MovingRectangleDesktop.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final CommandBuffer commands = new CommandBuffer(MovingRectangleDesktop.WIDTH, MovingRectangleDesktop.HEIGHT, 2);
        final MovingRectangle square = new MovingRectangle(backend.getTextureStore(),
                                                           commands,
                                                           MovingRectangleDesktop.WIDTH,
                                                           MovingRectangleDesktop.HEIGHT);
        final TakeFormat format = new TakeFormat(MovingRectangleDesktop.WIDTH,
                                                 MovingRectangleDesktop.HEIGHT,
                                                 RATE,
                                                 SOUND_RATE);
        // one mix is the sound of one step
        final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 4, SOUND_RATE, format.getSoundFrames());
        final int[] pixels = new int[format.getPixels()];
        final byte[] mixed = new byte[mixer.getBufferBytes()];
        final double start;
        final double end;

        square.enter();
        try (TakeRecorder take = new TakeRecorder(format, folder.resolve("square"), new RawEncoder()))
        {
            for (int step = 0; step < FIRST + STEPS; step++)
            {
                if (step == FIRST)
                {
                    BeepExample.play(mixer, BeepExample.beep(440.0, 1.0, SOUND_RATE), voice ->
                    {
                        // The end of the beep is not used.
                    });
                    take.mark(step, "beep", "440 Hz");
                }
                square.update(1.0 / RATE);
                mixer.mix(mixed);
                if (step >= FIRST)
                {
                    commands.clear();
                    square.render(1.0, 0.0);
                    backend.present(commands);
                    backend.capture(FrameSource.LOGICAL, pixels);
                    take.addFrame(pixels);
                    take.addSound(mixed, mixed.length);
                }
            }
            assertEquals(STEPS, take.getFrames());
        }
        end = square.getX();
        start = end - (STEPS - 1) * MovingRectangle.SPEED / RATE;
        square.exit();
        mixer.close();

        final ByteBuffer frames = ByteBuffer.wrap(Files.readAllBytes(folder.resolve("square.mkv")))
                                            .order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(STEPS * format.getPixels() * TakeFormat.PIXEL_BYTES, frames.capacity());
        final int centerY = MovingRectangleDesktop.HEIGHT / 2;
        assertEquals(MovingRectangle.COLOR, pixel(frames, 0, (int) Math.round(start) + 1, centerY));
        assertEquals(MovingRectangle.COLOR, pixel(frames, STEPS - 1, (int) Math.round(end) + 1, centerY));
        assertNotEquals(MovingRectangle.COLOR, pixel(frames, STEPS - 1, (int) Math.round(start) + 1, centerY));

        final byte[] sound = Files.readAllBytes(folder.resolve("square.wav"));
        assertEquals(HEADER + STEPS * mixed.length, sound.length);
        int loud = 0;
        for (int index = HEADER; index < sound.length; index++)
        {
            if (sound[index] != 0)
            {
                loud++;
            }
        }
        assertNotEquals(0, loud);
        assertEquals(List.of(FIRST + "\tbeep\t440 Hz"), Files.readAllLines(folder.resolve("square.tsv")));
    }
}
