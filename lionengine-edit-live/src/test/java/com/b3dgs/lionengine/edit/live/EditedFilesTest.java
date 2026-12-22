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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Tests of what a game builds after an edit (ADR-0468): the files served as edited by {@link LiveEditor#getProvider()},
 * and the objects an {@link ObjectReloader} is told of after a change, which get the changes made before them.
 */
final class EditedFilesTest
{
    /** Speed and mass of the file. */
    private static final double SPEED = 2.0;
    /** New speed. */
    private static final double NEW_SPEED = 5.0;
    /** New mass. */
    private static final double NEW_MASS = 7.0;

    /** The files of the game. */
    private final FakeResourceProvider files = LiveTesting.files();
    /** The resources serving the files as they are. */
    private final Resources shipped = new Resources(files);
    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The test traits. */
    private final LiveTesting.Traits traits = new LiveTesting.Traits();
    /** The editor. */
    private final LiveEditor editor = new LiveEditor(inbox,
                                                     shipped,
                                                     List.of(LiveTesting.PARTICLES,
                                                             LiveTesting.objects(traits.registry)),
                                                     new SaveStore(new FakeResourceProvider(true)),
                                                     new Log());
    /** The resources serving the files as edited. */
    private final Resources edited = new Resources(editor.getProvider(), files);

    /**
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        editor.close();
    }

    /**
     * Applies a group to the definition of the crate.
     *
     * @param group The group.
     */
    private void change(OperationGroup group)
    {
        assertTrue(editor.post(LiveTesting.CRATE, group));
        inbox.deliverAll();
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * Returns the group that replaces the mass.
     *
     * @return The group.
     */
    private static OperationGroup mass()
    {
        return new OperationGroup(List.of(Operation.replace("/traits/test:mass/value", NEW_MASS)));
    }

    /**
     * Creates a crate from resources, pending until the next flush of the world.
     *
     * @param resources The resources.
     * @return Its ID.
     */
    private long create(Resources resources)
    {
        return ObjectDefinition.read(resources.readJson(LiveTesting.CRATE, new JsonReader()), traits.registry).create();
    }

    /**
     * A loader of the game reads the file as edited after a change, its undo and its redo, and the file of the game
     * before the document is opened and after the editor is closed.
     */
    @Test
    void testProvider()
    {
        final ResourceProvider provider = editor.getProvider();
        final ParticleLoader loader = new ParticleLoader(edited);
        assertSame(provider, editor.getProvider());
        assertFalse(provider.has(LiveTesting.DUST));
        assertEquals(LiveTesting.OLD_RATE, Math.round(loader.load(LiveTesting.DUST).getRate()));

        assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
        inbox.deliverAll();
        assertEquals(LiveTesting.NEW_RATE, Math.round(loader.load(LiveTesting.DUST).getRate()));
        assertArrayEquals(editor.getDocument(LiveTesting.DUST).toBytes(),
                          edited.readBytes(LiveTesting.DUST, Integer.MAX_VALUE));
        assertFalse(provider.isWritable());

        assertTrue(editor.postUndo(LiveTesting.DUST));
        inbox.deliverAll();
        assertEquals(LiveTesting.OLD_RATE, Math.round(loader.load(LiveTesting.DUST).getRate()));
        assertTrue(editor.postRedo(LiveTesting.DUST));
        inbox.deliverAll();
        assertEquals(LiveTesting.NEW_RATE, Math.round(loader.load(LiveTesting.DUST).getRate()));

        editor.close();
        assertFalse(provider.has(LiveTesting.DUST));
        assertEquals(LiveTesting.OLD_RATE, Math.round(loader.load(LiveTesting.DUST).getRate()));
    }

    /**
     * The provider has no file but the documents opened.
     */
    @Test
    void testProviderMissing()
    {
        final ResourceProvider provider = editor.getProvider();
        final ResourceKey missing = new ResourceKey("missing.json");
        editor.getDocument(LiveTesting.DUST);

        assertTrue(provider.has(LiveTesting.DUST));
        assertFalse(provider.has(LiveTesting.CRATE));
        final ResourceException error = assertThrows(ResourceException.class, () -> provider.open(missing));
        assertEquals(ResourceException.Reason.MISSING, error.getReason());
    }

    /**
     * An object built from the file as it is after a change, alive when the reloader is told of it, gets that change;
     * its siblings are not changed again.
     */
    @Test
    void testLateObject()
    {
        final ObjectReloader reloader = new ObjectReloader(shipped, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long first = create(shipped);
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, first);
        change(LiveTesting.speed(NEW_SPEED));
        traits.world.flush();
        final LiveTesting.Amount speed = traits.speeds.get(first);

        final long late = create(shipped);
        traits.world.flush();
        assertEquals(SPEED, traits.speeds.get(late).value);
        reloader.add(LiveTesting.CRATE, late);
        traits.world.flush();

        assertEquals(NEW_SPEED, traits.speeds.get(late).value);
        assertSame(speed, traits.speeds.get(first));
    }

    /**
     * An object still pending when the reloader is told of it gets every change before it with the next one: the speed
     * changed before it, then the mass.
     */
    @Test
    void testLatePendingObject()
    {
        final ObjectReloader reloader = new ObjectReloader(shipped, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long first = create(shipped);
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, first);
        change(LiveTesting.speed(NEW_SPEED));
        final long late = create(shipped);
        reloader.add(LiveTesting.CRATE, late);
        traits.world.flush();
        change(mass());
        traits.world.flush();

        assertEquals(NEW_SPEED, traits.speeds.get(late).value);
        assertEquals(NEW_MASS, traits.masses.get(late).value);
        assertEquals(NEW_SPEED, traits.speeds.get(first).value);
    }

    /**
     * An object built from the file as edited has the change already, and nothing of it is replaced; the next change
     * replaces the trait it changes only.
     */
    @Test
    void testObjectFromEditedFile()
    {
        final ObjectReloader reloader = new ObjectReloader(edited, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long first = create(edited);
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, first);
        change(LiveTesting.speed(NEW_SPEED));
        final long late = create(edited);
        traits.world.flush();
        assertEquals(NEW_SPEED, traits.speeds.get(first).value);
        final LiveTesting.Amount speed = traits.speeds.get(late);
        assertEquals(NEW_SPEED, speed.value);
        reloader.add(LiveTesting.CRATE, late);
        change(mass());
        traits.world.flush();

        assertSame(speed, traits.speeds.get(late));
        assertEquals(NEW_MASS, traits.masses.get(late).value);
        assertEquals(NEW_MASS, traits.masses.get(first).value);
    }

    /**
     * An object removed keeps its place from no other: the ones after it still get their changes.
     */
    @Test
    void testRemoved()
    {
        final ObjectReloader reloader = new ObjectReloader(shipped, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long removed = create(shipped);
        final long kept = create(shipped);
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, removed);
        reloader.add(LiveTesting.CRATE, kept);
        assertTrue(reloader.remove(LiveTesting.CRATE, removed));
        change(LiveTesting.speed(NEW_SPEED));
        traits.world.flush();

        assertEquals(SPEED, traits.speeds.get(removed).value);
        assertEquals(NEW_SPEED, traits.speeds.get(kept).value);
    }

    /**
     * An object added for a file whose changed content has no traits, which no object was there to refuse, is refused
     * with the member missing, as is a change of an object whose file had no traits.
     */
    @Test
    void testWithoutTraits()
    {
        final ObjectReloader reloader = new ObjectReloader(shipped, traits.registry, traits.world);
        final long id = create(shipped);
        traits.world.flush();
        reloader.reload(editor.getDocument(LiveTesting.DUST));

        final DefinitionException late = assertThrows(DefinitionException.class,
                                                      () -> reloader.add(LiveTesting.DUST, id));
        assertEquals(ObjectDefinition.TRAITS, late.getParameter());

        files.put(LiveTesting.CRATE, LiveTesting.bytes("{}"));
        final ObjectReloader other = new ObjectReloader(shipped, traits.registry, traits.world);
        other.add(LiveTesting.CRATE, id);
        files.put(LiveTesting.CRATE, LiveTesting.bytes(LiveTesting.CRATE_FILE));
        final EditDocument document = editor.getDocument(LiveTesting.CRATE);
        final DefinitionException changed = assertThrows(DefinitionException.class, () -> other.reload(document));
        assertEquals(ObjectDefinition.TRAITS, changed.getParameter());
    }
}
