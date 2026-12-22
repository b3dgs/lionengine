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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A match against the computer (ADR-0272): the player plays side 1 with the faction of its settings, the computer side
 * 2 with the other faction, at the level of the option {@code COMPUTER} ({@link Rival}, ADR-0287). The scene turns the
 * keys and the pointer into the selection and the orders of the player through the panel, the minimap and the world,
 * scrolls the view, runs the rules, plays the sounds of what happens and draws the match, the minimap and the panel,
 * the cursor over them; the pointer over the panel or the top bar never reaches the world (ADR-0285). Played by touch,
 * the panel and the minimap take the taps of a finger as clicks, and a finger on the world selects, orders, draws a
 * box or drags the view by its {@link Gesture} (ADR-0290); the edges of the frame do not scroll then.
 *
 * <p>
 * Each match takes place on the map of the {@link Settings}: Mire Crossing, Twin Barrows, or a random map made from the
 * seed of the game and the count of matches played, Mire Crossing when no random map passed its checks (the log says
 * so), under the fog of the settings ({@link Veil}). When the match ends, it plays on without orders under the banner
 * of its result ({@link Banner}), the march fades out and the theme of the result plays; any key, click or touch after
 * {@value Banner#WAIT} s goes back to the menu (ADR-0286). The pause page offers the surrender. {@code ESC} leaves a
 * targeting, else acts on the command of the panel bound to it, else empties the selection, else opens the pause page;
 * the key of the pause opens it too (ADR-0283). The chunks of the layers, the overview of the minimap, the screens of
 * the panel, the shapes and the pause page create and release their textures here, on the runtime thread (ADR-0018).
 * </p>
 *
 * <p>
 * The same scene shows the demo of the menu ({@link Demo}, ADR-0287, ADR-0314): a random battle of two computer
 * players, the faction of each side drawn, a random map, the fog off, the resources of both sides on the top bar, no
 * command, no message, the camera led by the {@link Director} from the middle of the battle; any key, click or touch
 * goes back to the menu; the next battle starts once one is over ({@link DemoBattle}), or {@value Demo#NEXT} s after
 * the end of a match, under the banner of the winning faction.
 * </p>
 */
final class PlayScene implements Scene
{
    /** The side of the player. */
    static final int PLAYER = Match.PLAYER;
    /** The side of the computer. */
    static final int COMPUTER = 2;
    /** The line of the banner when the opponent left. */
    private static final String LEFT = "message.left";
    /** The left of the lines of the chat, in pixels. */
    private static final int CHAT_X = Lens.X + 4;
    /** The top of the last line of the chat, in pixels. */
    private static final int CHAT_Y = Lens.Y + Lens.HEIGHT - 14;

    /** The game. */
    private final Game game;
    /** The scroll of the view, with its camera. */
    private final Scroll scroll;
    /** The view of the match. */
    private final View view;
    /** The selection of the player. */
    private final Selection selection = new Selection(PLAYER);
    /** The orders of the player. */
    private final Commands commands = new Commands(PLAYER);
    /** The demo. */
    private final Demo demo = Demo.create();
    /** The pause page. */
    private final Pause pause;
    /** The panel. */
    private final Panel panel;
    /** The banner of the end of a match. */
    private final Banner banner = Banner.create();
    /** The seed of the game. */
    private final long seed;
    /** The camera. */
    private final Camera camera;
    /** The finger on the world, played by touch. */
    private final Gesture gesture;
    /** The match, once entered. */
    private Match match;
    /** {@code true} in network play: the view of a client world, the session stepped (ADR-0288). */
    private boolean networked;
    /** Matches entered: each one has its own random map. */
    private int matches;
    /** Time since the end of the match, in seconds. */
    private double ended;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param seed The seed of the first match.
     */
    PlayScene(Game game, long seed)
    {
        this.game = game;
        this.seed = seed;
        scroll = new Scroll();
        camera = scroll.getCamera();
        gesture = new Gesture(selection, commands, scroll);
        view = new View(game.getCommands(), game.getAssets().getSprites(), game.getAssets().getEffects());
        pause = new Pause(game);
        panel = new Panel(game);
        demo.attach(camera);
    }

    /**
     * Starts a match against the computer or a demo, at the end of the current step.
     *
     * @param shown {@code true} for a demo.
     */
    void start(boolean shown)
    {
        demo.setOn(shown);
        game.showMatch();
    }

    /**
     * Opens the match of the scene: the view of the client world of the session in network play, otherwise a local
     * match against the computer or a demo.
     *
     * @return The match.
     */
    private Match openMatch()
    {
        networked = game.getSession() != null && game.getSession().getMatch() != null;
        final Match opened;
        if (networked)
        {
            demo.setOn(false);
            opened = game.getSession().getMatch();
        }
        else
        {
            final boolean shown = demo.isOn();
            final Level level = game.getAssets()
                                    .getMaps()
                                    .play(shown ? demo.draw(seed + matches) : game.getSettings().getMap(),
                                          seed + matches,
                                          game.getLog());
            final Faction first = shown ? demo.getFirst() : game.getSettings().getFaction();
            opened = demo.open(level, first, seed + matches, game.getSettings());
        }
        return opened;
    }

    @Override
    public void enter()
    {
        matches++;
        if (match != null && !networked)
        {
            match.close();
        }
        match = openMatch();
        final boolean shown = demo.isOn();
        final Level level = match.getLevel();
        final int player = match.getPlayer();
        final Faction faction = match.getSide(player).getFaction();
        selection.setSide(player);
        commands.setSide(player);
        ended = 0.0;
        selection.clear();
        commands.cancel();
        gesture.reset();
        paused = false;
        banner.hide();
        view.getHud().clear();
        view.getEffects().clear();
        view.open(match, game.getAssets().getVeil(), game.getTextures());
        panel.open(faction);
        panel.setDemo(shown);
        panel.show(match, selection);
        if (shown)
        {
            final DemoBattle battle = demo.getBattle();
            scroll.center((battle.getFrontX(1) + battle.getFrontX(2)) / 2.0,
                          (battle.getFrontY(1) + battle.getFrontY(2)) / 2.0);
        }
        else
        {
            final double middle = Kind.GREAT_HUT.getSize() / 2.0;
            scroll.center(level.getStartX(player) + middle, level.getStartY(player) + middle);
        }
        Demo.prepare(camera);
        camera.snap();
        camera.capture();
        game.getSounds().playMarch();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        camera.capture();
        if (paused)
        {
            pause(controls, stepSeconds);
        }
        else if (banner.isShown())
        {
            finish(controls, stepSeconds);
        }
        else if (demo.isOn())
        {
            watch(controls, stepSeconds);
        }
        else
        {
            pause.close();
            play(controls, stepSeconds);
        }
        if (networked && game.getSession() != null)
        {
            game.getSession().hear(game.getSounds());
        }
        camera.update(stepSeconds);
        game.getSounds().update(stepSeconds);
    }

    /**
     * Runs a step of the pause page: {@code P} resumes; in network play the match goes on behind it.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void pause(Controls controls, double stepSeconds)
    {
        if (!networked && controls.wasPressed(Controls.PAUSE))
        {
            resume();
        }
        else
        {
            pause.update(stepSeconds);
        }
        if (networked)
        {
            run(controls, stepSeconds);
        }
    }

    /**
     * Reads the input of a step and runs the rules.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void play(Controls controls, double stepSeconds)
    {
        final boolean typing = networked && type(controls);
        if (!typing && controls.wasPressed(Controls.BACK))
        {
            back();
        }
        else if (!typing && !networked && controls.wasPressed(Controls.PAUSE))
        {
            open();
        }
        if (!paused)
        {
            if (!typing)
            {
                command(controls, stepSeconds);
            }
            run(controls, stepSeconds);
        }
    }

    /**
     * Types the line of the chat in network play (ADR-0288).
     *
     * @param controls The input.
     * @return {@code true} while the line is open, and at the step it closes.
     */
    private boolean type(Controls controls)
    {
        return game.getSession().getChat().type(controls, game.getSession()::say);
    }

    /**
     * Reads the input of a step: the scroll, the panel, the minimap, the commands and the selection give the orders.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void command(Controls controls, double stepSeconds)
    {
        final boolean touch = controls.isTouch();
        scroll.update(controls.getScrollX(),
                      controls.getScrollY(),
                      controls.getPointerX(),
                      controls.getPointerY(),
                      controls.isPointerInside() && !touch,
                      stepSeconds);
        final Lens lens = view.getLens();
        lens.aim(camera, 1.0);
        final boolean targeted = commands.isTargeting();
        final boolean over = panel.update(match, selection, commands, controls, stepSeconds);
        view.getMinimap().control(controls, scroll, commands, match, selection);
        commands.update(match, selection, controls, lens, !over && !touch);
        if (touch)
        {
            gesture.update(match, controls, lens, over, stepSeconds);
        }
        if (commands.takeGiven())
        {
            game.getSounds().playVoice(match.getSide(match.getPlayer()).getFaction(), true);
        }
        selection.update(match, controls, lens, stepSeconds, !targeted && !over && !touch);
        final Kind voice = selection.takeVoice();
        if (voice != null)
        {
            game.getSounds().playVoice(voice.getFaction(), false);
        }
        if (selection.takeCenter())
        {
            scroll.center(selection.getCenterX(), selection.getCenterY());
        }
    }

    /**
     * Runs a step of the match and what shows it, then the end: the selection pruned, the panel shown, the building
     * placed under the pointer.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void run(Controls controls, double stepSeconds)
    {
        step(stepSeconds);
        selection.prune(match);
        panel.show(match, selection);
        final Kind placing = commands.getPlacing();
        if (placing != null)
        {
            final Lens lens = view.getLens();
            final double worldX = lens.toWorldX(controls.getPointerX());
            final double worldY = lens.toWorldY(controls.getPointerY());
            view.setPlacing(placing, Commands.footprintX(placing, worldX), Commands.footprintY(placing, worldY));
        }
        else
        {
            view.setPlacing(null, 0, 0);
        }
        if (match.getResult() != Realm.PLAYING)
        {
            end();
        }
    }

    /**
     * Runs a step of the rules and of what shows them: the map, the fog, the sounds, the particles, the messages and
     * the minimap.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void step(double stepSeconds)
    {
        if (networked)
        {
            game.getSession().update(stepSeconds);
        }
        else
        {
            match.update(stepSeconds);
        }
        if (demo.isOn())
        {
            demo.follow(match, camera, stepSeconds);
        }
        match.getLevel().update(stepSeconds);
        view.getVeil().update(match);
        hear(stepSeconds);
        view.getEffects().burn(match, match.getPlayer(), stepSeconds);
        view.getEffects().update(stepSeconds);
        view.getHud().update(stepSeconds);
        view.getMinimap().step(stepSeconds);
    }

    /**
     * Ends the match: the banner of its result and its statistics, the stinger and the theme.
     */
    private void end()
    {
        commands.cancel();
        view.setPlacing(null, 0, 0);
        final int player = match.getPlayer();
        banner.show(match, player, game.getStrings(), demo.isOn());
        if (networked && game.getSession().hasOpponentLeft())
        {
            banner.setNote(game.getStrings().get(LEFT));
        }
        paused = false;
        pause.close();
        final int result = match.getResult();
        game.getSounds().end(demo.isOn() ? result != Realm.DRAW : result == player);
    }

    /**
     * Runs a step of a demo: the rules, the camera, the end, the next battle once one is over; any key, click or touch
     * goes back to the menu.
     *
     * @param controls The input of the game.
     * @param stepSeconds The step, in seconds.
     */
    private void watch(Controls controls, double stepSeconds)
    {
        if (controls.wasAnyPressed())
        {
            game.showMenu();
        }
        else
        {
            step(stepSeconds);
            panel.show(match, selection);
            if (match.getResult() != Realm.PLAYING)
            {
                end();
            }
            else if (demo.isOver(match, stepSeconds))
            {
                enter();
            }
        }
    }

    /**
     * Runs a step after the end of the match: the match plays on under the banner, without orders, so that its deaths
     * and its fires end, the texts of the banner fixed at the end; any key, click or touch goes back to the menu once
     * the banner was shown {@value Banner#WAIT} s.
     *
     * @param controls The input.
     * @param stepSeconds The step, in seconds.
     */
    private void finish(Controls controls, double stepSeconds)
    {
        banner.update(stepSeconds);
        ended += stepSeconds;
        step(stepSeconds);
        selection.prune(match);
        panel.show(match, selection);
        if (banner.isReady() && controls.wasAnyPressed())
        {
            game.showMenu();
        }
        else if (demo.isOn() && ended >= Demo.NEXT)
        {
            enter();
        }
    }

    /**
     * Leaves a targeting, else acts on the command of the panel bound to {@code ESC} (the back of the build page, the
     * cancel of a site), else empties the selection, else opens the pause page.
     */
    private void back()
    {
        if (!commands.cancel() && !panel.escape())
        {
            if (selection.size() > 0)
            {
                selection.clear();
            }
            else
            {
                open();
            }
        }
    }

    /**
     * Plays the sounds of the events of the step (the refusals of the player, the alarm of an attack on the player with
     * its alert on the minimap, the sounds of the world around the view, the battle layer of the music while a fight is
     * seen), sets off their particles and shows the messages of the player.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void hear(double stepSeconds)
    {
        final Events events = match.getEvents();
        final Soundboard sounds = game.getSounds();
        boolean fight = false;
        final double half = Lens.VIEW / 2.0;
        sounds.setListener(view.getLens().getPixelX() / (double) Lens.SCALE + half,
                           view.getLens().getPixelY() / (double) Lens.SCALE + Lens.HEIGHT / 2.0 / Lens.SCALE);
        for (int i = 0; i < events.getCount(); i++)
        {
            final int kind = events.getKind(i);
            final boolean own = events.getSide(i) == match.getPlayer() && !demo.isOn();
            if (kind == Events.REFUSED && own)
            {
                sounds.play(Soundboard.REFUSED);
            }
            else if (kind == Events.UNDER_ATTACK && own)
            {
                sounds.play(Soundboard.ALARM);
                view.getMinimap().alert(events.getX(i), events.getY(i));
            }
            fight = fight || isFight(kind) && view.getLens().isInView(events.getX(i), events.getY(i));
            sounds.ask(kind, events.getX(i), events.getY(i));
        }
        sounds.hearFight(stepSeconds, fight);
        sounds.playWorld();
        view.getEffects().hear(events);
        view.getHud().hear(events, demo.isOn() ? 0 : match.getPlayer(), game.getStrings());
    }

    /**
     * Tells whether an event is a blow or a shot.
     *
     * @param kind The kind of the event.
     * @return {@code true} for a blow or a shot that leaves.
     */
    private static boolean isFight(int kind)
    {
        return kind >= Events.CLEAVER && kind <= Events.BOW;
    }

    /**
     * Opens the pause page.
     */
    private void open()
    {
        paused = true;
        commands.cancel();
        gesture.reset();
        pause.show(networked);
    }

    /**
     * Resumes the match; the pause page closes at the next step, out of the update of its own screen.
     */
    void resume()
    {
        paused = false;
    }

    /**
     * Surrenders: the side of the player is defeated at the next step, and the match resumes to end.
     */
    void surrender()
    {
        match.give(Order.surrender(match.getPlayer()));
        resume();
    }

    /**
     * Leaves a network match: the session closed, back to the menu; the opponent wins (ADR-0288).
     */
    void leave()
    {
        game.showMenu();
    }

    /**
     * Starts a network match, its session started: the view of the player over its client world (ADR-0288).
     */
    void startNetwork()
    {
        demo.setOn(false);
        game.showMatch();
    }

    /**
     * Tells whether the match is a network match.
     *
     * @return {@code true} in network play.
     */
    boolean isNetworked()
    {
        return networked;
    }

    /**
     * Returns what is under the pointer, for the cursor.
     *
     * @return One of the hover constants of {@link Pointer}.
     */
    private int getHover()
    {
        final long id = selection.getHovered();
        final Board board = match.getBoard();
        final int hover;
        if (id == Selection.NONE)
        {
            hover = isOverTree() ? Pointer.HOVER_TREE : Pointer.HOVER_NONE;
        }
        else if (commands.isOwnSite(board, id))
        {
            hover = Pointer.HOVER_SITE;
        }
        else if (board.isUnit(id))
        {
            hover = board.getUnit(id).getSide() == match.getPlayer() ? Pointer.HOVER_OWN : Pointer.HOVER_OTHER;
        }
        else if (board.isBuilding(id))
        {
            hover = board.getBuilding(id).getSide() == match.getPlayer() ? Pointer.HOVER_OWN : Pointer.HOVER_OTHER;
        }
        else
        {
            hover = Pointer.HOVER_MINE;
        }
        return hover;
    }

    /**
     * Returns the shape of the cursor.
     *
     * @return The shape, the arrow while paused.
     */
    int getCursor()
    {
        final Controls controls = game.getControls();
        final boolean world = Lens.isInside(controls.getPointerX(), controls.getPointerY());
        final int shape;
        if (paused || banner.isShown() || demo.isOn())
        {
            shape = Pointer.ARROW;
        }
        else
        {
            shape = Pointer.choose(scroll.getDirection(), world, commands.getMode(), getHover(), getCommand());
        }
        return shape;
    }

    /**
     * Tells whether the pointer is over a tree with wood.
     *
     * @return {@code true} if over a tree.
     */
    private boolean isOverTree()
    {
        final Controls controls = game.getControls();
        final Lens lens = view.getLens();
        final int x = (int) Math.floor(lens.toWorldX(controls.getPointerX()));
        final int y = (int) Math.floor(lens.toWorldY(controls.getPointerY()));
        return match.getRealm().getWoods().isTree(x, y);
    }

    /**
     * Returns what the selection commands, for the cursor.
     *
     * @return {@link Pointer#IDLE}, {@link Pointer#COMMANDING} or {@link Pointer#WORKING}.
     */
    private int getCommand()
    {
        int command = selection.isCommanding() ? Pointer.COMMANDING : Pointer.IDLE;
        for (int i = 0; i < selection.size() && command == Pointer.COMMANDING; i++)
        {
            if (match.getBoard().getUnit(selection.get(i)).getKind().isWorker())
            {
                command = Pointer.WORKING;
            }
        }
        return command;
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final double factor = paused ? 1.0 : alpha;
        view.getLens().aim(camera, factor);
        view.render(match, selection, factor);
        final CommandBuffer buffer = game.getCommands();
        view.getHud().render(game.getText());
        if (networked && game.getSession() != null)
        {
            game.getSession().getChat().render(game.getText(), game.getStrings(), CHAT_X, CHAT_Y);
        }
        banner.render(buffer, view.getShapes(), game.getText());
        panel.render(buffer);
        if (paused)
        {
            pause.render(buffer, view.getShapes());
        }
        final Controls controls = game.getControls();
        game.getPointer()
            .render(buffer,
                    game.getAssets().getSprites().getCursor(),
                    getCursor(),
                    controls.getPointerX(),
                    controls.getPointerY(),
                    controls.isPointerInside());
    }

    @Override
    public void exit()
    {
        commands.cancel();
        if (networked)
        {
            game.closeSession();
        }
    }

    @Override
    public void dispose()
    {
        if (match != null)
        {
            match.close();
        }
        view.dispose();
        panel.close();
        pause.close();
    }

    /**
     * Returns the demo.
     *
     * @return The demo.
     */
    Demo getDemo()
    {
        return demo;
    }

    /**
     * Returns the match.
     *
     * @return The match, {@code null} before the first entry.
     */
    Match getMatch()
    {
        return match;
    }

    /**
     * Returns the selection of the player.
     *
     * @return The selection.
     */
    Selection getSelection()
    {
        return selection;
    }

    /**
     * Returns the orders of the player.
     *
     * @return The commands.
     */
    Commands getCommands()
    {
        return commands;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the scroll.
     *
     * @return The scroll.
     */
    Scroll getScroll()
    {
        return scroll;
    }

    /**
     * Returns the pause page.
     *
     * @return The page.
     */
    Pause getPause()
    {
        return pause;
    }

    /**
     * Returns the panel.
     *
     * @return The panel.
     */
    Panel getPanel()
    {
        return panel;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    View getView()
    {
        return view;
    }

    /**
     * Returns the banner of the end of a match.
     *
     * @return The banner.
     */
    Banner getBanner()
    {
        return banner;
    }

    /**
     * Tells whether the match is paused.
     *
     * @return {@code true} while the pause page is shown.
     */
    boolean isPaused()
    {
        return paused;
    }
}
