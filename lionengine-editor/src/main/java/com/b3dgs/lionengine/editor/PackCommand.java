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

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.AtlasBuilder;
import com.b3dgs.lionengine.graphics.BuiltAtlas;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The command {@code pack <resources> <output> <packing>...}: writes the atlas of each packing file, for the build of a
 * game (REQ-ATLAS-006, ADR-0568).
 *
 * <p>
 * Every atlas is built before the first file is written, so a mistake in a source writes nothing. The files are
 * generated: they replace those of the last run, and the same sources give the same bytes.
 * </p>
 */
final class PackCommand
{
    /** Separator of a message. */
    private static final String COLON = ": ";

    /**
     * Runs the command.
     *
     * @param args The folder of the resources, the folder written, then the packing files.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code.
     */
    static int run(List<String> args, PrintStream out, PrintStream err)
    {
        return new PackCommand(new File(args.get(0)), out, err).run(new File(args.get(1)),
                                                                   args.subList(2, args.size()));
    }

    /** The folder of the resources. */
    private final File folder;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** The files to write, by path below the folder written. */
    private final Map<String, byte[]> files = new LinkedHashMap<>();
    /** The lines of the report. */
    private final List<String> report = new ArrayList<>();

    /**
     * Creates the command.
     *
     * @param folder The folder of the resources.
     * @param out The standard output.
     * @param err The standard error.
     */
    private PackCommand(File folder, PrintStream out, PrintStream err)
    {
        super();

        this.folder = folder;
        this.out = out;
        this.err = err;
    }

    /**
     * Builds every atlas, then writes them.
     *
     * @param output The folder written.
     * @param packings The packing files.
     * @return The exit code.
     */
    private int run(File output, List<String> packings)
    {
        int code = CommandLine.USAGE;
        if (folder.isDirectory())
        {
            code = CommandLine.SUCCESS;
            for (int i = 0; i < packings.size() && code == CommandLine.SUCCESS; i++)
            {
                code = pack(packings.get(i));
            }
            if (code == CommandLine.SUCCESS)
            {
                code = write(output);
            }
            else
            {
                err.println("Packing refused, nothing written.");
            }
        }
        else
        {
            err.println("No such folder: " + folder.getPath());
        }
        return code;
    }

    /**
     * Builds the atlas of a packing file.
     *
     * @param packing The path of the file.
     * @return The exit code.
     */
    private int pack(String packing)
    {
        int code = CommandLine.INVALID;
        try
        {
            build(packing, PackingList.read(read(new File(packing), packing)));
            code = CommandLine.SUCCESS;
        }
        catch (final DefinitionException exception)
        {
            final String source = exception.getSource() == null ? packing : exception.getSource();
            err.println(Diagnostics.line(source, exception));
        }
        catch (final IllegalArgumentException | ResourceException | ImageDecodingException exception)
        {
            err.println(packing + COLON + Problem.describe(exception));
        }
        catch (final IOException exception)
        {
            err.println("Cannot read " + Problem.describe(exception));
            code = CommandLine.USAGE;
        }
        return code;
    }

    /**
     * Builds an atlas and keeps its files.
     *
     * @param packing The path of the packing file.
     * @param list Its content.
     * @throws IOException If a sheet file cannot be read or a page encoded.
     */
    private void build(String packing, PackingList list) throws IOException
    {
        if (list.isEmpty())
        {
            throw new IllegalArgumentException("Nothing to pack");
        }
        final Resources resources = new Resources(new FileProvider(folder));
        final AtlasBuilder builder = new AtlasBuilder(resources,
                                                      EditorImages.createCache(resources),
                                                      list.pageSize());
        PackingReader.add(builder, list);
        for (final String sheets : list.sheetFolders())
        {
            addFolder(builder, sheets);
        }
        final BuiltAtlas atlas = builder.build(list.atlas());
        add(list.atlas(), atlas.toBytes());
        long pixels = 0L;
        for (int i = 0; i < atlas.getPages().size(); i++)
        {
            final PixelBuffer page = atlas.getPages().get(i);
            add(atlas.getPageKeys().get(i), EditorImages.encode(page));
            pixels += (long) page.getWidth() * page.getHeight();
        }
        for (final ResourceKey image : atlas.getLeftAlone())
        {
            report.add("Too large for a page, not packed: " + image);
        }
        report.add("Packed " + packing + " into " + list.atlas() + COLON + atlas.getPages().size() + " pages, "
                   + pixels + " pixels for " + builder.countPixels() + " in the images.");
    }

    /**
     * Adds the sheet files of a folder of the resources, in name order.
     *
     * @param builder The builder.
     * @param path The folder, below that of the resources.
     * @throws IOException If a file cannot be read.
     */
    private void addFolder(AtlasBuilder builder, String path) throws IOException
    {
        final File sheets = new File(folder, path);
        if (!sheets.isDirectory())
        {
            throw new IllegalArgumentException("No such folder of sheets: " + path);
        }
        final List<File> found = new ArrayList<>();
        DataFiles.collect(sheets, found);
        for (final File file : found)
        {
            if (SheetLoader.FORMAT.equals(DataFiles.formatOf(read(file, file.getPath()))))
            {
                final String key = folder.toPath().relativize(file.toPath()).toString();
                builder.addSheet(new ResourceKey(key.replace(File.separatorChar, '/')));
            }
        }
    }

    /**
     * Reads a data file.
     *
     * @param file The file.
     * @param source Its name in the errors.
     * @return Its root.
     * @throws IOException If it cannot be read.
     */
    private static JsonValue read(File file, String source) throws IOException
    {
        return new JsonReader().read(Files.readAllBytes(file.toPath()), source);
    }

    /**
     * Keeps a file to write.
     *
     * @param key The key of the file.
     * @param bytes The content.
     * @throws IllegalArgumentException If another atlas writes this file.
     */
    private void add(ResourceKey key, byte[] bytes)
    {
        if (files.putIfAbsent(key.path(), bytes) != null)
        {
            throw new IllegalArgumentException("File of two atlases: " + key);
        }
    }

    /**
     * Writes the files and the report.
     *
     * @param output The folder written.
     * @return The exit code.
     */
    private int write(File output)
    {
        int code = CommandLine.SUCCESS;
        try
        {
            for (final Map.Entry<String, byte[]> entry : files.entrySet())
            {
                final File file = new File(output, entry.getKey());
                Files.createDirectories(file.toPath().toAbsolutePath().getParent());
                DataFiles.write(file, entry.getValue());
            }
            report.forEach(out::println);
        }
        catch (final IOException exception)
        {
            err.println("Cannot write " + Problem.describe(exception));
            code = CommandLine.USAGE;
        }
        return code;
    }
}
