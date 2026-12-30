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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Load;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.Samples;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.traits.Transformable;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Headless tests of the panel of a match (real-time-strategy.md, "Display"; ADR-0285), through the whole game: the
 * commands of each selection with their empty cells and disabled looks, a key and a click giving the same order, a
 * tooltip, the icons of a queue cancelling, the selection area, the resources bar, the texts of every language, and the
 * pointer over the panel or the top bar never reaching the world.
 */
final class PanelTest
{
    /** Steps of the tooltip delay after the step the pointer entered, and one more. */
    private static final int TOOLTIP_STEPS = 32;
    /** Width of the names of the selection area, in pixels. */
    private static final int NAME_WIDTH = 118;

    /** The game. */
    private Harness harness;
    /** The match shown. */
    private PlayScene scene;
    /** The match. */
    private Match match;

    /**
     * Starts a match on Mire Crossing with the goblins.
     */
    @BeforeEach
    void start()
    {
        harness = new Harness(false);
        harness.getGame().getSettings().changeFog(1);
        scene = harness.startMatch();
        match = scene.getMatch();
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        harness.close();
    }

    /**
     * Returns the middle of a cell of the grid of the commands.
     *
     * @param rank The rank of the cell, row by row.
     * @return The point, {@code x, y} in pixels of the frame.
     */
    private static double[] button(int rank)
    {
        final int pitch = Deck.SIZE + Deck.SPACING;
        return new double[]
        {
            Deck.LEFT + rank % Deck.COLUMNS * pitch + Deck.SIZE / 2.0,
            Deck.TOP + rank / Deck.COLUMNS * pitch + Deck.SIZE / 2.0
        };
    }

    /**
     * Returns the middle of a widget.
     *
     * @param widget The widget.
     * @return The point, {@code x, y} in pixels of the frame.
     */
    private static double[] middle(Widget widget)
    {
        return new double[]
        {
            widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0
        };
    }

    /**
     * Clicks with the left button.
     *
     * @param at The point, in pixels of the frame.
     */
    private void click(double[] at)
    {
        harness.click(PointerButton.LEFT, at[0], at[1]);
    }

    /**
     * Returns the place of the frame where a unit or a building is drawn.
     *
     * @param id The unit, or the building on its roof.
     * @return The place, in pixels of the frame.
     */
    private double[] place(long id)
    {
        final Lens lens = scene.getView().getLens();
        final Board board = match.getBoard();
        final double x;
        final double y;
        if (board.isUnit(id))
        {
            final Transformable position = board.getPosition(id);
            x = position.getX();
            y = position.getY() + Picking.BODY;
        }
        else
        {
            final Building building = board.getBuilding(id);
            x = building.getCellX() + building.getKind().getSize() / 2.0;
            y = building.getCellY() + building.getKind().getSize() / 2.0;
        }
        return new double[]
        {
            Lens.X + lens.toViewX(x) + 0.5, Lens.Y + lens.toViewY(y) + 0.5
        };
    }

    /**
     * Returns the units of the player.
     *
     * @return The units, in the order of the board.
     */
    private long[] units()
    {
        final Query units = match.getBoard().getUnits();
        final long[] found = new long[units.getCount()];
        int count = 0;
        for (int i = 0; i < units.getCount(); i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == Match.PLAYER)
            {
                found[count] = units.getId(i);
                count++;
            }
        }
        return Arrays.copyOf(found, count);
    }

    /**
     * Returns the town hall of the player.
     *
     * @return The town hall.
     */
    private long hall()
    {
        return match.getBoard().getBuildings().getId(0);
    }

    /**
     * Adds complete barracks of the player near its town hall, then lets them join the match.
     *
     * @return The barracks.
     */
    private long barracks()
    {
        final Building hall = match.getBoard().getBuilding(hall());
        long id = Board.NONE;
        for (int y = hall.getCellY() + 4; y < hall.getCellY() + 12 && id == Board.NONE; y++)
        {
            for (int x = hall.getCellX(); x < hall.getCellX() + 8 && id == Board.NONE; x++)
            {
                if (match.canBuild(Kind.WAR_CAMP, 1, x, y))
                {
                    id = MatchProbe.addBuilding(match, Kind.WAR_CAMP, Match.PLAYER, x, y);
                }
            }
        }
        harness.frames(2);
        return id;
    }

    /**
     * Returns the commands shown, by their ids, the empty cells as {@code null}.
     *
     * @return The ids, in the order of the grid.
     */
    private String[] shown()
    {
        final Page page = scene.getPanel().getDeck().getShown();
        final List<Widget> widgets = page.getWidgets();
        final String[] ids = new String[widgets.size()];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = widgets.get(i).isVisible() ? widgets.get(i).getId() : null;
        }
        return ids;
    }

    /**
     * Returns a command of the page shown.
     *
     * @param id The id of the command.
     * @return The command.
     */
    private ImageButton command(String id)
    {
        final ImageButton button = scene.getPanel().getDeck().getButton(id);
        assertNotNull(button, id);
        return button;
    }

    /**
     * The commands follow the selection: none, the workers with their build page, the soldiers, the town hall, the
     * barracks and a site, each command in its cell and the commands not shown leaving theirs empty; another side's
     * town hall shows none.
     */
    @Test
    void testCommandsOfEachSelection()
    {
        assertNull(scene.getPanel().getDeck().getShown());
        final long[] own = units();
        click(place(own[0]));
        assertEquals(1, scene.getSelection().size());
        assertArrayEquals(new String[]
        {
            Deck.MOVE, Deck.STOP, Deck.ATTACK, Deck.GATHER, Deck.RETURN, Deck.BUILD, null, null, null
        }, shown());
        harness.tap(Key.B);
        assertTrue(scene.getPanel().getDeck().isBuildPage());
        assertArrayEquals(new String[]
        {
            Deck.HALL, Deck.FARM, Deck.BARRACKS, null, null, null, null, null, Deck.BACK
        }, shown());
        assertEquals("H", command(Deck.HALL).getHint());
        assertEquals("ESC", command(Deck.BACK).getHint());
        click(button(8));
        assertFalse(scene.getPanel().getDeck().isBuildPage());

        final long raider = MatchProbe.addUnit(match, Kind.GOBLIN_RAIDER, Match.PLAYER, 20.5, 20.5);
        harness.frames(1);
        scene.getSelection().only(match, raider);
        harness.frames(1);
        assertArrayEquals(new String[]
        {
            Deck.SOLDIER + Deck.MOVE, Deck.SOLDIER + Deck.STOP, Deck.SOLDIER + Deck.ATTACK, Deck.ATTACK_MOVE, null,
            null, null, null, null
        }, shown());

        click(place(hall()));
        assertEquals(Deck.WORKER, shown()[0]);
        assertEquals("W", command(Deck.WORKER).getHint());
        final long camp = barracks();
        scene.getSelection().clear();
        click(place(camp));
        assertEquals(camp, scene.getSelection().get(0));
        assertEquals(Deck.MELEE, shown()[0]);
        assertEquals(Deck.DISTANT, shown()[1]);

        scene.getSelection().clear();
        harness.frames(1);
        assertNull(scene.getPanel().getDeck().getShown());
    }

    /**
     * A site shows its cancel, bound to {@code ESC}: the key cancels it, 75 % of its cost given back; the build page
     * and the placing of a farm by their keys, the footprint by a click.
     */
    @Test
    void testSite()
    {
        click(place(units()[0]));
        harness.tap(Key.B);
        harness.tap(Key.F);
        assertEquals(Kind.MUSHROOM_FARM, scene.getCommands().getPlacing());
        assertFalse(scene.getPanel().getDeck().isBuildPage());
        final Building hall = match.getBoard().getBuilding(hall());
        int site = -1;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE && site < 0; cell++)
        {
            final int x = cell % Level.SIZE;
            final int y = cell / Level.SIZE;
            final boolean near = Math.abs(x - hall.getCellX()) < 6 && y > hall.getCellY() + 3;
            if (near && y < hall.getCellY() + 8 && match.canBuild(Kind.MUSHROOM_FARM, 1, x, y))
            {
                site = cell;
            }
        }
        final Lens lens = scene.getView().getLens();
        final double x = Lens.X + lens.toViewX(site % Level.SIZE + 1.0) + 0.5;
        final double y = Lens.Y + lens.toViewY(site / Level.SIZE + 1.0) + 0.5;
        harness.click(PointerButton.LEFT, x, y);
        harness.frames(2);
        final Side side = match.getSide(Match.PLAYER);
        assertEquals(Fixtures.START_GOLD - Kind.MUSHROOM_FARM.getGold(), side.getGold());
        final Query buildings = match.getBoard().getBuildings();
        long farm = Board.NONE;
        for (int i = 0; i < buildings.getCount(); i++)
        {
            if (match.getBoard().getBuilding(buildings.getId(i)).getKind() == Kind.MUSHROOM_FARM)
            {
                farm = buildings.getId(i);
            }
        }
        assertNotEquals(Board.NONE, farm, scene.getHud().getMessage());
        final Building building = match.getBoard().getBuilding(farm);
        for (int i = 0; i < Harness.SECOND * 10 && building.getStage() != Building.SITE; i++)
        {
            harness.frames(1);
        }
        assertEquals(Building.SITE, building.getStage());
        scene.getSelection().clear();
        click(place(farm));
        assertEquals(farm, scene.getSelection().get(0));
        assertEquals(Deck.CANCEL, shown()[Deck.COLUMNS * Deck.COLUMNS - 1]);
        assertEquals("ESC", command(Deck.CANCEL).getHint());
        assertTrue(scene.getPanel().getCard().getProgress().toString().startsWith("BUILDING "));
        harness.tap(Key.ESCAPE);
        harness.frames(2);
        assertEquals(Fixtures.START_GOLD - Kind.MUSHROOM_FARM.getGold() + Kind.MUSHROOM_FARM.getGold() * 3 / 4,
                     side.getGold());
        assertFalse(scene.isPaused());
    }

    /**
     * The texture of the HUD is drawn over the frame, the size of the frame, at its origin.
     */
    @Test
    void testHudTexture()
    {
        harness.frames(1);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        assertTrue(frame.stream()
                        .anyMatch(entry -> entry.getLayer() == Paint.FRAME_LAYER
                                           && entry.getSourceWidth() == Game.WIDTH
                                           && entry.getSourceHeight() == Game.HEIGHT
                                           && entry.getX() == 0.0F
                                           && entry.getY() == 0.0F));
    }

    /**
     * The disabled looks: the return while no worker carries (its key doing nothing), a building or a unit the
     * side cannot pay, a full queue; a disabled command draws the disabled look and tints its icon, and its key does
     * nothing.
     */
    @Test
    void testDisabled()
    {
        click(place(hall()));
        for (int i = 0; i < Building.QUEUE; i++)
        {
            assertTrue(command(Deck.WORKER).isEnabled(), Integer.toString(i));
            harness.tap(Key.W);
        }
        harness.frames(1);
        assertEquals(Building.QUEUE, match.getBoard().getBuilding(hall()).getQueueSize());
        assertFalse(command(Deck.WORKER).isEnabled());
        harness.tap(Key.W);
        harness.frames(1);
        assertEquals(Building.QUEUE, match.getBoard().getBuilding(hall()).getQueueSize());

        scene.getSelection().clear();
        click(place(units()[0]));
        assertTrue(command(Deck.ATTACK).isEnabled());
        assertFalse(command(Deck.RETURN).isEnabled());
        assertTrue(command(Deck.GATHER).isEnabled());
        harness.frames(1);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        assertTrue(frame.stream()
                        .anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER
                                           && entry.getTint() == UiTheme.DEFAULT_DISABLED_ICON_TINT));
        harness.tap(Key.R);
        harness.frames(1);
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, units()[0]));
        harness.tap(Key.A);
        assertEquals(Commands.ATTACK, scene.getCommands().getMode());
        harness.tap(Key.ESCAPE);
        assertFalse(scene.getCommands().isTargeting());
        harness.tap(Key.B);
        assertTrue(command(Deck.FARM).isEnabled());
        assertTrue(command(Deck.BARRACKS).isEnabled());
        assertFalse(command(Deck.HALL).isEnabled());
        harness.tap(Key.H);
        assertNull(scene.getCommands().getPlacing());
        harness.tap(Key.ESCAPE);
        assertFalse(scene.getPanel().getDeck().isBuildPage());
        assertEquals(1, scene.getSelection().size());
    }

    /**
     * A key and a click give the same order: {@code W} and a click on the worker each queue one worker; {@code S}
     * and a click on the stop each stop a worker walking.
     */
    @Test
    void testKeyAndClick()
    {
        click(place(hall()));
        final Building hall = match.getBoard().getBuilding(hall());
        harness.tap(Key.W);
        harness.frames(1);
        assertEquals(1, hall.getQueueSize());
        final int gold = match.getSide(Match.PLAYER).getGold();
        click(button(0));
        harness.frames(1);
        assertEquals(2, hall.getQueueSize());
        assertEquals(gold - Kind.GOBLIN_DIGGER.getGold(), match.getSide(Match.PLAYER).getGold());

        final long worker = units()[0];
        scene.getSelection().clear();
        click(place(worker));
        final double[] at = place(worker);
        harness.click(PointerButton.RIGHT, at[0] + Lens.SCALE * 4.0, at[1] - Lens.SCALE * 2.0);
        harness.frames(Harness.SECOND / 2);
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, worker));
        harness.tap(Key.S);
        harness.frames(2);
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, worker));
        harness.click(PointerButton.RIGHT, at[0] - Lens.SCALE * 4.0, at[1] - Lens.SCALE * 2.0);
        harness.frames(Harness.SECOND / 2);
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, worker));
        click(button(1));
        harness.frames(2);
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, worker));

        click(button(0));
        assertEquals(Commands.MOVE, scene.getCommands().getMode());
        harness.tap(Key.ESCAPE);
        harness.tap(Key.M);
        assertEquals(Commands.MOVE, scene.getCommands().getMode());
    }

    /**
     * A tooltip shows after the pointer rested over a command, on the layers of the tooltip of the deck, with the
     * name, cost, time and food of a unit.
     */
    @Test
    void testTooltip()
    {
        click(place(hall()));
        final double[] at = button(0);
        harness.point(at[0], at[1]);
        harness.frames(TOOLTIP_STEPS);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        assertTrue(frame.stream().anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 2));
        assertTrue(frame.stream().anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 3));
        assertEquals("GOBLIN DIGGER\nGOLD 40  WOOD 0  TIME 6 S  FOOD 1\nGATHERS AND BUILDS",
                     command(Deck.WORKER).getTooltip().toString());
        assertEquals("MOVE\nGO TO A PLACE", tipOf(Deck.MOVE));
        harness.point(Lens.X + Lens.WIDTH / 2.0, Lens.Y + Lens.HEIGHT / 2.0);
        final List<RecordedCommand> after = harness.getRenderer().getLastFrame();
        assertFalse(after.stream().anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 2));
    }

    /**
     * Returns the tooltip of a command of the page of the workers.
     *
     * @param id The id of the command.
     * @return The tooltip.
     */
    private String tipOf(String id)
    {
        scene.getSelection().clear();
        click(place(units()[0]));
        return command(id).getTooltip().toString();
    }

    /**
     * The icons of a queue: one a unit queued, a click on one cancelling it with its whole cost given back.
     */
    @Test
    void testQueue()
    {
        click(place(hall()));
        harness.tap(Key.W);
        harness.tap(Key.W);
        harness.tap(Key.W);
        harness.frames(1);
        final Card card = scene.getPanel().getCard();
        assertEquals(3, card.getQueueShown());
        assertTrue(card.getProgress().toString().startsWith("TRAINING "));
        assertEquals("GOBLIN DIGGER\nCLICK TO CANCEL: ALL ITS COST BACK", card.getQueue(1).getTooltip().toString());
        final int gold = match.getSide(Match.PLAYER).getGold();
        click(middle(card.getQueue(1)));
        harness.frames(1);
        assertEquals(2, match.getBoard().getBuilding(hall()).getQueueSize());
        assertEquals(gold + Kind.GOBLIN_DIGGER.getGold(), match.getSide(Match.PLAYER).getGold());
        assertEquals(2, card.getQueueShown());
    }

    /**
     * The selection area: a unit alone with its name and health, a worker's load, a mine with its gold, several units
     * as icons with {@code +n} beyond twelve, a click on an icon selecting that unit alone.
     */
    @Test
    void testSelectionArea()
    {
        final Card card = scene.getPanel().getCard();
        assertEquals("", card.getName().toString());
        final long worker = units()[0];
        click(place(worker));
        assertEquals("GOBLIN DIGGER", card.getName().toString());
        assertEquals("30 / 30", card.getHealth().toString());
        assertEquals("", card.getDetail().toString());
        Samples.carry(match.getBoard().getUnit(worker), Load.WOOD, 7);
        harness.frames(1);
        assertEquals("CARRIES 7 WOOD", card.getDetail().toString());

        scene.getSelection().clear();
        final int[] spot = Fixtures.firstMine(match.getLevel());
        final Lens lens = scene.getView().getLens();
        harness.click(PointerButton.LEFT,
                      Lens.X + lens.toViewX(spot[0] + 1.5) + 0.5,
                      Lens.Y + lens.toViewY(spot[1] + 1.5) + 0.5);
        assertEquals("GOLD MINE", card.getName().toString());
        assertEquals("GOLD LEFT: 4000", card.getDetail().toString());
        assertEquals("", card.getHealth().toString());
        assertNull(scene.getPanel().getDeck().getShown());

        scene.getSelection().clear();
        final Transformable first = match.getBoard().getPosition(worker);
        for (int i = 0; i < Card.GRID + 2; i++)
        {
            final double x = first.getX() + i % 4 * 0.1;
            final double y = first.getY() + i / 4 * 0.1;
            MatchProbe.addUnit(match, Kind.GOBLIN_RAIDER, Match.PLAYER, x, y);
        }
        harness.frames(1);
        final double[] at = place(worker);
        harness.point(at[0] - Lens.SCALE * 2.0, at[1] - Lens.SCALE * 2.0);
        harness.getGame().getInput().press(PointerButton.LEFT);
        harness.frames(1);
        harness.point(at[0] + Lens.SCALE * 2.0, at[1] + Lens.SCALE * 2.0);
        harness.getGame().getInput().release(PointerButton.LEFT);
        harness.frames(2);
        final int count = scene.getSelection().size();
        assertTrue(count > Card.GRID, Integer.toString(count));
        assertEquals(Card.GRID, card.getUnitsShown());
        assertEquals("+" + (count - Card.GRID), card.getMore().toString());
        final long third = scene.getSelection().get(2);
        click(middle(card.getIcon(2)));
        assertEquals(1, scene.getSelection().size());
        assertEquals(third, scene.getSelection().get(0));
    }

    /**
     * The resources bar on the panel's screen: the gold, the wood, the food used over provided and the time; in a
     * demo, the group of the other side too.
     */
    @Test
    void testResourcesBar()
    {
        harness.frames(Harness.SECOND);
        final Tally tally = scene.getPanel().getTally();
        assertEquals("500", tally.getText(0, Tally.GOLD).toString());
        assertEquals("300", tally.getText(0, Tally.WOOD).toString());
        assertEquals("4 / 5", tally.getText(0, Tally.FOOD).toString());
        assertEquals("0:01", tally.getTime().toString());
        assertTrue(tally.isShown(0));
        assertFalse(tally.isShown(1));
        scene.getPanel().setDemo(true);
        MatchProbe.addGold(match, Match.COMPUTER, 25);
        harness.frames(1);
        assertTrue(tally.isShown(1));
        assertEquals(String.valueOf(match.getSide(Match.COMPUTER).getGold()), tally.getText(1, Tally.GOLD).toString());
        scene.getPanel().setDemo(false);
        harness.frames(1);
        assertFalse(tally.isShown(1));
    }

    /**
     * Every text of the panel exists in every language: the pages of both factions are made, each tooltip has its
     * lines, each name fits the selection area.
     */
    @Test
    void testTexts()
    {
        final GameStrings strings = harness.getGame().getStrings();
        final Game game = harness.getGame();
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final Faction faction : Faction.values())
            {
                scene.getPanel().open(faction);
                harness.frames(1);
            }
            for (final Kind kind : Kind.values())
            {
                assertTrue(game.getText().width(strings.get(kind.getKey()), 1) <= NAME_WIDTH, kind::name);
            }
            assertTrue(game.getText().width(strings.get("building.gold_mine"), 1) <= NAME_WIDTH);
            click(place(hall()));
            assertEquals(3, command(Deck.WORKER).getTooltip().toString().split("\n").length, language::name);
            scene.getSelection().clear();
            harness.frames(1);
        }
        strings.setLanguage(Language.ENGLISH);
    }

    /**
     * The pointer over the panel or the top bar never reaches the world: a right click there gives no order, a left
     * click there keeps the selection, a press on a command released over the world draws no box.
     */
    @Test
    void testPointerOverPanel()
    {
        final long worker = units()[0];
        click(place(worker));
        harness.click(PointerButton.RIGHT, Card.LEFT + 60.0, Card.TOP + 90.0);
        harness.click(PointerButton.RIGHT, Lens.X + 200.0, 4.0);
        harness.frames(2);
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, worker));
        harness.click(PointerButton.LEFT, Card.LEFT + 60.0, Card.TOP + 90.0);
        harness.click(PointerButton.LEFT, Lens.X + 200.0, 4.0);
        assertEquals(1, scene.getSelection().size());
        final double[] at = button(8);
        harness.point(at[0], at[1]);
        harness.getGame().getInput().press(PointerButton.LEFT);
        harness.frames(1);
        harness.point(Lens.X + 100.0, Lens.Y + 100.0);
        assertFalse(scene.getSelection().isDragging());
        harness.getGame().getInput().release(PointerButton.LEFT);
        harness.frames(1);
        assertEquals(1, scene.getSelection().size());
        assertEquals(worker, scene.getSelection().get(0));
    }
}
