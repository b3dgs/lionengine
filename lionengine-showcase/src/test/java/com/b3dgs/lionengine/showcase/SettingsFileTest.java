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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.SavedDocument;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests {@link SettingsFile}: the file read once at the start, written only when something changed, saved when the
 * application goes to the background, read from its backup when the file is damaged, and a failing write logged and
 * tried again (REQ-SAVE-006, REQ-SAVE-007, ADR-0193).
 */
final class SettingsFileTest
{
    /** Name of the game of the tests. */
    private static final String NAME = "test";
    /** Logical frame size of the test. */
    private static final int SIZE = 64;
    /** Display mode of the fake monitor. */
    private static final DisplayMode MODE = new DisplayMode(1280, 720, 60, 32);

    /** The saves of the tests. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The options of the game of the tests. */
    private final Options options = new Options();
    /** Game loop of the platform. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
    {
        // Nothing updates.
    }, (alpha, delta) ->
    {
        // Nothing renders.
    });
    /** Platform of the game, started. */
    private final HeadlessPlatform platform = new HeadlessPlatform(SIZE,
                                                                   SIZE,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Creates the test: the platform is started with a monitor.
     */
    SettingsFileTest()
    {
        platform.setDisplayModes(List.of(MODE));
        platform.start(loop, loop.getInbox());
    }

    /**
     * Keeps the settings of the game of the tests in a store.
     *
     * @param store The store.
     * @param content The options of the game.
     * @return The settings file.
     */
    private SavedDocument<SettingsContent> keep(SaveStore store, SettingsContent content)
    {
        return SettingsFile.keep(platform,
                                 store,
                                 NAME,
                                 content,
                                 TestStrings.create(),
                                 new DisplayOptions(platform, SIZE, SIZE),
                                 saves.getLog());
    }

    /**
     * Delivers an event of the application, on the runtime thread.
     *
     * @param kind The background or the foreground.
     */
    private void deliver(PlatformEvent.Kind kind)
    {
        platform.post(kind);
        platform.iterate();
    }

    /**
     * Without a file the options stay at their defaults without warning, and saving writes nothing; the document, once
     * an option changed, has the format, the version, the options, the language then the display.
     */
    @Test
    void testFirstStart()
    {
        final SavedDocument<SettingsContent> file = keep(saves.getStore(), options);

        assertEquals(0, saves.getWarnings());
        assertEquals(3, options.level);
        file.save();
        assertEquals(0, saves.getWrites(NAME));
        assertFalse(saves.has(NAME));

        options.level = 5;
        file.save();
        assertEquals(1, saves.getWrites(NAME));
        final String text = saves.get(NAME);
        final String start = """
            {
              "format": "showcase.test.settings",
              "version": 1,
              "level": 5,
              "language": "ENGLISH",
              "display": {""";
        assertTrue(text.startsWith(start), text);
        assertTrue(text.endsWith("}\n"), text);
    }

    /**
     * What was saved is read by the next start, which then writes nothing until an option changes.
     */
    @Test
    void testSavedThenRead()
    {
        final SavedDocument<SettingsContent> file = keep(saves.getStore(), options);
        options.level = 7;
        file.save();
        file.detach();

        final Options next = new Options();
        final SavedDocument<SettingsContent> again = keep(saves.getStore(), next);
        assertEquals(7, next.level);
        assertEquals(0, saves.getWarnings());
        again.save();
        assertEquals(1, saves.getWrites(NAME));

        next.level = 8;
        again.save();
        again.save();
        assertEquals(2, saves.getWrites(NAME));
    }

    /**
     * The application going to the background saves a change, once; coming back, or going again with nothing new,
     * writes nothing; a detached file is no longer told.
     */
    @Test
    void testBackground()
    {
        final SavedDocument<SettingsContent> file = keep(saves.getStore(), options);
        options.level = 4;

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, saves.getWrites(NAME));
        deliver(PlatformEvent.Kind.FOREGROUND);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(1, saves.getWrites(NAME));

        options.level = 6;
        file.detach();
        file.detach();
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * A file cut in half is read from its backup with a warning, and the defaults are kept when both are damaged.
     */
    @Test
    void testDamagedFile()
    {
        final SavedDocument<SettingsContent> file = keep(saves.getStore(), options);
        options.level = 2;
        file.save();
        options.level = 9;
        file.save();
        file.detach();
        assertEquals(0, saves.getWarnings());

        saves.put(NAME, "{\"format\": \"showcase.test.settings\", \"vers");
        final Options fromBackup = new Options();
        keep(saves.getStore(), fromBackup).detach();
        assertEquals(2, fromBackup.level);
        assertEquals(1, saves.getWarnings());
        assertTrue(saves.getMessages().get(0).contains("backup"), saves.getMessages().toString());

        saves.getStore().delete(new ResourceKey(NAME + "/settings.json"));
        saves.put(NAME, "{");
        final Options defaults = new Options();
        keep(saves.getStore(), defaults).detach();
        assertEquals(3, defaults.level);
        assertEquals(2, saves.getWarnings());
    }

    /**
     * A write that fails is logged and does not stop the game; the next save tries again with what then holds.
     */
    @Test
    void testFailingWrite()
    {
        final FailingProvider provider = new FailingProvider();
        final SavedDocument<SettingsContent> file = keep(new SaveStore(provider), options);
        assertEquals(0, saves.getWarnings());

        options.level = 5;
        provider.failing = true;
        file.save();
        assertEquals(1, saves.getWarnings());
        assertFalse(provider.memory.has(new ResourceKey(NAME + "/settings.json")));

        provider.failing = false;
        file.save();
        assertEquals(1, saves.getWarnings());
        assertTrue(provider.memory.has(new ResourceKey(NAME + "/settings.json")));
    }

    /**
     * The options of the game of the tests: one level, kept in the file.
     */
    private static final class Options implements SettingsContent
    {
        /** The level. */
        private int level = 3;

        /**
         * Creates the options.
         */
        Options()
        {
            super();
        }

        @Override
        public void write(JsonWriter writer)
        {
            writer.name("level").value(level);
        }

        @Override
        public void read(SettingsReader reader)
        {
            level = reader.getInt("level", level, 0, 9);
        }
    }

    /**
     * A provider whose writes fail on demand.
     */
    private static final class FailingProvider implements ResourceProvider
    {
        /** The memory behind. */
        private final FakeResourceProvider memory = new FakeResourceProvider(true);
        /** Whether a write fails. */
        private boolean failing;

        /**
         * Creates the provider.
         */
        FailingProvider()
        {
            super();
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return memory.has(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return memory.open(key);
        }

        @Override
        public boolean isWritable()
        {
            return true;
        }

        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            if (failing)
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, null);
            }
            return memory.openWrite(key);
        }

        @Override
        public List<ResourceKey> list(String folder)
        {
            return memory.list(folder);
        }

        @Override
        public boolean delete(ResourceKey key)
        {
            return memory.delete(key);
        }
    }
}
