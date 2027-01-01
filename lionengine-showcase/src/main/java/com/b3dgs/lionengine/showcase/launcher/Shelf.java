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
package com.b3dgs.lionengine.showcase.launcher;

import java.util.List;

/**
 * The games on offer side by side, the one chosen, and how far the strip that shows them is scrolled: just enough to
 * keep the chosen game whole in the view, whatever the number of games (ADR-0634).
 *
 * @since 11.0.0
 */
public final class Shelf
{
    /** Share of the distance left that the strip keeps after a second. */
    private static final double REMAINING = 1.0e-5;
    /** Time a strip let go keeps its speed, in seconds. */
    private static final double GLIDE = 0.25;
    /** Distance under which the strip stands still, in pixels. */
    private static final double STILL = 0.5;

    /** The games. */
    private final List<CatalogGame> games;
    /** Distance between two neighbours, in pixels. */
    private final int pitch;
    /** Width of the picture of a game, in pixels. */
    private final int width;
    /** Width of the view, in pixels. */
    private final int view;
    /** Index of the chosen game. */
    private int index;
    /** Where the strip is scrolled, in pixels. */
    private double scroll;
    /** Where the strip goes, in pixels. */
    private double target;

    /**
     * Creates a shelf on its first game.
     *
     * @param games The games, in order (at least one).
     * @param width The width of the picture of a game, in pixels.
     * @param gap The gap between two pictures, in pixels.
     * @param view The width of the view, in pixels, at least the one of a picture.
     * @throws IllegalArgumentException If there is no game.
     */
    public Shelf(List<CatalogGame> games, int width, int gap, int view)
    {
        if (games.isEmpty())
        {
            throw new IllegalArgumentException("A shelf needs a game");
        }
        this.games = List.copyOf(games);
        this.width = width;
        this.view = view;
        pitch = width + gap;
    }

    /**
     * Chooses the game some places further, the last one followed by the first.
     *
     * @param step The number of places, negative to the left.
     */
    public void move(int step)
    {
        choose(Math.floorMod(index + step, games.size()));
    }

    /**
     * Chooses a game by its place.
     *
     * @param place The place, from {@code 0}.
     */
    public void choose(int place)
    {
        index = place;
        final double left = (double) index * pitch;
        target = Math.clamp(target, left + width - view, left);
    }

    /**
     * Slides the strip with the pointer that holds it, the chosen game staying the same, up to its first or its last
     * picture.
     *
     * @param distance The distance, in pixels, positive to the right.
     */
    public void drag(double distance)
    {
        slide(scroll - distance);
        scroll = target;
    }

    /**
     * Lets the strip go: it slides on for a moment.
     *
     * @param speed The speed of the pointer that held it, in pixels per second, positive to the right.
     */
    public void release(double speed)
    {
        slide(scroll - speed * GLIDE);
    }

    /**
     * Sends the strip to a place, within its two ends.
     *
     * @param place The place, in pixels.
     */
    private void slide(double place)
    {
        final double end = (double) games.size() * pitch - pitch + width - view;
        target = Math.clamp(place, 0.0, Math.max(0.0, end));
    }

    /**
     * Opens the shelf on a game, without a movement; nothing if it does not hold the game.
     *
     * @param game The game.
     */
    public void open(CatalogGame game)
    {
        final int place = games.indexOf(game);
        if (place >= 0)
        {
            choose(place);
            scroll = target;
        }
    }

    /**
     * Moves the strip toward the chosen game.
     *
     * @param seconds The time passed, in seconds.
     */
    public void update(double seconds)
    {
        final double left = (scroll - target) * Math.pow(REMAINING, seconds);
        scroll = Math.abs(left) < STILL ? target : target + left;
    }

    /**
     * Returns the left edge of a picture in the view.
     *
     * @param place The place of the game.
     * @return The edge, in whole pixels from the left edge of the view.
     */
    public double getLeft(int place)
    {
        return Math.rint((double) place * pitch - scroll);
    }

    /**
     * Returns the games.
     *
     * @return The games, in order.
     */
    public List<CatalogGame> getGames()
    {
        return games;
    }

    /**
     * Returns the place of the chosen game.
     *
     * @return The place, from {@code 0}.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Returns the chosen game.
     *
     * @return The game.
     */
    public CatalogGame getGame()
    {
        return games.get(index);
    }
}
