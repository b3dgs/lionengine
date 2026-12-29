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
package com.b3dgs.lionengine.verification.web;

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Check of the fonts read from TrueType files: the browser gives the pixels and the measures of the Java machine
 * ({@code TrueTypeFontExampleTest}).
 */
final class FontChecks
{
    /** The font file. */
    private static final ResourceKey FILE = new ResourceKey("fonts/free-sans.ttf");
    /** Size of the font in pixels per em. */
    private static final int SIZE = 22;
    /** Hash of the pixels of its Latin characters, as in {@code TrueTypeFontExampleTest}. */
    private static final int HASH = -572_162_047;
    /** Text measured. */
    private static final String TEXT = "AVATAR To";
    /** Its width in pixels. */
    private static final int WIDTH = 117;
    /** Arabic text drawn: new game. */
    private static final String ARABIC = "لعبة جديدة";
    /** Hindi text drawn: new game. */
    private static final String HINDI = "नया खेल शुरू करें";
    /** Side of the frame of the texts. */
    private static final int COMMANDS_WIDTH = 256;
    /** Hash of the places of their glyphs, as in {@code ScriptTextExampleTest}. */
    private static final int SHAPES = -100_257_113;

    /**
     * Reads the font file and compares its pixels and the width of a text with those of the Java machine.
     *
     * @param resources The resources.
     * @return The number of pixels of the image.
     */
    static Object load(Resources resources)
    {
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new NoTextures()));
        final BitmapFont font = new TrueTypeLoader(resources).load(group,
                                                                   FILE,
                                                                   FILE,
                                                                   new TrueTypeSettings(SIZE, TrueTypeSettings.LATIN));
        final Image image = font.getSheet().getImage();
        final int[] pixels = new int[image.getWidth() * image.getHeight()];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = image.getPixel(i % image.getWidth(), i / image.getWidth());
        }
        final int hash = Arrays.hashCode(pixels);
        final int width = font.getWidth(TEXT, 1);
        group.release();
        if (hash != HASH || width != WIDTH)
        {
            throw new IllegalStateException("hash " + hash + ", width " + width);
        }
        return pixels.length + " pixels";
    }

    /**
     * Compares the places of the glyphs of an Arabic and a Hindi menu with those of the Java machine.
     *
     * @param resources The resources.
     * @return The number of glyphs.
     */
    static Object shape(Resources resources)
    {
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new NoTextures()));
        final CommandBuffer commands = new CommandBuffer(COMMANDS_WIDTH, COMMANDS_WIDTH, 1);
        draw(resources, group, new ResourceKey("fonts/noto-sans-arabic.ttf"), ARABIC, commands);
        draw(resources, group, new ResourceKey("fonts/noto-sans-devanagari.ttf"), HINDI, commands);
        final RenderCommand command = new RenderCommand();
        int hash = 1;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            hash = 31 * hash + command.getSourceX();
            hash = 31 * hash + command.getSourceY();
            hash = 31 * hash + (int) command.getX();
            hash = 31 * hash + (int) command.getY();
        }
        group.release();
        if (hash != SHAPES)
        {
            throw new IllegalStateException("hash " + hash);
        }
        return commands.size() + " glyphs";
    }

    /**
     * Draws a text with a font read from its file.
     *
     * @param resources The resources.
     * @param group The group of the image.
     * @param file The font file.
     * @param text The text.
     * @param commands The commands.
     */
    private static void draw(Resources resources, SheetGroup group, ResourceKey file, String text, CommandBuffer commands)
    {
        final TrueTypeSettings settings = new TrueTypeSettings(SIZE, text);
        final BitmapFont font = new TrueTypeLoader(resources).load(group, file, file, settings);
        font.draw(commands, text, 0.0, 0.0, new TextStyle());
    }

    /**
     * Private constructor.
     */
    private FontChecks()
    {
        super();
    }

    /**
     * A store that keeps nothing: the pixels are read from the image.
     */
    private static final class NoTextures implements TextureStore
    {
        /**
         * Creates the store.
         */
        NoTextures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            return 1;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }
}
