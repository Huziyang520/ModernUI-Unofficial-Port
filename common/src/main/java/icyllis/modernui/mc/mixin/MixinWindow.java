/*
 * Modern UI.
 * Copyright (C) 2019-2023 BloCamLimb. All rights reserved.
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

import com.mojang.blaze3d.platform.*;
import icyllis.modernui.ModernUI;
import icyllis.modernui.graphics.MathUtil;
import icyllis.modernui.mc.ModernUIClient;
import icyllis.modernui.mc.ModernUIMod;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.util.DisplayMetrics;
import org.lwjgl.system.Platform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(Window.class)
public abstract class MixinWindow {

    @Shadow
    private int guiScale;

    @Shadow
    public abstract int getWidth();

    @Shadow
    public abstract int getHeight();

    @Shadow
    @Nullable
    public abstract Monitor findBestMonitor();

    /**
     * @author BloCamLimb
     * @reason Make GUI scale not limited to even numbers when forceUnicode = true
     */
    @Inject(method = "calculateScale", at = @At("HEAD"), cancellable = true)
    public void onCalculateScale(int guiScaleIn, boolean forceUnicode, CallbackInfoReturnable<Integer> ci) {
        int r = MuiModApi.calcGuiScales((Window) (Object) this);
        ci.setReturnValue(guiScaleIn > 0 ? MathUtil.clamp(guiScaleIn, r >> 8 & 0xf, r & 0xf) : r >> 4 & 0xf);
    }

    @Inject(method = "setGuiScale", at = @At("HEAD"))
    private void onSetGuiScale(int scaleFactor, CallbackInfo ci) {
        int oldScale = (int) guiScale;
        int newScale = (int) scaleFactor;

        DisplayMetrics metrics = new DisplayMetrics();
        metrics.setToDefaults();

        metrics.widthPixels = getWidth();
        metrics.heightPixels = getHeight();

        // the base scale is 2x, so divide by 2
        metrics.density = newScale * 0.5f;
        metrics.densityDpi = (int) (metrics.density * DisplayMetrics.DENSITY_DEFAULT);
        metrics.scaledDensity = ModernUIClient.sFontScale * metrics.density;

        Monitor monitor = findBestMonitor();
        if (monitor != null) {
            // physical DPI is usually not necessary...
            // MC 26.3: Monitor is a record that exposes the physical size via w()/h(),
            // replacing the removed GLFW.glfwGetMonitorPhysicalSize call.
            int w = monitor.w(), h = monitor.h();
            if (w > 0 && h > 0) {
                VideoMode mode = monitor.currentMode();
                metrics.xdpi = 25.4f * mode.getWidth() / w;
                metrics.ydpi = 25.4f * mode.getHeight() / h;
            }
        }
        var ctx = ModernUI.getInstance();
        if (ctx != null) {
            var res = ctx.getResources();
            var dm = res.getDisplayMetrics();
            dm.widthPixels = metrics.widthPixels;
            dm.heightPixels = metrics.heightPixels;
            dm.density = metrics.density;
            dm.densityDpi = metrics.densityDpi;
            dm.scaledDensity = metrics.scaledDensity;
            dm.xdpi = metrics.xdpi;
            dm.ydpi = metrics.ydpi;
            res.updateDisplaySize(metrics.widthPixels, metrics.heightPixels);
        }

        MuiModApi.dispatchOnWindowResize(getWidth(), getHeight(), newScale, oldScale);
    }
}
