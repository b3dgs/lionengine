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
package com.b3dgs.lionengine.verification.ios;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.WavDecoder;
import com.b3dgs.lionengine.audio.codec.mp3.Mp3Decoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.ios.CoreGraphicsDecoder;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Checks of what the engine asks of the system beside the display: files, resources, images and sockets.
 */
final class SystemChecks
{
    /** Folder of the images of the example {@code DesertRun}. */
    private static final String IMAGES = "com/b3dgs/lionengine/examples/graphics/desert";
    /** Folder of the MP3 file, of the tests of its decoder. */
    private static final String SOUNDS = "com/b3dgs/lionengine/audio/codec/mp3";
    /** Rounds of the wait for a datagram. */
    private static final int ROUNDS = 200;
    /** Wait between two rounds in milliseconds. */
    private static final long WAIT = 10L;
    /** Value sent. */
    private static final int VALUE = 0x4C494F4E;

    /**
     * Runs the checks.
     *
     * @param list The results.
     * @param saves The saves of the application.
     */
    static void run(Checklist list, SaveStore saves)
    {
        list.run("save written and read again", () -> save(saves));
        list.run("JPEG of the class path decoded", SystemChecks::decode);
        list.run("MP3 of the class path decoded", SystemChecks::decodeMp3);
        list.run("invalid image refused", SystemChecks::refuse);
        list.run("datagram over the loopback", SystemChecks::exchange);
    }

    /**
     * Writes a save and reads it again.
     *
     * @param saves The saves.
     * @return The number of bytes.
     */
    private static Object save(SaveStore saves)
    {
        final ResourceKey key = new ResourceKey("verification.bin");
        final byte[] data = "Saved on iOS".getBytes(StandardCharsets.UTF_8);
        saves.write(key, data);
        final byte[] read = saves.read(key, (name, content) -> content);
        require(!saves.isOff(), "saves off");
        require(Arrays.equals(data, read), "other content");
        saves.delete(key);
        return read.length;
    }

    /**
     * Decodes a JPEG.
     *
     * @return Its size.
     * @throws Exception If it fails.
     */
    private static Object decode() throws Exception
    {
        final Resources resources = new Resources(new ClassPathProvider(SystemChecks.class.getClassLoader(), IMAGES));
        try (InputStream input = resources.open(new ResourceKey("desert.jpg")))
        {
            final PixelBuffer pixels = new CoreGraphicsDecoder().decode(input);
            final int top = pixels.getPixel(0, 0);
            require(top >>> 24 == 0xFF, "not opaque");
            require(top != pixels.getPixel(0, pixels.getHeight() - 1), "same sky and ground");
            return pixels.getWidth() + " x " + pixels.getHeight() + ", first pixel " + Integer.toHexString(top);
        }
    }

    /**
     * Decodes an MP3 file and compares it with its decoding by ffmpeg.
     *
     * @return Its format and its number of frames.
     * @throws Exception If it fails.
     */
    private static Object decodeMp3() throws Exception
    {
        final Resources resources = new Resources(new ClassPathProvider(SystemChecks.class.getClassLoader(), SOUNDS));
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
     * @throws Exception If it fails.
     */
    private static Object refuse() throws Exception
    {
        try
        {
            new CoreGraphicsDecoder().decode(new ByteArrayInputStream(new byte[]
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
     * Sends a datagram from a socket to another one.
     *
     * @return The address of the sender.
     * @throws Exception If it fails.
     */
    private static Object exchange() throws Exception
    {
        try (UdpTransport sender = UdpTransport.open(UdpTransport.EPHEMERAL_PORT);
             UdpTransport receiver = UdpTransport.open(UdpTransport.EPHEMERAL_PORT))
        {
            final NetWriter writer = new NetWriter(Integer.BYTES);
            writer.writeInt(VALUE);
            sender.send(writer, NetAddress.parse("127.0.0.1", receiver.getLocalAddress().getPort()));
            final NetReader reader = new NetReader(receiver.getMaxPayload());
            NetAddress from = null;
            for (int round = 0; round < ROUNDS && from == null; round++)
            {
                from = receiver.poll(reader);
                if (from == null)
                {
                    Thread.sleep(WAIT);
                }
            }
            require(from != null, "nothing received");
            require(reader.readInt() == VALUE, "other value");
            return from;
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
    private SystemChecks()
    {
        super();
    }
}
