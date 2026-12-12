package app.template.extension;

import android.os.Build;
import android.webkit.WebView;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.concurrent.Executor;

/**
 * Experimental WebView support-boundary bridge; not activated in the offline prototype.
 * Based on the AndroidX WebKit proxy boundary protocol (Apache-2.0):
 * https://github.com/androidx/androidx/tree/androidx-main/webkit/webkit
 */
public final class ExperimentalWebProxy {
    private ExperimentalWebProxy() {}

    /** The caller must keep WebView network loads blocked until onApplied runs. */
    public static void install(Runnable onApplied) throws Exception {
        if (Build.VERSION.SDK_INT < 28) throw new UnsupportedOperationException("WebView class loader unavailable");
        ClassLoader loader = ExperimentalWebProxy.class.getClassLoader();
        Class<?> factoryType = Class.forName("org.chromium.support_lib_boundary.WebViewProviderFactoryBoundaryInterface", false, loader);
        Class<?> proxyType = Class.forName("org.chromium.support_lib_boundary.ProxyControllerBoundaryInterface", false, loader);
        Class<?> glue = Class.forName("org.chromium.support_lib_glue.SupportLibReflectionUtil", false, WebView.getWebViewClassLoader());
        InvocationHandler factoryHandler = (InvocationHandler) glue.getDeclaredMethod("createWebViewProviderFactory").invoke(null);
        Object factory = Proxy.newProxyInstance(loader, new Class<?>[]{factoryType}, factoryHandler);
        String[] features = (String[]) factoryType.getMethod("getSupportedFeatures").invoke(factory);
        if (features == null || !Arrays.asList(features).contains("PROXY_OVERRIDE:3"))
            throw new UnsupportedOperationException("WebView proxy unsupported");
        InvocationHandler handler = (InvocationHandler) factoryType.getMethod("getProxyController").invoke(factory);
        Object controller = Proxy.newProxyInstance(loader, new Class<?>[]{proxyType}, handler);
        Executor executor = Runnable::run;
        proxyType.getMethod("setProxyOverride", String[][].class, String[].class, Runnable.class, Executor.class)
            .invoke(controller, new String[][]{{"*", "http://127.0.0.1:19283"}}, new String[]{"<-loopback>"}, onApplied, executor);
    }
}
