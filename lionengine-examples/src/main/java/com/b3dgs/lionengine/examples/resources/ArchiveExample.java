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
package com.b3dgs.lionengine.examples.resources;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.archive.ArchiveProvider;
import com.b3dgs.lionengine.resources.file.FileProvider;

/**
 * Reads game data from a ZIP archive, with a mod folder overriding some of its files (ADR-0212, REQ-RES-001,
 * REQ-RES-002, REQ-RES-003).
 *
 * <p>
 * The game ships its data as one archive, {@code data.zip}, whose files are under the folder {@code data} of the
 * archive: an {@link ArchiveProvider} rooted at {@code data} reads the key {@code text/greeting.txt} from the entry
 * {@code data/text/greeting.txt}. A {@link FileProvider} over a mod folder comes first in the lookup order, so a file
 * of the mod replaces the archive's file of the same key, and the other keys still come from the archive. The game
 * owns the archive provider and closes it once nothing reads through it any more, here at the end of a
 * {@code try}-with-resources statement. A desktop example; on Android the archive would be a file of the application
 * folders.
 * </p>
 *
 * @since 11.0.0
 */
public final class ArchiveExample
{
    /** Folder of the game data inside the archive. */
    public static final String ROOT = "data";
    /** Key of the greeting text, in the archive and in the mod folder. */
    public static final ResourceKey GREETING = new ResourceKey("text/greeting.txt");
    /** Key of the credits text, in the archive only. */
    public static final ResourceKey CREDITS = new ResourceKey("text/credits.txt");

    /**
     * Private constructor.
     */
    private ArchiveExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads the greeting and the credits through the mod folder and the archive, then closes the archive.
     *
     * @param archive The data archive, holding {@code data/text/greeting.txt} and {@code data/text/credits.txt}.
     * @param mods The mod folder, holding {@code text/greeting.txt}.
     * @return The greeting and the credits read.
     */
    public static Result run(File archive, File mods)
    {
        // #region archive-providers
        try (ArchiveProvider data = new ArchiveProvider(archive, ROOT))
        {
            final Resources resources = new Resources(new FileProvider(mods), data);
            return new Result(readText(resources, GREETING), readText(resources, CREDITS));
        }
        // #endregion archive-providers
    }

    /**
     * Reads a resource as UTF-8 text and closes its stream.
     *
     * @param resources The resources.
     * @param key The key.
     * @return The text.
     * @throws ResourceException If the key is missing or unreadable.
     */
    private static String readText(Resources resources, ResourceKey key)
    {
        try (InputStream input = resources.open(key))
        {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    /**
     * Runs the example on a data archive and a mod folder, and logs the result.
     *
     * @param args The path of the archive, then the path of the mod folder.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        if (args.length == 2)
        {
            final Result result = run(Path.of(args[0]).toFile(), Path.of(args[1]).toFile());
            log.log(LogLevel.INFO, "Greeting from the mods, credits from the archive, characters:",
                    result.greeting().length(),
                    result.credits().length());
        }
        else
        {
            log.log(LogLevel.WARNING, "Usage: ArchiveExample <data.zip holding data/text/> <mod folder holding text/>");
        }
    }

    /**
     * Result of the example.
     *
     * @param greeting The greeting, read from the mod folder.
     * @param credits The credits, read from the archive.
     * @since 11.0.0
     */
    public record Result(String greeting, String credits)
    {
        // Value type of the example.
    }
}
