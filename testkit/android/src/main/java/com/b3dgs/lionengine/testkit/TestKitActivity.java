package com.b3dgs.lionengine.testkit;

import android.opengl.GLES20;
import android.os.Build;
import android.util.Log;
import android.view.InputDevice;

import java.util.Locale;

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

    /** What Android sees plugged: the name, the identifiers and the kind of each device that is not part of the phone. */
    private static String plugged()
    {
        final StringBuilder text = new StringBuilder();
        for (final int id : InputDevice.getDeviceIds())
        {
            final InputDevice device = InputDevice.getDevice(id);
            if (device != null && !device.isVirtual() && (Build.VERSION.SDK_INT < 29 || device.isExternal()))
            {
                final int sources = device.getSources();
                final boolean pad = (sources & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                                    || (sources & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
                text.append(text.length() == 0 ? "" : "; ")
                    .append(device.getName())
                    .append(String.format(Locale.ROOT, " %04x:%04x %s", device.getVendorId(), device.getProductId(),
                                          pad ? "gamepad" : "not a gamepad, " + Integer.toHexString(sources)));
            }
        }
        return text.length() == 0 ? "nothing" : text.toString();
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
                           false).withDevices(TestKitActivity::plugged);
    }
}
