package com.b3dgs.lionengine.testkit;

import org.robovm.apple.uikit.UIDevice;
import org.robovm.rt.bro.Bro;
import org.robovm.rt.bro.annotation.Bridge;
import org.robovm.rt.bro.annotation.Library;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.material.DissolveShader;
import com.b3dgs.lionengine.launcher.ios.GameApplication;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ios.IosLogSink;
import com.b3dgs.lionengine.runtime.Scene;

/** Runs the hardware test on an iPhone or an iPad; its results go to the system log too. */
public final class TestKitIos extends GameApplication
{
    /** Creates the application. */
    public TestKitIos()
    {
        super();
    }

    /**
     * Starts the application.
     *
     * @param arguments The arguments.
     */
    public static void main(String[] arguments)
    {
        launch(arguments, TestKitIos.class);
    }

    private static String describe()
    {
        final UIDevice device = UIDevice.getCurrentDevice();
        return device.getModel() + ", " + device.getSystemName() + " " + device.getSystemVersion();
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine hardware test", TestKit.WIDTH, TestKit.HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withCommandCapacity(8192)
                            .withShaders(DissolveShader.createResources())
                            .withLog(new Log(new IosLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        final Log log = new Log(new IosLogSink());
        return new TestKit(context,
                           TestKitIos::describe,
                           lines -> log.log(LogLevel.INFO, "testkit: " + lines.get(lines.size() - 1)),
                           Gl::glFinish,
                           false);
    }

    /** The function of the system that waits for the graphics card. */
    @Library("OpenGLES")
    private static final class Gl
    {
        static
        {
            Bro.bind(Gl.class);
        }

        private Gl()
        {
            super();
        }

        @Bridge
        static native void glFinish();
    }
}
