package com.b3dgs.lionengine.testkit;

import android.opengl.GLES20;
import android.os.Build;
import android.util.Log;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.examples.material.DissolveShader;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.runtime.Scene;

/** Runs the hardware test on a phone; its results go to the log too (tag testkit). */
public final class TestKitActivity extends GameActivity
{
    /** Creates the activity. */
    public TestKitActivity()
    {
        super();
    }

    private static String describe()
    {
        return Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", "
               + GLES20.glGetString(GLES20.GL_RENDERER);
    }

    @Override
    protected LaunchOptions createOptions()
    {
        return LaunchOptions.of("LionEngine hardware test", TestKit.WIDTH, TestKit.HEIGHT)
                            .withDisplay(DisplayRequest.of(ScreenMode.FULL_WINDOW))
                            .withCommandCapacity(8192)
                            .withShaders(DissolveShader.createResources())
                            .withLog(new com.b3dgs.lionengine.Log(new AndroidLogSink()));
    }

    @Override
    public Scene create(GameContext context)
    {
        return new TestKit(context,
                           TestKitActivity::describe,
                           lines -> Log.i("testkit", lines.get(lines.size() - 1)),
                           GLES20::glFinish,
                           false);
    }
}
