package app.imotion;

import android.util.Log;
import androidx.annotation.NonNull;
import io.github.libxposed.api.XposedModule;

/**
 * Initial Modern Xposed entry point.
 * Intentionally does not hook system_server, SystemUI, or third-party apps yet.
 */
public final class MotionModule extends XposedModule {
    private static final String TAG = "iMotion";

    @Override
    public void onModuleLoaded(@NonNull ModuleLoadedParam param) {
        log(Log.INFO, TAG, "iMotion module loaded in " + param.getProcessName());
        log(Log.INFO, TAG, "Framework: " + getFrameworkName()
                + " / API " + getApiVersion());
        log(Log.INFO, TAG, "Safe bootstrap only: no system animation hooks are active.");
    }
}
