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
package com.b3dgs.lionengine.showcase.demos;

import java.util.ArrayDeque;
import java.util.Deque;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ShowcaseGame;

/**
 * What a demo is given: its files, the renderer, the controls and the report. It owns what the demo creates through it,
 * and releases it when the demo ends, in the reverse order.
 *
 * @since 11.0.0
 */
public final class DemoKit
{
    /** Width of the frame, in pixels. */
    public static final int WIDTH = 640;
    /** Height of the frame, in pixels. */
    public static final int HEIGHT = 360;
    /** First line under the bar of the title, in pixels. */
    public static final int TOP = 22;
    /** First line of the bar of the explanation, in pixels. */
    public static final int BOTTOM = 312;
    /** Layer of the panel: a demo draws under it. */
    public static final int LAYER_PANEL = 200;
    /** Opaque alpha, over which a color is written. */
    public static final int OPAQUE = 0xFF000000;

    /** Folder of the images. */
    private static final String IMAGE_FOLDER = "images/";
    /** Extension of the images. */
    private static final String PNG = ".png";

    /**
     * Returns the key of an image.
     *
     * @param name The name of the image, without its folder and extension.
     * @return The key.
     */
    public static ResourceKey image(String name)
    {
        return new ResourceKey(IMAGE_FOLDER + name + PNG);
    }

    /** The program of the demos. */
    private final ShowcaseGame game;
    /** The files. */
    private final Resources resources;
    /** The sound. */
    private final Audio audio;
    /** The controls. */
    private final DemoControls controls;
    /** The live values. */
    private final Report report;
    /** The images of the demo. */
    private final ImageCache images;
    /** The sheets of the demo. */
    private final SheetGroup sheets;
    /** What is released with the demo, the last one created first. */
    private final Deque<Runnable> owned = new ArrayDeque<>();
    /** The shapes, {@code null} until asked. */
    private Shapes shapes;

    /**
     * Creates what a demo is given.
     *
     * @param game The program of the demos.
     * @param resources The files.
     * @param audio The sound.
     * @param controls The controls.
     */
    public DemoKit(ShowcaseGame game, Resources resources, Audio audio, DemoControls controls)
    {
        this.game = game;
        this.resources = resources;
        this.audio = audio;
        this.controls = controls;
        report = new Report(game.getStrings());
        images = new ImageCache(resources, game.getTextures());
        sheets = new SheetGroup(images);
        own(sheets::release);
    }

    /**
     * Returns the program of the demos, for its display, its texts and its time.
     *
     * @return The program.
     */
    public ShowcaseGame getGame()
    {
        return game;
    }

    /**
     * Returns the files.
     *
     * @return The files.
     */
    public Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the sound.
     *
     * @return The sound.
     */
    public Audio getAudio()
    {
        return audio;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    public DemoControls getControls()
    {
        return controls;
    }

    /**
     * Returns the live values.
     *
     * @return The report.
     */
    public Report getReport()
    {
        return report;
    }

    /**
     * Returns the renderer.
     *
     * @return The renderer.
     */
    public RenderBackend getRenderer()
    {
        return game.getRenderer();
    }

    /**
     * Returns the textures.
     *
     * @return The textures.
     */
    public TextureStore getTextures()
    {
        return game.getTextures();
    }

    /**
     * Returns the images of the demo.
     *
     * @return The images.
     */
    public ImageCache getImages()
    {
        return images;
    }

    /**
     * Returns the sheets of the demo, released with it.
     *
     * @return The sheets.
     */
    public SheetGroup getSheets()
    {
        return sheets;
    }

    /**
     * Returns the shapes, released with the demo.
     *
     * @return The shapes.
     */
    public Shapes getShapes()
    {
        if (shapes == null)
        {
            shapes = new Shapes(getTextures());
            own(shapes::close);
        }
        return shapes;
    }

    /**
     * Fills a rectangle with one color.
     *
     * @param commands The commands of the frame.
     * @param layer The layer.
     * @param argb The color.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     */
    public void fill(CommandBuffer commands, int layer, int argb, double x, double y, double width, double height)
    {
        final Shapes pen = getShapes();
        pen.layer(layer).color(argb);
        pen.fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
    }

    /**
     * Loads an image, released with the demo.
     *
     * @param name The name of the image, without its folder and extension.
     * @return The image.
     */
    public Image loadImage(String name)
    {
        final Image image = images.load(image(name));
        own(image::release);
        return image;
    }

    /**
     * Loads a sheet of cells of one size, released with the demo.
     *
     * @param name The name of the image, without its folder and extension.
     * @param width The width of a cell, in pixels.
     * @param height The height of a cell, in pixels.
     * @return The sheet.
     */
    public SpriteSheet loadSheet(String name, int width, int height)
    {
        final ResourceKey key = image(name);
        return sheets.has(key) ? sheets.get(key) : sheets.add(key, key, new SheetGrid(width, height));
    }

    /**
     * Releases something with the demo, before what was given until now.
     *
     * @param release What releases it.
     */
    public void own(Runnable release)
    {
        owned.push(release);
    }

    /**
     * Releases what the demo created.
     */
    public void close()
    {
        while (!owned.isEmpty())
        {
            owned.pop().run();
        }
    }
}
