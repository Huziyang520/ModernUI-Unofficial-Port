/*
 * Modern UI.
 * Copyright (C) 2026 BloCamLimb. All rights reserved.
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

package icyllis.modernui.mc;

import icyllis.modernui.ModernUI;
import icyllis.modernui.core.CoreCompat;
import icyllis.modernui.material.MaterialTheme;
import icyllis.modernui.resources.AssetManager;
import icyllis.modernui.resources.AssetPack;
import icyllis.modernui.resources.Resources;
import icyllis.modernui.system.Handler;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.jetbrains.annotations.ApiStatus;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@ApiStatus.Internal
public class ResourcesStore implements PreparableReloadListener {

    private static final ResourcesStore INSTANCE = new ResourcesStore();

    private volatile Map<String, AssetPack> mPacksByMod = Collections.emptyMap();

    private ResourcesStore() {
    }

    public static ResourcesStore getInstance() {
        return INSTANCE;
    }

    /**
     * Called when resources reloaded.
     */
    @Nonnull
    @Override
    public CompletableFuture<Void> reload(@Nonnull SharedState currentReload,
                                          @Nonnull Executor preparationExecutor,
                                          @Nonnull PreparationBarrier preparationBarrier,
                                          @Nonnull Executor reloadExecutor) {
        final Map<String, AssetPack> oldPacks = mPacksByMod;
        return CompletableFuture.supplyAsync(() -> {
                    var listeners = MuiModApi.snapOnUpdateLoaderListeners();
                    var result = new HashMap<String, AssetPack>();

                    for (var e : listeners) {
                        var modid = e.getKey();
                        var newPack = e.getValue().onUpdateLoader(oldPacks.get(modid), currentReload.resourceManager());
                        if (newPack != null) {
                            result.put(modid, newPack);
                        }
                    }

                    return result;
                }, preparationExecutor)
                .thenCompose(preparationBarrier::wait)
                .thenAcceptAsync(r -> {
                    Handler handler = CoreCompat.getUiHandlerAsync();
                    if (r.equals(oldPacks)) {
                        if (handler != null) {
                            handler.post(() -> Config.CLIENT.applyTheme(false));
                        }
                        return;
                    }
                    mPacksByMod = r;
                    if (handler != null) {
                        handler.post(() -> {
                            var ab = new AssetManager.Builder();
                            ab.addAssetPack(MaterialTheme.getAssetPack());
                            r.values().forEach(ab::addAssetPack);

                            var old = ModernUI.getInstance().getResources();
                            var resources = new Resources(ab.build(), old.getDisplayMetrics());
                            ModernUIClient.getInstance().setResources(resources);
                            Config.CLIENT.applyTheme(true);
                        });
                    }
                }, reloadExecutor);
    }
}
