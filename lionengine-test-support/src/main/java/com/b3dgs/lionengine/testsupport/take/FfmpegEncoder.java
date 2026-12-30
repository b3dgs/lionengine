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

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Encodes the frames of a take without loss, with the program {@code ffmpeg} of the machine: H.264 in RGB, every pixel
 * kept as drawn, at the size and the rate of the take. What the program prints goes to a file beside the video, named
 * after it with {@code .log}, removed when the video is complete.
 *
 * @since 11.0.0
 */
public final class FfmpegEncoder implements TakeEncoder
{
    /** Name of the program. */
    public static final String DEFAULT_PROGRAM = "ffmpeg";
    /** Extension of the file that holds what the program printed. */
    public static final String LOG_EXTENSION = ".log";

    /** First words of the command: the program, and what starts it. */
    private final List<String> program;
    /** The running program, {@code null} when none. */
    private Process process;
    /** What the program prints. */
    private Path log;

    /**
     * Creates the encoder over {@code ffmpeg}, found by the system.
     */
    public FfmpegEncoder()
    {
        this(List.of(DEFAULT_PROGRAM));
    }

    /**
     * Creates the encoder over a program that takes the arguments of {@code ffmpeg}.
     *
     * @param program The first words of the command: the path of the program, after what starts it if anything (never
     *            {@code null} nor empty).
     * @throws IllegalArgumentException If {@code program} is {@code null} or empty.
     */
    public FfmpegEncoder(List<String> program)
    {
        if (program == null || program.isEmpty())
        {
            throw new IllegalArgumentException("No encoder program");
        }
        this.program = List.copyOf(program);
    }

    @Override
    public OutputStream start(TakeFormat format, Path video) throws IOException
    {
        if (process != null)
        {
            throw new IllegalStateException("Encoder already started");
        }
        final List<String> command = new ArrayList<>(program);
        command.addAll(List.of("-hide_banner", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "bgra"));
        command.addAll(List.of("-s", format.width() + "x" + format.height(), "-r", String.valueOf(format.frameRate())));
        command.addAll(List.of("-i", "-", "-c:v", "libx264rgb", "-preset", "veryfast", "-qp", "0", video.toString()));
        log = video.resolveSibling(video.getFileName() + LOG_EXTENSION);
        final File printed = log.toFile();
        final ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        builder.redirectOutput(printed);
        process = builder.start();
        return process.getOutputStream();
    }

    @Override
    public void end() throws IOException
    {
        if (process == null)
        {
            throw new IllegalStateException("Encoder not started");
        }
        final Process ended = process;
        process = null;
        final int code;
        try
        {
            code = ended.waitFor();
        }
        catch (final InterruptedException exception)
        {
            ended.destroy();
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while the video was written", exception);
        }
        if (code != 0)
        {
            throw new IOException("Encoder ended with " + code + ", see " + log);
        }
        Files.deleteIfExists(log);
    }
}
