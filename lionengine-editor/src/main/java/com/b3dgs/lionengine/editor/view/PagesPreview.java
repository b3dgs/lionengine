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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.page.PageArea;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PagesData;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The scene of the view of a file of interface pages ({@value PagesDefinition#FORMAT}) in the desktop editor, headless
 * (desktop-editor.md, "The page editor", ADR-0594): one page of the file at a time, created by {@link PagesDefinition}
 * and drawn by a {@link com.b3dgs.lionengine.ui.UiScreen} as a game does, with the theme and the strings the game gives
 * the editor ({@link PagesData}).
 *
 * <p>
 * What only the running game gives is stood in for ({@link PagesContent#createDraft()}). The page is shown as it opens,
 * its first widget focused, and takes no input. With what a game gives, and without background, the commands are those
 * of the game (REQ-EDIT-006). The page shown and the background are the editor's own state, never written in the file.
 * </p>
 *
 * <p>
 * After each change of the document, {@link #reload(EditDocument)} creates the pages again and shows the page of the
 * same index, or the last one. Pages that cannot be created leave the view as it was and are kept as the refusal
 * ({@link #getRefusal()}) until a reload succeeds; the document keeps the change. Thread: the runtime thread of its
 * view, the one of its creation. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesPreview implements ViewScene
{
    /** No widget: the index of none. */
    public static final int NO_WIDGET = -1;
    /** Background of a view without background: the frame is cleared by the backend. */
    public static final int NO_BACKGROUND = -1;
    /** Largest color. */
    private static final int MAX_COLOR = 0xFFFFFF;
    /** Opacity of the background. */
    private static final int OPAQUE = 0xFF000000;
    /** The pixel of the background. */
    private static final int WHITE = 0xFFFFFFFF;

    /** The key of the file. */
    private final ResourceKey key;
    /** The texture store of the view. */
    private final TextureStore textures;
    /** Logical frame width, in pixels. */
    private final int logicalWidth;
    /** Logical frame height, in pixels. */
    private final int logicalHeight;
    /** What the pages are drawn with. */
    private final PagesLook look;
    /** The pages shown. */
    private PagesShown shown;
    /** The texture of the background. */
    private final int pixel;
    /** The background. */
    private int background = NO_BACKGROUND;
    /** Why the last change is not shown, {@code null} if it is. */
    private String refusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the scene, which shows the first page.
     *
     * @param document The document of the page file (never {@code null}), at its current revision.
     * @param registry The registry of the editor, for what the game gives, {@code null} for the engine alone.
     * @param resources The resources of the file (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, the document is not of
     *             the format {@value PagesDefinition#FORMAT}, or a widget cannot be placed as the file states.
     * @throws DefinitionException If the document is not valid.
     * @throws ResourceException If an image, the font or the strings cannot be read.
     * @throws ImageDecodingException If an image cannot be decoded.
     */
    public PagesPreview(EditDocument document,
                        EditorRegistry registry,
                        Resources resources,
                        TextureStore textures,
                        int logicalWidth,
                        int logicalHeight)
    {
        super();

        Checks.notNull(document, "Document");
        Checks.notNull(resources, "Resources");
        Checks.notNull(textures, "Textures");
        Checks.positive(logicalWidth, logicalHeight, "Logical frame");
        if (!PagesDefinition.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not a page file: " + document.getFormat());
        }
        key = document.getKey();
        this.textures = textures;
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        final PagesDefinition definition = PagesDefinition.read(document.getRoot());
        final EditorRegistry known = registry == null ? new EditorRegistry() : registry;
        look = new PagesLook(known.getPages(), resources, textures);
        shown = PagesShown.open(definition, look, 0);
        pixel = textures.create(1, 1, new int[]
        {
            WHITE
        });
    }

    /**
     * Follows a change of the document.
     *
     * @param document The document of the page file, just changed, undone, redone or opened again (never
     *            {@code null}).
     * @return {@code true} if the view shows it, {@code false} if it stays as it was.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the scene is closed.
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
            final PagesDefinition definition = PagesDefinition.read(document.getRoot());
            show(definition, Math.min(shown.getIndex(), definition.getPageIds().size() - 1));
        }
        catch (final DefinitionException exception)
        {
            refusal = Problem.describe(exception);
        }
        return refusal == null;
    }

    /**
     * Shows a page.
     *
     * @param index The index of the page in the file.
     * @return {@code true} if it is shown, {@code false} if it cannot be, the view staying as it was.
     * @throws IllegalArgumentException If the file as shown has no such page.
     * @throws IllegalStateException If the scene is closed.
     */
    public boolean selectPage(int index)
    {
        checkOpen();
        final PagesDefinition definition = shown.getDefinition();
        if (index < 0 || index >= definition.getPageIds().size())
        {
            throw new IllegalArgumentException("No page " + index + " in " + key);
        }
        show(definition, index);
        return refusal == null;
    }

    /**
     * Returns why the last change or page is not shown.
     *
     * @return The message, {@code null} if it is shown.
     */
    public String getRefusal()
    {
        return refusal;
    }

    /**
     * Returns the ids of the pages.
     *
     * @return The ids, in the order of the file (never {@code null}).
     */
    public List<String> getPageIds()
    {
        return shown.getDefinition().getPageIds();
    }

    /**
     * Returns the page shown.
     *
     * @return Its index in the file.
     */
    public int getPageIndex()
    {
        return shown.getIndex();
    }

    /**
     * Returns the widgets of the page shown, for their ids and rectangles.
     *
     * @return The widgets, in the order of the file, unmodifiable; replaced by a reload.
     */
    public List<Widget> getWidgets()
    {
        return shown.getWidgets();
    }

    /**
     * Returns the places of the widgets of the page shown.
     *
     * @return Their rectangles, in the order of {@link #getWidgets()}.
     * @throws IllegalStateException If the scene is closed.
     */
    public List<PageArea> getAreas()
    {
        final List<PageArea> areas = new ArrayList<>();
        for (final Widget widget : getWidgets())
        {
            areas.add(new PageArea(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
        }
        return areas;
    }

    /**
     * Finds the widget under a point.
     *
     * @param frameX The horizontal position in pixels of the logical frame, from its left.
     * @param frameY The vertical position in pixels of the logical frame, from its top.
     * @return The index in {@link #getWidgets()} of the last one drawn there, hidden ones included;
     *         {@link #NO_WIDGET} if none.
     */
    public int getWidgetAt(double frameX, double frameY)
    {
        final List<Widget> widgets = getWidgets();
        int found = NO_WIDGET;
        for (int i = widgets.size() - 1; found == NO_WIDGET && i >= 0; i--)
        {
            final Widget widget = widgets.get(i);
            final double x = frameX - widget.getX();
            final double y = frameY - widget.getY();
            if (x >= 0.0 && y >= 0.0 && x < widget.getWidth() && y < widget.getHeight())
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Returns the width of the logical frame.
     *
     * @return The width in pixels.
     */
    public int getLogicalWidth()
    {
        return logicalWidth;
    }

    /**
     * Returns the height of the logical frame.
     *
     * @return The height in pixels.
     */
    public int getLogicalHeight()
    {
        return logicalHeight;
    }

    /**
     * Sets the background.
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
     * Returns the background.
     *
     * @return The color, {@code 0xRRGGBB}, or {@link #NO_BACKGROUND} for none.
     */
    public int getBackground()
    {
        return background;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the scene is closed.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the scene is closed.
     */
    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        checkOpen();
        if (background != NO_BACKGROUND)
        {
            buffer.add(pixel, 0, 0, 1, 1).scale((float) logicalWidth, (float) logicalHeight).tint(OPAQUE | background);
        }
        shown.render(buffer);
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            shown.close();
            look.close();
            textures.release(pixel);
        }
    }

    /**
     * Shows a page in place of the one shown, or keeps this one and the reason.
     *
     * @param definition The pages.
     * @param index The index of the page.
     */
    private void show(PagesDefinition definition, int index)
    {
        try
        {
            final PagesShown next = PagesShown.open(definition, look, index);
            shown.close();
            shown = next;
            refusal = null;
        }
        catch (final DefinitionException
                     | ResourceException
                     | ImageDecodingException
                     | IllegalArgumentException exception)
        {
            refusal = Problem.describe(exception);
        }
    }

    /**
     * Checks that the scene is not closed.
     *
     * @throws IllegalStateException If it is.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Preview closed");
        }
    }
}
