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
package com.b3dgs.lionengine.editor.swing.ground;

import java.awt.event.KeyEvent;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.GameTool;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolPress;

/**
 * The brush of the grounds in the level tab: a drag draws a ground of the style chosen, flat or with a slope, shown
 * under the pointer as it will be; it joins the grounds beside it, and the control key, or the eraser, takes a ground
 * away. The tiles come from the maps of the tileset ({@link GroundLibrary}).
 * 
 * @since 11.0.0
 */
public final class GroundTool implements GameTool
{
    /** Color of the line drawn. */
    private static final int LINE = 0xFF40FF60;
    /** Color of the line erased. */
    private static final int ERASED = 0xFFFF6050;
    /** Radius of the ends of the line, tiles. */
    private static final double RADIUS = 0.2;
    /** How many seeds are tried for another look. */
    private static final int LOOKS = 20;
    /** What is told when the drag follows no slope of the style. */
    private static final String IMPOSSIBLE = "This ground does not go that way. It has: ";
    /** What is told when the style has no tiles for a line at its place. */
    private static final String UNKNOWN = "The maps of the game never join this line to what is beside it";
    /** What is told when nothing is erased. */
    private static final String NOTHING = "No ground to erase here";
    /** How near a ground a line starts from it, half tiles. */
    private static final int NEAR_START = 2;

    /** The tab. */
    private final GameToolContext context;
    /** The ground of the level. */
    private final GroundBoard board;
    /** The palette. */
    private final GroundPalette palette;
    /** The grounds, {@code null} until they are learnt. */
    private GroundSet set;
    /** The map, {@code null} without the grounds. */
    private GroundMap map;
    /** The brush over the map. */
    private GroundBrush brush;
    /** The pointer, {@code null} outside. */
    private GameToolPress pointer;
    /** Where the drag in progress started, {@code null} for none. */
    private Side start;
    /** The last stroke seen, {@code null} for none. */
    private Drawn drawn;
    /** The line of a skyline in progress, {@code null} for none. */
    private SkylineHand hand;
    /** The last one applied, {@code null} for none. */
    private SkylineHand lastHand;
    /** The map before the last stroke applied, {@code null} for none. */
    private GroundMap undone;
    /** The last stroke applied. */
    private GroundStroke last;
    /** The seed of the next stroke. */
    private long seed = 1;
    /** {@code true} while the tool changes the level. */
    private boolean applying;

    /**
     * Create the tool.
     * 
     * @param context The tab.
     * @param library The grounds of each tileset.
     * @since 11.0.0
     */
    public GroundTool(GameToolContext context, GroundLibrary library)
    {
        super();
        this.context = context;
        palette = new GroundPalette(this);
        board = new GroundBoard(context, library, this::update, palette::fail);
    }

    @Override
    public String getName()
    {
        return "Ground brush";
    }

    @Override
    public Icon getIcon()
    {
        return EditorIcon.FLOORS;
    }

    @Override
    public String getUse()
    {
        return "draw floors and slopes that join by themselves";
    }

    @Override
    public int getKey()
    {
        return KeyEvent.VK_D;
    }

    @Override
    public JComponent getPalette()
    {
        return palette.getComponent();
    }

    /**
     * Get the palette.
     * 
     * @return The palette.
     */
    GroundPalette getControls()
    {
        return palette;
    }

    @Override
    public void update()
    {
        board.update();
        set = board.getSet();
        map = board.getMap();
        brush = set == null ? null : new GroundBrush(set.pairs(), set.walls(), set.rims(), map);
        drawn = null;
        hand = null;
        if (!applying)
        {
            last = null;
            lastHand = null;
        }
        palette.show(set, board.getTileset(), last != null || lastHand != null);
    }

    /**
     * Get the place of a press.
     * 
     * @param press The press.
     * @return The nearest side of a column, at the height of a ground near it if there is one.
     */
    private Side getSide(GameToolPress press)
    {
        final int x = Math.clamp((int) Math.rint(press.x()), 0, map.getWidth());
        final int y = Math.clamp((int) Math.rint(press.y() * 2.0), 0, map.getHeight() * 2);
        return new Side(x, brush.findHeight(x, y, NEAR_START));
    }

    @Override
    public void press(GameToolPress press)
    {
        pointer = press;
        start = null;
        hand = null;
        if (map == null)
        {
            context.tell("The grounds of this tileset are being learnt");
        }
        else if (set.skyline() != null)
        {
            hand = new SkylineHand(set, map, press);
        }
        else if (palette.getStyle() != null)
        {
            start = getSide(press);
        }
        else
        {
            context.tell("There is nothing to draw here: the maps of this tileset have no ground to learn from");
        }
        context.repaint();
    }

    @Override
    public void drag(GameToolPress press)
    {
        if (hand != null)
        {
            hand.follow(press);
        }
        move(press);
    }

    @Override
    public void move(GameToolPress press)
    {
        pointer = press;
        context.repaint();
    }

    @Override
    public void release(GameToolPress press)
    {
        pointer = press;
        if (hand != null)
        {
            releaseSkyline(press);
        }
        else if (start != null)
        {
            final Drawn done = getDrawn();
            start = null;
            if (done == null)
            {
                context.tell(IMPOSSIBLE + GroundTrail.describe(palette.getStyle().styles()));
            }
            else if (done.stroke.width() == 0)
            {
                context.tell("Drag to draw a ground: its length and its slope follow the pointer");
            }
            else if (done.change.isEmpty())
            {
                context.tell(done.erasing ? NOTHING : UNKNOWN);
            }
            else
            {
                apply(map, done);
            }
        }
        context.repaint();
    }

    /**
     * Apply a stroke.
     * 
     * @param before The map before it.
     * @param done The stroke.
     */
    private void apply(GroundMap before, Drawn done)
    {
        applying = true;
        undone = before;
        last = done.erasing ? null : done.stroke;
        lastHand = null;
        seed++;
        final boolean applied = board.apply(done.after);
        applying = false;
        if (applied && done.change.unseen() > 0)
        {
            context.tell("Drawn. Joins the original maps never show: " + done.change.unseen()
                         + " (another look may have fewer)");
        }
    }

    /**
     * End the line of a skyline.
     * 
     * @param press The pointer.
     */
    private void releaseSkyline(GameToolPress press)
    {
        final SkylineHand done = hand;
        final boolean erasing = palette.isErasing() || press.free();
        done.follow(press);
        hand = null;
        if (board.getChange(done.getAfter(erasing, seed)).isEmpty())
        {
            context.tell(erasing ? NOTHING : "The skyline is already as near this line as its pieces allow");
        }
        else
        {
            apply(done, done.getAfter(erasing, seed), erasing);
        }
    }

    /**
     * Apply the line of a skyline.
     * 
     * @param done The line.
     * @param after The map with it.
     * @param erasing {@code true} if it erases.
     */
    private void apply(SkylineHand done, GroundMap after, boolean erasing)
    {
        applying = true;
        last = null;
        lastHand = erasing ? null : done;
        seed++;
        board.apply(after);
        applying = false;
    }

    /**
     * Draw the last stroke again with other tiles.
     */
    void redraw()
    {
        if (lastHand != null)
        {
            redrawSkyline();
        }
        else if (last != null && palette.getStyle() != null)
        {
            final GroundBrush again = new GroundBrush(set.pairs(), set.walls(), set.rims(), undone);
            boolean same = true;
            for (int i = 0; same && i < LOOKS; i++)
            {
                seed++;
                final Drawn other = draw(again, undone, last, false);
                same = board.getChange(other.after).isEmpty() || other.change.isEmpty();
                if (!same)
                {
                    apply(undone, other);
                }
            }
            if (same)
            {
                context.tell("This ground has no other look here");
            }
        }
    }

    /**
     * Draw the last skyline again with other tiles.
     */
    private void redrawSkyline()
    {
        GroundMap other = lastHand.getBefore();
        for (int i = 0; i < LOOKS && (i == 0 || board.getChange(other).isEmpty()); i++)
        {
            seed++;
            other = lastHand.draw(false, seed);
        }
        apply(lastHand, other, false);
    }

    /**
     * Get the stroke of the drag in progress.
     * 
     * @return The stroke and what it changes, {@code null} if the style has no slope that way.
     */
    private Drawn getDrawn()
    {
        final boolean erasing = palette.isErasing() || pointer.free();
        final GroundStroke stroke = getStroke(erasing);
        final GroundOptions options = palette.getOptions(seed);
        if (stroke == null)
        {
            drawn = null;
        }
        else if (drawn == null
                 || !drawn.stroke.equals(stroke)
                 || drawn.erasing != erasing
                 || !drawn.options.equals(options))
        {
            drawn = draw(brush, map, stroke, erasing);
        }
        return drawn;
    }

    /**
     * Get the line of the drag in progress.
     * 
     * @param erasing {@code true} to erase: the line then goes anywhere.
     * @return The line, {@code null} if the style has no slope that way.
     */
    private GroundStroke getStroke(boolean erasing)
    {
        final GroundStroke stroke;
        if (erasing)
        {
            final Side end = getSide(pointer);
            stroke = new GroundStroke(start.x, start.y, end.x, end.y);
        }
        else
        {
            final GroundTrail trail = brush.getTrail(palette.getStyle().styles());
            stroke = trail.find(start.x, start.y, pointer.x(), pointer.y());
        }
        return stroke;
    }

    /**
     * Draw a stroke.
     * 
     * @param with The brush.
     * @param before The map before.
     * @param stroke The stroke.
     * @param erasing {@code true} to erase.
     * @return The stroke and what it changes.
     */
    private Drawn draw(GroundBrush with, GroundMap before, GroundStroke stroke, boolean erasing)
    {
        final List<GroundStyle> styles = palette.getStyle().styles();
        final GroundOptions options = palette.getOptions(seed);
        final GroundMap after;
        if (erasing)
        {
            after = with.erase(with.getStyle(styles, stroke), stroke, seed);
        }
        else
        {
            after = with.draw(GroundTrail.getStyle(styles, stroke), stroke, options);
        }
        return new Drawn(stroke, erasing, options, after, GroundChange.of(set.pairs(), before, after));
    }

    @Override
    public void cancel()
    {
        start = null;
        hand = null;
        palette.setErasing(false);
        context.repaint();
    }

    @Override
    public void draw(LevelShown shown, LevelPen pen)
    {
        if (hand != null)
        {
            final boolean erasing = palette.isErasing() || pointer.free();
            board.drawChange(pen, board.getChange(hand.getAfter(erasing, seed)));
            pen.setColor(erasing ? ERASED : LINE);
            hand.draw(pen);
        }
        else if (map != null && start != null)
        {
            drawDrag(pen, getDrawn());
        }
        else if (map != null && pointer != null)
        {
            drawPointer(pen);
        }
    }

    /**
     * Draw where a line would start.
     * 
     * @param pen The pen.
     */
    private void drawPointer(LevelPen pen)
    {
        if (set.skyline() == null && palette.getStyle() != null)
        {
            final Side side = getSide(pointer);
            pen.setColor(palette.isErasing() || pointer.free() ? ERASED : LINE);
            pen.circle(side.x, side.y / 2.0, RADIUS);
        }
    }

    /**
     * Draw the drag in progress: the ground it gives, or a line to the pointer when it gives none.
     * 
     * @param pen The pen.
     * @param done The stroke, {@code null} if the style has no slope that way.
     */
    private void drawDrag(LevelPen pen, Drawn done)
    {
        pen.setColor(ERASED);
        if (done == null)
        {
            pen.circle(start.x, start.y / 2.0, RADIUS);
            pen.line(start.x, start.y / 2.0, pointer.x(), pointer.y());
        }
        else
        {
            final GroundStroke line = done.stroke;
            board.drawChange(pen, done.change);
            pen.setColor(done.erasing ? ERASED : LINE);
            pen.circle(line.fromX(), line.fromY() / 2.0, RADIUS);
            pen.circle(line.toX(), line.toY() / 2.0, RADIUS);
            pen.line(line.fromX(), line.fromY() / 2.0, line.toX(), line.toY() / 2.0);
        }
    }

    /**
     * The side of a column.
     * 
     * @param x Its place, cells from the left of the map.
     * @param y The height, half tiles from the bottom.
     */
    private record Side(int x, int y)
    {
        // Data only.
    }

    /**
     * A stroke drawn.
     * 
     * @param stroke The stroke.
     * @param erasing {@code true} if it erases.
     * @param options How it is drawn.
     * @param after The map after it.
     * @param change What it changes.
     */
    private record Drawn(GroundStroke stroke, boolean erasing, GroundOptions options, GroundMap after,
            GroundChange change)
    {
        // Data only.
    }
}
