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
package com.b3dgs.lionengine.verification.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.AbstractCollection;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.StringJoiner;
import java.util.concurrent.FutureTask;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.WavDecoder;
import com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.web.BrowserImageDecoder;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.web.WebFiles;
import com.b3dgs.lionengine.resources.web.WebSaves;

/**
 * Checks of what the engine asks of the browser and of the Java library beside the display: files, images, saves, and
 * the classes that {@code classlib-web} adds.
 */
final class BrowserChecks
{
    /** Name of the game. */
    static final String GAME = "verification";
    /** Digest of the text {@code abc}, given by the standard FIPS 180-4. */
    private static final String DIGEST = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    /** Size of a large direct buffer, in bytes: the pixels of a texture of 2,048 pixels by side. */
    private static final int DIRECT_BYTES = 2_048 * 2_048 * Integer.BYTES;
    /** Time left to a thread to fall asleep, in milliseconds. */
    private static final long SLEEP_MILLIS = 50L;
    /** Longest time to wake a thread, in milliseconds. */
    private static final long WAKE_MILLIS = 2_000L;

    /**
     * Runs the checks.
     *
     * @param list The results.
     * @param files The files of the page.
     */
    static void run(Checklist list, WebFiles files)
    {
        final Resources resources = new Resources(files);
        list.run("PNG decoded by the engine", () -> decodePng(resources));
        list.run("JPEG decoded by the browser", () -> decodeJpeg(resources));
        list.run("MP3 decoded by the engine", () -> decodeMp3(resources));
        list.run("TrueType font drawn as on the Java machine", () -> FontChecks.load(resources));
        list.run("Arabic and Hindi shaped as on the Java machine", () -> FontChecks.shape(resources));
        list.run("invalid image refused", BrowserChecks::refuseImage);
        list.run("absent file refused", () -> refuseFile(files));
        list.run("save written and read again", BrowserChecks::save);
        list.run("digest", BrowserChecks::digest);
        list.run("joiner", () -> new StringJoiner("-", "[", "]").add("a").add("b").toString());
        list.run("deque", BrowserChecks::removeFromDeque);
        list.run("large direct buffer", BrowserChecks::fillDirect);
        list.run("task of another thread", BrowserChecks::await);
        list.run("sleeping thread woken", BrowserChecks::wake);
    }

    /**
     * Removes the elements of the second half of a deque.
     *
     * @return The elements left.
     */
    private static Object removeFromDeque()
    {
        final Deque<String> deque = new ArrayDeque<>(List.of("a", "b", "c", "d", "e", "f"));
        deque.removeIf(element -> element.compareTo("c") > 0);
        final String left = deque.toString();
        if (!"[a, b, c]".equals(left))
        {
            throw new IllegalStateException(left);
        }
        return left;
    }

    /**
     * Writes at the end of a large direct buffer, in the memory the page has from its start: a browser may refuse more,
     * and the page of this check always does.
     *
     * @return The size of the buffer, in bytes.
     */
    private static Object fillDirect()
    {
        final ByteBuffer buffer = ByteBuffer.allocateDirect(DIRECT_BYTES);
        final int last = DIRECT_BYTES - 1;
        buffer.put(last, (byte) 1);
        if (buffer.get(last) != 1)
        {
            throw new IllegalStateException("The end of the buffer is not kept");
        }
        return DIRECT_BYTES;
    }

    /**
     * Decodes a PNG, whose data is compressed.
     *
     * @param resources The resources.
     * @return Its size.
     * @throws Exception If it fails.
     */
    private static Object decodePng(Resources resources) throws Exception
    {
        try (InputStream input = resources.open(new ResourceKey("runner.png")))
        {
            final PixelBuffer pixels = new PngDecoder().decode(input);
            return pixels.getWidth() + " x " + pixels.getHeight();
        }
    }

    /**
     * Decodes a JPEG.
     *
     * @param resources The resources.
     * @return Its size.
     * @throws Exception If it fails.
     */
    private static Object decodeJpeg(Resources resources) throws Exception
    {
        try (InputStream input = resources.open(new ResourceKey("desert.jpg")))
        {
            final PixelBuffer pixels = new BrowserImageDecoder().decode(input);
            final int top = pixels.getPixel(0, 0);
            require(top >>> 24 == 0xFF, "not opaque");
            require(top != pixels.getPixel(0, pixels.getHeight() - 1), "same sky and ground");
            return pixels.getWidth() + " x " + pixels.getHeight() + ", first pixel " + Integer.toHexString(top);
        }
    }

    /**
     * Decodes an MP3 file and compares it with its decoding by ffmpeg.
     *
     * @param resources The resources.
     * @return Its format and its number of frames.
     * @throws Exception If it fails.
     */
    private static Object decodeMp3(Resources resources) throws Exception
    {
        try (InputStream input = resources.open(new ResourceKey("stereo-44100.mp3"));
             InputStream reference = resources.open(new ResourceKey("stereo-44100.reference.wav")))
        {
            final PcmBuffer sound = new Mp3Decoder().decode(input);
            final PcmBuffer expected = new WavDecoder().decode(reference);
            require(sound.getFormat().equals(expected.getFormat()), "other format");
            require(sound.getFrames() == expected.getFrames(), sound.getFrames() + " frames");
            final short[] samples = new short[sound.getFrames() * sound.getFormat().channels()];
            final short[] others = new short[samples.length];
            sound.readFrames(0, samples, 0, sound.getFrames());
            expected.readFrames(0, others, 0, expected.getFrames());
            for (int i = 0; i < samples.length; i++)
            {
                require(Math.abs(samples[i] - others[i]) <= 1, "sample " + i + ": " + samples[i] + ", " + others[i]);
            }
            return sound.getFormat() + ", " + sound.getFrames() + " frames";
        }
    }

    /**
     * Decodes bytes that are no image.
     *
     * @return The error message.
     * @throws IOException Never.
     */
    private static Object refuseImage() throws IOException
    {
        try
        {
            new BrowserImageDecoder().decode(new ByteArrayInputStream(new byte[]
            {
                1, 2, 3
            }));
        }
        catch (final ImageDecodingException exception)
        {
            return exception.getMessage();
        }
        throw new IllegalStateException("decoded");
    }

    /**
     * Opens a file the page does not list.
     *
     * @param files The files.
     * @return The reason.
     * @throws IOException Never.
     */
    private static Object refuseFile(WebFiles files) throws IOException
    {
        try (InputStream input = files.open(new ResourceKey("absent.png")))
        {
            throw new IllegalStateException("opened, " + input.available());
        }
        catch (final ResourceException exception)
        {
            require(exception.getReason() == ResourceException.Reason.MISSING, "other reason");
            return exception.getReason();
        }
    }

    /**
     * Opens the saves.
     *
     * @return The saves.
     */
    private static SaveStore openSaves()
    {
        return WebSaves.openOrOff(GAME, new Log((level, message, error) -> require(level != LogLevel.WARNING, "off")),
                                  SaveStore.DEFAULT_READ_LIMIT);
    }

    /**
     * Writes a save and reads it from another store.
     *
     * @return The number of bytes.
     */
    private static Object save()
    {
        final ResourceKey key = new ResourceKey("slots/one.bin");
        final byte[] data = "Saved in the browser: \u00e9".getBytes(StandardCharsets.UTF_8);
        openSaves().write(key, data);
        final SaveStore saves = openSaves();
        final byte[] read = saves.read(key, (name, content) -> content);
        require(!saves.isOff(), "saves off");
        require(Arrays.equals(data, read), "other content");
        require(saves.list("slots").size() == 1, "other list");
        saves.delete(key);
        require(saves.list("slots").isEmpty(), "not deleted");
        return read.length;
    }

    /**
     * Computes a known digest.
     *
     * @return The digest.
     * @throws Exception If it fails.
     */
    private static Object digest() throws Exception
    {
        final byte[] digest = MessageDigest.getInstance("SHA-256").digest("abc".getBytes(StandardCharsets.UTF_8));
        final String text = new BigInteger(1, digest).toString(16);
        require(DIGEST.equals(text), text);
        return text;
    }

    /**
     * Waits for the result of another thread.
     *
     * @return The result.
     * @throws Exception If it fails.
     */
    private static Object await() throws Exception
    {
        final FutureTask<String> task = new FutureTask<>(() ->
        {
            Thread.sleep(1L);
            return "done";
        });
        new Thread(task).start();
        return task.get();
    }

    /**
     * Wakes a thread that waits on a monitor, in an application with a collection whose size may wait: the monitor must
     * be free meanwhile, else nothing ever wakes the thread.
     *
     * @return The elements counted.
     * @throws InterruptedException Never.
     */
    private static Object wake() throws InterruptedException
    {
        final Collection<String> items = new SharedItems();
        require(!items.isEmpty(), "no element");
        final boolean[] state = new boolean[2];
        final Thread sleeper = new Thread(() ->
        {
            synchronized (state)
            {
                while (!state[0])
                {
                    sleep(state);
                }
                state[1] = true;
            }
        });
        sleeper.start();
        Thread.sleep(SLEEP_MILLIS);
        final Thread waker = new Thread(() ->
        {
            synchronized (state)
            {
                state[0] = true;
                state.notifyAll();
            }
        });
        waker.start();
        // Never by the monitor, which this thread would wait for too.
        waker.join(WAKE_MILLIS);
        sleeper.join(WAKE_MILLIS);
        require(state[1], "never woken");
        return items;
    }

    /**
     * Waits on a monitor the calling thread holds.
     *
     * @param monitor The monitor.
     */
    private static void sleep(Object monitor)
    {
        try
        {
            monitor.wait();
        }
        catch (@SuppressWarnings("unused") final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Fails unless a condition holds.
     *
     * @param condition The condition.
     * @param message What is wrong otherwise.
     */
    private static void require(boolean condition, String message)
    {
        if (!condition)
        {
            throw new IllegalStateException(message);
        }
    }

    /**
     * Private constructor.
     */
    private BrowserChecks()
    {
        super();
    }

    /**
     * Collection counted under its monitor, as one that threads share: its size may wait.
     */
    private static final class SharedItems extends AbstractCollection<String>
    {
        /** The elements. */
        private final List<String> items = List.of("a", "b");

        /**
         * Creates the collection.
         */
        SharedItems()
        {
            super();
        }

        @Override
        public synchronized int size()
        {
            return items.size();
        }

        @Override
        public Iterator<String> iterator()
        {
            return items.iterator();
        }
    }
}
