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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;

/**
 * The stage: it draws the match given to it, from the sky to the marks over the carts, as its camera sees it.
 *
 * <p>
 * Every layer has its own method, called in the order they stand from the back. The backdrop and the marks are drawn at
 * the size of the frame, the world between them in a zoomed viewport. The pictures are loaded once, on the thread that
 * creates the game; nothing is loaded while the game runs.
 * </p>
 *
 * @since 11.0.0
 */
public final class Stage
{
    /** Number of layers, from {@code 0}. */
    public static final int LAYERS = StageLayers.COUNT;

    /** What draws each part. */
    private final Views views;
    /** The camera. */
    private final StageCamera camera = new StageCamera();
    /** What shows for a moment. */
    private final Extras extras;
    /** Where the world is seen in the frame. */
    private final Lens lens = new Lens();
    /** The match drawn. */
    private Match match;

    /**
     * Loads the pictures and prepares the ground of every landscape.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     * @param textures The texture store of the render backend.
     * @param data The data of the rules, which own the maps.
     */
    public Stage(Resources resources, ImageCache cache, TextureStore textures, RidgeData data)
    {
        super();

        views = Views.create(resources, cache, textures, data);
        extras = Extras.create(resources, textures, data, views.pictures(), camera);
    }

    /**
     * Shows a match that starts, seen whole at first.
     *
     * @param started The match, started; kept.
     */
    public void start(Match started)
    {
        match = started;
        final Landscape landscape = started.getLandscape();
        views.scenery().start(landscape);
        views.ground().start(landscape);
        views.water().start(landscape);
        views.carts().start(started);
        extras.start(started);
        camera.start();
        lens.sample(camera.getCamera(), 1.0);
    }

    /**
     * Moves what moves by itself after a step of the match: the camera, the clouds, the sails, the water and the carts.
     *
     * @param stepSeconds The step, in seconds.
     */
    public void update(double stepSeconds)
    {
        camera.update(match, stepSeconds);
        views.scenery().update(match.getWind(), stepSeconds);
        views.water().update(match.getWater(), stepSeconds);
        views.carts().update(match, stepSeconds);
        views.marks().update(stepSeconds);
        extras.update(match, stepSeconds);
    }

    /**
     * Shows the whole map or what plays.
     *
     * @param whole {@code true} for the whole map.
     */
    public void setOverview(boolean whole)
    {
        camera.setOverview(whole);
    }

    /**
     * Tells that a turn starts.
     */
    public void turn()
    {
        camera.turn();
    }

    /**
     * Tells that a cart shot.
     *
     * @param cart The index of the cart.
     */
    public void fire(int cart)
    {
        views.carts().startRecoil(cart);
    }

    /**
     * Tells that a cart was hurt.
     *
     * @param cart The index of the cart.
     */
    public void hurt(int cart)
    {
        views.carts().startHurt(cart);
    }

    /**
     * Tells where something was hit, to look at it.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    public void hit(double x, double y)
    {
        camera.look(x, y);
    }

    /**
     * Shows an event of the step: its particles, its light and its shake.
     *
     * @param index The rank of the event in the ones of the match.
     */
    public void show(int index)
    {
        extras.reactions().show(match, index);
    }

    /**
     * Draws the match, on the layers from {@code 0} to {@link #LAYERS}, excluded, without the numbers of the damages.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    public void render(CommandBuffer commands, GameText text, double alpha)
    {
        lens.sample(camera.getCamera(), alpha);
        views.scenery().renderBackdrop(commands, lens);
        views.scenery().renderMill(commands, lens);
        lens.open(commands);
        views.flight().renderCrates(commands, lens, match, alpha);
        views.carts().render(commands, lens, match, alpha);
        views.ground().render(commands, lens);
        views.flight().renderShots(commands, lens, match, alpha);
        extras.particles().render(commands, lens, alpha);
        extras.glows().render(commands, lens, match, alpha);
        commands.resetViewport();
        views.water().render(commands, lens);
        views.marks().renderHealth(commands, lens, match, alpha);
        views.marks().renderPlayer(commands, text, lens, match, alpha);
        extras.preview().render(commands, lens);
        views.flight().renderMarks(commands, lens, match, alpha);
    }

    /**
     * Writes the numbers of the damages where they rise. A text is drawn over every layer: a scene that shows a panel
     * over the match does not call it.
     *
     * @param text The text drawer.
     */
    public void renderNumbers(GameText text)
    {
        extras.numbers().render(text, lens);
    }

    /**
     * Shows the start of the arc of the shot a person aims, or not, from the next update, and the power a finger holds.
     *
     * @param shown {@code true} for the dots.
     * @param pull The power held by a finger, from {@code 0} to {@code 1}, {@code 0} without.
     */
    public void setPreview(boolean shown, double pull)
    {
        extras.preview().set(shown, pull);
        views.marks().setPull(pull);
    }

    /**
     * Tells whether a place of the frame is on the small map.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return {@code true} on it or on its frame.
     */
    public static boolean isOnMinimap(double x, double y)
    {
        return Minimap.isOn(x, y);
    }

    /**
     * Draws the whole ridge in the top left corner of the frame.
     *
     * @param commands The render commands.
     * @param layer The layer.
     */
    public void renderMinimap(CommandBuffer commands, int layer)
    {
        extras.minimap().render(commands, lens, match, layer);
    }

    /**
     * Returns the horizontal place in the world of a pixel of the last frame.
     *
     * @param frameX The place in the frame, in pixels.
     * @return The place, in meters.
     */
    public double toWorldX(double frameX)
    {
        return lens.toWorldX(frameX);
    }

    /**
     * Returns the vertical place in the world of a pixel of the last frame.
     *
     * @param frameY The place in the frame, in pixels.
     * @return The place, in meters.
     */
    public double toWorldY(double frameY)
    {
        return lens.toWorldY(frameY);
    }

    /**
     * Returns the horizontal center of the last frame.
     *
     * @return The place in the world, in meters.
     */
    public double getCenterX()
    {
        return lens.getCenterX();
    }

    /**
     * Returns the vertical center of the last frame.
     *
     * @return The place in the world, in meters.
     */
    public double getCenterY()
    {
        return lens.getCenterY();
    }

    /**
     * Returns the width of the last frame.
     *
     * @return The width of what it showed of the world, in meters.
     */
    public double getWidth()
    {
        return lens.getWidth() / Lens.PIXELS;
    }

    /**
     * Returns the horizontal place in the last frame of a place of the world.
     *
     * @param worldX The place in the world, in meters.
     * @return The place, in pixels.
     */
    public double toFrameX(double worldX)
    {
        return lens.toFrameX(worldX);
    }

    /**
     * Returns the vertical place in the last frame of a place of the world.
     *
     * @param worldY The place in the world, in meters.
     * @return The place, in pixels.
     */
    public double toFrameY(double worldY)
    {
        return lens.toFrameY(worldY);
    }

    /**
     * Returns the carts, for the tests.
     *
     * @return The carts.
     */
    CartsView getCarts()
    {
        return views.carts();
    }

    /**
     * Returns what shows for a moment, for the tests.
     *
     * @return The particles, the lights and the numbers.
     */
    Extras getExtras()
    {
        return extras;
    }

    /**
     * Returns where the world is seen, for the tests.
     *
     * @return The lens of the last frame.
     */
    Lens getLens()
    {
        return lens;
    }

    /**
     * Releases the pictures, before the data of the rules, which close the chunks of the ground with the maps.
     */
    public void release()
    {
        extras.release();
        views.release();
    }
}
