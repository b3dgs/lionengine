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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.coast.Course;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Prop;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Traffic;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the drawing of a run of Copper Coast from the render commands of its frames: the road, the roadster and its
 * cells, the objects and the vehicles from the farthest to the nearest, the crests and the lights of the night
 * (REQ-DOC-001, ADR-0455).
 */
final class RoadViewTest
{
    /** Pixels of a vehicle image for a meter of the world. */
    private static final double TRAFFIC_PIXELS = 48.0;

    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    RoadViewTest()
    {
        super();
    }

    /**
     * Starts the game.
     */
    @BeforeEach
    void start()
    {
        rig = new CoastRig(true);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Creates a run on its start line, its count over.
     *
     * @return The run.
     */
    private static Race race()
    {
        final Race race = new Race();
        race.startCruise();
        return race;
    }

    /**
     * Draws a frame of a run alone.
     *
     * @param race The run.
     * @param roadster {@code true} to draw the roadster.
     * @return The view.
     */
    private RoadView render(Race race, boolean roadster)
    {
        final Game game = rig.getGame();
        final RoadView view = new RoadView(game.getAssets(), game.getCommands(), race, Traffic.CAPACITY);
        game.getCommands().clear();
        view.render(1.0, roadster);
        return view;
    }

    /**
     * Returns the cell of the roadster drawn.
     *
     * @return The cell.
     */
    private int getCell()
    {
        final RenderCommand car = rig.getDrawn(RoadView.CAR_LAYER).getFirst();
        final SpriteSheet sheet = rig.getGame().getAssets().getRoadster();
        int cell = 0;
        while (sheet.getCellX(cell) != car.getSourceX() || sheet.getCellY(cell) != car.getSourceY())
        {
            cell++;
        }
        return cell;
    }

    /**
     * Returns the distance of an object drawn from the camera.
     *
     * @param command The command of the object.
     * @return The distance, in meters.
     */
    private double getDepth(RenderCommand command)
    {
        final boolean vehicle = command.getTexture() == rig.getGame().getAssets().getTraffic().getImage().getTexture();
        return Projector.FOCAL / (command.getScaleX() * (vehicle ? TRAFFIC_PIXELS : Prop.PIXELS_PER_METER));
    }

    /**
     * Returns the glows drawn: the images added to the picture on the layers of the objects.
     *
     * @return The commands.
     */
    private List<RenderCommand> getGlows()
    {
        return rig.getDrawn().stream().filter(command -> command.getBlend() == BlendMode.ADDITIVE).toList();
    }

    /**
     * The road is one command, the whole texture through the line table of the view, clamped and as wide as the frame.
     */
    @Test
    void testRoad()
    {
        final RoadView view = render(race(), true);

        final List<RenderCommand> lines = rig.getDrawn()
                                             .stream()
                                             .filter(command -> command.getLineTable() != null)
                                             .toList();
        assertEquals(1, lines.size());
        final RenderCommand road = lines.getFirst();
        final Image image = rig.getGame().getAssets().getRoad();
        assertEquals(image.getTexture(), road.getTexture());
        assertEquals(RoadView.ROAD_LAYER, road.getLayer());
        assertEquals(view.getProjector().getTable(), road.getLineTable());
        assertEquals(Game.WIDTH, road.getLineWidth());
        assertEquals(WrapMode.CLAMP, road.getLineWrap());
        assertEquals(image.getHeight(), road.getSourceHeight());
    }

    /**
     * The roadster is drawn at its own size in the middle of the frame, its wheels on its row of the road, and only
     * when asked for.
     */
    @Test
    void testRoadster()
    {
        final Race race = race();
        final RoadView view = render(race, true);

        final List<RenderCommand> cars = rig.getDrawn(RoadView.CAR_LAYER);
        assertEquals(1, cars.size());
        final RenderCommand car = cars.getFirst();
        assertEquals(rig.getGame().getAssets().getRoadster().getImage().getTexture(), car.getTexture());
        assertEquals(Game.WIDTH / 2.0F, car.getX());
        assertEquals(1.0F, car.getScaleX());
        assertEquals(view.getCarRow(), car.getY(), 6.0);
        assertEquals(0, getCell());

        render(race, false);
        assertTrue(rig.getDrawn(RoadView.CAR_LAYER).isEmpty());
    }

    /**
     * The roadster turns with its steering, more when steered harder, differently on each side, and shows its brake
     * lights on five other cells.
     */
    @Test
    void testCells()
    {
        final Race race = race();
        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 20.0);
        render(race, true);
        assertEquals(0, getCell());

        final int[] cells = new int[4];
        final double[] steers = { -0.4, -1.0, 0.4, 1.0 };
        for (int i = 0; i < steers.length; i++)
        {
            final double steer = steers[i];
            Drives.hold(race, steer, true, run -> Math.abs(run.getSteer() - steer) < 0.05);
            render(race, true);
            cells[i] = getCell();
        }
        assertEquals(List.of(1, 2, 3, 4), IntStream.of(cells).boxed().toList());

        race.update(1.0, false, true, false, Drives.STEP);
        assertTrue(race.isBraking());
        render(race, true);
        assertEquals(cells[3] + 5, getCell());
    }

    /**
     * The roadster shakes while it drives: its body moves by a pixel on the road, more on the verge.
     */
    @Test
    void testBounce()
    {
        final Race race = race();
        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 20.0);
        assertEquals(1, countRows(race, 0.0));

        Drives.hold(race, 1.0, true, run -> run.isOffRoad() && run.getSpeed() > 15.0);
        assertTrue(countRows(race, 0.0) > 1);
    }

    /**
     * The body of the roadster leans out of the bends on its wheels: turned to the right, its left side goes down, its
     * right side up and its top to the left, while the wheels stay on the road.
     */
    @Test
    void testLean()
    {
        final Race race = race();
        Drives.hold(race, 1.0, true, run -> run.getSteer() > 0.9);
        render(race, true);
        final RenderCommand car = rig.getDrawn(RoadView.CAR_LAYER).getFirst();

        assertTrue(car.getMesh().getY(0) > car.getMesh().getY(1) + 4.0F);
        assertTrue(car.getMesh().getX(0) < -3.0F);
        assertEquals((float) car.getSourceHeight(), car.getMesh().getY(4));
        assertEquals((float) car.getSourceHeight(), car.getMesh().getY(5));
        assertEquals(0.0F, car.getMesh().getX(4));
    }

    /**
     * Measures how far the roadster bounces over some steps, on the flat start of the road.
     *
     * @param race The run.
     * @param steer The steering.
     * @return The largest difference of its rows, in pixels.
     */
    private int countRows(Race race, double steer)
    {
        float lowest = 0.0F;
        float highest = Game.HEIGHT;
        for (int i = 0; i < 20; i++)
        {
            race.update(steer, true, false, false, Drives.STEP);
            render(race, true);
            final RenderCommand car = rig.getDrawn(RoadView.CAR_LAYER).getFirst();
            final float row = car.getY() + (car.getMesh().getY(0) + car.getMesh().getY(1)) / 2.0F;
            lowest = Math.max(lowest, row);
            highest = Math.min(highest, row);
        }
        return Math.round(lowest - highest);
    }

    /**
     * What is farther than the roadster is drawn before it from the farthest to the nearest, faint at the far end; what
     * is nearer is drawn over it. The vehicles and the objects of the road are both seen.
     */
    @Test
    void testOrder()
    {
        final Race race = race();
        final int traffic = rig.getGame().getAssets().getTraffic().getImage().getTexture();
        boolean vehicles = false;
        boolean faint = false;
        boolean near = false;
        for (int i = 0; i < 40; i++)
        {
            final double next = race.getZ() + 25.0;
            Drives.pilot(race, run -> run.getZ() > next);
            render(race, true);
            final List<RenderCommand> far = rig.getDrawn(RoadView.FAR_LAYER);
            assertFalse(far.isEmpty());
            double depth = Projector.DRAW * Tuning.SEGMENT;
            for (final RenderCommand command : far)
            {
                final double other = getDepth(command);
                assertTrue(other <= depth + Tuning.SEGMENT, "Farther than the one before: " + other);
                assertTrue(other >= Projector.CAR_DISTANCE - 0.01);
                depth = other;
                vehicles |= command.getTexture() == traffic;
                faint |= command.getAlpha() < 1.0F;
            }
            final List<RenderCommand> over = rig.getDrawn(RoadView.NEAR_LAYER);
            near |= !over.isEmpty();
            assertTrue(over.stream().allMatch(command -> getDepth(command) < Projector.CAR_DISTANCE + 0.01));
        }
        assertTrue(vehicles);
        assertTrue(faint);
        assertTrue(near);
    }

    /**
     * An object behind a crest is cut: fewer rows of its image are drawn, its top where it stands.
     */
    @Test
    void testCrest()
    {
        final Race race = race();
        Drives.pilot(race, run -> run.getStage() == 1);
        final Assets assets = rig.getGame().getAssets();
        final List<Image> images = IntStream.range(0, Prop.values().length)
                                            .mapToObj(i -> assets.getProp(Prop.values()[i]))
                                            .toList();
        boolean cut = false;
        while (!cut && race.getStage() == 1)
        {
            final double next = race.getZ() + 10.0;
            Drives.pilot(race, run -> run.getZ() > next);
            render(race, true);
            cut = rig.getDrawn(RoadView.FAR_LAYER)
                     .stream()
                     .anyMatch(command -> images.stream()
                                                .anyMatch(image -> image.getTexture() == command.getTexture()
                                                                   && command.getSourceHeight() < image.getHeight()));
        }
        assertTrue(cut);
    }

    /**
     * Only the night stretch has lights: the beam of the headlights before the roadster, the lamps and the tail lights,
     * two by vehicle, added to the picture.
     */
    @Test
    void testNight()
    {
        final Race race = race();
        render(race, true);
        assertTrue(getGlows().isEmpty());

        Drives.pilot(race, run -> run.getStage() == Course.STAGES - 1);
        final Assets assets = rig.getGame().getAssets();
        final Image glow = assets.getGlow();
        final int traffic = assets.getTraffic().getImage().getTexture();
        long lights = 0L;
        long vehicles = 0L;
        long lamps = 0L;
        for (int i = 0; i < 20; i++)
        {
            final double next = race.getZ() + 20.0;
            Drives.pilot(race, run -> run.getZ() > next);
            render(race, true);
            assertEquals(1L, getGlows().stream()
                                       .filter(command -> command.getTexture() == assets.getBeam().getTexture())
                                       .count());
            lights += getGlows().stream().filter(command -> command.getTexture() == glow.getTexture()).count();
            vehicles += rig.getDrawn().stream().filter(command -> command.getTexture() == traffic).count();
            lamps += rig.getDrawn()
                        .stream()
                        .filter(command -> command.getTexture() == assets.getProp(Prop.LAMP_LEFT).getTexture()
                                           || command.getTexture() == assets.getProp(Prop.LAMP_RIGHT).getTexture())
                        .count();
        }
        assertTrue(vehicles > 0L);
        assertTrue(lamps > 0L);
        assertTrue(lights > vehicles, "Lights: " + lights + ", vehicles: " + vehicles);
    }

    /**
     * A frame between two steps places the camera between them.
     */
    @Test
    void testBetweenSteps()
    {
        final Race race = race();
        Drives.hold(race, 0.0, true, run -> run.getSpeed() > 30.0);
        final Game game = rig.getGame();
        final RoadView view = new RoadView(game.getAssets(), game.getCommands(), race, Traffic.CAPACITY);
        view.render(0.0, false);
        final double before = view.getProjector().getCameraZ();
        view.render(1.0, false);
        final double after = view.getProjector().getCameraZ();
        view.render(0.5, false);

        assertEquals(race.getPreviousZ(), before + Projector.CAR_DISTANCE, 1.0e-9);
        assertEquals(race.getZ(), after + Projector.CAR_DISTANCE, 1.0e-9);
        assertEquals((before + after) / 2.0, view.getProjector().getCameraZ(), 1.0e-9);
    }
}
