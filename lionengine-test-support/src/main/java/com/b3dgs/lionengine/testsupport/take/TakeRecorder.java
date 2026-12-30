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
package com.b3dgs.lionengine.testsupport.take;

import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Records a take of a game played without a window, step by step: each frame captured from the renderer, the sound a
 * software mixer mixed for the same step, and what happened, each to a file named after the take.
 * <ul>
 * <li>{@code <take>.mkv}: the frames, written by the {@link TakeEncoder};</li>
 * <li>{@code <take>.wav}: the sound, 16-bit stereo at the rate of the format;</li>
 * <li>{@code <take>.tsv}: the marks, one line each: the step, a name, a detail, separated by tabs.</li>
 * </ul>
 * The game decides which steps are recorded: marks are written for any step, so that a moment is found again in a long
 * run of which a part only is kept as frames. A file is created at the first frame, sound or mark it receives. Not
 * thread safe: used by the thread that steps the game.
 *
 * @since 11.0.0
 */
public final class TakeRecorder implements AutoCloseable
{
    /** Extension of the video. */
    public static final String VIDEO_EXTENSION = ".mkv";
    /** Extension of the sound. */
    public static final String SOUND_EXTENSION = ".wav";
    /** Extension of the marks. */
    public static final String MARKS_EXTENSION = ".tsv";

    /** Length of the header of the sound file, in bytes. */
    private static final int HEADER = 44;
    /** Bits of a sample. */
    private static final short BITS = 16;
    /** Channels of the sound. */
    private static final short CHANNELS = 2;
    /** Bytes of the header before the size of the file. */
    private static final int RIFF = 8;
    /** Length of the description of the format in the header, in bytes. */
    private static final int DESCRIPTION = 16;
    /** Size of the buffer between the recorder and the encoder, in bytes. */
    private static final int BUFFER = 4_194_304;
    /** Separator of the marks. */
    private static final char TAB = '\t';
    /** End of a mark. */
    private static final char LINE = '\n';

    /** The format. */
    private final TakeFormat format;
    /** The path of the take, without extension. */
    private final Path take;
    /** The encoder of the frames. */
    private final TakeEncoder encoder;
    /** The bytes of a frame. */
    private final ByteBuffer bytes;
    /** The frames, {@code null} before the first one. */
    private OutputStream video;
    /** The sound, {@code null} before the first one. */
    private RandomAccessFile sound;
    /** The marks, {@code null} before the first one. */
    private BufferedWriter marks;
    /** Count of frames written. */
    private long frames;
    /** Whether the take is closed. */
    private boolean closed;

    /**
     * Creates a recorder that encodes with {@code ffmpeg}.
     *
     * @param format The format of the take (never {@code null}).
     * @param take The path of the take without extension, in an existing folder (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TakeRecorder(TakeFormat format, Path take)
    {
        this(format, take, new FfmpegEncoder());
    }

    /**
     * Creates a recorder.
     *
     * @param format The format of the take (never {@code null}).
     * @param take The path of the take without extension, in an existing folder (never {@code null}).
     * @param encoder The encoder of the frames (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TakeRecorder(TakeFormat format, Path take, TakeEncoder encoder)
    {
        if (format == null || take == null || encoder == null)
        {
            throw new IllegalArgumentException("Null format, take or encoder");
        }
        this.format = format;
        this.take = take;
        this.encoder = encoder;
        bytes = ByteBuffer.allocate(format.getPixels() * TakeFormat.PIXEL_BYTES).order(ByteOrder.LITTLE_ENDIAN);
    }

    /**
     * Gets a file of the take.
     *
     * @param extension The extension: {@link #VIDEO_EXTENSION}, {@link #SOUND_EXTENSION} or {@link #MARKS_EXTENSION}.
     * @return The file.
     */
    public Path getFile(String extension)
    {
        return take.resolveSibling(take.getFileName() + extension);
    }

    /**
     * Gets the count of frames written.
     *
     * @return The frames.
     */
    public long getFrames()
    {
        return frames;
    }

    /**
     * Writes a frame: the pixels of a capture of the logical frame.
     *
     * @param pixels The pixels as {@code 0xAARRGGBB}, row-major from the top-left corner, at least as many as the
     *            format has (never {@code null}); the values after them are ignored.
     * @throws IOException If the frame cannot be written.
     * @throws IllegalArgumentException If {@code pixels} is {@code null} or too short.
     * @throws IllegalStateException If the take is closed.
     */
    public void addFrame(int[] pixels) throws IOException
    {
        check();
        if (pixels == null || pixels.length < format.getPixels())
        {
            throw new IllegalArgumentException("Null pixels or fewer than " + format.getPixels());
        }
        if (video == null)
        {
            video = new BufferedOutputStream(encoder.start(format, getFile(VIDEO_EXTENSION)), BUFFER);
        }
        bytes.clear();
        bytes.asIntBuffer().put(pixels, 0, format.getPixels());
        video.write(bytes.array());
        frames++;
    }

    /**
     * Writes the sound of a step, as a software mixer mixed it.
     *
     * @param mixed The bytes, 16-bit signed little-endian interleaved stereo (never {@code null}).
     * @param length The count of bytes to write, a whole number of sound frames (from 0 to the length of
     *            {@code mixed}).
     * @throws IOException If the sound cannot be written.
     * @throws IllegalArgumentException If {@code mixed} is {@code null}, or {@code length} is out of range or cuts a
     *             sound frame.
     * @throws IllegalStateException If the take is closed.
     */
    public void addSound(byte[] mixed, int length) throws IOException
    {
        check();
        final boolean inside = mixed != null && length >= 0 && length <= mixed.length;
        if (!inside || length % TakeFormat.SOUND_FRAME_BYTES != 0)
        {
            throw new IllegalArgumentException("Null sound, or wrong length: " + length);
        }
        if (sound == null)
        {
            sound = new RandomAccessFile(getFile(SOUND_EXTENSION).toFile(), "rw");
            sound.setLength(0L);
            sound.write(new byte[HEADER]);
        }
        sound.write(mixed, 0, length);
    }

    /**
     * Writes a mark: something worth finding again, at a step of the game.
     *
     * @param step The step of the game.
     * @param name What happened, in a word (never {@code null}, no tab nor line break).
     * @param detail Its detail, possibly empty (never {@code null}, no tab nor line break).
     * @throws IOException If the mark cannot be written.
     * @throws IllegalArgumentException If a text is {@code null} or holds a tab or a line break.
     * @throws IllegalStateException If the take is closed.
     */
    public void mark(long step, String name, String detail) throws IOException
    {
        check();
        if (isBroken(name) || isBroken(detail))
        {
            throw new IllegalArgumentException("Null text, or with a tab or a line break");
        }
        if (marks == null)
        {
            marks = Files.newBufferedWriter(getFile(MARKS_EXTENSION), StandardCharsets.UTF_8);
        }
        marks.write(Long.toString(step));
        marks.write(TAB);
        marks.write(name);
        marks.write(TAB);
        marks.write(detail);
        marks.write(LINE);
    }

    /**
     * Ends the take: the video is complete, the sound has its header, the marks are written. Nothing more is done by a
     * second call.
     *
     * @throws IOException If a file could not be completed; the others are closed all the same.
     */
    @Override
    public void close() throws IOException
    {
        if (!closed)
        {
            closed = true;
            try
            {
                if (marks != null)
                {
                    marks.close();
                }
            }
            finally
            {
                closeFiles();
            }
        }
    }

    /**
     * Completes the sound, then the video.
     *
     * @throws IOException If one cannot be completed; the video is closed all the same.
     */
    private void closeFiles() throws IOException
    {
        try
        {
            closeSound();
        }
        finally
        {
            closeVideo();
        }
    }

    /**
     * Refuses a closed take.
     */
    private void check()
    {
        if (closed)
        {
            throw new IllegalStateException("Take closed");
        }
    }

    /**
     * Writes the header of the sound and closes it.
     *
     * @throws IOException If it cannot be written.
     */
    private void closeSound() throws IOException
    {
        if (sound != null)
        {
            try
            {
                sound.seek(0L);
                sound.write(header(sound.length() - HEADER));
            }
            finally
            {
                sound.close();
            }
        }
    }

    /**
     * Closes the frames and waits for the video.
     *
     * @throws IOException If it cannot be completed.
     */
    private void closeVideo() throws IOException
    {
        if (video != null)
        {
            try
            {
                video.close();
            }
            finally
            {
                encoder.end();
            }
        }
    }

    /**
     * Builds the header of the sound file.
     *
     * @param data The length of the sound, in bytes.
     * @return The header.
     */
    private byte[] header(long data)
    {
        final int rate = format.soundRate();
        final ByteBuffer header = ByteBuffer.allocate(HEADER).order(ByteOrder.LITTLE_ENDIAN);
        header.put(ascii("RIFF")).putInt((int) (HEADER - RIFF + data)).put(ascii("WAVEfmt "));
        header.putInt(DESCRIPTION).putShort((short) 1).putShort(CHANNELS).putInt(rate);
        header.putInt(rate * TakeFormat.SOUND_FRAME_BYTES).putShort((short) TakeFormat.SOUND_FRAME_BYTES);
        header.putShort(BITS).put(ascii("data")).putInt((int) data);
        return header.array();
    }

    /**
     * Checks a text of a mark.
     *
     * @param text The text.
     * @return {@code true} if it cannot be written in a line.
     */
    private static boolean isBroken(String text)
    {
        return text == null || text.indexOf(TAB) >= 0 || text.indexOf(LINE) >= 0 || text.indexOf('\r') >= 0;
    }

    /**
     * Gets the bytes of a tag of the sound file.
     *
     * @param tag The tag.
     * @return Its bytes.
     */
    private static byte[] ascii(String tag)
    {
        return tag.getBytes(StandardCharsets.US_ASCII);
    }
}
