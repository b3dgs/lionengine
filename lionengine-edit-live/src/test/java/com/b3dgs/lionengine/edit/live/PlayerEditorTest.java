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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.StringTableBuilder;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Test the player profile of {@link LiveEditor}: the changes checked by the scope, saved into the patches and read
 * again after a restart, undo and redo left out of the patch, the inspector limited to the {@code player-editable}
 * parameters with the texts of the game, the level mode limited to the operations and definitions of the scope, and
 * the controls bar of a player.
 */
final class PlayerEditorTest
{
    /** The pointer of the count. */
    private static final String COUNT = "/count";
    /** A crate of the level, listed. */
    private static final LevelObject CRATE = new LevelObject(null, LevelFiles.CRATE, null, 0.0, 0.0, null);
    /** A post of the level, listed. */
    private static final LevelObject POST = new LevelObject(new ResourceKey("objects/post.json"),
                                                            null,
                                                            null,
                                                            0.0,
                                                            0.0,
                                                            null);
    /** A lamp, offered by the game but not listed by the scope. */
    private static final LevelObject LAMP = new LevelObject(new ResourceKey("objects/lamp.json"),
                                                            null,
                                                            null,
                                                            0.0,
                                                            0.0,
                                                            null);
    /** The strings of the game. */
    private static final StringTable STRINGS = new StringTableBuilder("en").put("all.count", "COUNT")
                                                                           .put(LiveEditor.STRING_UNDO, "BACK")
                                                                           .put(LiveEditor.STRING_REDO, "AGAIN")
                                                                           .put(LiveEditor.STRING_CLOSE, "DONE")
                                                                           .put(LiveEditor.STRING_REFUSED, "NO")
                                                                           .put(LiveEditor.STRING_REMOVE, "DEL")
                                                                           .put(LiveEditor.STRING_PLACE, "ADD")
                                                                           .put("edit.object.test:crate", "CRATE")
                                                                           .put("edit.object.post", "POST")
                                                                           .put("edit.object.lamp", "LAMP")
                                                                           .build();
    /** The layer of the objects of the level. */
    private static final int THINGS = 1;
    /** The marker layer of the level, the last object layer. */
    private static final int MARKERS = 2;
    /** The index of the status line in the controls bar. */
    private static final int STATUS = 3;

    /**
     * Creates the scope of the tests: the file of all types, and the level with operations.
     *
     * @param operations The operations on the level.
     * @return The scope, closed.
     */
    private static PlayerScope scope(Set<LevelOperation> operations)
    {
        final Schema crate = new Schema();
        crate.integer(LevelFiles.SIZE).description("Size.").min(1).playerEditable("crate.size").optional();
        crate.close();
        final Registry<Object> kinds = new Registry<>();
        kinds.register(LevelFiles.CRATE, crate, configuration -> configuration);
        final PlayerScope scope = new PlayerScope();
        scope.allowFile(EditorFixture.ALL);
        scope.allowFile(LiveTesting.CRATE);
        scope.allowLevel(LevelFiles.KEY, List.of(CRATE, POST), operations, kinds);
        scope.close();
        return scope;
    }

    /** The fixture, of a player. */
    private final EditorFixture fixture = new EditorFixture(scope(EnumSet.allOf(LevelOperation.class)), STRINGS);

    /**
     * Closes the fixture.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Posts a change of the count and delivers it.
     *
     * @param count The count.
     */
    private void count(long count)
    {
        fixture.editor.post(EditorFixture.ALL, new OperationGroup(List.of(Operation.replace(COUNT, count))));
        fixture.inbox.deliverAll();
    }

    /**
     * Returns the number of objects of an object layer of the level.
     *
     * @param layer The index of the layer.
     * @return The number of objects.
     */
    private int count(int layer)
    {
        return ((ObjectLayer) LevelFiles.level(fixture.editor.getDocument(LevelFiles.KEY)).layers().get(layer)).objects()
                                                                                                               .size();
    }

    /**
     * Reads the file of all types as a game started again reads it: through new patches over the same storage.
     *
     * @return The root of the file.
     */
    private JsonValue restarted()
    {
        final PlayerPatches patches = new PlayerPatches(new SaveStore(fixture.storage),
                                                        new Resources(fixture.files),
                                                        List.of(EditorFixture.ALL_FORMAT),
                                                        scope(Set.of()));
        try (InputStream input = patches.getProvider().open(EditorFixture.ALL))
        {
            return new JsonReader().read(input.readAllBytes(), EditorFixture.ALL.path());
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Returns the number of groups of the patch of the file of all types.
     *
     * @return The number of groups.
     */
    private int patchSize()
    {
        return new SaveStore(fixture.storage).read(PlayerPatches.getPatchKey(EditorFixture.ALL),
                                                   (key, data) -> Journal.read(data, key.path()))
                                             .size();
    }

    /**
     * A change of a {@code player-editable} parameter is applied and saved, read again after a restart; a change of
     * another parameter is refused and reported.
     */
    @Test
    void testChangesSaved()
    {
        assertEquals(EditProfile.PLAYER, fixture.editor.getProfile());
        count(4L);
        fixture.editor.post(EditorFixture.ALL, new OperationGroup(List.of(Operation.replace("/ratio", 0.5))));
        fixture.inbox.deliverAll();

        assertEquals(4, fixture.member(EditorFixture.ALL, "count").asInt());
        assertEquals(0.25, fixture.member(EditorFixture.ALL, "ratio").asDouble());
        assertEquals(1, fixture.editor.getRefusalCount());
        assertEquals("Not allowed for a player: replace /ratio", fixture.editor.getLastRefusal().getMessage());

        fixture.editor.save();
        assertEquals(4, restarted().asObject().get("count").asInt());
        assertFalse(new SaveStore(fixture.storage).list("edit").contains(LiveEditor.JOURNAL));
    }

    /**
     * An undo takes its change out of the patch and a redo puts it back; a change made after an undo drops the redo.
     */
    @Test
    void testUndoRedo()
    {
        count(4L);
        count(6L);
        fixture.editor.postUndo(EditorFixture.ALL);
        fixture.inbox.deliverAll();
        fixture.editor.save();
        assertEquals(1, patchSize());
        assertEquals(4, restarted().asObject().get("count").asInt());

        fixture.editor.postRedo(EditorFixture.ALL);
        fixture.inbox.deliverAll();
        fixture.editor.save();
        assertEquals(2, patchSize());
        assertEquals(6, restarted().asObject().get("count").asInt());

        fixture.editor.postUndo(EditorFixture.ALL);
        fixture.editor.postUndo(EditorFixture.ALL);
        fixture.inbox.deliverAll();
        count(2L);
        fixture.editor.postRedo(EditorFixture.ALL);
        fixture.inbox.deliverAll();
        fixture.editor.close();
        assertEquals(1, patchSize());
        assertEquals(2, restarted().asObject().get("count").asInt());
        assertEquals(1, fixture.editor.getRefusalCount());
    }

    /**
     * A document opened again after a save keeps the groups of its patch and adds the new ones.
     */
    @Test
    void testOpenedAfterSave()
    {
        count(4L);
        fixture.editor.close();
        try (EditorFixture next = new EditorFixture(scope(Set.of()), STRINGS))
        {
            final ResourceKey patch = PlayerPatches.getPatchKey(EditorFixture.ALL);
            next.storage.put(patch, new SaveStore(fixture.storage).read(patch, (key, data) -> data));
            assertEquals(4, next.member(EditorFixture.ALL, "count").asInt());
            next.editor.post(EditorFixture.ALL, new OperationGroup(List.of(Operation.replace(COUNT, 7L))));
            next.inbox.deliverAll();
            next.editor.save();
            final Journal journal = new SaveStore(next.storage).read(patch,
                                                                     (key, data) -> Journal.read(data, key.path()));
            assertEquals(2, journal.size());
        }
    }

    /**
     * A file the scope does not allow is refused; a remote group is never posted.
     */
    @Test
    void testOutOfScope()
    {
        final ResourceKey other = LiveTesting.DUST;
        fixture.editor.post(other, new OperationGroup(List.of(Operation.replace("/rate", 2L))));
        fixture.inbox.deliverAll();

        assertEquals("Not allowed for a player: " + other.path(), fixture.editor.getLastRefusal().getMessage());
        assertFalse(fixture.editor.isOpened(other));
        assertFalse(fixture.editor.postRemote(new JournalGroup(EditorFixture.ALL.path(),
                                                               1,
                                                               "0",
                                                               new OperationGroup(List.of(Operation.test(COUNT,
                                                                                                         3L))))));
    }

    /**
     * The inspector shows the {@code player-editable} parameters only, labeled by the strings of the game; an object
     * definition shows nothing; the controls bar holds undo, redo and close, and tells a refusal.
     */
    @Test
    void testInterface()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        final List<Widget> bar = fixture.editor.getInterface().getControls().getPage().getWidgets();
        assertEquals("BACK", bar.get(0).getLabel().toString());
        assertEquals("AGAIN", bar.get(1).getLabel().toString());
        assertEquals("DONE", bar.get(2).getLabel().toString());
        assertEquals(PlayerBar.STATUS, bar.get(STATUS).getId());

        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
        final List<Widget> widgets = fixture.widgets();
        assertEquals(2, widgets.size());
        assertEquals("", widgets.get(0).getLabel().toString());
        assertEquals("COUNT", widgets.get(1).getLabel().toString());

        fixture.click(fixture.screenX(2.0), fixture.screenY(1.0));
        assertNull(fixture.editor.getShownFile());

        fixture.editor.post(EditorFixture.ALL, new OperationGroup(List.of(Operation.replace("/ratio", 0.5))));
        fixture.deliver();
        assertEquals("NO", bar.get(STATUS).getLabel().toString());
        assertTrue(fixture.editor.isPaused());

        count(4L);
        fixture.update();
        fixture.click(EditorFixture.button(0), EditorFixture.row(-2));
        fixture.deliver();
        assertEquals(3, fixture.member(EditorFixture.ALL, "count").asInt());

        fixture.click(EditorFixture.button(2), EditorFixture.row(-2));
        assertFalse(fixture.editor.isInterfaceOpen());
        assertEquals(0, patchSize());
    }

    /**
     * The level mode offers the definitions the scope lists, labeled by the strings of the game, and places, moves and
     * removes them; an object not listed is never removed.
     */
    @Test
    void testLevelMode()
    {
        fixture.objects.setLevel(LevelFiles.KEY, List.of(CRATE, POST, LAMP));
        fixture.objects.addObject(LevelFiles.KEY, 0L, 1.0, 1.0, 1.0, 1.0);
        fixture.objects.addObject(LevelFiles.KEY, 2L, 2.0, 2.0, 1.0, 1.0);
        fixture.open(LiveFrontEnd.MOUSE);

        fixture.click(fixture.screenX(8.0), fixture.screenY(5.0));
        final List<Widget> widgets = fixture.widgets();
        assertEquals(List.of("", "", "DEL", "ADD", "CRATE", "POST"),
                     widgets.stream().map(widget -> widget.getLabel().toString()).toList());
        fixture.click(10.0, EditorFixture.row(4));
        fixture.deliver();
        assertEquals(1, count(MARKERS));

        fixture.click(fixture.screenX(2.0), fixture.screenY(2.0));
        assertEquals("", fixture.widgets().get(1).getLabel().toString());
        fixture.click(10.0, EditorFixture.row(2));
        fixture.deliver();
        assertEquals(3, count(THINGS));
        assertEquals("NO", fixture.editor.getInterface().getControls().getPage().getWidgets().get(STATUS).getLabel()
                                         .toString());

        fixture.click(fixture.screenX(1.0), fixture.screenY(1.0));
        assertEquals("CRATE", fixture.widgets().get(1).getLabel().toString());
        fixture.click(10.0, EditorFixture.row(2));
        fixture.deliver();
        assertEquals(2, count(THINGS));
    }

    /**
     * Without place and remove, the level mode offers neither.
     */
    @Test
    void testLevelModeLimited()
    {
        try (EditorFixture moves = new EditorFixture(scope(EnumSet.of(LevelOperation.MOVE)), STRINGS))
        {
            moves.objects.setLevel(LevelFiles.KEY, List.of(CRATE, POST));
            moves.objects.addObject(LevelFiles.KEY, 0L, 1.0, 1.0, 1.0, 1.0);
            moves.open(LiveFrontEnd.MOUSE);
            moves.click(moves.screenX(1.0), moves.screenY(1.0));

            assertEquals(2, moves.widgets().size());
        }
    }

    /**
     * The arguments of the player profile are checked.
     */
    @Test
    void testArguments()
    {
        final InboxSpy inbox = new InboxSpy();
        final Resources resources = new Resources();
        final List<EditFormat> formats = List.of();
        final PlayerPatches patches = fixture.patches;
        final Log log = new Log();
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(null, resources, formats, patches, STRINGS, log));
        assertThrows(IllegalArgumentException.class, () -> new LiveEditor(inbox, resources, formats, null, STRINGS, log));
        assertThrows(IllegalArgumentException.class, () -> new LiveEditor(inbox, resources, formats, patches, null, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new LiveEditor(inbox, resources, formats, patches, STRINGS, null));
    }
}
