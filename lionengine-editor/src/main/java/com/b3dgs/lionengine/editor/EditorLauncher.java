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
package com.b3dgs.lionengine.editor;

import java.io.BufferedOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * The launcher of the editor: fills an {@link EditorRegistry} with the {@link EngineExtension} then with the extensions
 * given, and runs a command of its command line (REQ-EDIT-010, ADR-0334 decision 5, ADR-0337 decision 1, ADR-0469,
 * editor-command-line.md).
 *
 * <p>
 * Commands, without a window:
 * </p>
 * <ul>
 * <li>{@code schema <folder>}: writes the JSON Schema (draft 2020-12) of each format that publishes its schema, as
 * {@code <format>.schema.json}, and of each trait id whose factory declares one, as
 * {@code traits/<namespace>.<name>.schema.json};</li>
 * <li>{@code validate <path>...}: checks each data file ({@code *.json}) of the files and folders with the engine's
 * reader of its format, one line per invalid file: {@code file:line:column: message (path P, id I, parameter N)},
 * then a summary line;</li>
 * <li>{@code apply <journal> <folder>...}: applies the groups of an operation journal to the data files under the
 * folders, each checked with the engine's reader of its format, writes back the files where a group applied, one line
 * per group skipped or refused, then a summary line;</li>
 * <li>{@code import <file> [--level <name>] [--tile-size <meters>] <folder>}: imports a Tiled map or a level of an
 * LDtk project into a level file and its tileset files written into the folder, never over an existing file
 * ({@link LevelImporter}), one line per property or tileset to review, then a summary line;</li>
 * <li>{@code import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>]
 * [--background <#rrggbb>] <folder>}: imports a level from a picture drawn with a tileset
 * ({@link PictureImporter}, ADR-0438);</li>
 * <li>{@code render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...}: draws a file of the
 * project as the window shows it, into a PNG, with the {@link EditorPictures} of the registry (ADR-0414): refused
 * without them, as from the {@link #main(String[])} of this class;</li>
 * <li>{@code playtest <script> [--report <file>] [--frames <folder>] <folder>...}: runs a level of the game headless
 * with an input script, through the {@link PlaytestGame} of the registry (ADR-0420);</li>
 * <li>{@code serve <folder>...}: serves the Model Context Protocol over the standard input and output for an agent,
 * on the project of the folders, until the end of the input (ADR-0415);</li>
 * <li>{@code help}: prints the usage.</li>
 * </ul>
 *
 * <p>
 * Exit code {@code 0} on success, {@code 1} when a data file is invalid, a group of a journal was not applied or an
 * imported level has lines to review, {@code 2} on a usage, input or output error or a refused import, which writes
 * nothing.
 * </p>
 *
 * <p>
 * {@link #main(String[])} is the default launcher, with the engine formats alone and no pictures: its command
 * {@code render} draws nothing. A game writes its own launcher, which gives its extension; without the window, one
 * that draws gives {@code com.b3dgs.lionengine.editor.view.ViewPictures} too:
 * </p>
 *
 * <pre>
 * public static void main(String[] args)
 * {
 *     EditorLauncher.run(args, new ViewPictures(), new GameExtension());
 * }
 * </pre>
 *
 * @since 11.0.0
 */
public final class EditorLauncher
{
    /**
     * Runs a command with the extension of the engine modules, then exits with its code.
     *
     * @param args The command, then its arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        run(args);
    }

    /**
     * Runs a command with extensions on the standard output and error, in UTF-8 whatever the encoding of the platform,
     * then exits the process with its code: the {@code main} of a game launcher.
     *
     * @param args The command, then its arguments (never {@code null}).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @throws IllegalArgumentException If an argument or an extension is {@code null}.
     * @since 11.0.0
     */
    @SuppressWarnings("java:S1147")
    public static void run(String[] args, EditorExtension... extensions)
    {
        final PrintStream out = open(FileDescriptor.out);
        final PrintStream err = open(FileDescriptor.err);
        final int code = launch(args, out, err, extensions);
        out.flush();
        err.flush();
        // The exit code is the contract of the command line (CI), so the process must exit
        System.exit(code);
    }

    /**
     * Fills a registry with extensions, in order, then runs a command; the command {@code serve} reads the standard
     * input of the process.
     *
     * @param args The command, then its arguments (never {@code null}).
     * @param out The standard output: the results (never {@code null}).
     * @param err The standard error: the usage and the input and output errors (never {@code null}).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @return The exit code: {@code 0} on success, {@code 1} when a data file is invalid or a group of a journal was
     *         not applied, {@code 2} on a usage, input or output error.
     * @throws IllegalArgumentException If an argument or an extension is {@code null}.
     */
    public static int launch(String[] args, PrintStream out, PrintStream err, EditorExtension... extensions)
    {
        return launch(args, System.in, out, err, extensions);
    }

    /**
     * Fills a registry with extensions, in order, then runs a command with a standard input, which the command
     * {@code serve} reads (editor-agents.md, ADR-0415).
     *
     * @param args The command, then its arguments (never {@code null}).
     * @param in The standard input: the messages of the agent server, in UTF-8 (never {@code null}).
     * @param out The standard output: the results (never {@code null}).
     * @param err The standard error: the usage and the input and output errors (never {@code null}).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @return The exit code: {@code 0} on success, {@code 1} when a data file is invalid or a group of a journal was
     *         not applied, {@code 2} on a usage, input or output error.
     * @throws IllegalArgumentException If an argument or an extension is {@code null}.
     * @since 11.0.0
     */
    public static int launch(String[] args,
                             InputStream in,
                             PrintStream out,
                             PrintStream err,
                             EditorExtension... extensions)
    {
        if (args == null || isMissing(in, out, err))
        {
            throw new IllegalArgumentException("Arguments and streams must not be null");
        }
        return CommandLine.run(args, createRegistry(extensions), in, out, err);
    }

    /**
     * Creates the registry of a launcher: filled by the {@link EngineExtension}, then by extensions, in order.
     *
     * @param extensions The extensions after that of the engine (never {@code null}, no {@code null} element, no
     *            {@link EngineExtension}, which the launcher registers itself).
     * @return The registry.
     * @throws IllegalArgumentException If the extensions or one of them is {@code null}, one is the
     *             {@link EngineExtension}, or one registers what another did.
     */
    public static EditorRegistry createRegistry(EditorExtension... extensions)
    {
        if (extensions == null)
        {
            throw new IllegalArgumentException("Extensions must not be null");
        }
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        for (final EditorExtension extension : extensions)
        {
            if (extension == null || extension instanceof EngineExtension)
            {
                throw new IllegalArgumentException("Not an extension of a game, the launcher registers the "
                                                   + EngineExtension.class.getSimpleName() + ": " + extension);
            }
            extension.register(registry);
        }
        return registry;
    }

    /**
     * Tells whether a standard stream is missing.
     *
     * @param in The standard input.
     * @param out The standard output.
     * @param err The standard error.
     * @return {@code true} if one is {@code null}.
     */
    private static boolean isMissing(InputStream in, PrintStream out, PrintStream err)
    {
        return in == null || out == null || err == null;
    }

    /**
     * Opens a standard stream in UTF-8, whatever the encoding of the platform.
     *
     * @param descriptor The descriptor of the stream.
     * @return The stream, flushed at each line.
     */
    private static PrintStream open(FileDescriptor descriptor)
    {
        final BufferedOutputStream stream = new BufferedOutputStream(new FileOutputStream(descriptor));
        return new PrintStream(stream, true, StandardCharsets.UTF_8);
    }

    /**
     * Private constructor.
     */
    private EditorLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
