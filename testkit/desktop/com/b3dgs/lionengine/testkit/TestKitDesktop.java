package com.b3dgs.lionengine.testkit;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.lwjgl.opengl.GL11C;

import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.material.DissolveShader;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;

/** Runs the hardware test on a computer and writes its results in the file given. */
public final class TestKitDesktop
{
    private TestKitDesktop()
    {
        super();
    }

    /**
     * Starts the test.
     *
     * @param args The file of the results.
     */
    public static void main(String[] args)
    {
        final Path file = Path.of(args[0]);
        LwjglLauncher.launch(LaunchOptions.of("LionEngine hardware test", TestKit.WIDTH, TestKit.HEIGHT)
                                          .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                                          .withCommandCapacity(8192)
                                          .withShaders(DissolveShader.createResources()),
                             context -> new TestKit(context, TestKitDesktop::describe, lines -> write(file, lines), GL11C::glFinish, true));
    }

    private static String describe()
    {
        return System.getProperty("os.name") + " " + System.getProperty("os.arch") + ", "
               + GL11C.glGetString(GL11C.GL_RENDERER) + ", OpenGL " + String.valueOf(GL11C.glGetString(GL11C.GL_VERSION)).split(" ")[0];
    }

    private static void write(Path file, List<String> lines)
    {
        try
        {
            Files.write(file, lines);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }
}
