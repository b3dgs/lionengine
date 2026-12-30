package com.b3dgs.lionengine.testkit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.examples.material.DissolveExample;
import com.b3dgs.lionengine.examples.material.FlagExample;
import com.b3dgs.lionengine.examples.material.MaterialPanel;
import com.b3dgs.lionengine.examples.shadow.CaveExample;
import com.b3dgs.lionengine.examples.shadow.ShadowPanel;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.NineSlice;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * Hardware test of LionEngine: the same few pages on every system. The first page measures alone, the next ones ask
 * the person to look, listen, type and touch, the last one sums up. Not a part of the engine.
 */
public final class TestKit implements Scene, UiListener, LoopHook
{
    /** Frame width. */
    public static final int WIDTH = 400;
    /** Frame height. */
    public static final int HEIGHT = 225;

    private static final int LAYER = 10;
    private static final int MARKS = 11;
    private static final int LINE = 11;
    private static final int LEFT = 40;
    /** Left side of the results, whose lines are long. */
    private static final int RESULTS_LEFT = 12;
    private static final int TOP = 30;
    private static final int BUTTONS_Y = 200;
    private static final int GOOD = 0xFF60E070;
    private static final int BAD = 0xFFFF7060;
    private static final int SOFT = 0xFFA0B0D0;
    private static final int YELLOW = 0xFFFFE070;
    private static final double SCENE_SECONDS = 4.0;
    private static final double WARM_SECONDS = 1.0;
    private static final int MAX_FRAMES = 60_000;
    private static final int SPRITES = 3000;
    private static final double CHIME = 4.0;
    private static final double FLASH = 0.12;
    private static final Reverb HALL = Reverb.HALL;
    private static final Reverb CAVE = Reverb.CAVE;

    private static final Action UP = new Action(0, "up", ActionKind.DIGITAL);
    private static final Action DOWN = new Action(1, "down", ActionKind.DIGITAL);
    private static final Action LEFT_A = new Action(2, "left", ActionKind.DIGITAL);
    private static final Action RIGHT = new Action(3, "right", ActionKind.DIGITAL);
    private static final Action CONFIRM = new Action(4, "confirm", ActionKind.DIGITAL);
    private static final Action BACK = new Action(5, "back", ActionKind.DIGITAL);
    private static final Action POINTER = new Action(6, "pointer", ActionKind.DIGITAL);
    private static final Action MOVE_X = new Action(7, "move_x", ActionKind.ANALOG);
    private static final Action MOVE_Y = new Action(8, "move_y", ActionKind.ANALOG);
    private static final Action RUMBLE = new Action(9, "rumble", ActionKind.DIGITAL);
    private static final UiActions MENU = new UiActions(UP, DOWN, LEFT_A, RIGHT, CONFIRM, BACK, POINTER);

    /** Pages, in their order. */
    private enum Step
    {
        AUTO("Measuring", "Wait, about 15 seconds.", ""),
        PICTURE("1/4 Picture", "The torch follows your finger or the mouse.", "Clean shadows, smooth moves?"),
        SOUND("2/4 Sound", "Each button plays a chime at once and flashes the square.", "Echo heard? Sound in time?"),
        TYPING("3/4 Typing", "Tap the field and type. Then copy and paste (phone: drag on it).", "All of it works?"),
        TOUCH("4/4 Touch and gamepad", "A white dot follows each finger. A gamepad moves the orange square.",
              "Dots under the fingers? The 4 corner marks visible?"),
        END("Results", "Please send a screenshot of this page.", "");

        private final String title;
        private final String help;
        private final String question;

        Step(String title, String help, String question)
        {
            this.title = title;
            this.help = help;
            this.question = question;
        }
    }

    private final GameContext context;
    private final Platform platform;
    private final RenderBackend backend;
    private final TextureStore textures;
    private final CommandBuffer commands;
    private final Audio audio;
    private final Supplier<String> device;
    private final Consumer<List<String>> report;
    private final Runnable finish;
    private final boolean quit;
    private final long[] works = new long[MAX_FRAMES];
    private long began;
    private long work;
    private final InputState input;
    private final UiInput ui = new UiInput();
    private final List<String> results = new ArrayList<>();
    private final long[] intervals = new long[MAX_FRAMES];
    private Step step = Step.AUTO;
    private Resources resources;
    private SheetGroup sheets;
    private BitmapFont font;
    private UiScreen screen;
    private CaveExample cave;
    private MaterialPanel panel;
    private ShadowPanel shadows;
    private DissolveExample orbs;
    private FlagExample flag;
    private int white;
    private ShortSound chime;
    private TextField field;
    private double time;
    private double clock;
    private double sinceChime;
    private double flash;
    private int scene;
    private int frames;
    private long last;
    private boolean checked;
    private boolean checking;
    private double squareX = WIDTH / 2.0;
    private double squareY = HEIGHT / 2.0;
    private int mostFingers;
    private boolean padSeen;
    private Supplier<String> devices = () -> "";
    private String plugged = "";
    private double sinceDevices;
    private int serial;
    private int header;

    /**
     * Shows on the last page what the system plugged, gamepads or not.
     *
     * @param plugged Tells the devices plugged, called on the thread of the game.
     * @return This test.
     */
    public TestKit withDevices(Supplier<String> plugged)
    {
        devices = plugged;
        return this;
    }

    /**
     * Creates the test.
     *
     * @param context The game.
     * @param device Tells the device and its graphics card, called once on the thread of the renderer.
     * @param report Gets the lines of the results, each time they change.
     * @param finish Waits until the graphics card has drawn, called on the thread of the renderer.
     * @param quit Whether the last page has a button that ends the program.
     */
    public TestKit(GameContext context, Supplier<String> device, Consumer<List<String>> report, Runnable finish, boolean quit)
    {
        this.finish = finish;
        this.context = context;
        this.device = device;
        this.report = report;
        this.quit = quit;
        platform = context.getPlatform();
        backend = context.getRenderer();
        textures = backend.getTextureStore();
        commands = context.getWiring().getCommands();
        audio = context.getAudio();
        input = new InputState(new BindingsBuilder().bind(UP, Key.UP)
                                                    .bind(DOWN, Key.DOWN)
                                                    .bind(LEFT_A, Key.LEFT, GamepadButton.DPAD_LEFT)
                                                    .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT)
                                                    .bind(CONFIRM, Key.ENTER)
                                                    .bind(BACK, Key.ESCAPE, Key.BACK)
                                                    .bind(POINTER, PointerButton.LEFT)
                                                    .bind(MOVE_X, GamepadAxis.LEFT_X)
                                                    .bind(MOVE_Y, GamepadAxis.LEFT_Y)
                                                    .bind(RUMBLE, GamepadButton.A)
                                                    .build());
        context.getDevice().attach(input);
        for (int i = 0; i < context.getGamepads().getGamepadCount(); i++)
        {
            context.getGamepads().getGamepad(i).attach(input);
        }
        context.getWiring().setLoopHook(this);
    }

    @Override
    public void enter()
    {
        final ClassLoader loader = TestKit.class.getClassLoader();
        final String root = "com/b3dgs/lionengine/examples";
        resources = new Resources(new ClassPathProvider(loader, root + "/ui/desktop"),
                                  new ClassPathProvider(loader, root + "/graphics"),
                                  new ClassPathProvider(loader, root + "/audio/sounds"));
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        font = new FontLoader(resources).load(sheets, new ResourceKey("fonts/proportional.fnt"));
        screen = new UiScreen(theme(), cache, textures);
        screen.setPlatform(platform);
        screen.setListener(this);
        white = textures.create(1, 1, new int[] {-1});
        cave = new CaveExample(backend);
        panel = new MaterialPanel(backend);
        shadows = new ShadowPanel(backend);
        orbs = new DissolveExample(backend, cache);
        flag = new FlagExample(textures);
        chime = new ShortSoundCache(resources).load(new ResourceKey("chime.wav"));
        String name;
        try
        {
            name = device.get();
        }
        catch (final RuntimeException exception)
        {
            name = "unknown device: " + exception;
        }
        for (final String line : name.split(", ", 2))
        {
            add(line);
        }
        add("Screen " + platform.getSurfaceWidth() + " x " + platform.getSurfaceHeight() + insets());
        header = results.size();
        open(Step.AUTO);
    }

    private static UiTheme theme(BitmapFont font)
    {
        return new UiTheme(font).withPadding(8)
                                .withTextColor(WidgetState.FOCUSED, YELLOW)
                                .withImage(WidgetState.NORMAL, new NineSlice(new ResourceKey("menu/frame.png"), 4, 4, 4, 4))
                                .withImage(WidgetState.FOCUSED,
                                           new NineSlice(new ResourceKey("menu/frame_focused.png"), 4, 4, 4, 4))
                                .withImage(WidgetState.PRESSED,
                                           new NineSlice(new ResourceKey("menu/frame_pressed.png"), 4, 4, 4, 4));
    }

    private UiTheme theme()
    {
        return theme(font);
    }

    private String insets()
    {
        final SafeArea area = platform.getCapability(SafeArea.class);
        return area == null ? ""
                            : ", edges " + area.getLeft() + " " + area.getTop() + " " + area.getRight() + " "
                              + area.getBottom();
    }

    private void add(String line)
    {
        results.add(line);
        report.accept(List.copyOf(results));
    }

    private void open(Step next)
    {
        if (screen.getEditedField() != null)
        {
            screen.endEdit();
        }
        step = next;
        clock = 0.0;
        final Page page = new Page(screen);
        switch (next)
        {
            case AUTO ->
            {
                scene = 0;
                frames = 0;
            }
            case SOUND ->
            {
                button(page, "dry", "No echo", LEFT, 70, 90);
                button(page, "hall", "Hall", LEFT + 100, 70, 90);
                button(page, "cave", "Cave", LEFT + 200, 70, 90);
            }
            case TYPING ->
            {
                field = new TextField("text " + serial++, "Text", 32);
                page.add(field);
                field.setBounds(LEFT, 40, 300, 22);
            }
            default ->
            {
                // Nothing but the answers.
            }
        }
        if (next == Step.END)
        {
            if (quit)
            {
                button(page, "quit", "Finish", 270, BUTTONS_Y, 90);
            }
            button(page, "again", "Start again", LEFT, BUTTONS_Y, 90);
        }
        else if (next != Step.AUTO)
        {
            button(page, "ok", "OK", 170, BUTTONS_Y, 60);
            button(page, "problem", "Problem", 235, BUTTONS_Y, 70);
            button(page, "skip", "Skip", 310, BUTTONS_Y, 50);
        }
        screen.closePages();
        screen.open(page);
    }

    private void button(Page page, String id, String label, int x, int y, int width)
    {
        final Button button = new Button(id + " " + serial++, label);
        page.add(button);
        button.setBounds(x, y, width, 20);
    }

    @Override
    public void onActivated(Widget widget)
    {
        switch (widget.getId().split(" ")[0])
        {
            case "dry" ->
            {
                audio.getGroup(MixerGroup.EFFECTS).setReverbSend(0.0);
                chime();
            }
            case "hall" -> echo(HALL);
            case "cave" -> echo(CAVE);
            case "ok" -> answer("OK");
            case "problem" -> answer("PROBLEM");
            case "skip" -> answer("skipped");
            case "again" ->
            {
                results.subList(header, results.size()).clear();
                checked = false;
                open(Step.AUTO);
            }
            case "quit" -> context.getWiring().stop();
            default ->
            {
                // The text field.
            }
        }
    }

    private void echo(Reverb reverb)
    {
        audio.setReverb(reverb);
        audio.getGroup(MixerGroup.EFFECTS).setReverbSend(0.6);
        chime();
    }

    /** Plays the chime now, by the timer or a button. */
    private void chime()
    {
        sinceChime = 0.0;
        audio.play(chime);
        flash = FLASH;
    }

    private void answer(String text)
    {
        String details = "";
        if (step == Step.TYPING)
        {
            details = ", typed \"" + field.getText() + "\"";
        }
        else if (step == Step.TOUCH)
        {
            details = ", " + mostFingers + " fingers, gamepad " + (padSeen ? "yes" : "no")
                      + (plugged.isEmpty() ? "" : ", plugged: " + plugged);
        }
        add(step.title.substring(4) + ": " + text + details);
        open(Step.values()[step.ordinal() + 1]);
    }

    @Override
    public void update(double seconds)
    {
        input.advance();
        MENU.fill(input, ui, true);
        time += seconds;
        cave.update(seconds);
        orbs.update(seconds);
        if (orbs.isGone())
        {
            orbs.update(-DissolveExample.DURATION);
        }
        flag.update(seconds);
        flash = Math.max(0.0, flash - seconds);
        if (step == Step.SOUND)
        {
            sinceChime += seconds;
            if (sinceChime >= CHIME)
            {
                chime();
            }
        }
        if (step == Step.TOUCH)
        {
            touch(seconds);
        }
        screen.update(ui, seconds);
    }

    private void touch(double seconds)
    {
        sinceDevices -= seconds;
        if (sinceDevices <= 0.0)
        {
            sinceDevices = 1.0;
            plugged = devices.get();
        }
        int fingers = 0;
        for (int i = 0; i < InputState.POINTERS; i++)
        {
            fingers += input.isPointerInside(i) ? 1 : 0;
        }
        mostFingers = Math.max(mostFingers, fingers);
        squareX = Math.clamp(squareX + input.getValue(MOVE_X) * 160.0 * seconds, 0.0, WIDTH - 12.0);
        squareY = Math.clamp(squareY + input.getValue(MOVE_Y) * 160.0 * seconds, 0.0, HEIGHT - 12.0);
        for (int i = 0; i < context.getGamepads().getGamepadCount(); i++)
        {
            final InputDevice pad = context.getGamepads().getGamepad(i);
            padSeen |= pad.isConnected();
            if (input.wasPressed(RUMBLE) && pad.isConnected() && pad.canRumble())
            {
                pad.rumble(1.0, 0.5, 0.3);
            }
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        if (step == Step.AUTO)
        {
            measure();
            if (step == Step.AUTO)
            {
                renderAuto();
            }
        }
        else if (step == Step.PICTURE)
        {
            renderPicture();
        }
        else if (step == Step.SOUND)
        {
            rectangle(LEFT, 105, 60, 60, flash > 0.0 ? YELLOW : 0xFF303848, LAYER);
        }
        else if (step == Step.TOUCH)
        {
            renderTouch();
        }
        else if (step == Step.END)
        {
            for (int i = 0; i < results.size(); i++)
            {
                final String line = results.get(i);
                final boolean bad = line.contains("PROBLEM") || line.contains("WRONG");
                font.draw(commands,
                          line,
                          RESULTS_LEFT,
                          TOP + 10 + i * LINE,
                          new TextStyle().layer(LAYER).tint(bad ? BAD : line.contains("OK") ? GOOD : -1));
            }
        }
        text(step.title, 8, YELLOW);
        text(step.help, 20, -1);
        if (!step.question.isEmpty())
        {
            text(step.question, BUTTONS_Y - 13, YELLOW);
        }
        screen.render(commands, LAYER);
    }

    private void text(String line, int y, int color)
    {
        font.draw(commands, line, LEFT, y, new TextStyle().tint(color).layer(LAYER));
    }

    private void rectangle(double x, double y, double width, double height, int color, int layer)
    {
        commands.add(white, 0, 0, 1, 1)
                .position((float) x, (float) y)
                .scale((float) width, (float) height)
                .tint(color)
                .layer(layer);
    }

    private void renderAuto()
    {
        if (!checked)
        {
            panel.render(commands, 20, 50);
            shadows.render(commands, 20, 110);
            checking = true;
        }
        else if (scene == 0)
        {
            sprites();
        }
        else if (scene == 1)
        {
            caves();
        }
        else
        {
            sprites();
            caves();
        }
    }

    private void sprites()
    {
        for (int i = 0; i < SPRITES; i++)
        {
            final double x = (i * 37 + time * (20 + i % 50)) % WIDTH;
            final double y = 40 + (i * 53 + time * (10 + i % 30)) % 150;
            commands.add(white, 0, 0, 1, 1)
                    .position((float) x, (float) y)
                    .scale(10.0f, 10.0f)
                    .rotation((float) (time * 90.0 + i))
                    .tint(0x80000000 | i * 0x050311 & 0xFFFFFF)
                    .layer(1);
        }
    }

    private void caves()
    {
        commands.setViewport(new Viewport(LEFT, 45, CaveExample.WIDTH, CaveExample.HEIGHT));
        cave.render(commands, 70.0f + (float) (Math.cos(time) * 30.0), 60.0f + (float) (Math.sin(time) * 30.0));
        commands.resetViewport();
    }

    private void renderPicture()
    {
        final int y = 45;
        commands.setViewport(new Viewport(LEFT, y, CaveExample.WIDTH, CaveExample.HEIGHT));
        final double x = Math.clamp(input.getPointerX(0) - LEFT, 0.0, CaveExample.WIDTH);
        final double row = Math.clamp(input.getPointerY(0) - y, 0.0, CaveExample.HEIGHT);
        cave.render(commands, (float) x, (float) row);
        commands.setViewport(new Viewport(LEFT + 175, y, 150, 120));
        orbs.render(commands);
        flag.render(commands, 60, 60);
        commands.resetViewport();
    }

    private void renderTouch()
    {
        double left = 0.0;
        double top = 0.0;
        double right = WIDTH;
        double bottom = HEIGHT;
        final SafeArea area = platform.getCapability(SafeArea.class);
        if (area != null)
        {
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            left = Math.max(left, geometry.toLogicalX(area.getLeft()));
            top = Math.max(top, geometry.toLogicalY(area.getTop()));
            right = Math.min(right, geometry.toLogicalX((double) platform.getSurfaceWidth() - area.getRight()));
            bottom = Math.min(bottom, geometry.toLogicalY((double) platform.getSurfaceHeight() - area.getBottom()));
        }
        rectangle(left, top, 8, 8, GOOD, MARKS);
        rectangle(right - 8, top, 8, 8, GOOD, MARKS);
        rectangle(left, bottom - 8, 8, 8, GOOD, MARKS);
        rectangle(right - 8, bottom - 8, 8, 8, GOOD, MARKS);
        rectangle(squareX, squareY, 12, 12, 0xFFFF8030, MARKS);
        for (int i = 0; i < InputState.POINTERS; i++)
        {
            if (input.isPointerInside(i))
            {
                rectangle(input.getPointerX(i) - 4, input.getPointerY(i) - 4, 8, 8, -1, MARKS);
            }
        }
        text("Fingers at once: " + mostFingers + "   Gamepad: " + (padSeen ? "seen (A: rumble)" : "none"), 60, SOFT);
        if (!plugged.isEmpty())
        {
            int line = 72;
            for (final String name : plugged.split("; "))
            {
                text("Plugged: " + name, line, SOFT);
                line += LINE;
            }
        }
    }

    @Override
    public void beforeRender()
    {
        began = System.nanoTime();
    }

    @Override
    public void afterRender()
    {
        if (step == Step.AUTO && checked)
        {
            finish.run();
            work = System.nanoTime() - began;
        }
        if (checking)
        {
            checking = false;
            clock += 1.0;
            if (clock >= 20.0)
            {
                checked = true;
                verify();
                last = 0L;
                clock = 0.0;
            }
        }
    }

    private void verify()
    {
        final int[] pixels = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, pixels);
        final String materials = MaterialPanel.check(pixels, WIDTH, 20, 50);
        final String cast = ShadowPanel.check(pixels, WIDTH, 20, 110);
        add("Shaders and meshes: " + (materials.isEmpty() ? "OK" : "WRONG " + materials));
        add("Shadows: " + (cast.isEmpty() ? "OK" : "WRONG " + cast));
    }

    private void measure()
    {
        if (!checked)
        {
            return;
        }
        final long now = System.nanoTime();
        if (last != 0L)
        {
            final double interval = (now - last) / 1.0e9;
            clock += interval;
            if (clock > WARM_SECONDS && frames < MAX_FRAMES)
            {
                intervals[frames] = now - last;
                works[frames] = work;
                frames++;
            }
        }
        last = now;
        if (clock >= SCENE_SECONDS + WARM_SECONDS)
        {
            final String[] names = {"3000 sprites", "Lights and shadows", "Both"};
            add(names[scene] + ": " + statistics());
            scene++;
            frames = 0;
            clock = 0.0;
            last = 0L;
            if (scene == names.length)
            {
                open(Step.PICTURE);
            }
        }
    }

    private String statistics()
    {
        if (frames == 0)
        {
            return "no frame";
        }
        long sum = 0L;
        for (int i = 0; i < frames; i++)
        {
            sum += intervals[i];
        }
        final long[] sorted = Arrays.copyOf(works, frames);
        Arrays.sort(sorted);
        return String.format(Locale.ROOT,
                             "%.0f images/s, %.2f ms each, slowest %.2f",
                             frames * 1.0e9 / sum,
                             sorted[frames / 2] / 1.0e6,
                             sorted[frames * 99 / 100] / 1.0e6);
    }

    @Override
    public void exit()
    {
        screen.close();
        cave.close();
        panel.close();
        shadows.close();
        orbs.close();
        flag.close();
        textures.release(white);
        sheets.release();
    }
}
