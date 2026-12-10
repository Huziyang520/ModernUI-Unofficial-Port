/*
 * Modern UI.
 * Copyright (C) 2019-2024 BloCamLimb. All rights reserved.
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

import icyllis.modernui.mc.BlurHandler;
import icyllis.modernui.mc.UIManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds the configured blur radius into vanilla's blur pass.
 */
@Mixin(GameRenderer.class)
public class MixinGameRenderer {

    @Shadow
    @Final
    private GameRenderState gameRenderState;

    // MC 26.4 renamed the post-chain screen quad shader, so the Modern UI gaussian post chain cannot be
    // built anymore; vanilla's own blur runs instead (do not cancel processBlurEffect).

    @ModifyArg(method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update" +
                    "(IIDJFILnet/minecraft/world/phys/Vec3;Z)V"),
            index = 5)
    private int onGetBlurRadius(int option) {
        return BlurHandler.INSTANCE.getBlurRadius(option);
    }

    // MC 26.2: GameRenderer.extractGui was removed in the new render pipeline.
    // UI extraction now lives in GuiRenderer; this hook is disabled.
    /*@Inject(method = "extractGui",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getToastManager()" +
                    "Lnet/minecraft/client/gui/components/toasts/ToastManager;"))
    private void onRenderToasts(DeltaTracker deltaTracker, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) {
        UIManager.getInstance().renderAbove(gameRenderState.guiRenderState);
    }
*/
}
