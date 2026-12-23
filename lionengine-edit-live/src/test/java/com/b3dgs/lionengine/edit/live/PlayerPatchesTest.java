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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Test {@link PlayerPatches}: the patches of a player in the save store, served patched by the provider placed first,
 * replayed after a game update, checked by the scope, rewritten at a save and reset.
 */
final class PlayerPatchesTest
{
    /** The format of the tuning file. */
    private static final String TUNING_FORMAT = "test.tuning";
    /** The key of the tuning file. */
    private static final ResourceKey TUNING = new ResourceKey("tuning.json");
    /** The tuning file. */
    private static final String TUNING_FILE = """
        {"format": "test.tuning", "version": 1, "speed": 1.0, "secret": 3}
        """;
    /** The key of the level of the player. */
    private static final ResourceKey MINE = new ResourceKey("levels/mine.json");
    /** The schema of the tuning file. */
    private static final Schema SCHEMA = new Schema();
    /** The schema of the values of a crate. */
    private static final Schema CRATE = new Schema();
    /** The edit format of the tuning file. */
    private static final EditFormat TUNING_EDIT;
    /** The crate of the level. */
    private static final LevelObject CRATE_OBJECT = new LevelObject(null, LevelFiles.CRATE, null, 0.0, 0.0, null);
    /** The layer of the objects. */
    private static final int THINGS = 1;
    /** The pointer of the horizontal position of the crate. */
    private static final String CRATE_X = "/layers/1/objects/0/x";
    /** The pointer of the size of the crate. */
    private static final String SIZE = "/layers/1/objects/0/values/size";

    static
    {
        SCHEMA.choice("format", TUNING_FORMAT).description("Kind.").required();
        SCHEMA.integer("version").description("Version.").min(1).required();
        SCHEMA.real("speed").description("Speed.").playerEditable("tuning.speed").defaultValue(Double.valueOf(1.0));
        SCHEMA.integer("secret").description("Secret.").defaultValue(Integer.valueOf(0));
        SCHEMA.close();
        CRATE.integer(LevelFiles.SIZE).description("Size.").min(1).playerEditable("crate.size").optional();
        CRATE.close();
        TUNING_EDIT = new EditFormat(TUNING_FORMAT, SCHEMA, (root, resources, key) ->
        {
            // Accepts every file the schema accepts.
        });
    }

    /** The shipped files. */
    private final FakeResourceProvider files = new FakeResourceProvider(false);
    /** The writable storage. */
    private final FakeResourceProvider storage = new FakeResourceProvider(true);
    /** The save store. */
    private final SaveStore store = new SaveStore(storage);

    /**
     * Creates the test.
     */
    PlayerPatchesTest()
    {
        files.put(LevelFiles.KEY, LiveTesting.bytes(LevelFiles.FILE));
        files.put(TUNING, LiveTesting.bytes(TUNING_FILE));
    }

    /**
     * Creates the closed scope of the tests: the tuning file, the level and the level of the player.
     *
     * @return The scope.
     */
    private static PlayerScope scope()
    {
        final Registry<Object> kinds = new Registry<>();
        kinds.register(LevelFiles.CRATE, CRATE, configuration -> configuration);
        final PlayerScope scope = new PlayerScope();
        scope.allowFile(TUNING);
        scope.allowLevel(LevelFiles.KEY, List.of(CRATE_OBJECT), EnumSet.allOf(LevelOperation.class), kinds);
        scope.allowLevel(MINE, List.of(CRATE_OBJECT), EnumSet.allOf(LevelOperation.class), kinds);
        scope.addPlayerLevel(MINE, LevelFiles.KEY);
        scope.close();
        return scope;
    }

    /**
     * Creates new patches over the store, as a game starting.
     *
     * @return The patches.
     */
    private PlayerPatches patches()
    {
        return new PlayerPatches(store, new Resources(files), List.of(LevelFiles.FORMAT, TUNING_EDIT), scope());
    }

    /**
     * Reads a document through the resources of a game, the provider of the patches first, with its format.
     *
     * @param patches The patches.
     * @param key The key of the document.
     * @param format The format.
     * @return The document read.
     */
    private EditDocument read(PlayerPatches patches, ResourceKey key, EditFormat format)
    {
        final Resources game = new Resources(patches.getProvider(), files);
        return EditDocument.open(game.readBytes(key, 1 << 20), key, format, game);
    }

    /**
     * Makes a group on a document opened by the patches, as the player editor does.
     *
     * @param patches The patches.
     * @param key The key of the document.
     * @param group The group.
     * @return The group as journaled.
     */
    private static JournalGroup made(PlayerPatches patches, ResourceKey key, OperationGroup group)
    {
        final Journal journal = new Journal();
        journal.apply(patches.open(key), group);
        return journal.get(0);
    }

    /**
     * Saves groups after the kept ones, as the player editor does.
     *
     * @param patches The patches.
     * @param key The key of the document.
     * @param groups The groups made.
     */
    private static void save(PlayerPatches patches, ResourceKey key, List<JournalGroup> groups)
    {
        final List<JournalGroup> written = patches.getKept(key);
        written.addAll(groups);
        patches.write(key, written);
    }

    /**
     * Returns a group of operations.
     *
     * @param operations The operations.
     * @return The group.
     */
    private static OperationGroup group(Operation... operations)
    {
        return new OperationGroup(List.of(operations));
    }

    /**
     * Writes a patch by hand.
     *
     * @param key The key of the document.
     * @param groups The groups.
     */
    private void write(ResourceKey key, JournalGroup... groups)
    {
        final Journal journal = new Journal();
        for (final JournalGroup group : groups)
        {
            journal.add(group);
        }
        store.write(PlayerPatches.getPatchKey(key), journal.toBytes());
    }

    /**
     * Without a patch, a key is left to the next providers; a level of the player serves its template.
     */
    @Test
    void testNoPatch()
    {
        final PlayerPatches patches = patches();

        assertFalse(patches.getProvider().has(LevelFiles.KEY));
        assertFalse(patches.isPatched(TUNING));
        assertTrue(patches.getProvider().has(MINE));
        assertFalse(patches.getProvider().isWritable());

        final Level mine = LevelFiles.level(read(patches, MINE, LevelFiles.FORMAT));
        assertEquals(LevelFiles.level(LevelFiles.open()).width(), mine.width());
        assertEquals(0, patches.getReport(MINE).getEntries().size());
        assertNull(patches.getReport(LevelFiles.KEY));
        assertNull(patches.getError(MINE));
    }

    /**
     * A change saved is served patched to a game started again, read by the reader of the level format.
     */
    @Test
    void testSaved()
    {
        final PlayerPatches first = patches();
        final JournalGroup moved = made(first, MINE, new LevelEdits(first.open(MINE).getRoot()).moveObject(THINGS,
                                                                                                          0,
                                                                                                          3.0,
                                                                                                          1.0));
        save(first, MINE, List.of(moved));
        final JournalGroup more = made(first, MINE, new LevelEdits(first.open(MINE).getRoot()).moveObject(THINGS,
                                                                                                         0,
                                                                                                         2.0,
                                                                                                         1.0));
        save(first, MINE, List.of(more));

        final PlayerPatches next = patches();
        assertTrue(next.hasPatch(MINE));
        final EditDocument mine = read(next, MINE, LevelFiles.FORMAT);

        assertEquals(2.0, ((ObjectLayer) LevelFiles.level(mine).layers().get(THINGS)).objects().get(0).x());
        assertEquals(2, next.getReport(MINE).getApplied());
        assertNotNull(next.getReport(MINE));
        assertFalse(next.hasPatch(LevelFiles.KEY));
    }

    /**
     * After a game update, a group whose tests pass is applied, the others skipped and reported, then dropped at the
     * next save.
     */
    @Test
    void testChangedBase()
    {
        final PlayerPatches first = patches();
        final JournalGroup moved = made(first, LevelFiles.KEY, group(Operation.test(CRATE_X, 1.0),
                                                                               Operation.replace(CRATE_X, 3.0)));
        final JournalGroup size = made(first, LevelFiles.KEY, group(Operation.test(SIZE, 2L), Operation.replace(SIZE, 5L)));
        save(first, LevelFiles.KEY, List.of(moved, size));

        files.put(LevelFiles.KEY,
                  LiveTesting.bytes(LevelFiles.FILE.replace("\"values\": {\"size\": 2}", "\"values\": {\"size\": 4}")));
        final PlayerPatches updated = patches();
        final EditDocument level = read(updated, LevelFiles.KEY, LevelFiles.FORMAT);
        final ReplayResult report = updated.getReport(LevelFiles.KEY);

        assertEquals(3.0, LevelFiles.at(level, CRATE_X).asDouble());
        assertEquals(4, LevelFiles.at(level, SIZE).asInt());
        assertEquals(1, report.getApplied());
        assertEquals(1, report.getSkipped());
        assertEquals(ReplayResult.Status.SKIPPED, report.getEntries().get(1).status());

        save(updated, LevelFiles.KEY, List.of());
        final Journal kept = store.read(PlayerPatches.getPatchKey(LevelFiles.KEY),
                                        (key, data) -> Journal.read(data, key.path()));
        assertEquals(1, kept.size());
    }

    /**
     * A patch written by hand cannot reach what the scope refuses: the group is refused, or skipped on a changed
     * document, never applied; a group of another document is refused.
     */
    @Test
    void testOutOfScope()
    {
        final EditDocument shipped = LevelFiles.open();
        final String hash = shipped.getHash();
        final OperationGroup cells = new OperationGroup(List.of(Operation.replace("/layers/0/rows/0",
                                                                                  LevelFiles.json("\"0 0 0 0\""))));
        write(LevelFiles.KEY,
              new JournalGroup(LevelFiles.KEY.path(), 1, hash, cells),
              new JournalGroup(LevelFiles.KEY.path(), 2, "0", cells),
              new JournalGroup(TUNING.path(), 1, hash, cells));
        final PlayerPatches patches = patches();

        assertArrayEquals(shipped.toBytes(), read(patches, LevelFiles.KEY, LevelFiles.FORMAT).toBytes());
        final List<ReplayResult.Entry> entries = patches.getReport(LevelFiles.KEY).getEntries();
        assertEquals(ReplayResult.Status.REFUSED, entries.get(0).status());
        assertEquals("Not allowed for a player: replace /layers/0/rows/0", entries.get(0).reason());
        assertEquals(ReplayResult.Status.SKIPPED, entries.get(1).status());
        assertTrue(entries.get(1).reason().startsWith("the base differs and Not allowed"), entries.get(1).reason());
        assertEquals(ReplayResult.Status.REFUSED, entries.get(2).status());
        assertEquals("Another document: " + TUNING.path(), entries.get(2).reason());
    }

    /**
     * The {@code player-editable} parameter of a file is patched, another one is refused.
     */
    @Test
    void testFile()
    {
        final EditDocument shipped = EditDocument.open(LiveTesting.bytes(TUNING_FILE),
                                                       TUNING,
                                                       TUNING_EDIT,
                                                       new Resources());
        final String hash = shipped.getHash();
        write(TUNING,
              new JournalGroup(TUNING.path(), 1, hash, group(Operation.replace("/speed", 2.5))),
              new JournalGroup(TUNING.path(), 2, hash, group(Operation.replace("/secret", 9L))),
              new JournalGroup(TUNING.path(), 2, hash, group(Operation.test("/secret", 3L))));
        final PlayerPatches patches = patches();
        final EditDocument tuning = read(patches, TUNING, TUNING_EDIT);

        assertEquals(2.5, LevelFiles.at(tuning, "/speed").asDouble());
        assertEquals(3, LevelFiles.at(tuning, "/secret").asInt());
        final ReplayResult report = patches.getReport(TUNING);
        assertEquals(2, report.getApplied());
        assertEquals(ReplayResult.Status.SKIPPED, report.getEntries().get(1).status());
        assertEquals("the base differs and Not allowed for a player: replace /secret", report.getEntries().get(1).reason());
    }

    /**
     * A copy of a patch that cannot be read falls back to its backup; with neither, the shipped document is served
     * and the error kept.
     */
    @Test
    void testBackup()
    {
        final PlayerPatches first = patches();
        save(first, TUNING, List.of(made(first, TUNING, group(Operation.replace("/speed", 2.0)))));
        save(first, TUNING, List.of());
        final ResourceKey patch = PlayerPatches.getPatchKey(TUNING);
        storage.put(patch, "{".getBytes(StandardCharsets.UTF_8));

        final PlayerPatches backup = patches();
        assertEquals(2.0, LevelFiles.at(read(backup, TUNING, TUNING_EDIT), "/speed").asDouble());

        storage.put(new ResourceKey(patch.path() + SaveStore.BACKUP_SUFFIX), "[".getBytes(StandardCharsets.UTF_8));
        final PlayerPatches broken = patches();
        assertEquals(1.0, LevelFiles.at(read(broken, TUNING, TUNING_EDIT), "/speed").asDouble());
        assertNotNull(broken.getError(TUNING));
        assertEquals(0, broken.getReport(TUNING).getEntries().size());
    }

    /**
     * A reset deletes the patch and its backup: the shipped data comes back.
     */
    @Test
    void testReset()
    {
        final PlayerPatches patches = patches();
        save(patches, TUNING, List.of(made(patches, TUNING, group(Operation.replace("/speed", 2.0)))));
        save(patches, TUNING, List.of());

        assertTrue(patches.reset(TUNING));
        assertFalse(patches.hasPatch(TUNING));
        assertFalse(patches.getProvider().has(TUNING));
        assertNull(patches.getReport(TUNING));
        assertTrue(store.list("edit/player").isEmpty());
        assertFalse(patches.reset(TUNING));
        assertEquals(1.0,
                     new JsonReader().read(new Resources(patches.getProvider(), files).readBytes(TUNING, 1 << 10),
                                           TUNING.path())
                                     .asObject()
                                     .get("speed")
                                     .asDouble());
    }

    /**
     * The arguments are checked, the provider refuses writing and a key it does not serve.
     */
    @Test
    void testArguments()
    {
        final Resources shipped = new Resources(files);
        final List<EditFormat> formats = List.of(TUNING_EDIT);
        final PlayerScope scope = scope();
        final PlayerScope open = new PlayerScope();
        final List<EditFormat> twice = List.of(TUNING_EDIT, TUNING_EDIT);
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(null, shipped, formats, scope));
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(store, null, formats, scope));
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(store, shipped, null, scope));
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(store, shipped, formats, null));
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(store, shipped, formats, open));
        assertThrows(IllegalArgumentException.class, () -> new PlayerPatches(store, shipped, twice, scope));
        assertThrows(IllegalArgumentException.class, () -> PlayerPatches.getPatchKey(null));
        assertEquals("edit/player/levels/mine.json", PlayerPatches.getPatchKey(MINE).path());

        final PlayerPatches patches = patches();
        final ResourceProvider provider = patches.getProvider();
        final ResourceException missing = assertThrows(ResourceException.class, () -> provider.open(LevelFiles.KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertThrows(IllegalStateException.class, () -> provider.openWrite(TUNING));
        assertThrows(IllegalArgumentException.class, () -> patches.isPatched(null));
        final ResourceKey other = new ResourceKey("other.json");
        assertThrows(IllegalArgumentException.class, () -> patches.open(other));
        final List<JournalGroup> withNull = new ArrayList<>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> save(patches, TUNING, withNull));
        final List<JournalGroup> another = List.of(new JournalGroup(MINE.path(), 1, "0", group(Operation.test("/speed", 1.0))));
        assertThrows(IllegalArgumentException.class, () -> save(patches, TUNING, another));
        assertEquals(scope.getPlayerLevels(), patches.getScope().getPlayerLevels());
    }
}
