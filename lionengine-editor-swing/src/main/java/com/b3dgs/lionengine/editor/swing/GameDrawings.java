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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.LevelDrawing;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The drawings of the game over the view of a level (ADR-0445): each {@link LevelDrawing} of the registry called in
 * turn by the {@link LevelOverlay} with the level shown (its key and its resources as edited, given again when the
 * level changes, ADR-0449) and this pen, whose meters are converted through the {@link LevelPreview} as the
 * last frame drew the level, then through the {@link ViewPanel}; the frames of sprite sheets are drawn from the sheets
 * of {@link PenSprites}, read with the resources of the level shown (ADR-0450). A drawing that throws an
 * {@link IllegalArgumentException}, an {@link IllegalStateException}, an {@link IndexOutOfBoundsException}, a
 * {@link DefinitionException} or a {@link ResourceException} is skipped for the paint, its message kept and shown over
 * the view; any other exception goes up to the window, as a defect of the game. Thread: the Swing event thread.
 */
final class GameDrawings implements LevelPen
{
    /** The text before the message of a drawing that failed. */
    static final String FAILED = "Drawing of the game failed: ";
    /** The color of the message of a drawing that failed. */
    private static final Color ERROR = LevelOverlay.REPORTED;
    /** The margin of the message, in AWT units. */
    private static final int MARGIN = 4;
    /** The message of a pen used outside a drawing. */
    private static final String OUTSIDE = "The pen is used outside a drawing";
    /** The bits of the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The drawings of the game. */
    private final List<LevelDrawing> drawings;
    /** The log of the sheets, animations and frames not found. */
    private final Log log = new Log();
    /** The sheets of the frames drawn. */
    private final PenSprites sprites = new PenSprites(log);
    /** The key of the level file and its resources as edited. */
    private final LevelSource source;
    /** {@code true} to draw the drawings of the game. */
    private boolean shownGame;
    /** The tool of the game selected, {@code null} for none. */
    private GameTool tool;
    /** The level the resources were given for, {@code null} before the first paint. */
    private Level resourcesLevel;
    /** The resources of the level file as edited when {@link #resourcesLevel} was shown. */
    private Resources resources;
    /** The graphics of the paint in progress, {@code null} outside it. */
    private Graphics2D graphics;
    /** The view of the paint in progress, {@code null} outside it. */
    private ViewPanel view;
    /** {@code true} while the color draws nothing. */
    private boolean transparent;
    /** The message of the last drawing that failed in the last paint, {@code null} if none. */
    private String failure;

    /**
     * Creates the drawings of a view.
     *
     * @param preview The view of the level (never {@code null}).
     * @param drawings The drawings of the game, in their order (never {@code null}).
     * @param source The key of the level file and its resources as edited (never {@code null}); the resources are
     *            asked once per change of the level shown, not at each paint.
     */
    GameDrawings(LevelPreview preview, List<LevelDrawing> drawings, LevelSource source)
    {
        super();

        this.preview = preview;
        this.drawings = drawings;
        this.source = source;
    }

    /**
     * Reads what to draw from the controls of the tab.
     *
     * @param controls The controls: the toggle of the drawings of the game and its tool selected.
     * @return {@code true} if there is something to draw.
     */
    boolean isShown(LevelControls controls)
    {
        shownGame = controls.isGame() && !drawings.isEmpty();
        tool = controls.getTools().getGame().getSelected();
        return shownGame || tool != null;
    }

    /**
     * Paints the drawings {@link #isShown(LevelControls)} read, then the message of the last one that failed.
     *
     * @param g The graphics, whose state the drawings may change.
     * @param panel The view.
     * @param level The level shown.
     * @param selected The selected object, {@code null} if none.
     */
    void paint(Graphics2D g, ViewPanel panel, Level level, LevelObject selected)
    {
        graphics = g;
        view = panel;
        failure = null;
        if (!level.equals(resourcesLevel))
        {
            resourcesLevel = level;
            resources = source.resources().get();
            sprites.setResources(resources);
        }
        final LevelShown shown = new LevelShown(source.key(), resources, level, selected);
        try
        {
            for (int i = 0; shownGame && i < drawings.size(); i++)
            {
                draw(drawings.get(i), shown);
            }
            if (tool != null)
            {
                draw(tool::draw, shown);
            }
        }
        finally
        {
            graphics = null;
            view = null;
        }
        if (failure != null)
        {
            g.setColor(ERROR);
            g.drawString(FAILED + failure, MARGIN, MARGIN + g.getFontMetrics().getAscent());
        }
    }

    /**
     * Reads the resources again at the next paint: a file beside the level changed.
     */
    void forget()
    {
        resourcesLevel = null;
    }

    /**
     * Returns the log of the sheets, animations and frames not found.
     *
     * @return The log, its sink the error stream at first.
     */
    Log getLog()
    {
        return log;
    }

    /**
     * Returns the sheets of the frames drawn.
     *
     * @return The sheets.
     */
    PenSprites getSprites()
    {
        return sprites;
    }

    /**
     * Returns the message of the last drawing that failed in the last paint.
     *
     * @return The message, {@code null} if every drawing succeeded.
     */
    String getFailure()
    {
        return failure;
    }

    /**
     * Calls a drawing, its color reset first.
     *
     * @param drawing The drawing.
     * @param shown The level shown.
     */
    private void draw(LevelDrawing drawing, LevelShown shown)
    {
        setColor(DEFAULT_COLOR);
        try
        {
            drawing.draw(shown, this);
        }
        catch (final IllegalArgumentException
                     | IllegalStateException
                     | IndexOutOfBoundsException
                     | DefinitionException
                     | ResourceException exception)
        {
            failure = Problem.describe(exception);
        }
    }

    /**
     * Returns the horizontal position in the component of a position in meters.
     *
     * @param x The position, in meters.
     * @return The position, in AWT units.
     */
    private int toX(double x)
    {
        return view.toComponentX(preview.toFrameX(x));
    }

    /**
     * Returns the vertical position in the component of a position in meters.
     *
     * @param y The position, in meters, Y up.
     * @return The position, in AWT units, Y down.
     */
    private int toY(double y)
    {
        return view.toComponentY(preview.toFrameY(y));
    }

    /**
     * Checks that a paint is in progress.
     *
     * @return {@code true} if something may be drawn: a paint in progress with a visible color.
     * @throws IllegalStateException If called outside a drawing.
     */
    private boolean isDrawing()
    {
        if (graphics == null)
        {
            throw new IllegalStateException(OUTSIDE);
        }
        return !transparent;
    }

    @Override
    public void setColor(int argb)
    {
        if (graphics == null)
        {
            throw new IllegalStateException(OUTSIDE);
        }
        transparent = argb >>> ALPHA_SHIFT == 0;
        graphics.setColor(new Color(argb, true));
    }

    @Override
    public void line(double x1, double y1, double x2, double y2)
    {
        if (isDrawing())
        {
            graphics.drawLine(toX(x1), toY(y1), toX(x2), toY(y2));
        }
    }

    @Override
    public void rectangle(double x, double y, double width, double height)
    {
        if (isDrawing() && width >= 0.0 && height >= 0.0)
        {
            final int left = toX(x);
            final int top = toY(y + height);
            graphics.drawRect(left, top, toX(x + width) - left, toY(y) - top);
        }
    }

    @Override
    public void fillRectangle(double x, double y, double width, double height)
    {
        if (isDrawing() && width >= 0.0 && height >= 0.0)
        {
            final int left = toX(x);
            final int top = toY(y + height);
            graphics.fillRect(left, top, toX(x + width) - left, toY(y) - top);
        }
    }

    @Override
    public void circle(double x, double y, double radius)
    {
        if (isDrawing() && radius >= 0.0)
        {
            final int left = toX(x - radius);
            final int top = toY(y + radius);
            graphics.drawOval(left, top, toX(x + radius) - left, toY(y - radius) - top);
        }
    }

    @Override
    public void text(String text, double x, double y)
    {
        Checks.notNull(text, "Text");
        if (isDrawing())
        {
            graphics.drawString(text, toX(x), toY(y));
        }
    }

    @Override
    public void sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror)
    {
        Checks.notNull(sprite, "Sprite");
        if (graphics == null)
        {
            throw new IllegalStateException(OUTSIDE);
        }
        final PenSheet sheet = sprites.getSheet(sprite.sheet());
        if (sheet != null)
        {
            final int cell = sprites.getCell(sheet, sprite, frame);
            if (cell >= 0)
            {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                          RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                sheet.draw(graphics,
                           view,
                           cell,
                           preview.toFrameX(x),
                           preview.toFrameY(y),
                           preview.getZoom(),
                           mirror);
            }
        }
    }

    @Override
    public void tile(ResourceKey tileset, int tile, double x, double y)
    {
        Checks.notNull(tileset, "Tileset key");
        if (graphics == null)
        {
            throw new IllegalStateException(OUTSIDE);
        }
        final PenTiles tiles = sprites.getTiles(tileset, tile);
        if (tiles != null)
        {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                      RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            tiles.draw(graphics, view, tile, preview.toFrameX(x), preview.toFrameY(y), preview.getZoom());
        }
    }
}
