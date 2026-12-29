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
package com.b3dgs.lionengine.edit.live;

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;
import com.b3dgs.lionengine.ui.file.PagesContent;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * An editor with its interface for the tests: the files of {@link LiveTesting}, a file of every parameter type, the
 * file of {@link GroupLists} and the level of {@link LevelFiles} (not listed: a test lists them), a font of 8 by 8
 * glyphs in memory, the recording backend, an inbox delivered by the test, and the entries the game exposes: the file
 * of every type (a box of 2 by 2 m at (2, 1)), the crate (a box of 1 by 1 m at (2, 1), listed after it) and the dust
 * (an effect at (5, 1)). A test may add the menu of {@link #addMenu()}.
 *
 * <p>
 * The view is {@value #SCALE} pixels per meter times the zoom, the world origin at ({@value #ORIGIN_X},
 * {@value #ORIGIN_Y}): right of the panel. With a mouse the rows are 16 pixels high: the bar on {@code y} from 0 to
 * 16, the line of the refusal from 18 to 34, the panel from 36, a row every 18 pixels.
 * </p>
 */
final class EditorFixture implements AutoCloseable
{
    /** Duration of a step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Pixels per meter at zoom 1. */
    static final double SCALE = 16.0;
    /** Horizontal position of the world origin, in pixels. */
    static final double ORIGIN_X = 300.0;
    /** Vertical position of the world origin, in pixels. */
    static final double ORIGIN_Y = 200.0;
    /** Key of the file of every type. */
    static final ResourceKey ALL = new ResourceKey("data/all.json");
    /** The format of the file of every type. */
    static final String FORMAT = "test.all";
    /** Id of the object of the file of every type. */
    static final long ALL_ID = 2L;
    /** Id of the crate. */
    static final long CRATE_ID = 1L;
    /** Id of the dust. */
    static final long DUST_ID = 0L;
    /** The file of every type: {@code speed} absent. */
    static final String ALL_FILE = """
        {
          "format": "test.all",
          "version": 1,
          "count": 3,
          "big": 10,
          "ratio": 0.25,
          "score": 2,
          "visible": true,
          "mode": "SLOW",
          "name": "crate"
        }
        """;
    /** The schema of the file of every type. */
    static final Schema SCHEMA = new Schema();
    /** The format, required. */
    static final Parameter<String> KIND = SCHEMA.choice("format", FORMAT).description("Kind.").required();
    /** The version. */
    static final Parameter<Integer> VERSION = SCHEMA.integer("version").description("Version.").min(1).required();
    /** A bounded integer, basic: a slider. */
    static final Parameter<Integer> COUNT = SCHEMA.integer("count")
                                                  .description("Count.")
                                                  .min(0)
                                                  .max(10)
                                                  .basic()
                                                  .playerEditable("all.count")
                                                  .defaultValue(Integer.valueOf(5));
    /** A bounded long with a step: a slider. */
    static final Parameter<Long> BIG = SCHEMA.longInteger("big")
                                             .description("Big.")
                                             .min(0L)
                                             .max(100L)
                                             .step(5L)
                                             .defaultValue(Long.valueOf(0L));
    /** A bounded real, basic: a slider of 100 steps. */
    static final Parameter<Double> RATIO = SCHEMA.real("ratio")
                                                 .description("Ratio.")
                                                 .min(0.0)
                                                 .max(1.0)
                                                 .basic()
                                                 .defaultValue(Double.valueOf(0.5));
    /** An integer without bounds: a stepper of 1. */
    static final Parameter<Integer> SCORE = SCHEMA.integer("score").description("Score.").defaultValue(Integer.valueOf(0));
    /** A real from 0, basic: a stepper of 0.1. */
    static final Parameter<Double> SPEED = SCHEMA.real("speed")
                                                 .description("Speed.")
                                                 .min(0.0)
                                                 .basic()
                                                 .defaultValue(Double.valueOf(1.0));
    /** A boolean: a toggle; {@code false} is refused by the check. */
    static final Parameter<Boolean> VISIBLE = SCHEMA.bool("visible").description("Visible.").defaultValue(Boolean.TRUE);
    /** A choice. */
    static final Parameter<String> MODE = SCHEMA.choice("mode", "FAST", "SLOW").description("Mode.").defaultValue("FAST");
    /** A text: a label. */
    static final Parameter<String> NAME = SCHEMA.text("name").description("Name.").defaultValue("");
    /** A real from 0 without limit by default: a stepper showing the infinite default. */
    static final Parameter<Double> LIMIT = SCHEMA.real("limit")
                                                 .description("Limit.")
                                                 .min(0.0)
                                                 .defaultValue(Double.valueOf(Double.POSITIVE_INFINITY));
    /** The edit format of the file of every type: refuses {@code visible} false. */
    static final EditFormat ALL_FORMAT = new EditFormat(FORMAT, SCHEMA, EditorFixture::check);
    /** Width of the frame. */
    static final int FRAME_WIDTH = 640;
    /** Height of the frame. */
    static final int FRAME_HEIGHT = 360;

    /** Key of the file of the menu. */
    static final ResourceKey MENU = new ResourceKey("data/menu.json");
    /** The menu: a page whose widgets have their bounds, one hidden, and a page in a column. */
    static final String MENU_FILE = """
        {
          "format": "lionengine.pages",
          "version": 1,
          "pages": [
            {
              "id": "title",
              "widgets": [
                {"id": "play", "label": "PLAY", "bounds": {"x": 200, "y": 100, "width": 80, "height": 20}, "button": {}},
                {"id": "ghost", "bounds": {"x": 200, "y": 100, "width": 80, "height": 20}, "visible": false},
                {"id": "quit", "label": "QUIT", "bounds": {"x": 200, "y": 10, "width": 80, "height": 20}, "button": {}}
              ]
            },
            {
              "id": "options",
              "column": {"x": 300, "y": 120, "width": 90, "height": 20, "spacing": 4},
              "widgets": [
                {"id": "sound", "label": "SOUND", "button": {}},
                {"id": "back", "label": "BACK", "button": {}}
              ]
            }
          ]
        }
        """;
    /** The format of the menu. */
    static final EditFormat MENU_FORMAT = new EditFormat(PagesDefinition.FORMAT,
                                                         PagesDefinition.getSchema(),
                                                         (root, resources, key) -> PagesDefinition.read(root));

    /** Characters of the font. */
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789<>";
    /** Size of a glyph, in pixels. */
    private static final int GLYPH = 8;
    /** Advance of a character, in pixels. */
    private static final int ADVANCE = 6;
    /** Key of the font image. */
    private static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/text.png");
    /** Id of the font sheet. */
    private static final ResourceKey FONT = new ResourceKey("sheets/text");
    /** Capacity of the command buffer. */
    private static final int COMMANDS = 1024;

    static
    {
        SCHEMA.close();
    }

    /**
     * The check of the file of every type: refuses {@code visible} false.
     *
     * @param root The root.
     * @param resources The resources, unused.
     * @param key The key.
     */
    private static void check(JsonValue root, Resources resources, ResourceKey key)
    {
        final JsonObject object = root.asObject();
        if (object.has("visible") && !object.get("visible").asBoolean())
        {
            throw new DefinitionException("Not visible", key.path(), 1, 1, "visible");
        }
    }

    /** The files of the game. */
    final FakeResourceProvider files = LiveTesting.files();
    /** The storage of the journal. */
    final FakeResourceProvider storage = new FakeResourceProvider(true);
    /** The inbox, delivered by the test. */
    final InboxSpy inbox = new InboxSpy();
    /** The test traits. */
    final LiveTesting.Traits traits = new LiveTesting.Traits();
    /** The entries exposed. */
    final LiveObjects objects = new LiveObjects(traits.registry);
    /** The recording backend. */
    final RecordingBackend backend = new RecordingBackend();
    /** The command buffer of a frame. */
    final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, COMMANDS);
    /** The input, reused. */
    final UiInput input = new UiInput();
    /** The editor. */
    final LiveEditor editor;
    /** The patches of a player, {@code null} for the development profile. */
    final PlayerPatches patches;
    /** The image cache. */
    private final ImageCache cache;
    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The theme. */
    private final UiTheme theme;
    /** The screen of the menu of the game, {@code null} if none. */
    private UiScreen menu;
    /** The view. */
    private CameraView view = view(SCALE, ORIGIN_X, ORIGIN_Y);

    /**
     * Creates the fixture of the development profile.
     */
    EditorFixture()
    {
        this(null, null);
    }

    /**
     * Creates the fixture of a profile.
     *
     * @param scope The scope of a player, closed, {@code null} for the development profile.
     * @param strings The strings of the game for a player, {@code null} for the development profile.
     */
    EditorFixture(PlayerScope scope, StringTable strings)
    {
        files.put(ALL, LiveTesting.bytes(ALL_FILE));
        files.put(GroupLists.KEY, LiveTesting.bytes(GroupLists.FILE));
        files.put(MENU, LiveTesting.bytes(MENU_FILE));
        files.put(LevelFiles.KEY, LiveTesting.bytes(LevelFiles.FILE));
        final int width = GLYPH * CHARACTERS.length();
        files.put(FONT_IMAGE, PngWriter.rgba(width, GLYPH, new int[width * GLYPH]).write());
        final Resources resources = new Resources(files);
        cache = new ImageCache(resources, backend);
        sheets = new SheetGroup(cache);
        theme = new UiTheme(new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)),
                                           CHARACTERS,
                                           ADVANCE));
        final List<EditFormat> formats = List.of(LiveTesting.PARTICLES,
                                                 LiveTesting.objects(traits.registry),
                                                 ALL_FORMAT,
                                                 GroupLists.EDIT_FORMAT,
                                                 MENU_FORMAT,
                                                 LevelFiles.FORMAT);
        if (scope == null)
        {
            patches = null;
            editor = new LiveEditor(inbox,
                                    resources,
                                    formats,
                                    new SaveStore(storage),
                                    new Log());
        }
        else
        {
            patches = new PlayerPatches(new SaveStore(storage), resources, formats, scope);
            editor = new LiveEditor(inbox, patches, strings, new Log());
        }
        objects.addObject(ALL, ALL_ID, 2.0, 1.0, 2.0, 2.0);
        objects.addObject(LiveTesting.CRATE, CRATE_ID, 2.0, 1.0, 1.0, 1.0);
        objects.addEffect(LiveTesting.DUST, DUST_ID, 5.0, 1.0);
    }

    /**
     * Creates the menu on a screen of the game, its title opened, followed by a reloader and exposed to the editor.
     *
     * @return The pages.
     */
    Pages addMenu()
    {
        menu = new UiScreen(theme, cache, backend);
        final Pages pages = PagesDefinition.read(editor.getDocument(MENU).getRoot()).create(menu, new PagesContent());
        menu.open(pages.getPage("title"));
        final PagesReloader reloader = new PagesReloader();
        reloader.add(MENU, pages);
        editor.register(PagesDefinition.FORMAT, reloader);
        objects.setPages(MENU, pages);
        return pages;
    }

    /**
     * Opens the interface.
     *
     * @param frontEnd The front-end.
     */
    void open(LiveFrontEnd frontEnd)
    {
        open(frontEnd, FRAME_WIDTH, FRAME_HEIGHT);
    }

    /**
     * Opens the interface in a frame.
     *
     * @param frontEnd The front-end.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void open(LiveFrontEnd frontEnd, int width, int height)
    {
        editor.openInterface(theme, cache, backend, objects, frontEnd, width, height);
    }

    /**
     * Creates the view of a frame of {@value #FRAME_WIDTH} by {@value #FRAME_HEIGHT} pixels from its scale and the
     * place of the world origin on the screen.
     *
     * @param scale The scale, in pixels per meter.
     * @param offsetX The horizontal screen position of the world origin, in pixels.
     * @param offsetY The vertical screen position of the world origin, in pixels, Y down.
     * @return The view.
     */
    static CameraView view(double scale, double offsetX, double offsetY)
    {
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH / scale);
        camera.setPosition((FRAME_WIDTH / 2.0 - offsetX) / scale, (offsetY - FRAME_HEIGHT / 2.0) / scale);
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        return view;
    }

    /**
     * Sets the zoom of the view.
     *
     * @param zoom The zoom, the scale being {@value #SCALE} times it.
     */
    void zoom(double zoom)
    {
        view = view(SCALE * zoom, ORIGIN_X, ORIGIN_Y);
    }

    /**
     * Turns the view about its center, at zoom 1.
     *
     * @param degrees The rotation of the camera, in degrees.
     */
    void turn(double degrees)
    {
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH / SCALE);
        camera.setPosition((FRAME_WIDTH / 2.0 - ORIGIN_X) / SCALE, (ORIGIN_Y - FRAME_HEIGHT / 2.0) / SCALE);
        camera.getRotation().set(degrees);
        view.sample(camera, 1.0);
    }

    /**
     * Returns the view.
     *
     * @return The view of the camera.
     */
    CameraView getView()
    {
        return view;
    }

    /**
     * Returns the horizontal pixel of a world position.
     *
     * @param x The position, in meters.
     * @return The pixel.
     */
    double screenX(double x)
    {
        return view.toScreenX(x);
    }

    /**
     * Returns the vertical pixel of a world position.
     *
     * @param y The position, in meters, Y up.
     * @return The pixel.
     */
    double screenY(double y)
    {
        return view.toScreenY(y);
    }

    /**
     * Updates the editor with the input.
     *
     * @return What the update returns.
     */
    boolean update()
    {
        return editor.update(input, view, STEP);
    }

    /**
     * Clicks with a mouse: a press, then a release in the next step.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return What the update of the press returns.
     */
    boolean click(double x, double y)
    {
        input.setPointer(x, y, true, true);
        input.setPrimary(true, true, false);
        final boolean taken = update();
        input.setPrimary(false, false, true);
        update();
        input.setPrimary(false, false, false);
        return taken;
    }

    /**
     * Taps with a finger: a press and its release in one step.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return What the update returns.
     */
    boolean tap(double x, double y)
    {
        input.setPointer(x, y, true, false);
        input.setPrimary(true, false, true);
        final boolean taken = update();
        input.setPrimary(false, false, false);
        return taken;
    }

    /**
     * Drags with a mouse: a press, the pointer moved by steps of a pixel held, then the release.
     *
     * @param fromX The horizontal position of the press, in pixels.
     * @param toX The horizontal position of the release, in pixels.
     * @param y The vertical position, in pixels.
     */
    void drag(double fromX, double toX, double y)
    {
        input.setPointer(fromX, y, true, true);
        input.setPrimary(true, true, false);
        update();
        input.setPrimary(false, true, false);
        for (double x = fromX + 1.0; x < toX; x += 1.0)
        {
            input.setPointer(x, y, true, true);
            update();
        }
        input.setPointer(toX, y, true, true);
        input.setPrimary(false, false, true);
        update();
        input.setPrimary(false, false, false);
    }

    /**
     * Delivers the inbox, as the loop does at the start of an iteration, then updates once.
     */
    void deliver()
    {
        inbox.deliverAll();
        update();
    }

    /**
     * Returns the top-level value of the document of a file as a text.
     *
     * @param key The key.
     * @param name The member.
     * @return The JSON value, {@code null} if absent.
     */
    JsonValue member(ResourceKey key, String name)
    {
        final EditDocument document = editor.getDocument(key);
        return document.getRoot().has(name) ? document.getRoot().get(name) : null;
    }

    /**
     * Returns the screen of the inspector.
     *
     * @return The screen.
     */
    UiScreen panel()
    {
        return editor.getInterface().getPanel();
    }

    /**
     * Returns the widgets of the top page of the inspector.
     *
     * @return The widgets.
     */
    List<Widget> widgets()
    {
        return panel().getPage().getWidgets();
    }

    /**
     * Returns the vertical center of a row of the panel with a mouse.
     *
     * @param row The row, from 0.
     * @return The pixel.
     */
    static double row(int row)
    {
        return 2.0 * (LiveEditor.MOUSE_ROW + LiveEditor.SPACING) + row * (LiveEditor.MOUSE_ROW + LiveEditor.SPACING)
               + LiveEditor.MOUSE_ROW / 2.0;
    }

    /**
     * Returns the horizontal center of a button of the bar.
     *
     * @param index The index of the button, from 0.
     * @return The pixel.
     */
    static double button(int index)
    {
        return index * (LiveEditor.BUTTON_WIDTH + LiveEditor.SPACING) + LiveEditor.BUTTON_WIDTH / 2.0;
    }

    @Override
    public void close()
    {
        editor.close();
        if (menu != null)
        {
            menu.close();
        }
        sheets.release();
    }
}
