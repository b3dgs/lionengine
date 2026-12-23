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

import java.util.List;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Chore;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Load;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The commands of the panel (real-time-strategy.md, "Display"; ADR-0285): pages of 3 by 3 image buttons of
 * {@value #SIZE} pixels with {@value #SPACING} pixels between them, placed by the grid of their page from
 * {@code (}{@value #LEFT}{@code , } {@value #TOP}{@code )}, each with its icon, its key hint and its shortcut code (the
 * character code of its key, or {@value #ESCAPE} for {@code ESC}), its tooltip (its name, then its cost, time and food
 * for a unit or a building, then one line of what it does) and its disabled look; a command not shown leaves its cell
 * empty (a hidden label).
 *
 * <p>
 * The page follows the selection: own units with at least one worker, the move, stop, attack, gather, return and
 * build commands, the build command opening the build page (town hall, farm, barracks of the faction of the player,
 * and back); other own units, the move, stop, attack and attack-move commands; an own complete town hall, the worker;
 * own complete barracks, the close combat and the distant soldiers; an own site, its cancel; anything else, no page.
 * The attacks target a unit or a building of another side, or a point (ADR-0286); the return is disabled while no
 * worker carries; a building or a unit the
 * side cannot pay, or a full queue, is disabled. The screen keeps an empty page at the bottom of its stack, so that
 * the page of a selection replaces the one before.
 * </p>
 */
final class Deck
{
    /** Left of the grid, in pixels of the frame. */
    static final int LEFT = 10;
    /** Top of the grid, in pixels of the frame. */
    static final int TOP = 246;
    /** Side of a button, in pixels. */
    static final int SIZE = 32;
    /** Space between two buttons, in pixels. */
    static final int SPACING = 6;
    /** Columns and rows of the grid. */
    static final int COLUMNS = 3;
    /** Shortcut code of {@code ESC}. */
    static final int ESCAPE = 27;
    /** Id of the move. */
    static final String MOVE = "move";
    /** Id of the stop. */
    static final String STOP = "stop";
    /** Id of the attack. */
    static final String ATTACK = "attack";
    /** Id of the attack-move. */
    static final String ATTACK_MOVE = "attack_move";
    /** Id of the gather. */
    static final String GATHER = "gather";
    /** Id of the return. */
    static final String RETURN = "return";
    /** Id of the build page. */
    static final String BUILD = "build";
    /** Id of the town hall placed. */
    static final String HALL = "hall";
    /** Id of the farm placed. */
    static final String FARM = "farm";
    /** Id of the barracks placed. */
    static final String BARRACKS = "barracks";
    /** Id of the back of the build page. */
    static final String BACK = "back";
    /** Id of the worker trained. */
    static final String WORKER = "worker";
    /** Id of the close combat soldier trained. */
    static final String MELEE = "melee";
    /** Id of the distant soldier trained. */
    static final String DISTANT = "distant";
    /** Id of the cancel of a site. */
    static final String CANCEL = "cancel";
    /** Cells of a page. */
    private static final int CELLS = COLUMNS * COLUMNS;
    /** The prefix of the ids of the commands of the page of the soldiers: an id is unique in a screen. */
    static final String SOLDIER = "soldier.";
    /** Hint of {@code ESC}. */
    private static final String ESC = "ESC";
    /** The prefix of the keys of the names of the commands. */
    private static final String COMMAND = "command.";
    /** The prefix of the keys of the lines of the tooltips. */
    private static final String TIP = "tip.";
    /** A line break. */
    private static final char LINE = '\n';
    /** Space between the cost and the food in a tooltip. */
    private static final String SPACE = "  ";

    /** The screen of the commands. */
    private final UiScreen screen;
    /** The faction of the player. */
    private final Faction faction;
    /** The texts of the game. */
    private final GameStrings strings;
    /** The empty page at the bottom of the stack. */
    private final Page basePage;
    /** The page of the workers. */
    private final Page workersPage;
    /** The build page. */
    private final Page buildPage;
    /** The page of the soldiers. */
    private final Page soldiersPage;
    /** The page of a town hall. */
    private final Page hallPage;
    /** The page of the barracks. */
    private final Page barracksPage;
    /** The page of a site. */
    private final Page sitePage;
    /** The return, disabled while no worker carries. */
    private ImageButton carry;
    /** The buildings of the build page, by their order in it. */
    private final ImageButton[] buildings = new ImageButton[COLUMNS];
    /** The units of the pages of the town hall and the barracks: worker, close combat, distant. */
    private final ImageButton[] trainees = new ImageButton[COLUMNS];
    /** The page of the selection, above the empty page, {@code null} for none. */
    private Page root;
    /** The empty cells added. */
    private int empties;

    /**
     * Creates the pages of the commands of the player on a screen, and opens the empty one.
     *
     * @param screen The screen of the commands.
     * @param faction The faction of the player.
     * @param strings The texts of the game.
     */
    Deck(UiScreen screen, Faction faction, GameStrings strings)
    {
        this.screen = screen;
        this.faction = faction;
        this.strings = strings;
        basePage = new Page(screen);
        buildPage = createBuild();
        workersPage = createWorkers();
        soldiersPage = createSoldiers();
        hallPage = createHall();
        barracksPage = createBarracks();
        sitePage = new Page(screen);
        fill(sitePage, CELLS - 1);
        sitePage.add(button(CANCEL, ESCAPE, ESC, Looks.command(Looks.CANCEL), tip(CANCEL)));
        place(sitePage);
        screen.open(basePage);
    }

    /**
     * Creates the build page: the town hall, the farm and the barracks of the faction, then the back in the last cell.
     *
     * @return The page.
     */
    private Page createBuild()
    {
        final Page page = new Page(screen);
        buildings[0] = button(HALL, 'H', faction.getHall());
        buildings[1] = button(FARM, 'F', faction.getFarm());
        buildings[2] = button(BARRACKS, 'K', faction.getBarracks());
        for (final ImageButton building : buildings)
        {
            page.add(building);
        }
        fill(page, CELLS - buildings.length - 1);
        page.add(button(BACK, ESCAPE, ESC, Looks.command(Looks.BACK), tip(BACK)));
        place(page);
        return page;
    }

    /**
     * Creates the page of the workers, its build command opening the build page.
     *
     * @return The page.
     */
    private Page createWorkers()
    {
        final Page page = new Page(screen);
        page.add(command(MOVE, 'M', Looks.MOVE));
        page.add(command(STOP, 'S', Looks.STOP));
        page.add(command(ATTACK, 'A', Looks.ATTACK));
        page.add(command(GATHER, 'G', Looks.GATHER));
        carry = command(RETURN, 'R', Looks.RETURN);
        page.add(carry);
        final ImageButton opener = new ImageButton(BUILD, "", buildPage);
        setUp(opener, 'B', "B", Looks.command(Looks.BUILD), tip(BUILD));
        page.add(opener);
        fill(page, COLUMNS);
        place(page);
        return page;
    }

    /**
     * Creates the page of the soldiers.
     *
     * @return The page.
     */
    private Page createSoldiers()
    {
        final Page page = new Page(screen);
        page.add(button(SOLDIER + MOVE, 'M', "M", Looks.command(Looks.MOVE), tip(MOVE)));
        page.add(button(SOLDIER + STOP, 'S', "S", Looks.command(Looks.STOP), tip(STOP)));
        page.add(button(SOLDIER + ATTACK, 'A', "A", Looks.command(Looks.ATTACK), tip(ATTACK)));
        page.add(command(ATTACK_MOVE, 'D', Looks.ATTACK_MOVE));
        fill(page, CELLS - 2 * 2);
        place(page);
        return page;
    }

    /**
     * Creates the page of a town hall: the worker.
     *
     * @return The page.
     */
    private Page createHall()
    {
        final Page page = new Page(screen);
        trainees[0] = button(WORKER, 'W', faction.getWorker());
        page.add(trainees[0]);
        fill(page, CELLS - 1);
        place(page);
        return page;
    }

    /**
     * Creates the page of the barracks: the close combat soldier and the distant one.
     *
     * @return The page.
     */
    private Page createBarracks()
    {
        final Page page = new Page(screen);
        trainees[1] = button(MELEE, 'F', faction.getMelee());
        trainees[2] = button(DISTANT, 'R', faction.getDistant());
        page.add(trainees[1]);
        page.add(trainees[2]);
        fill(page, CELLS - 2);
        place(page);
        return page;
    }

    /**
     * Places a page in the grid of the commands.
     *
     * @param page The page.
     */
    private static void place(Page page)
    {
        page.grid(LEFT, TOP, COLUMNS, SIZE, SIZE, SPACING);
    }

    /**
     * Adds hidden labels to a page: the empty cells of the commands not shown, each with an id of its own.
     *
     * @param page The page.
     * @param count The count of empty cells.
     */
    private void fill(Page page, int count)
    {
        for (int i = 0; i < count; i++)
        {
            final Label empty = new Label("empty" + empties, "");
            empties++;
            empty.setVisible(false);
            page.add(empty);
        }
    }

    /**
     * Creates a command of the units.
     *
     * @param id The id of the command, the end of the keys of its texts.
     * @param key The key of the command.
     * @param icon The rank of its icon.
     * @return The button.
     */
    private ImageButton command(String id, char key, int icon)
    {
        return button(id, key, String.valueOf(key), Looks.command(icon), tip(id));
    }

    /**
     * Creates the button that trains a unit or places a building.
     *
     * @param id The id of the button.
     * @param key The key of the command.
     * @param kind The unit or the building.
     * @return The button.
     */
    private ImageButton button(String id, char key, Kind kind)
    {
        return button(id, key, String.valueOf(key), Looks.of(kind), tip(kind));
    }

    /**
     * Creates a button that opens no page.
     *
     * @param id The id of the button.
     * @param code The shortcut code.
     * @param hint The key hint.
     * @param icon The icon.
     * @param tooltip The tooltip.
     * @return The button.
     */
    private static ImageButton button(String id, int code, String hint, Icon icon, String tooltip)
    {
        final ImageButton button = new ImageButton(id, "");
        setUp(button, code, hint, icon, tooltip);
        return button;
    }

    /**
     * Gives a button its icon, key hint, shortcut code and tooltip.
     *
     * @param button The button.
     * @param code The shortcut code.
     * @param hint The key hint.
     * @param icon The icon.
     * @param tooltip The tooltip.
     */
    private static void setUp(ImageButton button, int code, String hint, Icon icon, String tooltip)
    {
        button.setIcon(icon);
        button.setHint(hint);
        button.setShortcut(code);
        button.setTooltip(tooltip);
    }

    /**
     * Returns the tooltip of a command: its name, then one line of what it does.
     *
     * @param id The id of the command.
     * @return The tooltip.
     */
    private String tip(String id)
    {
        return strings.get(COMMAND + id) + LINE + strings.get(TIP + id);
    }

    /**
     * Returns the tooltip of a unit or a building: its name, then its cost, time and food, then one line of what it
     * does.
     *
     * @param kind The kind.
     * @return The tooltip.
     */
    private String tip(Kind kind)
    {
        final StringBuilder text = new StringBuilder(strings.get(kind.getKey())).append(LINE);
        strings.append(text,
                       "tip.cost",
                       String.valueOf(kind.getGold()),
                       String.valueOf(kind.getWood()),
                       String.valueOf(Math.round(kind.getTime())));
        if (kind.isUnit())
        {
            strings.append(text.append(SPACE), "tip.food_use", "1");
        }
        else if (kind.getFood() > 0)
        {
            strings.append(text.append(SPACE), "tip.food_give", String.valueOf(kind.getFood()));
        }
        return text.append(LINE).append(strings.get(TIP + kind.getId())).toString();
    }

    /**
     * Shows the page of the selection, replacing the one before unless it is the same (its build page kept open), and
     * enables its commands.
     *
     * @param match The match.
     * @param selection The selection.
     */
    void show(Match match, Selection selection)
    {
        final Page chosen = choose(match, selection);
        if (chosen != root)
        {
            while (screen.getPage() != basePage)
            {
                screen.closePage();
            }
            root = chosen;
            if (root != null)
            {
                screen.open(root);
            }
        }
        refresh(match, selection);
    }

    /**
     * Chooses the page of a selection.
     *
     * @param match The match.
     * @param selection The selection.
     * @return The page, {@code null} for none.
     */
    private Page choose(Match match, Selection selection)
    {
        Page chosen = null;
        final Board board = match.getBoard();
        if (selection.isCommanding())
        {
            chosen = selection.hasWorker(board) ? workersPage : soldiersPage;
        }
        else if (selection.size() == 1 && board.isBuilding(selection.get(0)))
        {
            final Building shown = board.getBuilding(selection.get(0));
            chosen = shown.getSide() == match.getPlayer() ? choose(shown) : null;
        }
        return chosen;
    }

    /**
     * Chooses the page of an own building.
     *
     * @param shown The building.
     * @return The page of its site, of its training, or {@code null} for none.
     */
    private Page choose(Building shown)
    {
        final Kind kind = shown.getKind();
        final Page chosen;
        if (!shown.isComplete())
        {
            chosen = sitePage;
        }
        else if (kind.isHall())
        {
            chosen = hallPage;
        }
        else
        {
            chosen = kind == kind.getFaction().getBarracks() ? barracksPage : null;
        }
        return chosen;
    }

    /**
     * Enables the commands of the page shown: what the side can pay, a queue with room, a return with a load.
     *
     * @param match The match.
     * @param selection The selection.
     */
    private void refresh(Match match, Selection selection)
    {
        final Side own = match.getSide(match.getPlayer());
        if (root == workersPage)
        {
            carry.setEnabled(isCarrying(match.getBoard(), selection));
            allow(buildings[0], own, faction.getHall(), true);
            allow(buildings[1], own, faction.getFarm(), true);
            allow(buildings[2], own, faction.getBarracks(), true);
        }
        else if (root == hallPage || root == barracksPage)
        {
            final Building shown = match.getBoard().getBuilding(selection.get(0));
            final boolean room = shown.getQueueSize() < Building.QUEUE;
            allow(trainees[0], own, faction.getWorker(), room);
            allow(trainees[1], own, faction.getMelee(), room);
            allow(trainees[2], own, faction.getDistant(), room);
        }
    }

    /**
     * Enables the button of a unit or a building when its side can have it.
     *
     * @param button The button.
     * @param own The side of the player.
     * @param kind The unit or the building.
     * @param room {@code false} when the queue is full.
     */
    private static void allow(ImageButton button, Side own, Kind kind, boolean room)
    {
        button.setEnabled(room && own.getShort(kind) == 0);
    }

    /**
     * Tells whether a worker selected carries a load.
     *
     * @param board The objects.
     * @param selection The selection, of own units.
     * @return {@code true} if one carries.
     */
    private static boolean isCarrying(Board board, Selection selection)
    {
        boolean carrying = false;
        for (int i = 0; i < selection.size() && !carrying; i++)
        {
            final Chore chore = board.getUnit(selection.get(i)).getChore();
            carrying = chore.getAmount() > 0 && chore.getLoad() != Load.NONE;
        }
        return carrying;
    }

    /**
     * Gives the command of a button activated, by a click or its key.
     *
     * @param widget The button.
     * @param match The match.
     * @param selection The selection.
     * @param commands The orders of the player.
     */
    void activate(Widget widget, Match match, Selection selection, Commands commands)
    {
        final Kind kind = getKind(widget.getId());
        if (kind == null)
        {
            final String id = widget.getId();
            order(id.startsWith(SOLDIER) ? id.substring(SOLDIER.length()) : id, match, selection, commands);
        }
        else if (kind.isUnit())
        {
            Commands.train(match, selection.get(0), kind);
        }
        else
        {
            placeFrom(commands, kind);
        }
    }

    /**
     * Returns the unit trained or the building placed by a button.
     *
     * @param id The id of the button.
     * @return The kind, {@code null} for a command of the units, the back or the cancel.
     */
    private Kind getKind(String id)
    {
        return switch (id)
        {
            case HALL -> faction.getHall();
            case FARM -> faction.getFarm();
            case BARRACKS -> faction.getBarracks();
            case WORKER -> faction.getWorker();
            case MELEE -> faction.getMelee();
            case DISTANT -> faction.getDistant();
            default -> null;
        };
    }

    /**
     * Gives the order of a command of the units, the back of the build page or the cancel of a site.
     *
     * @param id The id of the button.
     * @param match The match.
     * @param selection The selection.
     * @param commands The orders of the player.
     */
    private void order(String id, Match match, Selection selection, Commands commands)
    {
        switch (id)
        {
            case MOVE -> commands.target(Commands.MOVE);
            case GATHER -> commands.target(Commands.GATHER);
            case ATTACK -> commands.target(Commands.ATTACK);
            case ATTACK_MOVE -> commands.target(Commands.ADVANCE);
            case STOP -> commands.stop(match, selection);
            case RETURN -> commands.carry(match, selection);
            case BACK -> screen.closePage();
            case CANCEL -> Commands.cancelSite(match, selection.get(0));
            default -> commands.cancel();
        }
    }

    /**
     * Enters the placing of a building from the build page, and goes back to the page of the workers.
     *
     * @param commands The orders of the player.
     * @param kind The building.
     */
    private void placeFrom(Commands commands, Kind kind)
    {
        commands.startPlacing(kind);
        screen.closePage();
    }

    /**
     * Tells whether the page shown has a command bound to {@code ESC}: the back of the build page, the cancel of a
     * site.
     *
     * @return {@code true} if {@code ESC} acts on the panel.
     */
    boolean hasEscape()
    {
        final Page shown = screen.getPage();
        return shown == buildPage || shown == sitePage;
    }

    /**
     * Tells whether the build page is shown.
     *
     * @return {@code true} if shown.
     */
    boolean isBuildPage()
    {
        return screen.getPage() == buildPage;
    }

    /**
     * Returns the page shown.
     *
     * @return The page, {@code null} for none.
     */
    Page getShown()
    {
        final Page shown = screen.getPage();
        return shown == basePage ? null : shown;
    }

    /**
     * Returns a button of the page shown.
     *
     * @param id The id of the button.
     * @return The button, {@code null} if the page shown has none.
     */
    ImageButton getButton(String id)
    {
        ImageButton found = null;
        final Page shown = screen.getPage();
        final List<Widget> widgets = shown == null ? List.of() : shown.getWidgets();
        for (final Widget widget : widgets)
        {
            if (widget instanceof final ImageButton button && button.getId().equals(id))
            {
                found = button;
            }
        }
        return found;
    }
}
