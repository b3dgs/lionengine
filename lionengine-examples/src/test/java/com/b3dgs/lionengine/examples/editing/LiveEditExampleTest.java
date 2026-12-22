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
package com.b3dgs.lionengine.examples.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.ObjectReloader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Movable;

/**
 * Runs {@link LiveEditExample}: the change posted in a step applies before the next one, the emitter follows the new
 * rate, the journal saved replays on a copy of the file to the same bytes (REQ-DOC-001, REQ-EDIT-004, REQ-EDIT-007);
 * the object reloader applies a new {@code maxSpeed} of {@code lionengine:movable} to a living object; and the pointer
 * selects an object and changes a trait parameter in the interface of the editor (ADR-0354).
 */
final class LiveEditExampleTest
{
    /** Key of the object definition file. */
    private static final ResourceKey CRATE = new ResourceKey("objects/crate.json");
    /** The object definition file: a movable of a maximum speed of 6 m/s. */
    private static final String CRATE_FILE = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:movable": {"maxSpeed": 6.0}
          }
        }
        """;
    /** Registry id of the movable. */
    private static final String MOVABLE = "lionengine:movable";
    /** Maximum speed of the file, in m/s. */
    private static final double OLD_SPEED = 6.0;
    /** Maximum speed after the change, in m/s. */
    private static final double NEW_SPEED = 9.0;

    /**
     * The change is applied before step {@value LiveEditExample#CHANGE_STEP} + 1, the emitter emits at the new rate,
     * and the saved journal replays on a copy of the file to the bytes the editor holds.
     */
    @Test
    void testRun()
    {
        final MemoryProvider storage = new MemoryProvider();
        final RecordingBackend backend = new RecordingBackend();
        final LiveEditExample.Result result = LiveEditExample.run(backend, storage, new Log());

        assertEquals(LiveEditExample.CHANGE_STEP + 1, result.changedAt());
        assertEquals((double) LiveEditExample.NEW_RATE, result.rate());
        assertTrue(result.document().contains("\"rate\": 32"), result.document());

        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        final EditDocument copy = EditDocument.open(LiveEditExample.DUST_FILE.getBytes(StandardCharsets.UTF_8),
                                                    LiveEditExample.DUST,
                                                    LiveEditExample.PARTICLES,
                                                    LiveEditExample.resources());
        final ReplayResult replay = journal.replay(List.of(copy));

        assertEquals(1, journal.size());
        assertTrue(replay.isComplete());
        assertEquals(result.document(), new String(copy.toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * A click selects the crate, its movable page opens, the {@code +} of {@code maxSpeed} changes the document; the
     * crate keeps its speed while the world is paused and takes the new one after the step button; the interface was
     * drawn and the journal saved at the close.
     */
    @Test
    void testSelect()
    {
        final MemoryProvider files = new MemoryProvider();
        final int width = LiveEditExample.GLYPH * LiveEditExample.FONT_CHARACTERS.length();
        new SaveStore(files).write(LiveEditExample.FONT_IMAGE,
                                   PngWriter.rgba(width, LiveEditExample.GLYPH, new int[width * LiveEditExample.GLYPH])
                                            .write());
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(files), backend);
        final MemoryProvider storage = new MemoryProvider();

        final LiveEditExample.Selection result = LiveEditExample.select(cache, backend, storage, new Log());

        assertEquals(LiveEditExample.CRATE, result.shown());
        assertEquals(LiveEditExample.OLD_SPEED, result.pausedSpeed());
        assertEquals(LiveEditExample.NEW_SPEED, result.speed());
        assertTrue(result.drawn() > 0);
        assertTrue(result.document().contains("\"maxSpeed\": 6.1"), result.document());
        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        assertEquals(1, journal.size());
    }

    /**
     * A new {@code maxSpeed} of the movable trait of a definition file reaches a living object built from it at the
     * next flush, through {@link ObjectReloader} and {@link ObjectDefinition#replaceTrait(long, String)}; undo brings
     * the old value back.
     */
    @Test
    void testMovableMaxSpeed()
    {
        final World world = new World();
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(MOVABLE, movables, Movable.FACTORY);
        final StreamProvider files = new StreamProvider();
        files.register(CRATE, () -> new ByteArrayInputStream(CRATE_FILE.getBytes(StandardCharsets.UTF_8)));
        final Resources resources = new Resources(files);
        final EditFormat objects = new EditFormat(ObjectDefinition.FORMAT,
                                                  ObjectDefinition.getSchema(),
                                                  (root, res, key) -> ObjectDefinition.read(root, registry));
        final InboxSpy inbox = new InboxSpy();
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 inbox,
                                                 resources,
                                                 List.of(objects),
                                                 new SaveStore(new MemoryProvider()),
                                                 new Log());
        final ObjectReloader reloader = new ObjectReloader(resources, registry, world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long id = ObjectDefinition.read(new JsonReader().read(CRATE_FILE.getBytes(StandardCharsets.UTF_8),
                                                                    CRATE.path()),
                                              registry)
                                        .create();
        world.flush();
        reloader.add(CRATE, id);
        assertEquals(OLD_SPEED, movables.get(id).getMaxSpeed());

        final OperationGroup change = new OperationGroup(List.of(Operation.replace("/traits/lionengine:movable/maxSpeed",
                                                                                   NEW_SPEED)));
        assertTrue(editor.post(CRATE, change));
        inbox.deliverAll();
        assertEquals(OLD_SPEED, movables.get(id).getMaxSpeed());
        world.flush();
        assertEquals(NEW_SPEED, movables.get(id).getMaxSpeed());

        assertTrue(editor.postUndo(CRATE));
        inbox.deliverAll();
        world.flush();
        assertEquals(OLD_SPEED, movables.get(id).getMaxSpeed());
        assertEquals(0, editor.getRefusalCount());
        editor.close();
    }
}
