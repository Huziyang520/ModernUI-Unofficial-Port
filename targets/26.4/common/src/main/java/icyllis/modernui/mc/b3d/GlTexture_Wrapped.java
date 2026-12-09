package icyllis.modernui.mc.b3d;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.opengl.GlConst;
import icyllis.arc3d.core.SharedPtr;
import icyllis.modernui.mc.ModernUIMod;

import javax.annotation.Nonnull;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/**
 * Wraps an Arc3D OpenGL texture as a Blaze3D {@link GpuTexture} without copying pixels.
 * <p>
 * MC 26.4 made {@code GlDevice}, {@code GlTexture} and {@code FrameBufferCache} package-private
 * and removed the public wrapping path, so the concrete texture is built reflectively. The
 * wrapper never closes that texture: its GL name belongs to Arc3D. Ref-counting is done on the
 * Arc3D owner instead.
 */
public class GlTexture_Wrapped {

    public icyllis.arc3d.opengl.GLTexture source;

    public final GpuTexture delegate;

    private boolean closed;

    public GlTexture_Wrapped(@Nonnull @SharedPtr icyllis.arc3d.opengl.GLTexture source) {
        this.source = source;
        this.delegate = wrap(source);
    }

    private static GpuTexture wrap(icyllis.arc3d.opengl.GLTexture source) {
        try {
            Object frontend = RenderSystem.getDevice();
            Field backendField = frontend.getClass().getDeclaredField("backend");
            backendField.setAccessible(true);
            Object backend = backendField.get(frontend);
            Class<?> glDeviceClass = Class.forName("com.mojang.renderpearl.backend.opengl.GlDevice");
            if (glDeviceClass.isInstance(backend)) {
                int usage = GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING
                        | (source.isRenderable() ? GpuTexture.USAGE_RENDER_ATTACHMENT : 0);
                GpuFormat format = source.getGLFormat() == GlConst.GL_RGBA8
                        ? GpuFormat.RGBA8_UNORM : GpuFormat.R8_UNORM;
                Class<?> fboCacheClass = Class.forName(
                        "com.mojang.renderpearl.backend.opengl.FrameBufferCache");
                Object fboCache = glDeviceClass.getMethod("frameBufferCache").invoke(backend);
                Constructor<?> ctor = Class.forName("com.mojang.renderpearl.backend.opengl.GlTexture")
                        .getDeclaredConstructor(glDeviceClass, int.class, String.class, GpuFormat.class,
                                int.class, int.class, int.class, int.class, int.class, fboCacheClass);
                ctor.setAccessible(true);
                return (GpuTexture) ctor.newInstance(backend, usage, source.getLabel(), format,
                        source.getWidth(), source.getHeight(), 1, source.getMipLevelCount(),
                        source.getHandle(), fboCache);
            }
            ModernUIMod.LOGGER.error("Cannot wrap the Arc3D GUI texture: the GPU backend is not OpenGL");
        } catch (Throwable t) {
            ModernUIMod.LOGGER.error("Failed to wrap the Arc3D GUI texture", t);
        }
        return null;
    }

    // Re-acquire the Arc3D ownership when the same wrapper is reused across frames.
    public void touch() {
        if (closed) {
            closed = false;
            source.ref();
        }
    }

    public void close() {
        if (!closed && source != null) {
            closed = true;
            source.unref();
        }
    }
}
