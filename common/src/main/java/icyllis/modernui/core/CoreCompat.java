package icyllis.modernui.core;

import icyllis.arc3d.engine.ContextOptions;
import icyllis.arc3d.engine.ImmediateContext;
import icyllis.arc3d.granite.GraniteUtil;
import icyllis.arc3d.granite.RecordingContext;
import icyllis.arc3d.opengl.GLUtil;
import icyllis.arc3d.vulkan.VKUtil;
import icyllis.arc3d.vulkan.VulkanBackendContext;
import icyllis.modernui.system.Arch;
import icyllis.modernui.system.Handler;
import icyllis.modernui.system.Looper;
import icyllis.modernui.view.View;
import com.ibm.icu.util.ULocale;
import java.util.Locale;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.ReadableByteChannel;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Re-implements the core GPU/thread bootstrap that ModernUI 3.13 exposed from
 * {@link Core}, on top of the 3.14 renderer/Arch APIs, for Minecraft integration.
 */
@SuppressWarnings("deprecation")
public final class CoreCompat {

    private static volatile ImmediateContext sImmediateContext;

    private CoreCompat() {
    }

    public static void initialize() {
        Arch.setMainThread();
    }

    public static void terminate() {
        synchronized (CoreCompat.class) {
            if (sImmediateContext != null) {
                sImmediateContext.unref();
                sImmediateContext = null;
            }
        }
    }

    public static boolean initOpenGL(@NonNull ContextOptions options) {
        synchronized (CoreCompat.class) {
            if (sImmediateContext != null) {
                if (sImmediateContext.getBackend() != 0) {
                    throw new IllegalStateException();
                }
                return true;
            }
            ImmediateContext ic = GLUtil.makeOpenGL(options);
            if (ic == null) {
                return false;
            }
            if (!GraniteUtil.init(ic)) {
                ic.unref();
                return false;
            }
            sImmediateContext = ic;
            Arch.setRenderThread(ic);
            return true;
        }
    }

    public static boolean initVulkan(@NonNull VulkanBackendContext context, @NonNull ContextOptions options) {
        synchronized (CoreCompat.class) {
            if (sImmediateContext != null) {
                if (sImmediateContext.getBackend() == 0) {
                    throw new IllegalStateException();
                }
                return true;
            }
            ImmediateContext ic = VKUtil.makeVulkan(context, options);
            if (ic == null) {
                return false;
            }
            if (!GraniteUtil.init(ic)) {
                ic.unref();
                return false;
            }
            sImmediateContext = ic;
            Arch.setRenderThread(ic);
            return true;
        }
    }

    public static void glSetupDebugCallback() {
    }

    public static void glShowCapsErrorDialog() {
    }

    public static Looper initUiThread() {
        Looper looper = Looper.myLooper();
        if (looper == null) {
            looper = Looper.prepare();
        }
        RecordingContext rc = null;
        ImmediateContext ic = sImmediateContext;
        if (ic != null) {
            rc = RecordingContext.makeRecordingContext(ic, new RecordingContext.Options());
            Objects.requireNonNull(rc);
        }
        Arch.setUiThread(rc);
        return looper;
    }

    public static void checkMainThread() {
        Arch.checkMainThread();
    }

    public static Thread getMainThread() {
        return Arch.getMainThread();
    }

    public static boolean isOnMainThread() {
        return Arch.isOnMainThread();
    }

    public static Handler getMainHandlerAsync() {
        return Arch.getMainHandlerAsync();
    }

    public static void postOnMainThread(@NonNull Runnable r) {
        Arch.postOnMainThread(r);
    }

    public static void executeOnMainThread(@NonNull Runnable r) {
        Arch.executeOnMainThread(r);
    }

    public static Executor getMainThreadExecutor() {
        return Arch.getMainThreadExecutor();
    }

    public static void flushMainCalls() {
    }

    public static void checkRenderThread() {
        Arch.checkRenderThread();
    }

    public static Thread getRenderThread() {
        return Arch.getRenderThread();
    }

    public static boolean isOnRenderThread() {
        return Arch.isOnRenderThread();
    }

    @NonNull
    public static ImmediateContext requireImmediateContext() {
        return Arch.requireImmediateContext();
    }

    @Nullable
    public static ImmediateContext peekImmediateContext() {
        return Arch.peekImmediateContext();
    }

    public static void checkUiThread() {
        Arch.checkUiThread();
    }

    public static Thread getUiThread() {
        return Arch.getUiThread();
    }

    public static boolean isOnUiThread() {
        return Arch.isOnUiThread();
    }

    @NonNull
    public static RecordingContext requireUiRecordingContext() {
        return Arch.requireUiRecordingContext();
    }

    @Nullable
    public static RecordingContext peekUiRecordingContext() {
        return Arch.peekUiRecordingContext();
    }

    public static Handler getUiHandler() {
        return Arch.getUiHandler();
    }

    public static Handler getUiHandlerAsync() {
        return Arch.getUiHandlerAsync();
    }

    public static void postOnUiThread(@NonNull Runnable r) {
        Arch.postOnUiThread(r);
    }

    public static void executeOnUiThread(@NonNull Runnable r) {
        Arch.executeOnUiThread(r);
    }

    public static Executor getUiThreadExecutor() {
        return Arch.getUiThreadExecutor();
    }

    public static long timeNanos() {
        return Core.timeNanos();
    }

    public static long timeMillis() {
        return Core.timeMillis();
    }

    public static ByteBuffer readIntoNativeBuffer(ReadableByteChannel channel) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocateDirect(8192);
        while (true) {
            int r = channel.read(buffer);
            if (r < 0) {
                break;
            }
            if (!buffer.hasRemaining()) {
                ByteBuffer bigger = ByteBuffer.allocateDirect(buffer.capacity() * 2);
                buffer.flip();
                bigger.put(buffer);
                buffer = bigger;
            }
        }
        return buffer;
    }

    public static ByteBuffer readIntoNativeBuffer(InputStream in) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocateDirect(8192);
        byte[] tmp = new byte[8192];
        int r;
        while ((r = in.read(tmp)) >= 0) {
            if (r == 0) {
                continue;
            }
            if (buffer.remaining() < r) {
                ByteBuffer bigger = ByteBuffer.allocateDirect(Math.max(buffer.capacity() * 2, buffer.position() + r));
                buffer.flip();
                bigger.put(buffer);
                buffer = bigger;
            }
            buffer.put(tmp, 0, r);
        }
        return buffer;
    }

    public static boolean openURI(@NonNull URI uri) {
        return Core.openURI(uri);
    }

    public static boolean openURI(@NonNull String uri) {
        return Core.openURI(uri);
    }

    public static int getLayoutDirectionFromLocale(@Nullable Locale locale) {
        if (locale != null && !locale.equals(Locale.ROOT)) {
            ULocale ulocale = ULocale.forLocale(locale);
            if (ulocale.isRightToLeft()) {
                return View.LAYOUT_DIRECTION_RTL;
            }
        }
        return View.LAYOUT_DIRECTION_LTR;
    }
}