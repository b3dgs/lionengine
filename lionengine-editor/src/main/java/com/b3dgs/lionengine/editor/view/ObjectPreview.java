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
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.drawing.BodyOutlines;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorImages;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The scene of the preview of an object definition file ({@value ObjectDefinition#FORMAT}) in the desktop editor,
 * headless (object-editors.md "The object definition editor", decisions 2 to 6, 8 to 10, ADR-0373): the object the
 * game builds from the file, in a world of its own, its sprite and, over it, the outlines of its collision shapes
 * drawn by the debug drawing of the engine.
 *
 * <p>
 * <b>The object.</b> The preview owns a {@link World} whose trait factory registry is a copy of
 * {@link EditorRegistry#getTraits()} ({@link TraitFactoryRegistry#copy(World)}: the same ids, factories and trait
 * types); the world of the registry never holds an object, and two previews keep their objects apart. The document is
 * read with {@link ObjectDefinition#read} over that copy and one object is created from it, then flushed; when the
 * file names no {@code Transformable}, the preview adds one at the origin to its object, never to the file (decision
 * 4). No system of the world runs (decision 5): the object stands where it is created, at {@code (0, 0)} meters unless
 * its file places it elsewhere. After each group, undo or redo applied to the document, {@link #reload(EditDocument)}
 * removes the object and creates it again from the new definition (decision 6), so that the view shows exactly what
 * the file says, a removed trait included; a definition the reader refuses leaves the object as it was and is kept as
 * the refusal ({@link #getRefusal()}).
 * </p>
 *
 * <p>
 * <b>The view.</b> Meters become pixels of the logical frame through the {@link CameraView} of a {@link Camera} of
 * the logical frame centered on the origin, at the scale of the game ({@link EditorRegistry#getPixelsPerMeter()},
 * decision 10) times the zoom, Y up. A frame adds, in this order: the background when one is chosen, the sprite of the
 * object with the pivot of its sheet on the position of the object (decision 9), then the outline of its
 * {@code Collidable} by {@link CollisionBoxes} (a box, or a circle) and of its {@code RigidBody} by
 * {@link BodyOutlines} (a circle, an oriented box or a convex polygon at its angle), in the default colors of the
 * debug overlay, with one {@link Shapes} of default line width, layer and blend mode. The same file, sprite and steps
 * give, at the zoom {@value #MIN_ZOOM} and without background, the commands a game gives when it creates the same
 * object at the same place and draws its sprite and its shapes with the debug drawing through the same camera
 * (REQ-EDIT-006). The toggles of the shapes and of the sprite, the zoom and the background are the editor's own state,
 * never written in the file.
 * </p>
 *
 * <p>
 * <b>The sprite</b> (decision 8). At the creation, the sprite the game gives for the key of the file
 * ({@link EditorRegistry#getObjectSprite(ResourceKey)}), if any, is loaded: its sheet file read from the resources of
 * the object file as {@link SheetLoader} reads it, its image with the decoders of {@link SheetPreview}, and its
 * animation played by an {@link AnimatedSprite}; {@link #setSprite(ObjectSprite, EditDocument)} chooses another one,
 * or none, and reads the sheet from the open document of its file when the editor gives it, so that a change of the
 * sheet is seen here too. A step updates the animated sprite by the seconds of the step; the pause, one step and the
 * time scale are those of the {@link EngineView}. A sprite that cannot be loaded (a sheet or an image missing or
 * refused, an animation the sheet lacks) leaves the sprite as it was and is kept as the refusal of the sprite
 * ({@link #getSpriteRefusal()}); without a sprite, the view shows the shapes alone.
 * </p>
 *
 * <p>
 * Thread: the runtime thread of its view, the Swing event thread in the desktop editor, which must be the thread of
 * its creation (the owner of its image cache, ADR-0055). Not thread-safe. {@link #close()} removes the object and
 * releases the sheet, its image and the texture of the shapes.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectPreview implements ViewScene
{
    /** Smallest zoom, the initial one. */
    public static final int MIN_ZOOM = 1;
    /** Largest zoom. */
    public static final int MAX_ZOOM = 8;
    /** Background of a preview without background: the frame is cleared by the backend. */
    public static final int NO_BACKGROUND = -1;
    /** Largest color of a background, {@code 0xRRGGBB}. */
    private static final int MAX_COLOR = 0xFFFFFF;
    /** Opaque bits of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** Error of a use after the close. */
    private static final String ERROR_CLOSED = "Preview closed";

    /** Key of the object file. */
    private final ResourceKey key;
    /** Resources of the object file, which serve the sheet of its sprite and its image. */
    private final Resources resources;
    /** Image cache of the preview, over the resources of the file and the textures. */
    private final ImageCache cache;
    /** The world of the preview and its object. */
    private final ObjectContent content;
    /** Shapes of the outlines and the background. */
    private final Shapes shapes;
    /** Camera of the logical frame, centered on the origin, at the scale of the game. */
    private final Camera camera;
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** View of the camera at the current zoom. */
    private final CameraView view = new CameraView();
    /** Sheet and animated sprite of the sprite, {@code null} if none. */
    private SheetContent sheet;
    /** The sprite drawn, {@code null} if none. */
    private ObjectSprite sprite;
    /** Zoom, whole. */
    private int zoom = MIN_ZOOM;
    /** Background, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND}. */
    private int background = NO_BACKGROUND;
    /** {@code true} while the shapes are drawn. */
    private boolean shapesVisible = true;
    /** {@code true} while the sprite is drawn. */
    private boolean spriteVisible = true;
    /** Refusal of the last reload, {@code null} if it succeeded. */
    private DefinitionException refusal;
    /** Refusal of the last sprite asked, {@code null} if it was loaded. */
    private RuntimeException spriteRefusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the preview of an object document: its object created in a world of its own, its sprite loaded when the
     * game gives one for the file.
     *
     * @param document The document of the object definition file (never {@code null}), at its current revision.
     * @param registry The registry of the editor, filled by the extensions of the launcher: its trait factories, the
     *            scale of the game and the sprites of its object files (never {@code null}).
     * @param resources The resources the file is read with, its resource root, which serve the sheet of its sprite
     *            and the image of the sheet (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, or the document is not
     *             of the object format.
     * @throws DefinitionException If the object reader refuses the document.
     */
    public ObjectPreview(EditDocument document,
                         EditorRegistry registry,
                         Resources resources,
                         TextureStore textures,
                         int logicalWidth,
                         int logicalHeight)
    {
        if (document == null || registry == null || resources == null || textures == null)
        {
            throw new IllegalArgumentException("Document, registry, resources and textures must not be null");
        }
        if (logicalWidth < 1 || logicalHeight < 1)
        {
            throw new IllegalArgumentException("Logical frame not positive: " + logicalWidth + 'x' + logicalHeight);
        }
        if (!ObjectDefinition.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not an object file: " + document.getFormat());
        }
        key = document.getKey();
        this.resources = resources;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        content = new ObjectContent(registry.getTraits());
        content.create(content.read(document));
        camera = new Camera(logicalWidth, logicalHeight, logicalWidth / registry.getPixelsPerMeter());
        camera.getZoom().setRange(MIN_ZOOM, MAX_ZOOM);
        view.sample(camera, 0.0);
        shapes = new Shapes(textures);
        content.setShapes(shapes);
        cache = EditorImages.createCache(resources, textures);
        final ObjectSprite given = registry.getObjectSprite(key);
        if (given != null)
        {
            loadSprite(given, resources);
        }
    }

    /**
     * Follows the document as it is now: the object removed and created again from its definition.
     *
     * @param document The document of the object file, just changed, undone, redone or opened again (never
     *            {@code null}).
     * @return {@code true} if the view follows the document, {@code false} if the reader refused it: the object
     *         unchanged, the refusal kept.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean reload(EditDocument document)
    {
        checkOpen();
        if (document == null || !key.equals(document.getKey()))
        {
            throw new IllegalArgumentException("Not the document of " + key);
        }
        try
        {
            content.create(content.read(document));
            refusal = null;
        }
        catch (final DefinitionException exception)
        {
            refusal = exception;
        }
        return refusal == null;
    }

    /**
     * Returns the refusal of the last reload.
     *
     * @return Its message, {@code null} if the last reload succeeded or none was asked.
     */
    public String getRefusal()
    {
        return refusal == null ? null : refusal.getMessage();
    }

    /**
     * Returns the world of the preview.
     *
     * @return The world of its own, holding the object only; its trait types are those of the registry of the editor.
     */
    public World getWorld()
    {
        return content.getWorld();
    }

    /**
     * Returns the trait factory registry of the world of the preview, whose storages hold the traits of the object
     * ({@link TraitFactoryRegistry#getStorage(com.b3dgs.lionengine.ecs.TraitType)}).
     *
     * @return The copy of the registry of the editor, over {@link #getWorld()}.
     */
    public TraitFactoryRegistry getTraits()
    {
        return content.getTraits();
    }

    /**
     * Returns the object of the preview.
     *
     * @return Its ID in {@link #getWorld()}, alive; another one after each reload that succeeded.
     */
    public long getObject()
    {
        return content.getObject();
    }

    /**
     * Sets the sprite the object is drawn with, or none.
     *
     * @param value The sprite: the key of its sheet file in the resources of the object file and the animation played
     *            from its first frame; {@code null} for none.
     * @param document The open document of the sheet file of the sprite, whose content is read instead of the file,
     *            {@code null} to read the file from the resources; ignored without a sprite.
     * @return {@code true} if the sprite is drawn (or none is), {@code false} if it could not be loaded: the sprite
     *         unchanged, the refusal kept.
     * @throws IllegalArgumentException If the document is not of the sheet format or not of the sheet file of the
     *             sprite.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean setSprite(ObjectSprite value, EditDocument document)
    {
        checkOpen();
        boolean loaded = true;
        if (value == null)
        {
            releaseSheet();
            spriteRefusal = null;
        }
        else if (document == null)
        {
            loaded = loadSprite(value, resources);
        }
        else
        {
            if (!SheetLoader.FORMAT.equals(document.getFormat()) || !value.sheet().equals(document.getKey()))
            {
                throw new IllegalArgumentException("Not the sheet file of " + value.sheet() + ": " + document.getKey());
            }
            loaded = loadSprite(value, PreviewResources.serve(document));
        }
        return loaded;
    }

    /**
     * Returns the sprite the object is drawn with.
     *
     * @return The sprite, {@code null} if none.
     */
    public ObjectSprite getObjectSprite()
    {
        return sprite;
    }

    /**
     * Returns the animated sprite of the object.
     *
     * @return The sprite playing the animation of {@link #getObjectSprite()}, {@code null} if none.
     */
    public AnimatedSprite getSprite()
    {
        return sheet == null ? null : sheet.getSprite();
    }

    /**
     * Returns the refusal of the last sprite asked.
     *
     * @return Its message, {@code null} if it was loaded or none was asked.
     */
    public String getSpriteRefusal()
    {
        return spriteRefusal == null ? null : spriteRefusal.getMessage();
    }

    /**
     * Shows or hides the outlines of the shapes.
     *
     * @param visible {@code true} to draw them (the initial state).
     */
    public void setShapesVisible(boolean visible)
    {
        shapesVisible = visible;
    }

    /**
     * Tells whether the outlines of the shapes are drawn.
     *
     * @return {@code true} if drawn.
     */
    public boolean isShapesVisible()
    {
        return shapesVisible;
    }

    /**
     * Shows or hides the sprite; its animation still plays.
     *
     * @param visible {@code true} to draw it (the initial state).
     */
    public void setSpriteVisible(boolean visible)
    {
        spriteVisible = visible;
    }

    /**
     * Tells whether the sprite is drawn.
     *
     * @return {@code true} if drawn.
     */
    public boolean isSpriteVisible()
    {
        return spriteVisible;
    }

    /**
     * Sets the zoom of the preview: the scale of the camera and of the sprite.
     *
     * @param value The zoom, a whole factor in {@code [}{@value #MIN_ZOOM}{@code , }{@value #MAX_ZOOM}{@code ]}.
     * @throws IllegalArgumentException If the zoom is out of its range.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setZoom(int value)
    {
        checkOpen();
        if (value < MIN_ZOOM || value > MAX_ZOOM)
        {
            throw new IllegalArgumentException("Zoom out of [1, " + MAX_ZOOM + "]: " + value);
        }
        zoom = value;
        camera.getZoom().set(zoom);
        view.sample(camera, 0.0);
        if (sheet != null)
        {
            sheet.setZoom(zoom);
        }
    }

    /**
     * Returns the zoom of the preview.
     *
     * @return The whole zoom, {@value #MIN_ZOOM} at the creation.
     */
    public int getZoom()
    {
        return zoom;
    }

    /**
     * Returns the pixels of the logical frame per meter.
     *
     * @return The scale of the game times the zoom.
     */
    public double getScale()
    {
        return view.getScale();
    }

    /**
     * Sets the background drawn under the object.
     *
     * @param rgb The color, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND} for none.
     * @throws IllegalArgumentException If the color is out of {@code [0, 0xFFFFFF]} and not {@link #NO_BACKGROUND}.
     */
    public void setBackground(int rgb)
    {
        if (rgb != NO_BACKGROUND && (rgb < 0 || rgb > MAX_COLOR))
        {
            throw new IllegalArgumentException("Background not a color 0xRRGGBB: " + rgb);
        }
        background = rgb;
    }

    /**
     * Returns the background drawn under the object.
     *
     * @return The color, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND} (the initial value).
     */
    public int getBackground()
    {
        return background;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Updates the animated sprite only: no system of the world runs.
     * </p>
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
        if (sheet != null)
        {
            sheet.getSprite().update(stepSeconds);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        checkOpen();
        if (background != NO_BACKGROUND)
        {
            shapes.color(OPAQUE | background)
                  .fillRectangle(buffer, 0.0F, 0.0F, (float) logicalWidth, (float) logicalHeight);
        }
        if (spriteVisible && sheet != null)
        {
            sheet.renderSprite(buffer, view.toScreenX(content.getX(alpha)), view.toScreenY(content.getY(alpha)));
        }
        if (shapesVisible)
        {
            content.drawShapes(buffer, view, logicalWidth, logicalHeight, alpha);
        }
    }

    /**
     * Closes the preview: the object removed from its world, the sheet of the sprite and its image released, the
     * texture of the shapes released. Nothing if already closed.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            content.close();
            releaseSheet();
            shapes.close();
        }
    }

    /**
     * Loads the sheet of a sprite and plays its animation, in place of the sprite drawn, or keeps the sprite drawn and
     * the refusal if it cannot.
     *
     * @param value The sprite.
     * @param definition The resources serving the content of its sheet file under its key.
     * @return {@code true} if the sprite is loaded.
     */
    private boolean loadSprite(ObjectSprite value, Resources definition)
    {
        RuntimeException refused = null;
        try
        {
            final SheetContent next = new SheetContent(cache, definition, resources, value.sheet());
            if (next.getSheet().hasAnimation(value.animation()))
            {
                next.play(value.animation());
                next.setZoom(zoom);
                releaseSheet();
                sheet = next;
                sprite = value;
            }
            else
            {
                next.release(value.sheet());
                refused = new IllegalArgumentException("No animation " + value.animation() + " in "
                                                       + value.sheet().path());
            }
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException exception)
        {
            refused = exception;
        }
        spriteRefusal = refused;
        return refused == null;
    }

    /**
     * Releases the sheet of the sprite drawn, if any: no sprite is drawn afterwards.
     */
    private void releaseSheet()
    {
        if (sheet != null)
        {
            sheet.release(sprite.sheet());
            sheet = null;
            sprite = null;
        }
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
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
