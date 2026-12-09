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

import icyllis.modernui.mc.IModernGuiGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the hovered stack so the tooltip renderer can look it up.
 * <p>
 * MC 26.4 moved slot rendering into {@link SlotWidget}; there is no screen-level hovered
 * slot or extractTooltip method left to hook.
 */
@Mixin(SlotWidget.class)
public abstract class MixinSlotWidget {

    @Shadow
    public abstract Slot slot();

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"))
    private void modernUI_MC$preExtractTooltip(GuiGraphicsExtractor gr, CallbackInfo ci) {
        Slot slot = slot();
        if (slot != null && slot.hasItem()) {
            ((IModernGuiGraphics) gr).modernUI_MC$setTooltipStack(slot.getItem());
        }
    }

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("RETURN"))
    private void modernUI_MC$postExtractTooltip(GuiGraphicsExtractor gr, CallbackInfo ci) {
        ((IModernGuiGraphics) gr).modernUI_MC$setTooltipStack(ItemStack.EMPTY);
    }
}
