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
package com.b3dgs.lionengine.scenery;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The files of the theme tests (ADR-0439): a palette of three source colors, two background files of one parallax
 * layer each, two water files, the theme files the tests write, a recording backend and an image cache.
 */
final class ThemeFixture
{
    /** Key of the first theme file. */
    static final ResourceKey FIRST = new ResourceKey("theme/first.json");
    /** Key of the second theme file. */
    static final ResourceKey SECOND = new ResourceKey("theme/second.json");
    /** Key of the palette: three source colors. */
    static final ResourceKey PALETTE = new ResourceKey("theme/palette.png");
    /** Key of a palette of other source colors. */
    static final ResourceKey OTHER_PALETTE = new ResourceKey("theme/other.png");
    /** Key of the hills background: horizon 100, one layer of a 32 by 16 image at half the scroll, layer 1. */
    static final ResourceKey HILLS = new ResourceKey("theme/hills.json");
    /** Key of the clouds background: horizon 60, one layer of a 64 by 8 image at a quarter of the scroll, layer 0. */
    static final ResourceKey CLOUDS = new ResourceKey("theme/clouds.json");
    /** Key of the pond water. */
    static final ResourceKey POND = new ResourceKey("theme/pond.json");
    /** Key of the lake water. */
    static final ResourceKey LAKE = new ResourceKey("theme/lake.json");
    /** First source color of the palette. */
    static final int DARK = 0x102030;
    /** Second source color of the palette. */
    static final int MIDDLE = 0x405060;
    /** Third source color of the palette. */
    static final int LIGHT = 0x708090;
    /** Width of the frame. */
    static final int WIDTH = 64;
    /** Height of the frame: the lines of the themes. */
    static final int HEIGHT = 48;
    /** Capacity of the commands. */
    private static final int CAPACITY = 64;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;

    /**
     * Returns the text of a theme file of members.
     *
     * @param members The members after the version, without the comma before them; empty for none.
     * @return The text.
     */
    static String file(String members)
    {
        final String rest = members.isEmpty() ? "" : ", " + members;
        return "{\"format\": \"lionengine.theme\", \"version\": 1" + rest + "}";
    }

    /** The provider of the files. */
    final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The resources. */
    final Resources resources = new Resources(provider);
    /** The backend of the textures and the frames. */
    final RecordingBackend backend = new RecordingBackend();
    /** The image cache. */
    final ImageCache cache = new ImageCache(resources, backend);
    /** The commands. */
    final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

    /**
     * Stores the images and the files.
     */
    ThemeFixture()
    {
        super();

        provider.put(PALETTE, PngWriter.rgba(3, 2, OPAQUE | DARK, OPAQUE | MIDDLE, OPAQUE | LIGHT, OPAQUE, OPAQUE, OPAQUE)
                                       .write());
        provider.put(OTHER_PALETTE, PngWriter.rgba(1, 2, OPAQUE | DARK, OPAQUE).write());
        provider.put(new ResourceKey("theme/hills.png"), PngWriter.rgba(32, 16, new int[32 * 16]).write());
        provider.put(new ResourceKey("theme/clouds.png"), PngWriter.rgba(64, 8, new int[64 * 8]).write());
        put(HILLS, """
            {"format": "lionengine.background", "version": 1, "horizon": 100,
             "parallax": [{"name": "hills", "image": "theme/hills.png", "factor": {"x": 0.5, "y": 0.0}, "layer": 1}]}
            """);
        put(CLOUDS, """
            {"format": "lionengine.background", "version": 1, "horizon": 60,
             "parallax": [{"name": "clouds", "image": "theme/clouds.png", "factor": {"x": 0.25, "y": 0.0}}]}
            """);
        put(POND, "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 200}");
        put(LAKE, "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 150}");
    }

    /**
     * Stores a file.
     *
     * @param key The key.
     * @param text The text.
     */
    void put(ResourceKey key, String text)
    {
        provider.put(key, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Stores and loads a theme file.
     *
     * @param key The key.
     * @param members The members after the version, empty for none.
     * @return The definition.
     */
    ThemeDefinition define(ResourceKey key, String members)
    {
        put(key, file(members));
        return new ThemeLoader(resources).load(key);
    }

    /**
     * Stores, loads and builds a theme of the frame height.
     *
     * @param key The key.
     * @param members The members after the version, empty for none.
     * @return The theme, to close.
     */
    Theme create(ResourceKey key, String members)
    {
        return new Theme(define(key, members), cache, backend, HEIGHT);
    }

    /**
     * Presents the commands and returns the frame.
     *
     * @return The entries, in presentation order.
     */
    List<RecordedCommand> present()
    {
        backend.present(commands);
        return backend.getLastFrame();
    }
}
