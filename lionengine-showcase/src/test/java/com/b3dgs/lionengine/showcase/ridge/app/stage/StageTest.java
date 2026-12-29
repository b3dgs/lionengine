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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the stage on scripted matches, by the commands it draws and by where its camera looks.
 */
final class StageTest
{
    /** Layer of the texts. */
    private static final int TEXT = 90;
    /** Seed of the matches. */
    private static final long SEED = 5L;

    /** The rules. */
    private final Fixtures fixtures = new Fixtures();
    /** The renderer. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The resources. */
    private final Resources resources = PackagedResources.create(RidgeData.class);
    /** The images. */
    private final ImageCache cache = new ImageCache(resources, renderer.getTextureStore());
    /** The sheets of the font. */
    private final SheetGroup sheets = new SheetGroup(cache);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(StageCamera.WIDTH, StageCamera.HEIGHT, 512);
    /** The font. */
    private final BitmapFont font = new FontLoader(resources).load(sheets,
                                                                   new ResourceKey("fonts/proportional.fnt"));
    /** The text drawer. */
    private final GameText text = new GameText(font, TEXT, commands);
    /** The stage. */
    private final Stage stage = new Stage(resources, cache, renderer.getTextureStore(), fixtures.getData());

    /**
     * Releases the pictures, then the data.
     */
    @AfterEach
    void close()
    {
        stage.release();
        sheets.release();
        fixtures.close();
    }

    /**
     * Starts a match shown by the stage, until its first cart aims.
     *
     * @param landscape The landscape.
     * @return The match.
     */
    private Match start(Landscape landscape)
    {
        final Match match = fixtures.start(SEED, landscape);
        stage.start(match);
        play(match, 180);
        assertEquals(Phase.AIM, match.getPhase());
        return match;
    }

    /**
     * Plays steps followed by the stage.
     *
     * @param match The match.
     * @param steps The number of steps.
     */
    private void play(Match match, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            fixtures.step(match);
            stage.update(Fixtures.STEP);
        }
    }

    /**
     * Draws a frame.
     *
     * @return The commands, in the order they are drawn.
     */
    private List<RenderCommand> frame()
    {
        commands.clear();
        stage.render(commands, text, 1.0);
        final List<RenderCommand> read = new ArrayList<>();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            final RenderCommand command = new RenderCommand();
            commands.read(rank, command);
            read.add(command);
        }
        return read;
    }

    /**
     * Returns the commands of a layer.
     *
     * @param layer The layer.
     * @return The commands.
     */
    private List<RenderCommand> frame(int layer)
    {
        return frame().stream().filter(command -> command.getLayer() == layer).toList();
    }

    /**
     * Every layer of a landscape is drawn: the backdrop, the mill, the chunks of the ground, the six carts, their
     * barrels and their flags in the colors of two crews, the water and its crests on the whole map.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testLayers(Landscape landscape)
    {
        final Match match = start(landscape);
        stage.setOverview(true);
        play(match, 240);
        for (int layer = 0; layer <= StageLayers.MILL; layer++)
        {
            assertTrue(!frame(layer).isEmpty(), "Layer " + layer);
        }
        assertEquals(2, frame(StageLayers.MILL).size());
        assertTrue(frame(StageLayers.GROUND).size() > 10);
        final List<RenderCommand> carts = frame(StageLayers.CARTS);
        assertEquals(3 * Tuning.CARTS, carts.size());
        assertEquals(4, carts.stream().map(RenderCommand::getTexture).distinct().count());
        assertTrue(!frame(StageLayers.WATER).isEmpty());
        assertTrue(frame(StageLayers.CRESTS).size() >= 20);
        assertEquals(2 * Tuning.CARTS + 2 + 4, frame(StageLayers.MARKS).size());
        assertTrue(frame().stream()
                          .mapToInt(RenderCommand::getLayer)
                          .allMatch(layer -> layer < Stage.LAYERS || layer == TEXT));
    }

    /**
     * The camera frames the cart that plays, then the shot while it flies, then what it hit, where a crater changes the
     * ground drawn; the overview shows the whole map.
     */
    @Test
    void testCamera()
    {
        final Match match = start(Landscape.FIELDS);
        final Cart cart = match.getCart(match.getPlayer());
        assertInside(cart.getX(1.0), cart.getY(1.0));
        assertTrue(frame(StageLayers.SHOTS).isEmpty());

        fixtures.shoot(match, Crop.PUMPKIN, cart.isFacingLeft() ? 120.0 : 60.0, 0.7);
        stage.fire(match.getPlayer());
        play(match, 1);
        assertEquals(CartsView.RECOIL, stage.getCarts().getFrame(match, match.getPlayer()));
        play(match, 20);
        assertEquals(1, frame(StageLayers.SHOTS).size());
        assertInside(match.getFlying(0).getX(1.0), match.getFlying(0).getY(1.0));

        int hit = -1;
        while (hit < 0)
        {
            play(match, 1);
            hit = Fixtures.find(match, EventKind.BLAST);
        }
        final double x = match.getEvents().getX(hit);
        final double y = match.getEvents().getY(hit);
        stage.hit(x, y);
        play(match, 30);
        assertInside(x, y);

        stage.setOverview(true);
        play(match, 300);
        frame();
        assertEquals(0.0, stage.toWorldX(0.0), 0.1);
        assertEquals(Tuning.WIDTH, stage.toWorldX(StageCamera.WIDTH), 0.1);
        assertEquals(Tuning.HEIGHT, stage.toWorldY(0.0), 0.1);
        assertEquals(0.5, stage.getLens().getZoom(), 0.01);
    }

    /**
     * Checks that a place of the world is in the frame.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    private void assertInside(double x, double y)
    {
        frame();
        final double frameX = stage.toFrameX(x);
        final double frameY = stage.toFrameY(y);
        assertTrue(frameX > 0.0 && frameX < StageCamera.WIDTH, "Column " + frameX);
        assertTrue(frameY > 0.0 && frameY < StageCamera.HEIGHT, "Line " + frameY);
        assertEquals(x, stage.toWorldX(frameX), 1.0E-9);
        assertEquals(y, stage.toWorldY(frameY), 1.0E-9);
    }

    /**
     * A tile dug out of the ground draws its chunk again in the next frame, and nothing is drawn again without a
     * change.
     */
    @Test
    void testDig()
    {
        final Match match = start(Landscape.FIELDS);
        final List<Integer> before = getGround();
        assertEquals(before, getGround());
        final Cart cart = match.getCart(match.getPlayer());
        final int column = (int) (cart.getX(1.0) / Tuning.TILE);
        final int row = (int) (match.getFloor(cart.getX(1.0), cart.getY(1.0)) / Tuning.TILE) - 1;
        assertTrue(!match.getMap().isEmpty(column, row));
        match.getMap().clear(column, row);
        final List<Integer> after = getGround();
        assertNotEquals(before, after);
        assertEquals(after, getGround());
    }

    /**
     * Returns the textures the ground of the next frame is drawn from.
     *
     * @return The textures, in the order they are drawn.
     */
    private List<Integer> getGround()
    {
        return frame(StageLayers.GROUND).stream().map(RenderCommand::getTexture).toList();
    }
}
