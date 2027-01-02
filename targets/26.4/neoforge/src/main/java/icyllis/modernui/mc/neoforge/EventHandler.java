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

package icyllis.modernui.mc.neoforge;

import com.mojang.blaze3d.platform.InputConstants;

import icyllis.modernui.ModernUI;
import icyllis.modernui.core.CoreCompat;
import icyllis.modernui.mc.ModernUIMod;
import icyllis.modernui.mc.StillAlive;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nonnull;

/**
 * Handles game server or client events from Forge event bus
 */
@EventBusSubscriber(modid = ModernUI.ID)
final class EventHandler {

    @SubscribeEvent
    static void onRightClickItem(@Nonnull PlayerInteractEvent.RightClickItem event) {
        if (ModernUIMod.sDevelopment) {
            final boolean diamond;
            if (event.getSide().isServer() && ((diamond = event.getItemStack().is(Items.DIAMOND))
                    || event.getItemStack().is(Items.EMERALD))) {
                if (event.getEntity().isShiftKeyDown()) {
                    // 26.4 folded the extra-data writer into MenuProvider itself.
                    event.getEntity().openMenu(new MenuProvider() {
                        @Nonnull
                        @Override
                        public Component getDisplayName() {
                            return CommonComponents.EMPTY;
                        }

                        @Override
                        public AbstractContainerMenu createMenu(int containerId,
                                                                @Nonnull Inventory inventory,
                                                                @Nonnull Player player) {
                            return new TestContainerMenu(containerId, inventory, player);
                        }

                        @Override
                        public void writeClientSideData(@Nonnull AbstractContainerMenu menu,
                                                        @Nonnull RegistryFriendlyByteBuf buffer) {
                            buffer.writeBoolean(diamond);
                        }
                    });
                }
            }
        }
    }

    /**
     * Handles game client events from Forge event bus
     */
    @EventBusSubscriber(modid = ModernUI.ID, value = Dist.CLIENT)
    static class Client {

        static {
            assert (FMLEnvironment.getDist().isClient());
        }

        private Client() {
        }

        @SubscribeEvent
        static void onRenderFramePre(@Nonnull RenderFrameEvent.Pre event) {
            CoreCompat.flushMainCalls();
            StillAlive.tick();
        }

        @SubscribeEvent
        static void onRenderFramePost(@Nonnull RenderFrameEvent.Post event) {
            CoreCompat.flushMainCalls();
            StillAlive.tick();
        }
    }

    static class ClientDebug {

        static {
            assert (FMLEnvironment.getDist().isClient());
        }

        private ClientDebug() {
        }
    }
}
