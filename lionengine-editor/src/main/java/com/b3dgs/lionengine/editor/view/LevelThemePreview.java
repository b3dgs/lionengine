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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The scene of the preview of a theme file ({@value ThemeLoader#FORMAT}) in the desktop editor, headless
 * (REQ-RASTER-007, ADR-0441, features/themes.md "The generator"): the {@link Theme} built from the document by
 * {@link ThemeLoader}, as a game builds it, drawn as a game draws it, over a level the user chooses, and faded to a
 * second theme.
 *
 * <p>
 * A frame is the sky and the background of the theme, or of its {@link ThemeFade} when a second theme is chosen; then
 * the gradation written into the line program of the tiles from the camera line and resolved; then the tile maps of the
 * level chosen ({@link #setLevel(ResourceKey, Resources)}), drawn with the line palette of the theme or of the fade
 * ({@link LevelThemeMaps}). Without a level only the sky and the background are drawn. The camera is the left column
 * and the top level line of the frame in the level ({@link #setCamera(int, int)}); the weight of the fade is set by
 * {@link #setWeight(double)}, {@code 0} the theme of the document, {@code 1} the second theme. A step advances the
 * background and the water clock of the themes and the animations of the tiles. The same files, camera, weight and
 * steps give the commands a game gives with {@link Theme}, {@link ThemeFade} and its tile maps drawn the same way
 * (REQ-EDIT-006). The level, the second theme, the camera and the weight are the editor's own state, never written in
 * the file.
 * </p>
 *
 * <p>
 * After each group, undo or redo applied to the document, {@link #reload(EditDocument)} builds the theme (and the fade)
 * again from the document and the files it names; a theme that cannot be built (a refused definition, a missing palette
 * image, a second theme of other source colors) leaves the view as it was and is kept as the refusal
 * ({@link #getRefusal()}) until a reload succeeds; the document keeps the change. The files the theme names are read
 * from the resources of the file, the document of the theme itself as it is now ({@link DocumentResources}).
 * </p>
 *
 * <p>
 * Images: read with the decoders of the engine and the ImageIO decoder, as the {@code validate} command reads them,
 * into an {@link ImageCache} of the texture store of the view; {@link #close()} releases the themes, the maps and their
 * images. Thread: the runtime thread of its view, the Swing event thread in the desktop editor, which must be the
 * thread of its creation (the owner of its image cache, ADR-0055). Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelThemePreview implements ViewScene
{
    /** Weight of the theme of the document in the fade. */
    public static final double FIRST = 0.0;
    /** Weight of the second theme in the fade. */
    public static final double SECOND = 1.0;

    /** The registry, which gives the schema of the level properties. */
    private final EditorRegistry registry;
    /** The resources of the files, which serve the files the theme names and the images. */
    private final Resources resources;
    /** The texture store of the render backend. */
    private final TextureStore textures;
    /** The image cache of the preview. */
    private final ImageCache cache;
    /** The key of the theme document. */
    private final ResourceKey key;
    /** The line program of the tiles. */
    private final LineProgram program;
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** The document of the theme, at the last reload. */
    private EditDocument document;
    /** The themes. */
    private LevelThemeSet built;
    /** The maps of the level chosen, {@code null} for none. */
    private LevelThemeMaps maps;
    /** The key of the level chosen, {@code null} for none. */
    private ResourceKey level;
    /** The key of the second theme, {@code null} for none. */
    private ResourceKey secondKey;
    /** Weight of the fade, in {@code [0, 1]}. */
    private double weight;
    /** Left column of the frame in the level. */
    private int cameraX;
    /** Level line shown by the line {@code 0} of the frame. */
    private int cameraLine;
    /** Refusal of the last reload or choice, {@code null} if it succeeded. */
    private String refusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the preview of a theme document, without level nor second theme.
     *
     * @param document The document of the theme file (never {@code null}), at its current revision.
     * @param registry The registry, which gives the schema of the level properties (never {@code null}).
     * @param resources The resources the file is read with, its resource root, which serve the palette image, the
     *            background and water files it names and their images (never {@code null}).
     * @param textures The texture store of the render backend of the view, which holds raster resources (never
     *            {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive): the lines of the theme and of the line
     *            program.
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, or the document is not
     *             of the theme format.
     * @throws DefinitionException If the theme or a file it names is not valid.
     * @throws ResourceException If a file or an image it names is missing or cannot be read.
     * @throws ImageDecodingException If the palette image cannot be decoded.
     * @throws UnsupportedOperationException If the theme has a gradation and the texture store holds no raster
     *             resource.
     */
    public LevelThemePreview(EditDocument document,
                             EditorRegistry registry,
                             Resources resources,
                             TextureStore textures,
                             int logicalWidth,
                             int logicalHeight)
    {
        super();

        if (document == null || registry == null || resources == null || textures == null)
        {
            throw new IllegalArgumentException("Document, registry, resources and textures must not be null");
        }
        if (logicalWidth < 1 || logicalHeight < 1)
        {
            throw new IllegalArgumentException("Logical frame not positive: " + logicalWidth + 'x' + logicalHeight);
        }
        if (!ThemeLoader.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not a theme file: " + document.getFormat());
        }
        this.registry = registry;
        this.resources = resources;
        this.textures = textures;
        width = logicalWidth;
        height = logicalHeight;
        key = document.getKey();
        cache = PreviewResources.createCache(resources, textures);
        program = new LineProgram(logicalHeight);
        this.document = document;
        built = create(document, null);
    }

    /**
     * Follows the document as it is now: the theme, and the fade to the second theme, built again from the document and
     * the files it names.
     *
     * @param next The document of the theme file, just changed, undone, redone or opened again (never {@code null}).
     * @return {@code true} if the view follows the document, {@code false} if the theme could not be built again: the
     *         view unchanged, the refusal kept.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean reload(EditDocument next)
    {
        checkOpen();
        if (next == null || !key.equals(next.getKey()))
        {
            throw new IllegalArgumentException("Not the document of " + key);
        }
        return replace(next, secondKey);
    }

    /**
     * Chooses the second theme, the fade of which is drawn at the weight set by {@link #setWeight(double)}.
     *
     * @param file The key of a theme file of the same resources, with a gradation of the same source colors as the
     *            theme of the document (or none), {@code null} for no second theme.
     * @return {@code true} if the second theme is drawn, or none is asked; {@code false} if it was refused: the view
     *         unchanged, the refusal kept.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean setSecond(ResourceKey file)
    {
        checkOpen();
        return replace(document, file);
    }

    /**
     * Chooses the level the theme is drawn over.
     *
     * @param file The key of a level file, {@code null} for none.
     * @param files The resources of the level file, which serve its tileset files.
     * @return {@code true} if the level is drawn, or none is asked; {@code false} if the level was refused: the view
     *         unchanged, the refusal kept.
     * @throws IllegalArgumentException If a level is given without resources.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean setLevel(ResourceKey file, Resources files)
    {
        checkOpen();
        if (file != null && files == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        boolean done = true;
        LevelThemeMaps next = null;
        try
        {
            if (file != null)
            {
                next = createMaps(file, files);
                next.bind(cache, built.getLinePalette());
            }
            if (maps != null)
            {
                maps.close();
            }
            maps = next;
            level = file;
            refusal = null;
            setCamera(cameraX, cameraLine);
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException | IllegalArgumentException
                     | UnsupportedOperationException cause)
        {
            if (next != null)
            {
                next.close();
            }
            refusal = describe(cause);
            done = false;
        }
        return done;
    }

    /**
     * Sets the weight of the fade to the second theme.
     *
     * @param next The weight, in {@code [0, 1]}: {@value #FIRST} the theme of the document, {@value #SECOND} the second
     *            theme; steps of the fade apply ({@link ThemeFade#getSteps()}).
     * @throws IllegalArgumentException If the weight is not in {@code [0, 1]}.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setWeight(double next)
    {
        checkOpen();
        if (!(next >= FIRST && next <= SECOND))
        {
            throw new IllegalArgumentException("Weight not in [0, 1]: " + next);
        }
        weight = next;
        if (built.getFade() != null)
        {
            built.getFade().follow(FIRST, SECOND, weight);
        }
    }

    /**
     * Moves the camera: the left column and the top line of the frame in the level, kept inside the level.
     *
     * @param x The left column, in pixels.
     * @param line The level line shown by the line {@code 0} of the frame, Y down.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setCamera(int x, int line)
    {
        checkOpen();
        final int rangeX = maps == null ? 0 : Math.max(0, maps.getWidth() - width);
        final int rangeY = maps == null ? 0 : Math.max(0, maps.getHeight() - height);
        cameraX = Math.clamp(x, 0, rangeX);
        cameraLine = Math.clamp(line, 0, rangeY);
    }

    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
        if (built.getFade() == null)
        {
            built.getTheme().advance(stepSeconds);
        }
        else
        {
            built.getFade().advance(stepSeconds);
        }
        if (maps != null)
        {
            maps.update(stepSeconds);
        }
    }

    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        checkOpen();
        final int bottom = maps == null ? 0 : maps.getHeight() - cameraLine - height;
        final LinePalette palette = built.getLinePalette();
        if (built.getFade() == null)
        {
            built.getTheme().render(buffer, cameraX, bottom, width, height);
            built.getTheme().apply(program, cameraLine);
        }
        else
        {
            built.getFade().render(buffer, cameraX, bottom, width, height);
            built.getFade().apply(program, cameraLine);
        }
        if (palette != null)
        {
            palette.resolve(program);
        }
        if (maps != null)
        {
            maps.render(buffer, cameraX, cameraLine, width, height);
        }
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            if (maps != null)
            {
                maps.close();
            }
            built.close();
        }
    }

    /**
     * Returns the theme of the document.
     *
     * @return The theme, as built at the last reload.
     * @throws IllegalStateException If the preview is closed.
     */
    public Theme getTheme()
    {
        checkOpen();
        return built.getTheme();
    }

    /**
     * Returns the second theme.
     *
     * @return The second theme, {@code null} for none.
     * @throws IllegalStateException If the preview is closed.
     */
    public Theme getSecondTheme()
    {
        checkOpen();
        return built.getSecond();
    }

    /**
     * Returns the fade between the theme of the document and the second theme.
     *
     * @return The fade, {@code null} without second theme.
     * @throws IllegalStateException If the preview is closed.
     */
    public ThemeFade getFade()
    {
        checkOpen();
        return built.getFade();
    }

    /**
     * Returns the line program of the tiles, as written for the last frame.
     *
     * @return The program, of the lines of the logical frame.
     */
    public LineProgram getProgram()
    {
        return program;
    }

    /**
     * Returns the weight of the fade.
     *
     * @return The weight, in {@code [0, 1]}.
     */
    public double getWeight()
    {
        return weight;
    }

    /**
     * Returns the key of the level chosen.
     *
     * @return The key, {@code null} for none.
     */
    public ResourceKey getLevel()
    {
        return level;
    }

    /**
     * Returns the key of the second theme chosen.
     *
     * @return The key, {@code null} for none.
     */
    public ResourceKey getSecond()
    {
        return secondKey;
    }

    /**
     * Returns the width of the level chosen.
     *
     * @return The width, in pixels, {@code 0} without level.
     */
    public int getLevelWidth()
    {
        return maps == null ? 0 : maps.getWidth();
    }

    /**
     * Returns the height of the level chosen.
     *
     * @return The height, in pixels, {@code 0} without level.
     */
    public int getLevelHeight()
    {
        return maps == null ? 0 : maps.getHeight();
    }

    /**
     * Returns the left column of the frame in the level.
     *
     * @return The column, in pixels.
     */
    public int getCameraX()
    {
        return cameraX;
    }

    /**
     * Returns the level line shown by the line {@code 0} of the frame.
     *
     * @return The line, Y down.
     */
    public int getCameraLine()
    {
        return cameraLine;
    }

    /**
     * Returns the width of the logical frame.
     *
     * @return The width, in pixels.
     */
    public int getFrameWidth()
    {
        return width;
    }

    /**
     * Returns the height of the logical frame.
     *
     * @return The height, in pixels.
     */
    public int getFrameHeight()
    {
        return height;
    }

    /**
     * Returns the refusal of the last reload or choice.
     *
     * @return The message, {@code null} if the last one succeeded.
     */
    public String getRefusal()
    {
        return refusal;
    }

    /**
     * Builds the themes of a document and a second theme, the fade at the weight of the view.
     *
     * @param source The document of the theme.
     * @param next The key of the second theme, {@code null} for none.
     * @return The themes, to close.
     */
    private LevelThemeSet create(EditDocument source, ResourceKey next)
    {
        final LevelThemeSet set = LevelThemeSet.build(DocumentResources.over(resources, source),
                                                      key,
                                                      next,
                                                      cache,
                                                      textures,
                                                      height);
        if (set.getFade() != null)
        {
            set.getFade().follow(FIRST, SECOND, weight);
        }
        return set;
    }

    /**
     * Builds the themes of a document and a second theme again, then draws the tiles with their palette.
     *
     * @param source The document of the theme.
     * @param next The key of the second theme, {@code null} for none.
     * @return {@code true} if the themes were built.
     */
    private boolean replace(EditDocument source, ResourceKey next)
    {
        boolean replaced = true;
        try
        {
            final LevelThemeSet created = create(source, next);
            bindMaps(created);
            built.close();
            built = created;
            document = source;
            secondKey = next;
            refusal = null;
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException | IllegalArgumentException
                     | UnsupportedOperationException | IllegalStateException cause)
        {
            refusal = describe(cause);
            replaced = false;
        }
        return replaced;
    }

    /**
     * Binds the maps of the level chosen to the line palette of themes just built, closing them when it fails.
     *
     * @param created The themes built.
     * @throws IllegalStateException If the maps are closed.
     * @throws IllegalArgumentException If the palette does not suit the maps.
     */
    private void bindMaps(LevelThemeSet created)
    {
        if (maps != null)
        {
            try
            {
                maps.bind(cache, created.getLinePalette());
            }
            catch (final IllegalStateException | IllegalArgumentException cause)
            {
                created.close();
                throw cause;
            }
        }
    }

    /**
     * Describes a refusal.
     *
     * @param cause The refusal.
     * @return Its message, the name of its class if it has none.
     */
    private static String describe(Exception cause)
    {
        final String message = cause.getMessage();
        return message == null ? cause.getClass().getName() : message;
    }

    /**
     * Reads a level and creates its maps.
     *
     * @param file The key of the level file.
     * @param files The resources of the level file.
     * @return The maps.
     */
    private LevelThemeMaps createMaps(ResourceKey file, Resources files)
    {
        final JsonReader reader = new JsonReader();
        final JsonObject root = reader.read(files.readBytes(file, reader.getMaxDocumentSize()), file.path()).asObject();
        final Level read = LevelReader.read(root, registry.getLevelProperties(), null, new TilesetLoader(files));
        return LevelThemeMaps.load(read, cache, files);
    }

    /**
     * Checks that the preview is open.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Preview closed");
        }
    }
}
