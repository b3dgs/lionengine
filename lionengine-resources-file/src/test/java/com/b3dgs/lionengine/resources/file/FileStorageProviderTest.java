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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.WritableProviderContract;

/**
 * Test {@link FileStorageProvider} against the writable provider contract of the {@code resources} test JAR (which runs
 * the provider contract too), and its own rules: atomic replace through a temporary file, leftover temporary files,
 * failed writes, the root and the per-user folder of each desktop system (REQ-SAVE-002, REQ-SAVE-003).
 */
final class FileStorageProviderTest extends WritableProviderContract
{
    /** Key of a save. */
    private static final ResourceKey SLOT = new ResourceKey("saves/slot.json");
    /** Home folder of the per-user folder tests. */
    private static final String HOME = "/home/ann";
    /** Game id of the per-user folder tests. */
    private static final String GAME = "lionengine-showcase";

    /**
     * Writes a file without the provider, creating its folders.
     *
     * @param file The file.
     * @param data The content.
     * @throws IOException If the file cannot be written.
     */
    private static void writeFile(File file, byte[] data) throws IOException
    {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), data);
    }

    /**
     * Creates a symbolic link.
     *
     * @param link The link to create.
     * @param target The file it points to.
     * @return {@code true} if created, {@code false} if the system refuses symbolic links.
     */
    private static boolean createLink(File link, File target)
    {
        try
        {
            Files.createDirectories(link.getParentFile().toPath());
            Files.createSymbolicLink(link.toPath(), target.toPath());
            return true;
        }
        catch (final IOException | UnsupportedOperationException exception)
        {
            return false;
        }
    }

    /**
     * Returns the per-user folder of {@link #GAME}.
     *
     * @param system The system name.
     * @param environment The environment variables.
     * @return The folder.
     */
    private static File userData(String system, Map<String, String> environment)
    {
        return FileStorageProvider.getUserDataFolder(GAME, system, environment, HOME);
    }

    /** Folder of each test, holding the root and files outside it. */
    @TempDir
    File folder;

    @Override
    protected ResourceProvider createWritableProvider()
    {
        return new FileStorageProvider(new File(folder, "root"));
    }

    /**
     * Creates a provider over the root of the test.
     *
     * @return The provider.
     */
    private FileStorageProvider createStorage()
    {
        return new FileStorageProvider(new File(folder, "root"));
    }

    /**
     * The root is created with its parents when missing and kept canonical; a {@code null} root and a root that is a
     * file are refused.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRoot() throws IOException
    {
        final File missing = new File(folder, "a/b/c");
        final File file = new File(folder, "file.bin");
        writeFile(file, new byte[1]);

        assertEquals(missing.getCanonicalFile(), new FileStorageProvider(missing).getRoot());
        assertTrue(missing.isDirectory());
        assertEquals(folder.getCanonicalFile(), new FileStorageProvider(new File(folder, ".")).getRoot());
        assertThrows(IllegalArgumentException.class, () -> new FileStorageProvider(null));
        assertThrows(IllegalArgumentException.class, () -> new FileStorageProvider(file));
        final File below = new File(file, "below");
        assertThrows(IllegalArgumentException.class, () -> new FileStorageProvider(below));
    }

    /**
     * A write goes to a temporary file beside the target, which keeps its content until the close; the close moves
     * the temporary file onto the target.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testAtomicReplace() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        write(provider, SLOT, bytes("previous"));
        final File target = new File(provider.getRoot(), SLOT.path());
        final File temporary = new File(target.getParentFile(), "slot.json" + FileStorageProvider.TEMPORARY_SUFFIX);

        final OutputStream output = provider.openWrite(SLOT);
        output.write(bytes("next"));
        output.flush();

        assertTrue(temporary.isFile());
        assertArrayEquals(bytes("next"), Files.readAllBytes(temporary.toPath()));
        assertArrayEquals(bytes("previous"), Files.readAllBytes(target.toPath()));
        assertEquals(List.of(SLOT), provider.list("saves"));

        output.close();

        assertFalse(temporary.exists());
        assertArrayEquals(bytes("next"), Files.readAllBytes(target.toPath()));
        assertThrows(IOException.class, () -> output.write(1));
        assertThrows(IOException.class, output::flush);
    }

    /**
     * A leftover temporary file is neither present, read nor listed, and the next write of its key replaces it.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLeftoverTemporary() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        write(provider, SLOT, bytes("saved"));
        final File saves = new File(provider.getRoot(), "saves");
        final File leftover = new File(saves, "slot.json" + FileStorageProvider.TEMPORARY_SUFFIX);
        writeFile(leftover, bytes("half"));
        writeFile(new File(saves, "lost.json" + FileStorageProvider.TEMPORARY_SUFFIX), bytes("lost"));
        final ResourceKey lost = new ResourceKey("saves/lost.json");

        assertEquals(List.of(SLOT), provider.list("saves"));
        assertArrayEquals(bytes("saved"), readAll(provider.open(SLOT)));
        assertFalse(provider.has(lost));
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> provider.open(lost)).getReason());
        assertFalse(provider.delete(lost));

        write(provider, SLOT, bytes("replaced"));

        assertFalse(leftover.exists());
        assertArrayEquals(bytes("replaced"), readAll(provider.open(SLOT)));
    }

    /**
     * A key ending with the temporary suffix is refused by every method; a {@code null} key too.
     */
    @Test
    void testTemporaryKeyRefused()
    {
        final FileStorageProvider provider = createStorage();
        final ResourceKey temporary = new ResourceKey("saves/slot.json" + FileStorageProvider.TEMPORARY_SUFFIX);

        assertThrows(IllegalArgumentException.class, () -> provider.has(temporary));
        assertThrows(IllegalArgumentException.class, () -> provider.open(temporary));
        assertThrows(IllegalArgumentException.class, () -> provider.openWrite(temporary));
        assertThrows(IllegalArgumentException.class, () -> provider.delete(temporary));
        assertThrows(IllegalArgumentException.class, () -> provider.has(null));
        assertThrows(IllegalArgumentException.class, () -> provider.open(null));
        assertFalse(new File(provider.getRoot(), "saves").exists());
    }

    /**
     * A write whose target is a folder fails at the close with the key: the folder stays and no temporary file is
     * left.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testFailedWriteOnFolder() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        final File target = new File(provider.getRoot(), SLOT.path());
        writeFile(new File(target, "inside.json"), bytes("inside"));

        final OutputStream output = provider.openWrite(SLOT);
        output.write(bytes("content"));
        final ResourceException exception = assertThrows(ResourceException.class, output::close);

        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(SLOT, exception.getKey());
        assertTrue(target.isDirectory());
        assertArrayEquals(new String[]
        {
            "slot.json"
        }, target.getParentFile().list());
        assertDoesNotThrow(output::close);
    }

    /**
     * A key under a file cannot be written: its folder cannot be created.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testFolderOfKeyIsFile() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        writeFile(new File(provider.getRoot(), "saves"), bytes("file"));

        final ResourceException exception = assertThrows(ResourceException.class, () -> provider.openWrite(SLOT));

        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(List.of(), provider.list("saves"));
    }

    /**
     * A failure while writing or flushing the temporary file deletes it, leaves the target unchanged, throws with the
     * key from the call that failed and closes the stream; a failure to close the temporary file is kept as
     * suppressed.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testFailureDeletesTemporary() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        write(provider, SLOT, bytes("previous"));
        final File target = new File(provider.getRoot(), SLOT.path());
        final File temporary = new File(target.getParentFile(), "slot.json" + FileStorageProvider.TEMPORARY_SUFFIX);

        final StorageOutput writing = new StorageOutput(SLOT, temporary, target, new FailingOutput(temporary, 1));
        final byte[] next = bytes("next");
        final ResourceException written = assertThrows(ResourceException.class, () -> writing.write(next));
        assertEquals(SLOT, written.getKey());
        assertEquals(ResourceException.Reason.INACCESSIBLE, written.getReason());
        assertFalse(temporary.exists());
        assertThrows(IOException.class, () -> writing.write(1));
        assertDoesNotThrow(writing::close);

        final StorageOutput single = new StorageOutput(SLOT, temporary, target, new FailingOutput(temporary, 1));
        assertThrows(ResourceException.class, () -> single.write(1));
        assertFalse(temporary.exists());

        final StorageOutput flushing = new StorageOutput(SLOT, temporary, target, new FailingOutput(temporary, 2));
        flushing.write(bytes("next"));
        assertThrows(ResourceException.class, flushing::flush);
        assertFalse(temporary.exists());

        final StorageOutput closing = new StorageOutput(SLOT, temporary, target, new FailingOutput(temporary, 3));
        closing.write(bytes("next"));
        final ResourceException closed = assertThrows(ResourceException.class, closing::close);
        assertEquals(1, closed.getSuppressed().length);
        assertFalse(temporary.exists());

        assertArrayEquals(bytes("previous"), readAll(provider.open(SLOT)));
    }

    /**
     * A key that resolves outside the root through a link is refused by writing, reading and deleting, and nothing is
     * written outside the root.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLinkOutsideRootRefused() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        final File outside = new File(folder, "outside");
        writeFile(new File(outside, "secret.json"), bytes("secret"));
        assumeTrue(createLink(new File(provider.getRoot(), "saves"), outside), "Symbolic links not available");
        final ResourceKey secret = new ResourceKey("saves/secret.json");
        final ResourceKey created = new ResourceKey("saves/new/created.json");

        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.openWrite(created)).getReason());
        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.open(secret)).getReason());
        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.delete(secret)).getReason());
        assertFalse(new File(outside, "new").exists());
        assertTrue(new File(outside, "secret.json").isFile());
    }

    /**
     * A folder of the root that is a link to a folder that does not exist is refused by writing, and its target is not
     * created: such a link has no real path (ADR-0393: the links are resolved by the file system, not by the
     * canonical path, which resolves none on Windows before Java 24).
     */
    @Test
    void testLinkWithoutTargetRefused()
    {
        final FileStorageProvider provider = createStorage();
        final File absent = new File(folder, "absent");
        assumeTrue(createLink(new File(provider.getRoot(), "saves"), absent), "Symbolic links not available");

        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.openWrite(SLOT)).getReason());
        assertFalse(provider.has(SLOT));
        assertFalse(absent.exists());
    }

    /**
     * A root reached through a link is a root as another: its files resolve under its real path, so they are written,
     * read and deleted, and a link out of it is still refused.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRootBehindLink() throws IOException
    {
        final File real = new File(folder, "real");
        Files.createDirectories(real.toPath());
        final File outside = new File(folder, "outside");
        writeFile(new File(outside, "secret.json"), bytes("secret"));
        final File linked = new File(folder, "linked");
        assumeTrue(createLink(linked, real), "Symbolic links not available");
        final FileStorageProvider provider = new FileStorageProvider(linked);
        assumeTrue(createLink(new File(real, "out"), outside), "Symbolic links not available");
        final ResourceKey secret = new ResourceKey("out/secret.json");

        write(provider, SLOT, bytes("saved"));
        assertArrayEquals(bytes("saved"), readAll(provider.open(SLOT)));
        assertTrue(new File(real, SLOT.path()).isFile());
        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.open(secret)).getReason());
        assertTrue(provider.delete(SLOT));
        assertFalse(provider.has(SLOT));
    }

    /**
     * The root is under itself, and a file that is not built from the root is not under it.
     *
     * @throws IOException If a real path cannot be read.
     */
    @Test
    void testUnderRoot() throws IOException
    {
        final FileRoot files = new FileRoot(folder);

        assertTrue(files.isUnderRoot(files.getRoot()));
        assertTrue(files.isUnderRoot(new File(files.getRoot(), "absent/file.json")));
        assertFalse(files.isUnderRoot(new File("absent-and-relative.json")));
        assertFalse(files.isUnderRoot(folder.getAbsoluteFile().getParentFile()));
    }

    /**
     * A link that stays under the root is followed for reading and deleted as a link.
     */
    @Test
    void testLinkInsideRoot()
    {
        final FileStorageProvider provider = createStorage();
        write(provider, SLOT, bytes("saved"));
        final File slot = new File(provider.getRoot(), SLOT.path());
        assumeTrue(createLink(new File(provider.getRoot(), "alias.json"), slot), "Symbolic links not available");
        final ResourceKey alias = new ResourceKey("alias.json");

        assertArrayEquals(bytes("saved"), readAll(provider.open(alias)));
        assertTrue(provider.delete(alias));
        assertTrue(provider.has(SLOT));
    }

    /**
     * A file name that cannot be a key segment (a backslash, possible on some systems) is not listed.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testListSkipsInvalidNames() throws IOException
    {
        final FileStorageProvider provider = createStorage();
        write(provider, SLOT, bytes("saved"));
        final File odd = new File(new File(provider.getRoot(), "saves"), "odd\\name.json");
        assumeTrue(odd.getParentFile().equals(new File(provider.getRoot(), "saves")), "Backslash is a separator");
        writeFile(odd, bytes("odd"));

        assertEquals(List.of(SLOT), provider.list("saves"));
    }

    /**
     * Windows: {@code APPDATA}, else the roaming folder of the home folder when it is unset or empty.
     */
    @Test
    void testUserDataWindows()
    {
        assertEquals(new File("C:/Users/ann/AppData/Roaming/" + GAME),
                     userData("Windows 11", Map.of("APPDATA", "C:/Users/ann/AppData/Roaming")));
        assertEquals(new File("D:/Data/" + GAME), userData("Windows 10", Map.of("APPDATA", "D:/Data")));
        assertEquals(new File(HOME + "/AppData/Roaming/" + GAME), userData("Windows Server 2022", Map.of()));
        assertEquals(new File(HOME + "/AppData/Roaming/" + GAME), userData("Windows 11", Map.of("APPDATA", "")));
    }

    /**
     * macOS: the application support folder of the home folder, whatever the environment.
     */
    @Test
    void testUserDataMac()
    {
        final File expected = new File(HOME + "/Library/Application Support/" + GAME);

        assertEquals(expected, userData("Mac OS X", Map.of()));
        assertEquals(expected, userData("Mac OS X", Map.of("XDG_DATA_HOME", "/data", "APPDATA", "/appdata")));
    }

    /**
     * Any other system: {@code XDG_DATA_HOME} when it is an absolute path, else the shared data folder of the home
     * folder.
     */
    @Test
    void testUserDataLinux()
    {
        final File local = new File(HOME + "/.local/share/" + GAME);

        assertEquals(new File("/data/user/" + GAME), userData("Linux", Map.of("XDG_DATA_HOME", "/data/user")));
        assertEquals(local, userData("Linux", Map.of()));
        assertEquals(local, userData("Linux", Map.of("XDG_DATA_HOME", "")));
        assertEquals(local, userData("Linux", Map.of("XDG_DATA_HOME", "relative/data")));
        assertEquals(local, userData("FreeBSD", Map.of("APPDATA", "/appdata")));
    }

    /**
     * A game id is a lower case letter, then lower case letters, digits, {@code _} and {@code -}, at most 64
     * characters; any other id is refused, by the factory too, before a folder is created.
     */
    @Test
    void testGameId()
    {
        final String longest = "a" + "b".repeat(FileStorageProvider.MAX_GAME_ID_LENGTH - 1);
        for (final String id : List.of("a", GAME, "my_game-2", longest))
        {
            assertEquals(new File(HOME + "/.local/share/" + id),
                         FileStorageProvider.getUserDataFolder(id, "Linux", Map.of(), HOME),
                         id);
        }
        final List<String> refused = List.of("", "Game", "1game", "-game", "_game", "my game", "my.game", "my/game",
                                             "mygAme", "my~game");
        for (final String id : refused)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> FileStorageProvider.getUserDataFolder(id, "Linux", Map.of(), HOME),
                         id);
            assertThrows(IllegalArgumentException.class, () -> FileStorageProvider.forUserData(id), id);
        }
        final String tooLong = longest + "c";
        assertThrows(IllegalArgumentException.class,
                     () -> FileStorageProvider.getUserDataFolder(tooLong, "Linux", Map.of(), HOME));
        assertThrows(IllegalArgumentException.class, () -> FileStorageProvider.forUserData(null));
    }

    /**
     * Stream of a temporary file that fails on demand.
     */
    private static final class FailingOutput extends FileOutputStream
    {
        /** Failure: 1 on writing, 2 on flushing, 3 on closing. */
        private final int failure;

        /**
         * Creates the stream.
         *
         * @param file The temporary file.
         * @param failure 1 to fail on writing, 2 on flushing, 3 on closing.
         * @throws FileNotFoundException If the file cannot be created.
         */
        FailingOutput(File file, int failure) throws FileNotFoundException
        {
            super(file);
            this.failure = failure;
        }

        @Override
        public void write(int value) throws IOException
        {
            if (failure == 1)
            {
                throw new IOException("Disk full");
            }
            super.write(value);
        }

        @Override
        public void write(byte[] data, int offset, int length) throws IOException
        {
            if (failure == 1)
            {
                throw new IOException("Disk full");
            }
            super.write(data, offset, length);
        }

        @Override
        public void flush() throws IOException
        {
            if (failure == 2)
            {
                throw new IOException("Flush failure");
            }
            super.flush();
        }

        @Override
        public void close() throws IOException
        {
            super.close();
            if (failure == 3)
            {
                throw new IOException("Close failure");
            }
        }
    }
}
