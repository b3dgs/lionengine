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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The command {@code playtest <script> [--report <file>] [--frames <folder>] <folder>...} (playtest-bots.md, "The
 * command playtest", ADR-0420): the script, a data file of the project of the folders, run through the playtest hook
 * of the launcher; the report written to the file, else to the standard output; the pictures written to the folder of
 * {@code --frames}, else next to the report, none when the report goes to the standard output.
 *
 * <p>
 * Exit codes: {@code 0} every expectation passed; {@code 1} an expectation failed or the script is invalid (nothing
 * run); {@code 2} a usage, input or output error, or a launcher with no hook.
 * </p>
 */
final class PlaytestCommand
{
    /** The option of the report file. */
    static final String OPTION_REPORT = "--report";
    /** The option of the folder of the pictures. */
    static final String OPTION_FRAMES = "--frames";
    /** The prefix of an option. */
    private static final String OPTION = "--";
    /** The extension of a script and of a report. */
    private static final String JSON = ".json";
    /** Separator of a message and its value. */
    private static final String COLON = ": ";

    /** The registry of the launcher. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** The script then the folders. */
    private final List<String> positionals = new ArrayList<>();
    /** The report file, {@code null} for the standard output. */
    private String report;
    /** The folder of the pictures, {@code null} for none given. */
    private String frames;

    /**
     * Creates the command.
     *
     * @param registry The registry of the launcher.
     * @param out The standard output.
     * @param err The standard error.
     */
    PlaytestCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param registry The registry of the launcher.
     * @param out The standard output.
     * @param err The standard error.
     * @param args The arguments after the command name.
     * @return The exit code.
     */
    static int run(EditorRegistry registry, PrintStream out, PrintStream err, List<String> args)
    {
        return new PlaytestCommand(registry, out, err).run(args);
    }

    /**
     * Runs the command.
     *
     * @param args The arguments after the command name.
     * @return The exit code.
     */
    private int run(List<String> args)
    {
        final String error = parse(args);
        final int code;
        if (error != null)
        {
            err.println(error);
            err.println(CommandLine.HELP);
            code = CommandLine.USAGE;
        }
        else if (registry.getPlaytest() == null)
        {
            err.println("The launcher gives no playtest hook: the game cannot be playtested");
            code = CommandLine.USAGE;
        }
        else
        {
            code = playtest();
        }
        return code;
    }

    /**
     * Parses the arguments.
     *
     * @param args The arguments.
     * @return The usage error, {@code null} if none.
     */
    private String parse(List<String> args)
    {
        String error = null;
        final int count = args.size();
        int i = 0;
        while (error == null && i < count)
        {
            final String arg = args.get(i);
            if (arg.startsWith(OPTION))
            {
                error = option(arg, i + 1 < count ? args.get(i + 1) : null);
                i += 2;
            }
            else
            {
                positionals.add(arg);
                i++;
            }
        }
        if (error == null && positionals.size() < 2)
        {
            error = "The script and a folder must be given";
        }
        return error;
    }

    /**
     * Reads an option.
     *
     * @param name The option.
     * @param value Its value, {@code null} if missing.
     * @return The usage error, {@code null} if none.
     */
    private String option(String name, String value)
    {
        String error = null;
        if (value == null)
        {
            error = "Missing value of " + name;
        }
        else if (OPTION_REPORT.equals(name) && report == null)
        {
            report = value;
        }
        else if (OPTION_FRAMES.equals(name) && frames == null)
        {
            frames = value;
        }
        else
        {
            error = "Unknown or repeated option" + COLON + name;
        }
        return error;
    }

    /**
     * Finds the script in the project and runs it.
     *
     * @return The exit code.
     */
    private int playtest()
    {
        final String source = positionals.get(0);
        final File file = new File(source);
        int code = CommandLine.USAGE;
        try
        {
            final List<File> folders = new ArrayList<>();
            for (final String folder : positionals.subList(1, positionals.size()))
            {
                folders.add(new File(folder));
            }
            final Workspace workspace = new Workspace(registry, folders);
            final ProjectFile data = workspace.getFile(file);
            if (data == null)
            {
                err.println("Not a data file of the project" + COLON + source);
            }
            else if (data.hasProblem())
            {
                out.println(Diagnostics.line(source, data.problem()));
                code = CommandLine.INVALID;
            }
            else if (!PlaytestSchema.FORMAT.equals(data.format()))
            {
                err.println("Not a playtest script" + COLON + source);
            }
            else
            {
                code = run(workspace, file, source);
            }
        }
        catch (final IllegalArgumentException exception)
        {
            err.println(ValidateCommand.describe(exception));
        }
        return code;
    }

    /**
     * Runs a script and writes its report.
     *
     * @param workspace The workspace of the project.
     * @param file The script.
     * @param source The name of the script, as given.
     * @return The exit code.
     */
    private int run(Workspace workspace, File file, String source)
    {
        int code = CommandLine.USAGE;
        try
        {
            final PlaytestScript script = PlaytestReader.read(workspace.open(file).getRoot(), registry);
            final File folder = getFramesFolder();
            final PlaytestRunner runner = new PlaytestRunner(registry, registry.getPlaytest());
            final PlaytestResult result = runner.run(script, workspace.getResources(file), folder != null);
            final List<String> files = writeFrames(folder, file.getName(), result);
            final byte[] bytes = PlaytestReport.write(source, script, result, files);
            if (report == null)
            {
                out.write(bytes);
                out.flush();
            }
            else
            {
                Files.write(new File(report).toPath(), bytes);
                out.println("Playtest " + (result.isPassed() ? PlaytestReport.PASSED : PlaytestReport.FAILED)
                            + ", wrote " + report + '.');
            }
            code = result.isPassed() ? CommandLine.SUCCESS : CommandLine.INVALID;
        }
        catch (final DefinitionException exception)
        {
            out.println(Diagnostics.line(exception.getSource() == null ? source : exception.getSource(), exception));
            code = CommandLine.INVALID;
        }
        catch (final ResourceException | ImageDecodingException | IllegalArgumentException
                     | IllegalStateException exception)
        {
            err.println(source + COLON + ValidateCommand.describe(exception));
        }
        catch (final IOException exception)
        {
            err.println("Cannot write the report of " + source + COLON + ValidateCommand.describe(exception));
        }
        return code;
    }

    /**
     * Returns the folder of the pictures.
     *
     * @return The folder of {@code --frames}, else the folder of the report, {@code null} for no picture.
     */
    private File getFramesFolder()
    {
        final File folder;
        if (frames != null)
        {
            folder = new File(frames);
        }
        else if (report != null)
        {
            folder = new File(report).getAbsoluteFile().getParentFile();
        }
        else
        {
            folder = null;
        }
        return folder;
    }

    /**
     * Writes the pictures of a run.
     *
     * @param folder The folder, {@code null} for none.
     * @param name The file name of the script.
     * @param result The result of the run.
     * @return The paths of the pictures written, in order.
     * @throws IOException If a picture cannot be written.
     */
    private static List<String> writeFrames(File folder, String name, PlaytestResult result) throws IOException
    {
        final List<String> files = new ArrayList<>();
        if (folder != null)
        {
            final String base = name.endsWith(JSON) ? name.substring(0, name.length() - JSON.length()) : name;
            Files.createDirectories(folder.toPath());
            for (final PlaytestResult.Frame frame : result.frames())
            {
                final File png = new File(folder, base + '-' + frame.step() + ".png");
                final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                new PngEncoder().encode(frame.picture(), bytes);
                Files.write(png.toPath(), bytes.toByteArray());
                files.add(png.getPath());
            }
        }
        return files;
    }
}
