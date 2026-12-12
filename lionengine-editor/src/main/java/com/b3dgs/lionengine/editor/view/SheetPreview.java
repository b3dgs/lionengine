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

import java.io.ByteArrayInputStream;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.live.SheetReloader;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The scene of the preview of a sprite sheet file ({@value SheetLoader#FORMAT}) in the desktop editor, headless
 * (object-editors.md "The sprite sheet editor", decisions 7, 11 and 12, ADR-0371): the sheet built from the document
 * by {@link SheetLoader}, as a game builds it, its image read from the resources of the file into the textures of the
 * view, in one of two {@link Mode modes}.
 *
 * <p>
 * In the {@link Mode#SHEET} mode, the initial one, the whole image of the sheet is drawn at the zoom, its top-left
 * corner at {@link #getImageX()}, {@link #getImageY()}: centered in the logical frame, or at its left or top edge when
 * larger. The overlay of the editor outlines and numbers the cells over it, from the getters of the sheet
 * ({@link #getSheet()}) and {@link #getCellAt(double, double)}; it is drawn outside the commands of the engine. In the
 * {@link Mode#ANIMATION} mode, the selected animation ({@link #selectAnimation(String)}, the first of the sheet at the
 * creation) is played by an {@link AnimatedSprite} over the cells of the sheet, its pivot at the center of the logical
 * frame, scaled by the zoom. A step updates the animated sprite in both modes, by the seconds of the step; the pause,
 * one step and the time scale are those of the {@link EngineView}. The same file, animation and steps give, at the
 * zoom {@value #MIN_ZOOM} and without background, the commands a game gives with {@code SheetLoader} and
 * {@code AnimatedSprite} drawn at the same place (REQ-EDIT-006). The color templates of the sheet are not applied
 * (decision 12). The mode, the animation, the zoom and the background are the editor's own state, never written in the
 * file.
 * </p>
 *
 * <p>
 * After each group, undo or redo applied to the document, {@link #reload(EditDocument)} follows it (decision 7): the
 * {@link SheetReloader} of {@code edit-live} gives the sheet and the sprite the new animations, the sprite keeping its
 * frame and the time spent in it (ADR-0349); when the reloader refuses (other cells or pivot, the selected animation
 * removed or renamed) or the document names another image, which the reloader never reads, the sheet is built again
 * from the document and the selected animation, or the first one when it is gone, is played from its start. A sheet
 * that cannot be built again (an image that cannot be read or decoded) leaves the view as it was and is kept as the
 * refusal ({@link #getRefusal()}) until a reload succeeds; the document keeps the change.
 * </p>
 *
 * <p>
 * Images: read with the decoders of the engine for {@code png} and {@code gif} and the {@link ImageIoDecoder} for
 * {@code jpg}, {@code jpeg} and {@code bmp}, as the {@code validate} command reads them, into an {@link ImageCache} of
 * the texture store of the view; {@link #close()} releases the sheet and its image. Thread: the runtime thread of its
 * view, the Swing event thread in the desktop editor, which must be the thread of its creation (the owner of its image
 * cache, ADR-0055). Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetPreview implements ViewScene
{
    /** Smallest zoom, the initial one. */
    public static final int MIN_ZOOM = 1;
    /** Largest zoom. */
    public static final int MAX_ZOOM = 8;
    /** Background of a preview without background: the frame is cleared by the backend. */
    public static final int NO_BACKGROUND = -1;
    /** Cell index of a point outside every cell. */
    public static final int NO_CELL = -1;
    /** The image extensions read by the ImageIO decoder, which the decoders of the engine do not read. */
    private static final String[] IMAGE_IO =
    {
        "jpg", "jpeg", "bmp"
    };
    /** The member of the image in a sheet file. */
    private static final String IMAGE = "image";
    /** Largest color of a background, {@code 0xRRGGBB}. */
    private static final int MAX_COLOR = 0xFFFFFF;
    /** Opaque bits of a tint. */
    private static final int OPAQUE = 0xFF000000;
    /** Opaque white pixel of the background texture. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Half, of a frame. */
    private static final double HALF = 0.5;

    /** Key of the sheet file. */
    private final ResourceKey key;
    /** Resources of the file, which serve its image. */
    private final Resources resources;
    /** Textures of the render backend. */
    private final TextureStore textures;
    /** Image cache of the preview, over the resources of the file and the textures. */
    private final ImageCache cache;
    /** Texture of the background, one white pixel. */
    private final int pixel;
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** Sheet and sprites of the last load. */
    private SheetContent content;
    /** Mode of the view. */
    private Mode mode = Mode.SHEET;
    /** Zoom, whole. */
    private int zoom = MIN_ZOOM;
    /** Background, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND}. */
    private int background = NO_BACKGROUND;
    /** Refusal of the last reload, {@code null} if it succeeded. */
    private RuntimeException refusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the preview of a sheet document, in the {@link Mode#SHEET} mode, its first animation selected.
     *
     * @param document The document of the sheet file (never {@code null}), at its current revision.
     * @param resources The resources the file is read with, its resource root, which serve the image of the sheet
     *            (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, or the document is not
     *             of the sheet format.
     * @throws DefinitionException If the sheet reader refuses the document.
     * @throws ResourceException If the image of the sheet is missing or cannot be read.
     * @throws ImageDecodingException If the image of the sheet cannot be decoded.
     */
    public SheetPreview(EditDocument document,
                        Resources resources,
                        TextureStore textures,
                        int logicalWidth,
                        int logicalHeight)
    {
        if (document == null || resources == null || textures == null)
        {
            throw new IllegalArgumentException("Document, resources and textures must not be null");
        }
        if (logicalWidth < 1 || logicalHeight < 1)
        {
            throw new IllegalArgumentException("Logical frame not positive: " + logicalWidth + 'x' + logicalHeight);
        }
        if (!SheetLoader.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not a sheet file: " + document.getFormat());
        }
        key = document.getKey();
        this.resources = resources;
        this.textures = textures;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        cache = new ImageCache(resources, textures);
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        content = new SheetContent(cache, serve(document), resources, key);
        content.play(null);
        pixel = textures.create(1, 1, new int[]
        {
            WHITE
        });
    }

    /**
     * Follows the document as it is now: the new animations through the {@link SheetReloader}, or the sheet built
     * again when the reloader refuses or the image changed.
     *
     * @param document The document of the sheet file, just changed, undone, redone or opened again (never
     *            {@code null}).
     * @return {@code true} if the view follows the document, {@code false} if the sheet could not be built again: the
     *         view unchanged, the refusal kept.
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
        final String image = content.getSheet().getImage().getKey().path();
        if (image.equals(imageOf(document)) && tryReload(document) == null)
        {
            refusal = null;
        }
        else
        {
            rebuild(document);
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
     * Returns the sheet the view draws, for the overlay of its cells.
     *
     * @return The sheet of the last load, another one after the sheet was built again; released with the preview.
     */
    public SpriteSheet getSheet()
    {
        return content.getSheet();
    }

    /**
     * Returns the animated sprite of the {@link Mode#ANIMATION} mode.
     *
     * @return The sprite of the last load, another one after the sheet was built again.
     */
    public AnimatedSprite getSprite()
    {
        return content.getSprite();
    }

    /**
     * Returns the names of the animations of the sheet.
     *
     * @return The names, in the order of the file, unmodifiable.
     */
    public List<String> getAnimationNames()
    {
        return content.getSheet().getAnimationNames();
    }

    /**
     * Selects the animation the view plays, from its first frame.
     *
     * @param name The name of an animation of the sheet (never {@code null}).
     * @throws IllegalArgumentException If the sheet has no animation of this name.
     * @throws IllegalStateException If the preview is closed.
     */
    public void selectAnimation(String name)
    {
        checkOpen();
        if (name == null || !content.getSheet().hasAnimation(name))
        {
            throw new IllegalArgumentException("No animation " + name + " in " + key);
        }
        content.play(name);
    }

    /**
     * Returns the selected animation.
     *
     * @return Its name, {@code null} if the sheet has no animation.
     */
    public String getSelectedAnimation()
    {
        return content.getAnimation();
    }

    /**
     * Sets the mode of the view.
     *
     * @param value The mode (never {@code null}).
     * @throws IllegalArgumentException If the mode is {@code null}.
     */
    public void setMode(Mode value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException("Mode must not be null");
        }
        mode = value;
    }

    /**
     * Returns the mode of the view.
     *
     * @return The mode, {@link Mode#SHEET} at the creation.
     */
    public Mode getMode()
    {
        return mode;
    }

    /**
     * Returns the horizontal position of the top-left corner of the image in the {@link Mode#SHEET} mode.
     *
     * @return The position in pixels of the logical frame, from its left: the image centered, {@code 0} if wider than
     *         the frame.
     */
    public int getImageX()
    {
        return Math.max(0, (logicalWidth - content.getSheet().getImage().getWidth() * zoom) / 2);
    }

    /**
     * Returns the vertical position of the top-left corner of the image in the {@link Mode#SHEET} mode.
     *
     * @return The position in pixels of the logical frame, from its top: the image centered, {@code 0} if higher than
     *         the frame.
     */
    public int getImageY()
    {
        return Math.max(0, (logicalHeight - content.getSheet().getImage().getHeight() * zoom) / 2);
    }

    /**
     * Returns the cell under a point of the logical frame in the {@link Mode#SHEET} mode, at the current zoom.
     *
     * @param frameX The horizontal position in pixels of the logical frame, from its left.
     * @param frameY The vertical position in pixels of the logical frame, from its top.
     * @return The index of the cell, {@link #NO_CELL} if the point is in no cell (outside the image, in a margin or a
     *         spacing).
     */
    public int getCellAt(double frameX, double frameY)
    {
        final SpriteSheet sheet = content.getSheet();
        final double x = (frameX - getImageX()) / zoom;
        final double y = (frameY - getImageY()) / zoom;
        int found = NO_CELL;
        final int count = sheet.getCellCount();
        for (int i = 0; found == NO_CELL && i < count; i++)
        {
            if (isInCell(sheet, i, x, y))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Sets the zoom of the preview.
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
        content.setZoom(zoom);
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
     * Sets the background drawn under the sheet.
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
     * Returns the background drawn under the sheet.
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
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
        content.getSprite().update(stepSeconds);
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
            buffer.add(pixel, 0, 0, 1, 1).scale((float) logicalWidth, (float) logicalHeight).tint(OPAQUE | background);
        }
        if (mode == Mode.SHEET)
        {
            content.renderImage(buffer, getImageX(), getImageY());
        }
        else
        {
            content.renderSprite(buffer, logicalWidth * HALF, logicalHeight * HALF);
        }
    }

    /**
     * Closes the preview: the sprite forgotten by the reloader, the sheet and its image released, the texture of the
     * background released. Nothing if already closed.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            content.release(key);
            textures.release(pixel);
        }
    }

    /**
     * Gives the content the animations of the document through its reloader.
     *
     * @param document The document.
     * @return The refusal of the reloader, {@code null} if it accepted.
     */
    private RuntimeException tryReload(EditDocument document)
    {
        RuntimeException refused = null;
        try
        {
            content.reload(document);
        }
        catch (final IllegalArgumentException | DefinitionException | ResourceException exception)
        {
            refused = exception;
        }
        return refused;
    }

    /**
     * Builds the sheet again from the document, the selected animation played from its start, or keeps the view and
     * the refusal if it cannot be built.
     *
     * @param document The document.
     */
    private void rebuild(EditDocument document)
    {
        try
        {
            final SheetContent next = new SheetContent(cache, serve(document), resources, key);
            next.setZoom(zoom);
            next.play(content.getAnimation());
            content.release(key);
            content = next;
            refusal = null;
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException exception)
        {
            refusal = exception;
        }
    }

    /**
     * Returns resources that serve the content of a document under its key.
     *
     * @param document The document.
     * @return The resources, read only.
     */
    private static Resources serve(EditDocument document)
    {
        final StreamProvider provider = new StreamProvider();
        final byte[] bytes = document.toBytes();
        provider.register(document.getKey(), () -> new ByteArrayInputStream(bytes));
        return new Resources(provider);
    }

    /**
     * Returns the image a document names.
     *
     * @param document The document of a sheet file.
     * @return The resource path of its image, {@code null} if it names none.
     */
    private static String imageOf(EditDocument document)
    {
        final JsonValue image = document.getRoot().get(IMAGE);
        String path = null;
        if (image != null && image.getKind() == JsonValue.Kind.STRING)
        {
            path = image.asString();
        }
        return path;
    }

    /**
     * Tells whether a point of the image is in a cell.
     *
     * @param sheet The sheet.
     * @param index The index of the cell.
     * @param x The horizontal position in pixels of the image.
     * @param y The vertical position in pixels of the image.
     * @return {@code true} if the point is in the cell.
     */
    private static boolean isInCell(SpriteSheet sheet, int index, double x, double y)
    {
        final int left = sheet.getCellX(index);
        final int top = sheet.getCellY(index);
        final boolean inX = x >= left && x < left + sheet.getCellWidth(index);
        return inX && y >= top && y < top + sheet.getCellHeight(index);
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

    /**
     * The modes of the view of a sheet (decision 11).
     *
     * @since 11.0.0
     */
    public enum Mode
    {
        /** The whole image of the sheet, its cells outlined and numbered by the overlay of the editor. */
        SHEET,
        /** The selected animation, played with its pivot at the center of the logical frame. */
        ANIMATION
    }
}
