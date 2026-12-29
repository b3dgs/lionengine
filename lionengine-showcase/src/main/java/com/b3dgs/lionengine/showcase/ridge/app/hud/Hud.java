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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The heads-up display of a match, from the numbers and the texts given to it: the crews at the top corners, the clock
 * and the wind at the top, the crops at the bottom, the power and the fuel at the bottom left, the banners and the
 * panel of the pause. The top left corner under the first crew is left free for the small map.
 *
 * <p>
 * The pictures are loaded once, on the thread that creates the game; the methods run on the runtime thread and allocate
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hud
{
    /** Number of layers. */
    public static final int LAYERS = 2;
    /** The clock shows nothing. */
    public static final int NO_CLOCK = Dials.NO_CLOCK;
    /** Count of a crop without end. */
    public static final int ENDLESS = CropBar.ENDLESS;
    /** Rank of no crop. */
    public static final int NO_CROP = CropBar.NONE;
    /** Colors of a banner of nobody; those of a crew follow, in the order of the crews. */
    public static final int STYLE_GOLD = 0;
    /** Time of a banner that stays. */
    public static final double FOREVER = Banner.FOREVER;

    /** Center of the frame. */
    private static final int CENTER = 320;
    /** Width of the panel. */
    private static final int PANEL_WIDTH = 480;
    /** Top of the panel. */
    private static final int PANEL_Y = 104;
    /** Top of the title in the panel. */
    private static final int TITLE_Y = 14;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 3;
    /** Top of the first line in the panel. */
    private static final int LINES_Y = 54;
    /** Height of a line. */
    private static final int LINE = 16;
    /** Room under the last line. */
    private static final int BOTTOM = 6;
    /** Color of the title. */
    private static final int GOLD = 0xFFFFE27A;
    /** Color of the lines. */
    private static final int LIGHT = 0xFFFFF6E0;

    /** The pictures. */
    private final HudPictures pictures;
    /** The two crews. */
    private final CrewPanel[] crews =
    {
        new CrewPanel(0), new CrewPanel(1)
    };
    /** The clock and the wind. */
    private final Dials dials = new Dials();
    /** The crops. */
    private final CropBar crops;
    /** The power and the fuel. */
    private final Gauges gauges = new Gauges();
    /** The banner. */
    private final Banner banner = new Banner();

    /**
     * Loads the pictures.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     * @param cropCount The number of crops.
     */
    public Hud(Resources resources, ImageCache cache, int cropCount)
    {
        super();

        pictures = new HudPictures(resources, cache);
        crops = new CropBar(cropCount);
    }

    /**
     * Shows a match that starts.
     *
     * @param first The name of the first crew.
     * @param second The name of the second crew.
     * @param power The label of the power.
     */
    public void start(String first, String second, String power)
    {
        crews[0].start(first);
        crews[1].start(second);
        gauges.setLabel(power);
        banner.hide();
    }

    /**
     * Sets the health of a crew.
     *
     * @param crew The crew.
     * @param part The part left, from {@code 0} to {@code 1}.
     */
    public void setHealth(int crew, double part)
    {
        crews[crew].setHealth(part);
    }

    /**
     * Sets the clock of the turn.
     *
     * @param seconds The seconds left, {@link #NO_CLOCK} for none.
     */
    public void setClock(int seconds)
    {
        dials.setClock(seconds);
    }

    /**
     * Sets the wind.
     *
     * @param level The level, positive to the right.
     */
    public void setWind(int level)
    {
        dials.setWind(level);
    }

    /**
     * Sets what is left of a crop.
     *
     * @param crop The rank of the crop.
     * @param count The count, {@link #ENDLESS} without end.
     */
    public void setCount(int crop, int count)
    {
        crops.setCount(crop, count);
    }

    /**
     * Sets the crop chosen.
     *
     * @param crop The rank of the crop.
     * @param name Its name.
     */
    public void setChosen(int crop, String name)
    {
        crops.setChosen(crop, name);
    }

    /**
     * Sets the gauges of the cart that plays.
     *
     * @param power The power of the charge, from {@code 0} to {@code 1}.
     * @param fuel The fuel, from {@code 0} to {@code 1}.
     */
    public void setGauges(double power, double fuel)
    {
        gauges.setPower(power);
        gauges.setFuel(fuel);
    }

    /**
     * Tells whether a person plays, who has the gauges and chooses a crop.
     *
     * @param playing {@code true} while one does.
     */
    public void setActive(boolean playing)
    {
        crops.setActive(playing);
        gauges.setActive(playing);
    }

    /**
     * Finds the crop of the bar at a place of the frame.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return Its rank, {@link #NO_CROP} for none.
     */
    public int findCrop(double x, double y)
    {
        return crops.find(x, y);
    }

    /**
     * Raises the gauges, to leave their corner to the buttons of a touch screen.
     *
     * @param raised {@code true} to raise them.
     */
    public void setRaised(boolean raised)
    {
        gauges.setRaised(raised);
    }

    /**
     * Returns the pictures of the display, those of the buttons of a touch screen among them.
     *
     * @return The sheet.
     */
    public SpriteSheet getIcons()
    {
        return pictures.getIcons();
    }

    /**
     * Shows a banner.
     *
     * @param text The text.
     * @param style {@link #STYLE_GOLD}, or {@code 1} and more for the colors of a crew.
     * @param seconds The time it stays, in seconds, or {@link #FOREVER}.
     */
    public void announce(String text, int style, double seconds)
    {
        banner.show(text, style, seconds);
    }

    /**
     * Lets the time pass.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        crews[0].update(stepSeconds);
        crews[1].update(stepSeconds);
        banner.update(stepSeconds);
    }

    /**
     * Draws the display.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param layer The first of its {@link #LAYERS} layers.
     */
    public void render(CommandBuffer commands, GameText text, int layer)
    {
        crews[0].render(commands, text, pictures, layer);
        crews[1].render(commands, text, pictures, layer);
        dials.render(commands, text, pictures, layer);
        crops.render(commands, text, pictures, layer);
        gauges.render(commands, text, pictures, layer);
        banner.render(commands, text, pictures, layer + 1);
    }

    /**
     * Draws a panel of lines in the middle of the frame, for a pause.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param title The title.
     * @param lines The lines.
     * @param layer The layer of the panel.
     */
    public void renderPanel(CommandBuffer commands, GameText text, String title, String[] lines, int layer)
    {
        final int height = LINES_Y + lines.length * LINE + BOTTOM;
        pictures.drawPanel(commands, CENTER - PANEL_WIDTH / 2, PANEL_Y, PANEL_WIDTH, height, layer);
        text.drawCentered(title, CENTER, (double) PANEL_Y + TITLE_Y, TITLE_SCALE, GOLD);
        for (int i = 0; i < lines.length; i++)
        {
            text.drawCentered(lines[i], CENTER, (double) PANEL_Y + LINES_Y + i * LINE, 1, LIGHT);
        }
    }

    /**
     * Releases the pictures.
     */
    public void release()
    {
        pictures.close();
    }
}
