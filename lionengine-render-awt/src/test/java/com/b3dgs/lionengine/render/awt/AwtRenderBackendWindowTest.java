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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Canvas;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TestHqxRules;

/**
 * Test of the AWT renderer in a real window of the AWT platform (platform test, REQ-PLATFORM-001, REQ-FE-003).
 */
@Tag(AwtRenderFixtures.PLATFORM)
final class AwtRenderBackendWindowTest
{
    /** Logical frame width. */
    private static final int WIDTH = 32;
    /** Logical frame height. */
    private static final int HEIGHT = 24;
    /** Longest wait for the frames, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Pause between two checks of the surface size, in nanoseconds. */
    private static final long CHECK_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);

    /**
     * Skips the tests without display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /**
     * Waits until the loop has presented a number of frames.
     *
     * @param driver The driver.
     * @param frames The number of frames.
     */
    private static void await(PresentingDriver driver, int frames)
    {
        final long end = System.nanoTime() + TIMEOUT;
        while (driver.getFrames() < frames)
        {
            assertTrue(System.nanoTime() < end, "Frames not presented in time");
            Thread.onSpinWait();
        }
    }

    /**
     * Waits until the platform has the surface size, which it takes from the resize event of the canvas. The window
     * system delivers that event after the resize, so frames presented before it are drawn with the earlier size. The
     * surface size is written by the loop thread before it presents a frame: the volatile frame counter is read before
     * each check, which makes the size visible to this thread.
     *
     * @param platform The platform.
     * @param driver The driver, whose frame counter is read.
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     * @return The number of frames presented when the surface size was found.
     */
    private static int awaitSurface(AwtPlatform platform, PresentingDriver driver, int width, int height)
    {
        final long end = System.nanoTime() + TIMEOUT;
        int frames = driver.getFrames();
        while (platform.getSurfaceWidth() != width || platform.getSurfaceHeight() != height)
        {
            assertTrue(System.nanoTime() < end, "Surface size not received in time");
            LockSupport.parkNanos(CHECK_NANOS);
            frames = driver.getFrames();
        }
        return frames;
    }

    /**
     * Resizes the window so that the canvas has a size, and waits for the AWT event thread.
     *
     * @param canvas The canvas.
     * @param width The canvas width in AWT units.
     * @param height The canvas height in AWT units.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    private static void resize(Canvas canvas, int width, int height)
            throws InterruptedException, InvocationTargetException
    {
        EventQueue.invokeAndWait(() ->
        {
            final Frame window = (Frame) canvas.getParent();
            final Insets insets = window.getInsets();
            window.setSize(width + insets.left + insets.right, height + insets.top + insets.bottom);
            window.validate();
        });
        EventQueue.invokeAndWait(() ->
        {
            // Processes the resize events queued before.
        });
    }

    /**
     * Presents a frame whose left half is red and right half green in a window of 3 by 2 logical frames, stops the
     * loop, checks the window closed, and returns the last capture of the surface, read through the renderer (ADR-0199).
     *
     * @param request The initial display request.
     * @return The last capture of the surface, {@code null} if the scale of the screen is not 1.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    private static Surface capture(DisplayRequest request) throws InterruptedException, InvocationTargetException
    {
        final Shown shown = present(request, false);
        return shown == null ? null : shown.surface();
    }

    /**
     * Presents a frame whose left half is red and right half green in a window of 3 by 2 logical frames, capturing the
     * surface after each present, stops the loop, checks the window closed, and returns the last capture. When
     * {@code recorded}, the renderer draws through a {@link FrameRecorder} too, and the frame it handed to its buffer
     * strategy is returned with the capture.
     *
     * @param request The initial display request.
     * @param recorded {@code true} to record the frame handed to the buffer strategy.
     * @return The last capture, {@code null} if the scale of the screen is not 1.
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    private static Shown present(DisplayRequest request, boolean recorded)
            throws InterruptedException, InvocationTargetException
    {
        final AwtPlatform platform = new AwtPlatform(WIDTH, HEIGHT, request, AwtRenderFixtures.SINK);
        final FrameRecorder recorder = recorded ? new FrameRecorder(platform) : null;
        final AwtRenderBackend backend = new AwtRenderBackend(recorded ? recorder.attach() : platform);
        backend.registerHqx(new TestHqxRules());
        platform.attach(backend);
        final int[] pixels = new int[WIDTH * HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = i % WIDTH < WIDTH / 2 ? 0xFFFF0000 : 0xFF00FF00;
        }
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.add(backend.getTextureStore().create(WIDTH, HEIGHT, pixels), 0, 0, WIDTH, HEIGHT);
        final InboxSpy inbox = new InboxSpy();
        final int[][] captured = new int[1][];
        final PresentingDriver driver = new PresentingDriver(inbox, () ->
        {
            backend.present(commands);
            final int size = platform.getSurfaceWidth() * platform.getSurfaceHeight();
            if (captured[0] == null || captured[0].length != size)
            {
                captured[0] = new int[size];
            }
            backend.capture(FrameSource.SURFACE, captured[0]);
        });
        final Thread game = new Thread(() -> platform.start(driver, inbox));
        game.start();
        await(driver, 3);

        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final double scale = canvas.getGraphicsConfiguration().getDefaultTransform().getScaleX();
        final boolean checked = Double.compare(scale, 1.0) == 0;
        if (checked)
        {
            resize(canvas, 3 * WIDTH, 2 * HEIGHT);
            await(driver, awaitSurface(platform, driver, 3 * WIDTH, 2 * HEIGHT) + 5);
        }
        driver.stop();
        game.join(TimeUnit.NANOSECONDS.toMillis(TIMEOUT));
        assertFalse(game.isAlive());
        if (!checked)
        {
            return null;
        }
        return new Shown(recorded ? recorder.getShown() : null,
                         new Surface(captured[0], platform.getSurfaceWidth()));
    }

    /**
     * The logical frame is scaled into the window with the presentation geometry, black outside it; the stop closes
     * the window.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    @Test
    void testPresent() throws InterruptedException, InvocationTargetException
    {
        final Surface screen = capture(AwtRenderFixtures.REQUEST);
        assumeTrue(screen != null, "Pixel checks written for a scale of 1");

        assertEquals(3 * WIDTH, screen.width());
        // FIT: a scale of 2, the frame of 64 by 48 pixels centered, black bars of 16 pixels on the sides.
        assertEquals(0xFF000000, screen.get(WIDTH / 4, HEIGHT));
        assertEquals(0xFFFF0000, screen.get(WIDTH / 2 + 2, HEIGHT));
        assertEquals(0xFF00FF00, screen.get(WIDTH / 2 + WIDTH + 30, HEIGHT));
        assertEquals(0xFF000000, screen.get(3 * WIDTH - 2, HEIGHT));
        // NONE: the edge between the halves is sharp.
        assertEquals(0xFFFF0000, screen.get(WIDTH / 2 + WIDTH - 1, HEIGHT));
        assertEquals(0xFF00FF00, screen.get(WIDTH / 2 + WIDTH, HEIGHT));
    }

    /**
     * With bilinear filtering, the edge between the red and green halves mixes both colors (ADR-0063).
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    @Test
    void testPresentBilinear() throws InterruptedException, InvocationTargetException
    {
        final Surface screen = capture(new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of(OutputFilter.BILINEAR)));
        assumeTrue(screen != null, "Pixel checks written for a scale of 1");

        final int edge = screen.get(WIDTH / 2 + WIDTH - 1, HEIGHT);
        assertTrue((edge >> 16 & 0xFF) > 0 && (edge >> 8 & 0xFF) > 0, Integer.toHexString(edge));
        assertEquals(0xFFFF0000, screen.get(WIDTH / 2 + 2, HEIGHT));
    }

    /**
     * A capture of the surface in a real window gives the frame the renderer handed to its buffer strategy, drawn into
     * an image of the graphics configuration of the window, within 2 units per channel, for each scaling filter and
     * the CRT (ADR-0199, REQ-FE-004). This is the one test that keeps the {@link FrameRecorder}: it checks the capture
     * against the buffer strategy itself, which no other read can do.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the resize fails.
     */
    @Test
    void testCaptureIsShown() throws InterruptedException, InvocationTargetException
    {
        for (final OutputFilter filter : List.of(OutputFilter.NONE,
                                                 OutputFilter.BILINEAR,
                                                 OutputFilter.HQ2X,
                                                 OutputFilter.HQ3X,
                                                 OutputFilter.CRT))
        {
            final Shown shown = present(new DisplayRequest(ScreenMode.WINDOWED,
                                                           null,
                                                           null,
                                                           ScalingPolicy.FIT,
                                                           List.of(filter)),
                                        true);
            assumeTrue(shown != null, "Pixel checks written for a scale of 1");

            final BufferedImage image = shown.image();
            final int[] surface = shown.surface().pixels();
            final int width = image.getWidth();
            assertEquals(width * image.getHeight(), surface.length);
            for (int i = 0; i < surface.length; i++)
            {
                final int expected = image.getRGB(i % width, i / width);
                final int actual = surface[i];
                assertEquals(0xFF, actual >>> 24);
                for (int shift = 0; shift < 24; shift += 8)
                {
                    final int difference = Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF));
                    final int index = i;
                    assertTrue(difference <= 2,
                               () -> filter + " at " + index + ": " + Integer.toHexString(actual) + " instead of "
                                     + Integer.toHexString(expected));
                }
            }
        }
    }

    /**
     * The pixels of a capture of the surface.
     *
     * @param pixels The pixels, {@code 0xAARRGGBB} from the top-left corner.
     * @param width The surface width, the stride.
     */
    private record Surface(int[] pixels, int width)
    {
        /**
         * Returns a pixel.
         *
         * @param x The horizontal position.
         * @param y The vertical position.
         * @return The color.
         */
        int get(int x, int y)
        {
            return pixels[y * width + x];
        }
    }

    /**
     * The last capture of the surface, and the frame recorded from the buffer strategy.
     *
     * @param image The frame handed to the buffer strategy, of the surface size, {@code null} if not recorded.
     * @param surface The capture of the surface after the same present.
     */
    private record Shown(BufferedImage image, Surface surface)
    {
        // Values only.
    }

    /**
     * Loop driver delivering the inbox and presenting one frame per iteration until stopped; thread-safe.
     */
    private static final class PresentingDriver implements LoopDriver
    {
        /** Inbox delivered at each iteration. */
        private final InboxSpy inbox;
        /** Presentation of a frame. */
        private final Runnable present;
        /** Number of frames presented. */
        private volatile int frames;
        /** {@code true} once a stop is requested. */
        private volatile boolean stopRequested;

        /**
         * Creates the driver.
         *
         * @param inbox The inbox delivered at each iteration.
         * @param present The presentation of a frame.
         */
        PresentingDriver(InboxSpy inbox, Runnable present)
        {
            this.inbox = inbox;
            this.present = present;
        }

        /**
         * Returns the number of frames presented.
         *
         * @return The number of frames.
         */
        int getFrames()
        {
            return frames;
        }

        @Override
        public void iterate()
        {
            inbox.deliverAll();
            present.run();
            frames = frames + 1;
        }

        @Override
        public boolean isRunning()
        {
            return !stopRequested;
        }

        @Override
        public void pause()
        {
            // Not used by this test.
        }

        @Override
        public void resume()
        {
            // Not used by this test.
        }

        @Override
        public void dropLag()
        {
            // Not used by this test.
        }

        @Override
        public void stop()
        {
            stopRequested = true;
        }

        @Override
        public void setTimeScale(double scale)
        {
            // Not used by this test.
        }
    }
}
