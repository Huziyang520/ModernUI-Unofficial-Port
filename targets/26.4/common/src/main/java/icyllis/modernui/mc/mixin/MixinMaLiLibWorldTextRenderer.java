/*
 * Modern UI.
 * Copyright (C) 2019-2026 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */

package icyllis.modernui.mc.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import icyllis.modernui.mc.text.GlyphManager;
import icyllis.modernui.mc.text.TextRenderType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Unique;

/**
 * MaLiLib's text plate renderer copies glyph textures but selects its own plain text pipeline,
 * which samples ModernUI's distance field as alpha. Use the glyph's own pipeline for our atlas.
 */
@Pseudo
@Mixin(targets = "fi.dy.masa.malilib.render.text.MaLiLibWorldTextRenderer", remap = false)
public abstract class MixinMaLiLibWorldTextRenderer {

    @Invoker("selectColor")
    protected abstract RenderPipeline modernui$selectColor(Font.DisplayMode mode);

    @Invoker("selectGrayscale")
    protected abstract RenderPipeline modernui$selectGrayscale(Font.DisplayMode mode);

    @Redirect(method = "acceptRenderable",
            at = @At(value = "INVOKE", target = "Lfi/dy/masa/malilib/render/text/MaLiLibWorldTextRenderer;" +
                    "selectColor(Lnet/minecraft/client/gui/Font$DisplayMode;)Lcom/mojang/blaze3d/pipeline/RenderPipeline;"),
            require = 0)
    private RenderPipeline modernui$redirectSelectColor(Font.DisplayMode mode, TextRenderable renderable) {
        RenderPipeline pipeline = modernui$sdfPipeline(renderable, mode);
        return pipeline != null ? pipeline : modernui$selectColor(mode);
    }

    @Redirect(method = "acceptRenderable",
            at = @At(value = "INVOKE", target = "Lfi/dy/masa/malilib/render/text/MaLiLibWorldTextRenderer;" +
                    "selectGrayscale(Lnet/minecraft/client/gui/Font$DisplayMode;)Lcom/mojang/blaze3d/pipeline/RenderPipeline;"),
            require = 0)
    private RenderPipeline modernui$redirectSelectGrayscale(Font.DisplayMode mode, TextRenderable renderable) {
        RenderPipeline pipeline = modernui$sdfPipeline(renderable, mode);
        return pipeline != null ? pipeline : modernui$selectGrayscale(mode);
    }

    @Unique
    private static RenderPipeline modernui$sdfPipeline(TextRenderable renderable, Font.DisplayMode mode) {
        RenderType type = renderable.renderType(mode);
        if (type == TextRenderType.getOrCreate(GlyphManager.FONT_SHEET, mode, true)) {
            return ((AccessRenderType) type).modernui$getNonOitPipeline();
        }
        return null;
    }
}
