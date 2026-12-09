package icyllis.modernui.mc.text;

import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureHandle;

/**
 * Replacement for the texture base that MC 26.4 removed: owns a GPU texture, its view
 * and its sampler, and exposes them as a {@link TextureHandle}.
 */
public abstract class MuiTexture implements TextureHandle {

    protected GpuTexture texture;
    protected GpuTextureView textureView;
    protected GpuSampler sampler;

    public GpuTexture getTexture() {
        return texture;
    }

    public GpuTextureView getTextureView() {
        return textureView;
    }

    @Override
    public GpuTextureView textureView() {
        return textureView;
    }

    @Override
    public GpuSampler sampler() {
        return sampler;
    }

    public boolean isClosed() {
        return texture == null || texture.isClosed();
    }

    public void close() {
        if (textureView != null) {
            textureView.close();
            textureView = null;
        }
        if (texture != null) {
            texture.close();
            texture = null;
        }
    }
}
