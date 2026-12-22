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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParticleReloader} and {@link ObjectReloader} through a {@link LiveEditor}: the emitters and the
 * living objects built from a changed file see its new values.
 */
final class ReloaderTest
{
    /** Capacity of the emitters. */
    private static final int CAPACITY = 64;
    /** Seconds of an update of the emitters. */
    private static final double QUARTER_SECOND = 0.25;
    /** New speed of the crates. */
    private static final double NEW_SPEED = 5.0;
    /** Mass of the crates. */
    private static final double MASS = 3.0;
    /** New mass of the crates. */
    private static final double NEW_MASS = 7.0;
    /** Speed of the crates. */
    private static final double SPEED = 2.0;

    /**
     * Reads a JSON value.
     *
     * @param text The text.
     * @return The value.
     */
    private static JsonValue json(String text)
    {
        return new JsonReader().read(LiveTesting.bytes(text), "test");
    }

    /** The resources of the game. */
    private final Resources resources = new Resources(LiveTesting.files());
    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The test traits. */
    private final LiveTesting.Traits traits = new LiveTesting.Traits();
    /** The editor. */
    private final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                     inbox,
                                                     resources,
                                                     List.of(LiveTesting.PARTICLES,
                                                             LiveTesting.objects(traits.registry)),
                                                     new SaveStore(new FakeResourceProvider(true)),
                                                     new Log());

    /**
     * An emitter built from a particle file emits at the new rate from the next update.
     */
    @Test
    void testParticleRate()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticleReloader reloader = new ParticleReloader(resources);
        editor.register(ParticleLoader.FORMAT, reloader);
        try (ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(LiveTesting.DUST),
                                                           CAPACITY,
                                                           new RandomSource(1L),
                                                           backend);
             ParticleEmitter other = new ParticleEmitter(new ParticleLoader(resources).load(LiveTesting.DUST),
                                                         CAPACITY,
                                                         new RandomSource(2L),
                                                         backend))
        {
            reloader.add(LiveTesting.DUST, emitter);
            reloader.add(LiveTesting.DUST, other);
            assertTrue(reloader.remove(LiveTesting.DUST, other));
            assertFalse(reloader.remove(LiveTesting.DUST, other));
            assertFalse(reloader.remove(LiveTesting.CRATE, other));
            assertEquals(1, reloader.getCount(LiveTesting.DUST));
            assertEquals(0, reloader.getCount(LiveTesting.CRATE));
            emitter.start();
            emitter.update(QUARTER_SECOND);
            assertEquals(2, emitter.getCount());

            assertTrue(editor.post(LiveTesting.DUST, LiveTesting.rate(LiveTesting.NEW_RATE)));
            inbox.deliverAll();
            emitter.clear();
            emitter.update(QUARTER_SECOND);

            assertEquals(LiveTesting.NEW_RATE, Math.round(emitter.getDefinition().getRate()));
            assertEquals(LiveTesting.OLD_RATE, Math.round(other.getDefinition().getRate()));
            assertEquals(Math.toIntExact(LiveTesting.NEW_RATE / 4L), emitter.getCount());
            assertEquals(0, editor.getRefusalCount());
        }
    }

    /**
     * A definition whose frames differ from an emitter's is refused for all, reported; the document keeps the change.
     */
    @Test
    void testParticleFramesRefused()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticleReloader reloader = new ParticleReloader(resources);
        editor.register(ParticleLoader.FORMAT, reloader);
        try (ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(LiveTesting.DUST),
                                                           CAPACITY,
                                                           new RandomSource(1L),
                                                           backend))
        {
            reloader.add(LiveTesting.DUST, emitter);
            final OperationGroup frames = new OperationGroup(List.of(Operation.replace(LiveTesting.RATE,
                                                                                       LiveTesting.NEW_RATE),
                                                                     Operation.add("/frames",
                                                                                   json("{\"first\": 0, \"last\": 1}"))));
            assertTrue(editor.post(LiveTesting.DUST, frames));
            inbox.deliverAll();

            assertEquals(LiveTesting.OLD_RATE, Math.round(emitter.getDefinition().getRate()));
            assertEquals(1, editor.getRefusalCount());
            assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
            assertEquals(1, editor.getJournalSize());
        }
    }

    /**
     * The particle reloader checks its arguments and refuses an emitter added twice.
     */
    @Test
    void testParticleArguments()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticleReloader reloader = new ParticleReloader(resources);
        assertThrows(IllegalArgumentException.class, () -> new ParticleReloader(null));
        try (ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(LiveTesting.DUST),
                                                           CAPACITY,
                                                           new RandomSource(1L),
                                                           backend))
        {
            reloader.add(LiveTesting.DUST, emitter);
            assertThrows(IllegalArgumentException.class, () -> reloader.add(LiveTesting.DUST, emitter));
            assertThrows(IllegalArgumentException.class, () -> reloader.add(null, emitter));
            assertThrows(IllegalArgumentException.class, () -> reloader.remove(LiveTesting.DUST, null));
        }
    }

    /**
     * The living objects of a definition file get a new trait for the parameters that changed, at the next flush; the
     * traits that did not change are the same instances; a pending or removed object is skipped.
     */
    @Test
    void testObjectTraits()
    {
        final ObjectReloader reloader = new ObjectReloader(resources, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final ObjectDefinition definition = ObjectDefinition.read(json(LiveTesting.CRATE_FILE), traits.registry);
        final long first = definition.create();
        final long removed = definition.create();
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, first);
        reloader.add(LiveTesting.CRATE, removed);
        traits.world.remove(removed);
        traits.world.flush();
        final long pending = definition.create();
        reloader.add(LiveTesting.CRATE, pending);
        final LiveTesting.Amount mass = traits.masses.get(first);

        assertTrue(editor.post(LiveTesting.CRATE, LiveTesting.speed(NEW_SPEED)));
        inbox.deliverAll();
        traits.world.flush();

        assertEquals(NEW_SPEED, traits.speeds.get(first).value);
        assertSame(mass, traits.masses.get(first));
        assertEquals(MASS, traits.masses.get(first).value);
        assertEquals(SPEED, traits.speeds.get(pending).value);
        assertEquals(0, editor.getRefusalCount());

        final LiveTesting.Amount speed = traits.speeds.get(first);
        final OperationGroup masses = new OperationGroup(List.of(Operation.replace("/traits/test:mass/value",
                                                                                   NEW_MASS)));
        assertTrue(editor.post(LiveTesting.CRATE, masses));
        inbox.deliverAll();
        traits.world.flush();

        assertSame(speed, traits.speeds.get(first));
        assertEquals(NEW_SPEED, speed.value);
        assertEquals(NEW_MASS, traits.masses.get(first).value);
    }

    /**
     * Undoing a change applies the old values again.
     */
    @Test
    void testObjectUndo()
    {
        final ObjectReloader reloader = new ObjectReloader(resources, traits.registry, traits.world);
        editor.register(ObjectDefinition.FORMAT, reloader);
        final long id = ObjectDefinition.read(json(LiveTesting.CRATE_FILE), traits.registry).create();
        traits.world.flush();
        reloader.add(LiveTesting.CRATE, id);

        assertTrue(editor.post(LiveTesting.CRATE, LiveTesting.speed(NEW_SPEED)));
        assertTrue(editor.postUndo(LiveTesting.CRATE));
        inbox.deliverAll();
        traits.world.flush();

        assertEquals(SPEED, traits.speeds.get(id).value);
        assertEquals(2, editor.getJournalSize());
    }

    /**
     * The object reloader counts and forgets its objects, ignores a file without objects and checks its arguments.
     */
    @Test
    void testObjectArguments()
    {
        final ObjectReloader reloader = new ObjectReloader(resources, traits.registry, traits.world);
        reloader.add(LiveTesting.CRATE, 1L);
        reloader.add(LiveTesting.CRATE, 2L);
        for (long id = 3L; id < 20L; id++)
        {
            reloader.add(LiveTesting.CRATE, id);
        }
        assertTrue(reloader.remove(LiveTesting.CRATE, 1L));
        assertFalse(reloader.remove(LiveTesting.CRATE, 1L));
        assertFalse(reloader.remove(LiveTesting.DUST, 2L));
        assertEquals(18, reloader.getCount(LiveTesting.CRATE));
        assertEquals(0, reloader.getCount(LiveTesting.DUST));
        reloader.reload(editor.getDocument(LiveTesting.DUST));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(null, 1L));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(null, 1L));
        assertThrows(IllegalArgumentException.class, () -> new ObjectReloader(null, traits.registry, traits.world));
        assertThrows(IllegalArgumentException.class, () -> new ObjectReloader(resources, null, traits.world));
        assertThrows(IllegalArgumentException.class, () -> new ObjectReloader(resources, traits.registry, null));
    }

    /**
     * Two values are the same by content, whatever the order of the members and their places in their files.
     */
    @Test
    void testSameValues()
    {
        assertTrue(JsonValues.same(json("{\"a\": [1, 2.5, \"x\", true, null], \"b\": {}}"),
                                   json("{\"b\": {},\n \"a\": [1, 2.5, \"x\", true, null]}")));
        assertFalse(JsonValues.same(json("{\"a\": 1}"), json("{\"a\": 1.0}")));
        assertFalse(JsonValues.same(json("{\"a\": 1}"), json("{\"b\": 1}")));
        assertFalse(JsonValues.same(json("{\"a\": 1}"), json("{\"a\": 1, \"b\": 2}")));
        assertFalse(JsonValues.same(json("[1, 2]"), json("[2, 1]")));
        assertFalse(JsonValues.same(json("[1]"), json("[1, 1]")));
        assertFalse(JsonValues.same(json("\"x\""), json("\"y\"")));
        assertFalse(JsonValues.same(json("1.5"), json("2.5")));
        assertFalse(JsonValues.same(json("true"), json("false")));
        assertTrue(JsonValues.same(json("null"), json("null")));
    }

    /**
     * The resources of a reloader serve the document under its key, the other files from the game, and write nothing.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testDocumentProvider() throws IOException
    {
        final EditDocument document = editor.getDocument(LiveTesting.DUST);
        final DocumentProvider provider = new DocumentProvider(document.getKey(), document.toBytes(), resources);
        final ResourceKey missing = new ResourceKey("missing.json");

        assertTrue(provider.has(LiveTesting.DUST));
        assertTrue(provider.has(LiveTesting.CRATE));
        assertFalse(provider.has(missing));
        assertFalse(provider.isWritable());
        try (InputStream stream = provider.open(LiveTesting.CRATE))
        {
            assertEquals(LiveTesting.CRATE_FILE.length(), stream.readAllBytes().length);
        }
        try (InputStream stream = provider.open(LiveTesting.DUST))
        {
            assertEquals(document.toBytes().length, stream.readAllBytes().length);
        }
        assertThrows(IllegalStateException.class, () -> provider.openWrite(LiveTesting.DUST));
    }
}
