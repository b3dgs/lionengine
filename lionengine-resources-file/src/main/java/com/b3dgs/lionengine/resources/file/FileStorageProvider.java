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
package com.b3dgs.lionengine.resources.file;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * Writable provider of the files under a root folder, where a game keeps its own files: settings, save slots, bindings
 * (ADR-0032, ADR-0189, REQ-SAVE-002, REQ-SAVE-003).
 *
 * <p>
 * The key {@code saves/slot1.json} is the file {@code saves/slot1.json} under the root, whatever the separator of the
 * system. As for {@link FileProvider}, keys are case-sensitive on every system (a key matches a file only when every
 * segment has the exact case of its name), folders are not resources, and the provider never leaves its root: a file
 * that resolves outside the root through a symbolic link is refused with reason
 * {@link ResourceException.Reason#INACCESSIBLE} by {@link #open(ResourceKey)}, {@link #openWrite(ResourceKey)} and
 * {@link #delete(ResourceKey)}. The same code runs on the desktop and on Android, in {@code java.io} and
 * {@code java.nio.file}.
 * </p>
 *
 * <p>
 * Atomic replace: {@link #openWrite(ResourceKey)} creates the missing folders of the key and writes to a temporary file
 * beside the target, named after it with {@link #TEMPORARY_SUFFIX}; the first close flushes it, forces it to the
 * device, closes it and moves it onto the target in one atomic rename that replaces the previous file. Any failure
 * deletes the temporary file, leaves the target unchanged and throws {@link ResourceException} with reason
 * {@link ResourceException.Reason#INACCESSIBLE} from the call that failed. A stop at any point leaves the previous
 * content or the new one whole; the folder itself is not forced to the device (Java has no portable call for it), so
 * after a power loss right after a write the previous content may come back, never a mix. A key whose last segment ends
 * with {@link #TEMPORARY_SUFFIX} is refused by every method; a leftover temporary file (a stopped process) is never
 * listed nor read, and the next write of its key replaces it.
 * </p>
 *
 * <p>
 * On Windows a file cannot be replaced or deleted while a stream reads it: the write or the deletion then fails with
 * reason {@link ResourceException.Reason#INACCESSIBLE} and the previous content stays, so readers close their stream
 * before the game writes or deletes the same key (the save store does), and one key has one write stream at a time.
 * </p>
 *
 * <p>
 * Locations: {@link #forUserData(String)} gives the per-user data folder of a game id on the desktop; a game may give
 * its own folder to the constructor; on Android the root is the private files folder of the application.
 * </p>
 *
 * <p>
 * Threads: {@link #has(ResourceKey)}, {@link #open(ResourceKey)} and {@link #list(String)} are thread-safe; writing and
 * deleting run on the runtime thread only. The provider keeps no state but its root.
 * </p>
 *
 * @since 11.0.0
 */
public final class FileStorageProvider implements ResourceProvider
{
    /** Suffix of the temporary file written beside its target; a key ending with it is refused. */
    public static final String TEMPORARY_SUFFIX = ".part";
    /** Largest number of characters of a game id. */
    public static final int MAX_GAME_ID_LENGTH = 64;

    /** Start of the system name of Windows. */
    private static final String WINDOWS = "Windows";
    /** Start of the system name of macOS. */
    private static final String MAC = "Mac";
    /** Environment variable of the roaming application data folder of Windows. */
    private static final String APPDATA = "APPDATA";
    /** Environment variable of the user data folder of the XDG base directory rules. */
    private static final String XDG_DATA_HOME = "XDG_DATA_HOME";
    /** Folder of the application data of Windows under the home folder, when {@value #APPDATA} is not set. */
    private static final String WINDOWS_FOLDER = "AppData/Roaming";
    /** Folder of the application data of macOS under the home folder. */
    private static final String MAC_FOLDER = "Library/Application Support";
    /** Folder of the user data of other systems under the home folder, when {@value #XDG_DATA_HOME} is not set. */
    private static final String SHARE_FOLDER = ".local/share";
    /** Start of an absolute path in {@value #XDG_DATA_HOME}. */
    private static final String ABSOLUTE = "/";
    /** Character refused in a listed name: it is not a key character. */
    private static final char BACKSLASH = '\\';
    /** Error message of a {@code null} key. */
    private static final String ERROR_KEY = "Key must not be null";
    /** Error message of an invalid game id. */
    private static final String ERROR_GAME_ID = "Invalid game id: ";

    /**
     * Gives the provider of the per-user data folder of a game id on the desktop, created when missing.
     *
     * <p>
     * The folder is {@code <base>/<game id>}, the base being chosen by the {@code os.name} system property: on Windows,
     * the {@code APPDATA} environment variable, or {@code <user.home>/AppData/Roaming} when it is unset or empty;
     * on macOS, {@code <user.home>/Library/Application Support}; on any other system, the {@code XDG_DATA_HOME}
     * environment variable when it is an absolute path, else {@code <user.home>/.local/share}. The folder is a place
     * for the game's files, not a display settings location (ADR-0025). Android games use the private files folder of
     * the application instead, given by {@code ApplicationStorage.forFilesFolder(Context)} of
     * {@code resources-android}.
     * </p>
     *
     * @param gameId The game id: a lower case letter, then lower case letters, digits, {@code _} and {@code -}, at most
     *            {@value #MAX_GAME_ID_LENGTH} characters, for example {@code lionengine-showcase}.
     * @return The provider of the folder.
     * @throws IllegalArgumentException If {@code gameId} is {@code null} or not a valid game id, or if the folder is
     *             not a folder and cannot be created.
     */
    public static FileStorageProvider forUserData(String gameId)
    {
        return new FileStorageProvider(getUserDataFolder(gameId,
                                                         System.getProperty("os.name"),
                                                         System.getenv(),
                                                         System.getProperty("user.home")));
    }

    /**
     * Returns the per-user data folder of a game id, as {@link #forUserData(String)} chooses it.
     *
     * @param gameId The game id.
     * @param systemName The name of the system, as the {@code os.name} system property gives it.
     * @param environment The environment variables.
     * @param userHome The home folder of the user, as the {@code user.home} system property gives it.
     * @return The folder, existing or not.
     * @throws IllegalArgumentException If {@code gameId} is {@code null} or not a valid game id.
     */
    static File getUserDataFolder(String gameId, String systemName, Map<String, String> environment, String userHome)
    {
        checkGameId(gameId);
        final File base;
        if (systemName.startsWith(WINDOWS))
        {
            final String appData = environment.get(APPDATA);
            if (appData == null || appData.isEmpty())
            {
                base = new File(userHome, WINDOWS_FOLDER);
            }
            else
            {
                base = new File(appData);
            }
        }
        else if (systemName.startsWith(MAC))
        {
            base = new File(userHome, MAC_FOLDER);
        }
        else
        {
            base = getDataHome(environment, userHome);
        }
        return new File(base, gameId);
    }

    /**
     * Returns the user data folder of a system other than Windows and macOS (XDG base directory rules).
     *
     * @param environment The environment variables.
     * @param userHome The home folder of the user.
     * @return {@value #XDG_DATA_HOME} when it is an absolute path, else {@code <user.home>/.local/share}.
     */
    private static File getDataHome(Map<String, String> environment, String userHome)
    {
        final String dataHome = environment.get(XDG_DATA_HOME);
        if (dataHome != null && dataHome.startsWith(ABSOLUTE))
        {
            return new File(dataHome);
        }
        return new File(userHome, SHARE_FOLDER);
    }

    /**
     * Checks a game id: a lower case letter, then lower case letters, digits, {@code _} and {@code -}, at most
     * {@value #MAX_GAME_ID_LENGTH} characters (the namespace rule of ADR-0032).
     *
     * @param gameId The game id.
     * @throws IllegalArgumentException If the game id is {@code null} or not valid.
     */
    private static void checkGameId(String gameId)
    {
        if (gameId == null
            || gameId.isEmpty()
            || gameId.length() > MAX_GAME_ID_LENGTH
            || !isLowerLetter(gameId.charAt(0)))
        {
            throw new IllegalArgumentException(ERROR_GAME_ID + gameId);
        }
        for (int i = 1; i < gameId.length(); i++)
        {
            if (!isIdCharacter(gameId.charAt(i)))
            {
                throw new IllegalArgumentException(ERROR_GAME_ID + gameId);
            }
        }
    }

    /**
     * Tells whether a character is a lower case letter of ASCII.
     *
     * @param character The character.
     * @return {@code true} for {@code a} to {@code z}.
     */
    private static boolean isLowerLetter(char character)
    {
        return character >= 'a' && character <= 'z';
    }

    /**
     * Tells whether a character may follow the first one of a game id.
     *
     * @param character The character.
     * @return {@code true} for a lower case letter, a digit, {@code _} and {@code -}.
     */
    private static boolean isIdCharacter(char character)
    {
        final boolean digit = character >= '0' && character <= '9';
        return isLowerLetter(character) || digit || character == '_' || character == '-';
    }

    /**
     * Checks a key: not {@code null}, not ending with {@link #TEMPORARY_SUFFIX}.
     *
     * @param key The key.
     * @throws IllegalArgumentException If the key is {@code null} or ends with {@link #TEMPORARY_SUFFIX}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException(ERROR_KEY);
        }
        if (key.path().endsWith(TEMPORARY_SUFFIX))
        {
            throw new IllegalArgumentException("Key of a temporary file: " + key.path());
        }
    }

    /**
     * Returns the start of the paths of the keys stored directly in a folder.
     *
     * @param folder The folder, {@code ""} for the root.
     * @return {@code ""} for the root, otherwise the folder followed by the separator.
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    private static String toPrefix(String folder)
    {
        if (folder == null)
        {
            throw new IllegalArgumentException("Folder must not be null");
        }
        final String prefix;
        if (folder.isEmpty())
        {
            prefix = folder;
        }
        else
        {
            prefix = new ResourceKey(folder).path() + FileRoot.SEPARATOR;
        }
        return prefix;
    }

    /**
     * Tells whether an entry of a folder is listed: a regular file whose name is a key segment and not a temporary
     * file.
     *
     * @param folder The folder.
     * @param name The name of the entry.
     * @return {@code true} if the entry is listed.
     */
    private static boolean isListed(File folder, String name)
    {
        final boolean temporary = name.endsWith(TEMPORARY_SUFFIX);
        return !temporary && name.indexOf(BACKSLASH) < 0 && new File(folder, name).isFile();
    }

    /** Files under the root. */
    private final FileRoot files;

    /**
     * Creates a provider of the files under a root folder, created with its parents when missing.
     *
     * @param root The root folder.
     * @throws IllegalArgumentException If {@code root} is {@code null}, is not a folder and cannot be created, or has
     *             no canonical path.
     */
    public FileStorageProvider(File root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        try
        {
            Files.createDirectories(root.toPath());
        }
        catch (final IOException exception)
        {
            throw new IllegalArgumentException("Not a folder: " + root, exception);
        }
        files = new FileRoot(root);
    }

    /**
     * Returns the root folder.
     *
     * @return The canonical root folder.
     */
    public File getRoot()
    {
        return files.getRoot();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #TEMPORARY_SUFFIX}.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        checkKey(key);
        return files.find(key) != null;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #TEMPORARY_SUFFIX}.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} also when the file resolves
     *             outside the root.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        checkKey(key);
        return files.open(key);
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code true}: the provider stores the game's files.
     */
    @Override
    public boolean isWritable()
    {
        return true;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Creates the missing folders of the key and the temporary file at once; the target is replaced at the first close
     * of the stream (see the class description).
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #TEMPORARY_SUFFIX}.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if a folder or the temporary
     *             file cannot be created, or if the file resolves outside the root.
     */
    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        checkKey(key);
        final File target = new File(files.getRoot(), key.path());
        try
        {
            if (!files.isUnderRoot(target))
            {
                throw FileRoot.outside(key, target);
            }
            final File folder = target.getParentFile();
            Files.createDirectories(folder.toPath());
            final File temporary = new File(folder, target.getName() + TEMPORARY_SUFFIX);
            return new StorageOutput(key, temporary, target, new FileOutputStream(temporary));
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Lists the regular files of the folder, with the exact case of the folder; never a temporary file nor a name that
     * is not a key segment. A file that resolves outside the root is listed, as {@link #has(ResourceKey)} tells it,
     * and refused when opened.
     * </p>
     *
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    @Override
    public List<ResourceKey> list(String folder)
    {
        final String prefix = toPrefix(folder);
        final File directory = files.findFolder(folder);
        final List<ResourceKey> keys = new ArrayList<>();
        if (directory != null)
        {
            for (final String name : FileRoot.getNames(directory))
            {
                if (isListed(directory, name))
                {
                    keys.add(new ResourceKey(prefix + name));
                }
            }
        }
        return keys;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * A leftover temporary file of the key stays; the next write of the key replaces it.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #TEMPORARY_SUFFIX}.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the file cannot be deleted
     *             or resolves outside the root.
     */
    @Override
    public boolean delete(ResourceKey key)
    {
        checkKey(key);
        final File file = files.find(key);
        boolean deleted = false;
        if (file != null)
        {
            try
            {
                if (!files.isUnderRoot(file))
                {
                    throw FileRoot.outside(key, file);
                }
                deleted = Files.deleteIfExists(file.toPath());
            }
            catch (final IOException exception)
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
            }
        }
        return deleted;
    }
}
