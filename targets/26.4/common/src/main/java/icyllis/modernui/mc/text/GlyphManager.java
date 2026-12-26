/*
 * Modern UI.
 * Copyright (C) 2020-2025 BloCamLimb. All rights reserved.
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

package icyllis.modernui.mc.text;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Transparency;
import icyllis.arc3d.engine.Engine;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.graphics.Bitmap;
import icyllis.modernui.graphics.BitmapFactory;
import icyllis.modernui.graphics.text.EmojiFont;
import icyllis.modernui.graphics.text.Font;
import icyllis.modernui.graphics.text.FontCollection;
import icyllis.modernui.graphics.text.OutlineFont;
import icyllis.modernui.mc.ModernUIMod;
import icyllis.modernui.mc.text.mixin.AccessFontManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;

import static icyllis.modernui.mc.ModernUIMod.LOGGER;

/**
 * Manages all glyphs, font atlases, measures glyph metrics and draw them of
 * different sizes and styles, and upload them to generated OpenGL textures.
 *
 * @see ModernFontAtlas
 * @see FontCollection
 * @see icyllis.arc3d.granite.GlyphAtlasManager
 */
public class GlyphManager {

    public static final Marker MARKER = MarkerManager.getMarker("Glyph");

    public static final Identifier FONT_SHEET = ModernUIMod.location("textures/atlas/font.png");
    public static final Identifier COMPAT_FONT_SHEET = ModernUIMod.location("textures/atlas/compat_font.png");
    public static final Identifier EMOJI_SHEET = ModernUIMod.location("textures/atlas/emoji.png");
    public static final Identifier BITMAP_SHEET = ModernUIMod.location("textures/atlas/bitmap.png");

    /**
     * The width in pixels of a transparent border between individual glyphs in the atlas.
     * This border keeps neighboring glyphs from "bleeding through" when mipmap used.
     * <p>
     * Additional notes: two pixels because we may use SDF to stroke.
     */
    public static final int GLYPH_BORDER = 2;

    /**
     * We only allow glyphs with a maximum of 256x256 pixels to be uploaded to the atlas.
     * This value must be less than {@link ModernFontAtlas#CHUNK_SIZE}.
     */
    public static final int IMAGE_SIZE = 256;

    /**
     * How far the distance stored in one font atlas texel can reach, in texels. The A8 atlas
     * holds a signed distance field, so the text shaders can rebuild the outline at any scale
     * instead of relying on the antialiasing of the source bitmap. A wider spread covers a
     * larger band around the edge but must not exceed {@link #GLYPH_BORDER}, which is the empty
     * margin kept around every glyph.
     */
    public static final float SDF_SPREAD = 2.0f;

    /**
     * Radius searched for the nearest pixel of the other side of the outline. Must stay
     * greater than {@link #SDF_SPREAD} so the field is exact inside the useful band.
     */
    private static final int SDF_SEARCH_RADIUS = 3;

    /**
     * Transparent (alpha zero) black background color for use with BufferedImage.clearRect().
     */
    private static final Color BG_COLOR = new Color(0, 0, 0, 0);

    /**
     * Config values.
     * Bitmap-like fonts, with anti aliasing and high precision OFF.
     * This may require additional reviews on pixel alignment.
     */
    public static volatile boolean sAntiAliasing = true;
    public static volatile boolean sFractionalMetrics = true;

    /**
     * Emoji font design.
     */
    public static final int EMOJI_SIZE = 72;
    public static final int EMOJI_ASCENT = 56;
    public static final int EMOJI_SPACING = 4;
    public static final int EMOJI_BASE = 64;

    /**
     * The global instance.
     */
    private static volatile GlyphManager sInstance;

    private ModernFontAtlas mFontAtlas;
    private ModernFontAtlas mCompatFontAtlas;
    private boolean mCompatFontAtlasHadView;
    private boolean mCompatFontCacheInvalidated;
    private ModernFontAtlas mEmojiAtlas;
    private ModernFontAtlas mBitmapAtlas;
    //private GLDevice mDevice;

    /**
     * Font (with size and style) to int key.
     */
    private HashMap<java.awt.Font, GlyphStrike> mFontTable = new HashMap<>();
    private final Function<java.awt.Font, GlyphStrike> mFontTableMapper =
            f -> new GlyphStrike(mFontTable.size() + 1);

    private final Object2IntOpenHashMap<EmojiFont> mEmojiFontTable = new Object2IntOpenHashMap<>();
    private final ToIntFunction<EmojiFont> mEmojiFontTableMapper =
            f -> mEmojiFontTable.size() + 1;

    /**
     * Emoji glyph IDs that were requested but have no image in the emoji map, so a warning is
     * logged once per glyph instead of every frame.
     */
    private final IntOpenHashSet mMissingEmojiGlyphs = new IntOpenHashSet();

    private HashMap<BitmapFont, GlyphStrike> mBitmapFontTable = new HashMap<>();
    private final Function<BitmapFont, GlyphStrike> mBitmapFontTableMapper =
            f -> new GlyphStrike(mBitmapFontTable.size() + 1);

    private static class GlyphStrike {

        final int mStrikeId; // by font face, style, font size; AA setting is global
        /**
         * For obfuscated char rendering.
         * Map from standard width to a set of pointers to glyphs that
         * have the same pixel width (for outline fonts),
         * or have the same advance (for Minecraft bitmap fonts).
         * The number of glyphs in each set can be dynamically changed.
         */
        final Int2ObjectOpenHashMap<FastCharSet> mFastCharMap = new Int2ObjectOpenHashMap<>(1);
        /**
         * Preload some random characters or glyphs in case there is no glyphs to sample.
         */
        boolean mPreloadedFastChars = false;

        GlyphStrike(int strikeId) {
            mStrikeId = strikeId;
        }
    }

    /**
     * Draw a single glyph onto this image and then loaded from here into an OpenGL texture.
     */
    private BufferedImage mImage;

    /**
     * The Graphics2D associated with glyph image and used for bit blit.
     */
    private Graphics2D mGraphics;

    /**
     * Intermediate data array for use with image.
     */
    private int[] mImageData;

    /**
     * A direct buffer used for loading the pre-rendered glyph images into OpenGL textures.
     */
    private ByteBuffer mImageBuffer;

    //private ByteBuffer mEmojiBuffer;

    private long mLastPurgeNanos;

    private final CopyOnWriteArrayList<Consumer<AtlasInvalidationInfo>> mAtlasInvalidationCallbacks
            = new CopyOnWriteArrayList<>();

    /**
     * Called when atlas resize or evict entries
     *
     * @param maskFormat type of atlas, {@link Engine#MASK_FORMAT_A8}
     * @param resize     true=texture resize, false=evict
     */
    public record AtlasInvalidationInfo(int maskFormat, boolean resize) {
    }

    private FontManager mVanillaFontManager;

    private GlyphManager() {
        // init
        reload();
    }

    @Nonnull
    public static GlyphManager getInstance() {
        if (sInstance == null) {
            synchronized (GlyphManager.class) {
                if (sInstance == null) {
                    sInstance = new GlyphManager();
                }
            }
        }
        return sInstance;
    }

    public void injectFontManager(@Nonnull FontManager manager) {
        mVanillaFontManager = manager;
    }

    @RenderThread
    public void closeAtlases() {
        if (mFontAtlas != null) {
            mFontAtlas.close();
            Minecraft.getInstance().getTextureManager().release(FONT_SHEET);
        }
        if (mCompatFontAtlas != null) {
            mCompatFontAtlas.close();
            Minecraft.getInstance().getTextureManager().release(COMPAT_FONT_SHEET);
        }
        if (mEmojiAtlas != null) {
            mEmojiAtlas.close();
            Minecraft.getInstance().getTextureManager().release(EMOJI_SHEET);
        }
        if (mBitmapAtlas != null) {
            mBitmapAtlas.close();
            Minecraft.getInstance().getTextureManager().release(BITMAP_SHEET);
        }
        mFontAtlas = null;
        mCompatFontAtlas = null;
        mCompatFontAtlasHadView = false;
        mCompatFontCacheInvalidated = false;
        mEmojiAtlas = null;
        mBitmapAtlas = null;
    }

    /**
     * Reload the glyph manager, clear all created textures.
     */
    @RenderThread
    public void reload() {
        closeAtlases();
        mFontTable.values().forEach(s -> s.mFastCharMap.clear());
        mFontTable.clear();
        mFontTable = new HashMap<>();
        mEmojiFontTable.clear();
        mEmojiFontTable.trim();
        mBitmapFontTable.values().forEach(s -> s.mFastCharMap.clear());
        mBitmapFontTable.clear();
        mBitmapFontTable = new HashMap<>();
        allocateImage();
    }

    /**
     * Given a font, perform full text layout/shaping and create a new GlyphVector for a text.
     *
     * @param text  the U16 text to layout
     * @param start the offset into text at which to start the layout
     * @param limit the (offset + length) at which to stop performing the layout
     * @param isRtl whether the text should layout right-to-left
     * @return the newly laid-out GlyphVector
     */
    @Nonnull
    public GlyphVector layoutGlyphVector(@Nonnull java.awt.Font awtFont, @Nonnull char[] text,
                                         int start, int limit, boolean isRtl) {
        return awtFont.layoutGlyphVector(mGraphics.getFontRenderContext(), text, start, limit,
                isRtl ? java.awt.Font.LAYOUT_RIGHT_TO_LEFT : java.awt.Font.LAYOUT_LEFT_TO_RIGHT);
    }

    /**
     * Create glyph vector without text shaping, which means by mapping
     * characters to glyphs one-to-one.
     *
     * @param text the U16 text to layout
     * @return the newly created GlyphVector
     */
    @Nonnull
    public GlyphVector createGlyphVector(@Nonnull java.awt.Font awtFont, @Nonnull char[] text) {
        return awtFont.createGlyphVector(mGraphics.getFontRenderContext(), text);
    }

    /**
     * Compute a glyph key used to retrieve GPU baked glyph, the key is valid
     * until next {@link #reload()}.
     *
     * @param glyphCode the font specific glyph code
     * @return a key
     */
    private long computeGlyphKey(@Nonnull java.awt.Font awtFont, int glyphCode) {
        long fontKey = mFontTable.computeIfAbsent(awtFont, mFontTableMapper)
                .mStrikeId;
        return (fontKey << 32) | glyphCode;
    }

    private long computeEmojiKey(@Nonnull EmojiFont font, int glyphId) {
        long fontKey = mEmojiFontTable.computeIfAbsent(font, mEmojiFontTableMapper);
        return (fontKey << 32) | glyphId;
    }

    private long computeBitmapGlyphKey(@Nonnull BitmapFont font, int glyphId) {
        long fontKey = mBitmapFontTable.computeIfAbsent(font, mBitmapFontTableMapper)
                .mStrikeId;
        return (fontKey << 32) | glyphId;
    }

    /**
     * Given a font and a glyph ID within that font, locate the glyph's pre-rendered image
     * in the glyph atlas and return its cache entry. The entry stores the texture with the
     * pre-rendered glyph image, as well as the position and size of that image within the texture.
     *
     * @param font     the font (with style) to which this glyph ID belongs and which
     *                 was used to pre-render the glyph
     * @param fontSize the font size in device space
     * @param glyphId  the font specific glyph ID (should be laid-out) to lookup in the atlas
     * @return the cached glyph sprite or null if the glyph has nothing to render
     */
    @Nullable
    @RenderThread
    public ModernBakedGlyph lookupGlyph(@Nonnull Font font, int fontSize, int glyphId) {
        if (font instanceof OutlineFont) {
            java.awt.Font awtFont = ((OutlineFont) font).chooseFont(fontSize);
            long key = computeGlyphKey(awtFont, glyphId);
            if (mFontAtlas == null) {
                // we use mipmapping and SDF, so 2px width border around it
                var atlas = new ModernFontAtlas(Engine.MASK_FORMAT_A8, GLYPH_BORDER, true);
                atlas.setTextureViewListener(() -> registerAtlas(FONT_SHEET, atlas));
                mFontAtlas = atlas;
            }
            ModernBakedGlyph glyph = mFontAtlas.getGlyph(key);
            if (glyph != null && glyph.x == Integer.MIN_VALUE) {
                return cacheGlyph(
                        awtFont,
                        glyphId,
                        mFontAtlas,
                        glyph,
                        key,
                        true,
                        true
                );
            }
            return glyph;
        } else if (font instanceof EmojiFont emojiFont) {
            long key = computeEmojiKey(emojiFont, glyphId);
            if (mEmojiAtlas == null) {
                // we assume emoji images have a border, and no additional border
                // linear sampling, but no mipmap: the half resolution level either dilutes the
                // alpha of sparse emoji (star / tree / gear / trash outlines) until they are
                // invisible, or is left stale after a resize (level 0 is the only copied one)
                var atlas = new ModernFontAtlas(Engine.MASK_FORMAT_ARGB, 0, true, false);
                atlas.setTextureViewListener(() -> registerAtlas(EMOJI_SHEET, atlas));
                mEmojiAtlas = atlas;
            }
            ModernBakedGlyph glyph = mEmojiAtlas.getGlyph(key);
            if (glyph != null && glyph.x == Integer.MIN_VALUE) {
                return cacheEmoji(
                        emojiFont,
                        glyphId,
                        mEmojiAtlas,
                        glyph,
                        key
                );
            }
            return glyph;
        } else if (font instanceof BitmapFont bitmapFont) {
            if (bitmapFont.nothingToDraw()) {
                return null;
            }
            if (bitmapFont.fitsInAtlas()) {
                long key = computeBitmapGlyphKey(bitmapFont, glyphId);
                if (mBitmapAtlas == null) {
                    var atlas = new ModernFontAtlas(Engine.MASK_FORMAT_ARGB, 0, false);
                    atlas.setTextureViewListener(() -> registerAtlas(BITMAP_SHEET, atlas));
                    mBitmapAtlas = atlas;
                }
                ModernBakedGlyph glyph = mBitmapAtlas.getGlyph(key);
                if (glyph != null && glyph.x == Integer.MIN_VALUE) {
                    return cacheBitmapGlyph(
                            bitmapFont,
                            glyphId,
                            mBitmapAtlas,
                            glyph,
                            key
                    );
                }
                return glyph;
            } else {
                // auto bake
                return bitmapFont.getBakedGlyph(glyphId);
            }
        }
        return null;
    }

    @Nullable
    @RenderThread
    public ModernBakedGlyph lookupCompatGlyph(@Nonnull OutlineFont font, int fontSize, int glyphId) {
        java.awt.Font awtFont = font.chooseFont(fontSize);
        long key = computeGlyphKey(awtFont, glyphId);
        if (mCompatFontAtlas == null) {
            var atlas = ModernFontAtlas.createCompatFontAtlas(GLYPH_BORDER);
            atlas.setTextureViewListener(() -> onCompatFontAtlasTextureView(atlas));
            mCompatFontAtlas = atlas;
        }
        ModernBakedGlyph glyph = mCompatFontAtlas.getGlyph(key);
        if (glyph != null && glyph.x == Integer.MIN_VALUE) {
            return cacheGlyph(
                    awtFont,
                    glyphId,
                    mCompatFontAtlas,
                    glyph,
                    key,
                    false,
                    false
            );
        }
        return glyph;
    }

    private void onCompatFontAtlasTextureView(@Nonnull ModernFontAtlas atlas) {
        registerAtlas(COMPAT_FONT_SHEET, atlas);
        if (mCompatFontAtlasHadView) {
            mCompatFontCacheInvalidated = true;
        } else {
            mCompatFontAtlasHadView = true;
        }
    }

    // MC 26.4 only resolves texture identifiers through a provider; third-party glyph visitors
    // also cast the handle to TextureResources, so publish a snapshot and refresh it on growth.
    private static void registerAtlas(@Nonnull Identifier location, @Nonnull MuiTexture atlas) {
        if (atlas.getTexture() == null || atlas.textureView() == null) {
            return;
        }
        var resources = new TextureResources(atlas.getTexture(), atlas.textureView(), atlas.sampler());
        Minecraft.getInstance().getTextureManager().registerProvider(
                location, new ExternalTextureProvider(resources, (id, path) -> {
                }));
    }

    /**
     * @return true if the given texture already has a GPU texture view, i.e. it has been
     * initialized by whoever owns it
     */
    public static boolean hasTextureView(@Nonnull TextureHandle texture) {
        return texture != null && texture.textureView() != null && !texture.textureView().isClosed();
    }

    @RenderThread
    public TextureHandle getCurrentTexture(int maskFormat) {
        ModernFontAtlas atlas = null;
        if (maskFormat == Engine.MASK_FORMAT_A8) {
            atlas = mFontAtlas;
        } else if (maskFormat == Engine.MASK_FORMAT_ARGB) {
            atlas = mEmojiAtlas;
        }
        if (atlas != null) {
            atlas.ensureTextureView();
        }
        return atlas;
    }

    public TextureHandle getFontTexture() {
        return getCurrentTexture(Engine.MASK_FORMAT_A8);
    }

    @Nullable
    @RenderThread
    public TextureHandle getCompatFontTexture() {
        if (mCompatFontAtlas != null) {
            mCompatFontAtlas.ensureTextureView();
        }
        return mCompatFontAtlas;
    }

    boolean isCompatFontAtlasBusy() {
        return mCompatFontAtlas != null && mCompatFontAtlas.mResizeRequested;
    }

    @RenderThread
    boolean isFontAtlasReadyOrUnallocated() {
        if (mFontAtlas == null) {
            return true;
        }
        if (mFontAtlas.getWidth() == 0 && !mFontAtlas.mResizeRequested) {
            return true;
        }
        mFontAtlas.ensureTextureView();
        return hasTextureView(mFontAtlas);
    }

    public TextureHandle getEmojiTexture() {
        return getCurrentTexture(Engine.MASK_FORMAT_ARGB);
    }

    @RenderThread
    public TextureHandle getCurrentTexture(BitmapFont font) {
        if (font.nothingToDraw()) {
            return null;
        }
        if (font.fitsInAtlas()) {
            if (mBitmapAtlas != null) {
                mBitmapAtlas.ensureTextureView();
            }
            return mBitmapAtlas;
        } else {
            return font.ensureCurrentTexture();
        }
    }

    /**
     * Compact atlases immediately.
     */
    @RenderThread
    public void compact() {
        compactInternal();
        flushCompatFontCacheInvalidation();
    }

    @RenderThread
    private void compactInternal() {
        boolean didWork = false;
        if (mFontAtlas != null && mFontAtlas.compact()) {
            var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_A8, false);
            for (var callback : mAtlasInvalidationCallbacks) {
                callback.accept(info);
            }
            didWork = true;
        }
        if (mCompatFontAtlas != null && mCompatFontAtlas.compact()) {
            mCompatFontCacheInvalidated = true;
        }
        if (mEmojiAtlas != null && mEmojiAtlas.compact()) {
            var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_ARGB, false);
            for (var callback : mAtlasInvalidationCallbacks) {
                callback.accept(info);
            }
            didWork = true;
        }
        if (mBitmapAtlas != null && mBitmapAtlas.compact()) {
            var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_ARGB, false);
            for (var callback : mAtlasInvalidationCallbacks) {
                callback.accept(info);
            }
            didWork = true;
        }
        if (didWork) {
            // Some glyph have been evicted, also remove them from fast char sets
            for (var glyphStrike : mFontTable.values()) {
                for (var fastCharSet : glyphStrike.mFastCharMap.values()) {
                    fastCharSet.glyphs.removeIf(glyph -> glyph.x == Integer.MIN_VALUE);
                }
            }
            for (var glyphStrike : mBitmapFontTable.values()) {
                for (var fastCharSet : glyphStrike.mFastCharMap.values()) {
                    fastCharSet.glyphs.removeIf(glyph -> glyph.x == Integer.MIN_VALUE);
                }
            }
        }
    }

    /**
     * Clear unused entries and perform atlas resizing.
     */
    public void onEndRenderTick() {
        if (System.nanoTime() - mLastPurgeNanos >= 20_000_000_000L) {
            mLastPurgeNanos = System.nanoTime();
            compactInternal();
        }
        ModernFontAtlas atlas;
        if ((atlas = mFontAtlas) != null && atlas.mResizeRequested) {
            if (atlas.resize()) {
                var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_A8, true);
                for (var callback : mAtlasInvalidationCallbacks) {
                    callback.accept(info);
                }
            }
        }
        if ((atlas = mCompatFontAtlas) != null && atlas.mResizeRequested) {
            if (atlas.resize()) {
                mCompatFontCacheInvalidated = true;
            }
        }
        if ((atlas = mEmojiAtlas) != null && atlas.mResizeRequested) {
            if (atlas.resize()) {
                var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_ARGB, true);
                for (var callback : mAtlasInvalidationCallbacks) {
                    callback.accept(info);
                }
            }
        }
        if ((atlas = mBitmapAtlas) != null && atlas.mResizeRequested) {
            if (atlas.resize()) {
                var info = new AtlasInvalidationInfo(Engine.MASK_FORMAT_ARGB, true);
                for (var callback : mAtlasInvalidationCallbacks) {
                    callback.accept(info);
                }
            }
        }
        flushCompatFontCacheInvalidation();
    }

    @RenderThread
    private void flushCompatFontCacheInvalidation() {
        if (mCompatFontCacheInvalidated) {
            mCompatFontCacheInvalidated = false;
            invalidateStandardFontSets();
        }
    }

    @RenderThread
    private void invalidateStandardFontSets() {
        if (mVanillaFontManager == null) {
            return;
        }
        var fontSets = ((AccessFontManager) mVanillaFontManager).getFontSets();
        for (var fontSet : fontSets.values()) {
            if (fontSet instanceof StandardFontSet standardFontSet) {
                standardFontSet.clearGlyphCache();
            }
        }
    }

    public void debug() {
        debug(mFontAtlas, "FontAtlas");
        debug(mCompatFontAtlas, "CompatFontAtlas");
        debug(mEmojiAtlas, "EmojiAtlas");
        debug(mBitmapAtlas, "BitmapAtlas");
    }

    private static void debug(ModernFontAtlas atlas, String name) {
        if (atlas != null) {
            String path = Bitmap.saveDialogGet(Bitmap.SaveFormat.PNG, null, name);
            atlas.debug(name, path);
        }
    }

    public void dumpInfo(PrintWriter pw) {
        if (mFontAtlas != null) {
            mFontAtlas.dumpInfo(pw, "FontAtlas");
        }
        if (mCompatFontAtlas != null) {
            mCompatFontAtlas.dumpInfo(pw, "CompatFontAtlas");
        }
        if (mEmojiAtlas != null) {
            mEmojiAtlas.dumpInfo(pw, "EmojiAtlas");
        }
        if (mBitmapAtlas != null) {
            mBitmapAtlas.dumpInfo(pw, "BitmapAtlas");
        }
    }

    @Nullable
    @RenderThread
    private ModernBakedGlyph cacheGlyph(@Nonnull java.awt.Font font, int glyphCode,
                                        @Nonnull ModernFontAtlas atlas, @Nonnull ModernBakedGlyph glyph,
                                        long key, boolean generateSdf, boolean addToFastCharMap) {
        if (atlas.mResizeRequested) {
            // defer to next frame
            return null;
        }
        // there's no need to layout glyph vector, we only draw the specific glyphCode
        // which is already laid-out in LayoutEngine
        GlyphVector vector = font.createGlyphVector(mGraphics.getFontRenderContext(), new int[]{glyphCode});

        Rectangle bounds = vector.getPixelBounds(null, 0, 0);

        if (bounds.width == 0 || bounds.height == 0) {
            atlas.setNoPixels(key);
            return null;
        }

        //glyph.advance = vector.getGlyphMetrics(0).getAdvanceX();
        glyph.x = bounds.x;
        glyph.y = bounds.y;
        glyph.width = (short) bounds.width;
        glyph.height = (short) bounds.height;
        int borderedWidth = bounds.width + GLYPH_BORDER * 2;
        int borderedHeight = bounds.height + GLYPH_BORDER * 2;

        if (borderedWidth > mImage.getWidth() || borderedHeight > mImage.getHeight()) {
            atlas.setNoPixels(key);
            return null;
        }

        // give it an offset to draw at origin
        mGraphics.drawGlyphVector(vector, GLYPH_BORDER - bounds.x, GLYPH_BORDER - bounds.y);

        // copy raw pixel data from BufferedImage to imageData array with one integer per pixel in 0xAARRGGBB form
        mImage.getRGB(0, 0, borderedWidth, borderedHeight, mImageData, 0, borderedWidth);

        final int size = borderedWidth * borderedHeight;
        if (atlas.getMaskFormat() == Engine.MASK_FORMAT_A8) {
            // only the primary A8 font atlas is sampled as a distance field, see generateSDF
            if (generateSdf) {
                generateSDF(mImageData, borderedWidth, borderedHeight);
            }
            for (int i = 0; i < size; i++) {
                // alpha channel for grayscale texture
                mImageBuffer.put((byte) (mImageData[i] >>> 24));
            }
        } else {
            // used only when texture swizzle is broken
            for (int i = 0; i < size; i++) {
                mImageBuffer.put((byte) 255).put((byte) 255).put((byte) 255)
                        .put((byte) (mImageData[i] >>> 24));
            }
        }
        ByteBuffer src = (mImageBuffer.flip());

        boolean success = atlas.stitch(glyph, src, null);

        mGraphics.clearRect(0, 0, mImage.getWidth(), mImage.getHeight());
        mImageBuffer.clear();

        if (!success) {
            // invalidate glyph image and defer to next frame
            glyph.x = Integer.MIN_VALUE;
            return null;
        }
        if (addToFastCharMap) {
            int standardWidth = computeStandardWidth(glyph, font.getSize());
            mFontTable.get(font).mFastCharMap
                    .computeIfAbsent(standardWidth, __ -> new FastCharSet())
                    .glyphs.add(glyph);
        }

        return glyph;
    }

    /**
     * Replaces the antialiased coverage of one baked glyph with a signed distance field, stored
     * in the alpha channel: 0.5 lies on the outline and one texel of distance is
     * {@code 1 / (2 * SDF_SPREAD)} of the stored range, positive inside the glyph.
     * <p>
     * The outline is the 50% coverage contour, so the glyph keeps its exact position and
     * weight. A pixel the rasterizer left partially covered straddles the outline and its
     * coverage fraction already is the sub-texel distance; the rest are filled in from the
     * nearest pixel of the other side. Distances farther than {@link #SDF_SPREAD} texels
     * saturate, which is what the shaders want: there the glyph is opaque or transparent.
     *
     * @param pixels ARGB pixels of one glyph, rewritten in place
     */
    private static void generateSDF(@Nonnull int[] pixels, int width, int height) {
        final int radius = SDF_SEARCH_RADIUS;
        final int unreachable = (radius + 1) * (radius + 1);
        final float spread = SDF_SPREAD;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                final int index = y * width + x;
                final int coverage = pixels[index] >>> 24;
                float d;
                if (coverage > 0 && coverage < 255) {
                    d = coverage * (1.0f / 255.0f) - 0.5f;
                } else {
                    final boolean inside = coverage >= 128;
                    int nearest = unreachable;
                    for (int dy = -radius; dy <= radius && nearest > 1; dy++) {
                        final int ny = y + dy;
                        if (ny < 0 || ny >= height) {
                            continue;
                        }
                        final int row = ny * width;
                        for (int dx = -radius; dx <= radius; dx++) {
                            final int nx = x + dx;
                            if (nx < 0 || nx >= width) {
                                continue;
                            }
                            if (((pixels[row + nx] >>> 24) >= 128) == inside) {
                                continue;
                            }
                            final int d2 = dx * dx + dy * dy;
                            if (d2 < nearest) {
                                nearest = d2;
                            }
                        }
                    }
                    // the outline runs half a texel between the centres of the two sides
                    d = (float) Math.sqrt(nearest) - 0.5f;
                    if (d > spread) {
                        d = spread;
                    }
                    if (!inside) {
                        d = -d;
                    }
                }
                int a = (int) ((0.5f + d / (2.0f * spread)) * 255.0f + 0.5f);
                if (a > 255) {
                    a = 255;
                } else if (a < 0) {
                    a = 0;
                }
                pixels[index] = a << 24;
            }
        }
    }

    @Nullable
    @RenderThread
    private ModernBakedGlyph cacheEmoji(@Nonnull EmojiFont font, int glyphId,
                                        @Nonnull ModernFontAtlas atlas, @Nonnull ModernBakedGlyph glyph,
                                        long key) {
        if (atlas.mResizeRequested) {
            // defer to next frame
            return null;
        }
        if (glyphId == 0) {
            // The sequence is not in the emoji map at all, the font only claimed coverage for
            // that code point. There is nothing to draw; report it (once per glyph ID) so a
            // missing image is discoverable instead of silently rendering nothing.
            if (mMissingEmojiGlyphs.add(glyphId)) {
                LOGGER.warn(MARKER, "Emoji glyph ID is 0 for font '{}', no image for this sequence",
                        font.getFamilyName());
            }
            atlas.setNoPixels(key);
            return null;
        }
        String path = "emoji/" + font.getFileName(glyphId);
        var opts = new BitmapFactory.Options();
        opts.inPreferredFormat = Bitmap.Format.RGBA_8888;
        try (InputStream inputStream = Minecraft.getInstance().getResourceManager()
                .open(ModernUIMod.location(path));
             Bitmap bitmap = BitmapFactory.decodeStream(inputStream, opts)) {
            if (bitmap.getWidth() == EMOJI_SIZE && bitmap.getHeight() == EMOJI_SIZE) {
                long src = bitmap.getAddress();
                @SuppressWarnings("resource") NativeImage[] mips = MipmapGenerator.generateMipLevels(
                        ModernUIMod.location(path),
                        new NativeImage[]{new NativeImage(NativeImage.Format.RGBA, EMOJI_SIZE, EMOJI_SIZE,
                                false, src)},
                        1,
                        MipmapStrategy.MEAN,
                        0,
                        Transparency.TRANSPARENT_AND_TRANSLUCENT
                );
                glyph.x = 0;
                glyph.y = -EMOJI_ASCENT;
                glyph.width = EMOJI_SIZE;
                glyph.height = EMOJI_SIZE;
                boolean success = atlas.stitch(glyph,
                        MemoryUtil.memByteBuffer(src, (int) bitmap.getSize()), mips[1]);
                mips[1].close();
                if (!success) {
                    // invalidate glyph image and defer to next frame
                    glyph.x = Integer.MIN_VALUE;
                    LOGGER.debug(MARKER, "Emoji atlas is full, defer '{}' to the next frame", path);
                    return null;
                }
                return glyph;
            } else {
                atlas.setNoPixels(key);
                LOGGER.warn(MARKER, "Emoji is not {}x{}: {} {}", EMOJI_SIZE, EMOJI_SIZE,
                        font.getFamilyName(), path);
                return null;
            }
        } catch (Exception e) {
            atlas.setNoPixels(key);
            LOGGER.warn(MARKER, "Failed to load emoji: {} {}", font.getFamilyName(), path, e);
            return null;
        }
    }

    @Nullable
    @RenderThread
    private ModernBakedGlyph cacheBitmapGlyph(@Nonnull BitmapFont font, int glyphId,
                                              @Nonnull ModernFontAtlas atlas, @Nonnull ModernBakedGlyph glyph,
                                              long key) {
        if (atlas.mResizeRequested) {
            // defer to next frame
            return null;
        }
        long src = MemoryUtil.memAddress(mImageBuffer);
        if (!font.getGlyphImage(glyphId, src)) {
            atlas.setNoPixels(key);
            return null;
        }
        // here width and height are in pixels
        glyph.width = (short) font.getSpriteWidth();
        glyph.height = (short) font.getSpriteHeight();
        boolean success = atlas.stitch(glyph, mImageBuffer, null);
        // here width and height are scaled
        font.setGlyphMetrics(glyph);
        if (!success) {
            // invalidate glyph image and defer to next frame
            glyph.x = Integer.MIN_VALUE;
            return null;
        }
        BitmapFont.Glyph glyphInfo = font.getGlyph(glyphId);
        assert glyphInfo != null;
        int standardWidth = (int) glyphInfo.advance;
        mBitmapFontTable.get(font).mFastCharMap
                .computeIfAbsent(standardWidth, __ -> new FastCharSet())
                .glyphs.add(glyph);

        return glyph;
    }

    private void allocateImage() {
        mImage = new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_ARGB);
        mGraphics = mImage.createGraphics();

        mImageData = new int[IMAGE_SIZE * IMAGE_SIZE];
        mImageBuffer = BufferUtils.createByteBuffer(mImageData.length * 4); // auto GC

        // set background color for use with clearRect()
        mGraphics.setBackground(BG_COLOR);

        // drawImage() to this buffer will copy all source pixels instead of alpha blending them into the current image
        mGraphics.setComposite(AlphaComposite.Src);

        // this only for shape rendering, so we turn it off
        mGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        if (sAntiAliasing) {
            mGraphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        } else {
            mGraphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        }
        if (sFractionalMetrics) {
            mGraphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                    RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        } else {
            mGraphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                    RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        }
    }

    /**
     * Lookup fast char glyph with given font.
     * The pair right is the offsetX to standard '0' advance alignment (already scaled by GUI factor).
     * Because we assume FAST digit glyphs are monospaced, no matter whether it's a monospaced font.
     *
     * @param font derived font including style
     * @return array of all fast char glyphs, and others, or null if not supported
     */
    @Nullable
    public FastCharSet lookupFastChars(@Nonnull Font font, int fontSize, int glyphId) {
        if (!(font instanceof OutlineFont || font instanceof BitmapFont)) {
            // Emojis are not supported for obfuscated rendering
            return null;
        }
        ModernBakedGlyph glyph = lookupGlyph(font, fontSize, glyphId);
        if (glyph == null) {
            // The original glyph is empty
            return null;
        }
        if (font instanceof OutlineFont) {
            java.awt.Font awtFont = ((OutlineFont) font).chooseFont(fontSize);
            GlyphStrike strike = mFontTable.get(awtFont);
            assert strike != null;
            if (!strike.mPreloadedFastChars) {
                cacheFastChars(font, fontSize, awtFont);
                strike.mPreloadedFastChars = true;
            }
            int standardWidth = computeStandardWidth(glyph, awtFont.getSize());
            return strike.mFastCharMap.get(standardWidth);
        } else {
            BitmapFont bitmapFont = (BitmapFont) font;
            GlyphStrike strike = mBitmapFontTable.get(bitmapFont);
            if (strike == null) {
                // nothing to draw, or too large for atlasing
                return null;
            }
            if (!strike.mPreloadedFastChars) {
                cacheFastChars(bitmapFont);
                strike.mPreloadedFastChars = true;
            }
            BitmapFont.Glyph glyphInfo = bitmapFont.getGlyph(glyphId);
            assert glyphInfo != null;
            int standardWidth = (int) glyphInfo.advance;
            return strike.mFastCharMap.get(standardWidth);
        }
    }

    private void cacheFastChars(@Nonnull Font font, int fontSize,
                                @Nonnull java.awt.Font awtFont) {
        // cache some ASCII characters
        forEachRandomGlyph(33, 127, 62, ch -> {
            char[] chars = {(char) ch};
            GlyphVector vector = createGlyphVector(awtFont, chars);
            if (vector.getNumGlyphs() == 1 &&
                    vector.getGlyphCode(0) != awtFont.getMissingGlyphCode()) {
                lookupGlyph(font, fontSize, vector.getGlyphCode(0));
            }
        });
        // cache some random glyphs
        forEachRandomGlyph(0, awtFont.getNumGlyphs(), 127, glyph -> {
            if (glyph != awtFont.getMissingGlyphCode()) {
                lookupGlyph(font, fontSize, glyph);
            }
        });
    }

    private void cacheFastChars(@Nonnull BitmapFont font) {
        int[][] grid = font.getCodepointGrid();
        int cols = grid[0].length;
        // cache some random characters
        forEachRandomGlyph(0, grid.length * cols, 160, idx -> {
            int ch = grid[idx / cols][idx % cols];
            if (ch != '\u0000') {
                lookupGlyph(font, TextLayoutProcessor.DEFAULT_BASE_FONT_SIZE, ch);
            }
        });
    }

    @Nonnull
    public EffectGlyph getEffectGlyph() {
        return ((AccessFontManager) mVanillaFontManager).getAnyGlyphs().effect();
    }

    /*@Nullable
    private FastCharSet cacheFastChars(@Nonnull FontStrikeDesc desc) {
        java.awt.Font awtFont = null;
        BitmapFont bitmapFont = null;
        int deviceFontSize = 1;
        if (desc.font instanceof OutlineFont) {
            deviceFontSize = TextLayoutProcessor.computeFontSize(desc.resLevel);
            awtFont = ((OutlineFont) desc.font).chooseFont(deviceFontSize);
        } else if (desc.font instanceof BitmapFont) {
            bitmapFont = (BitmapFont) desc.font;
        } else {
            return null;
        }

        // initial table
        GLBakedGlyph[] glyphs = new GLBakedGlyph[189]; // 126 - 33 + 1 + 255 - 161 + 1
        // normalized offsets
        float[] offsets = new float[glyphs.length];

        char[] chars = new char[1];
        int n = 0;

        // 48 to 57, always cache all digits for fast digit replacement
        for (int i = 0; i < 10; i++) {
            chars[0] = (char) ('0' + i);
            float advance;
            GLBakedGlyph glyph;
            // no text shaping
            if (awtFont != null) {
                GlyphVector vector = createGlyphVector(awtFont, chars);
                if (vector.getNumGlyphs() == 0) {
                    if (i == 0) {
                        LOGGER.warn(MARKER, awtFont + " does not support ASCII digits");
                        return null;
                    }
                    continue;
                }
                advance = (float) vector.getGlyphPosition(1).getX() / desc.resLevel;
                glyph = lookupGlyph(desc.font, deviceFontSize, vector.getGlyphCode(0));
                if (glyph == null) {
                    if (i == 0) {
                        LOGGER.warn(MARKER, awtFont + " does not support ASCII digits");
                        return null;
                    }
                    continue;
                }
            } else {
                var gl = bitmapFont.getGlyph(chars[0]);
                if (gl == null) {
                    if (i == 0) {
                        LOGGER.warn(MARKER, bitmapFont + " does not support ASCII digits");
                        return null;
                    }
                    continue;
                }
                advance = gl.advance;
                glyph = lookupGlyph(bitmapFont, deviceFontSize, chars[0]);
                if (glyph == null) {
                    if (i == 0) {
                        LOGGER.warn(MARKER, bitmapFont + " does not support ASCII digits");
                        return null;
                    }
                    continue;
                }
            }
            glyphs[i] = glyph;
            // '0' is standard, because it's wider than other digits in general
            if (i == 0) {
                // 0 is standard advance
                offsets[n] = advance;
            } else {
                // relative offset to standard advance, to center the glyph
                offsets[n] = (offsets[0] - advance) / 2f;
            }
            n++;
        }

        char[][] ranges = {{33, 48}, {58, 127}, {161, 256}};

        // cache only narrow chars
        for (char[] range : ranges) {
            for (char c = range[0], e = range[1]; c < e; c++) {
                chars[0] = c;
                float advance;
                GLBakedGlyph glyph;
                // no text shaping
                if (awtFont != null) {
                    GlyphVector vector = createGlyphVector(awtFont, chars);
                    if (vector.getNumGlyphs() == 0) {
                        continue;
                    }
                    advance = (float) vector.getGlyphPosition(1).getX() / desc.resLevel;
                    // too wide
                    if (advance - 1f > offsets[0]) {
                        continue;
                    }
                    glyph = lookupGlyph(desc.font, deviceFontSize, vector.getGlyphCode(0));
                } else {
                    var gl = bitmapFont.getGlyph(chars[0]);
                    // allow empty
                    if (gl == null) {
                        continue;
                    }
                    advance = gl.advance;
                    // too wide
                    if (advance - 1f > offsets[0]) {
                        continue;
                    }
                    glyph = lookupGlyph(bitmapFont, deviceFontSize, chars[0]);
                }
                // allow empty
                if (glyph != null) {
                    glyphs[n] = glyph;
                    offsets[n] = (offsets[0] - advance) / 2f;
                    n++;
                }
            }
        }

        if (n < glyphs.length) {
            glyphs = Arrays.copyOf(glyphs, n);
            offsets = Arrays.copyOf(offsets, n);
        }
        return new FastCharSet(glyphs, offsets);
    }*/

    /**
     * FastCharSet have uniform widths.
     * <p>
     * This is used to render obfuscated chars.
     */
    public static class FastCharSet extends ModernBakedGlyph {

        // The size of this list would dynamically change, we set the initial capacity to 1
        public final ArrayList<ModernBakedGlyph> glyphs = new ArrayList<>(1);

        public FastCharSet() {
            super();
        }
    }

    // We store glyphs with similar widths into the same FastCharSet
    static int computeStandardWidth(@Nonnull ModernBakedGlyph glyph, int fontSize) {
        int multiple = (fontSize + (TextLayoutProcessor.DEFAULT_BASE_FONT_SIZE / 2)) /
                TextLayoutProcessor.DEFAULT_BASE_FONT_SIZE;
        return Math.round((float) glyph.width / multiple) * multiple;
    }

    static void forEachRandomGlyph(int start, int end, int needed, IntConsumer action) {
        assert needed > 0;
        var rand = new Random();
        int remaining = end - start;
        for (int glyph = start; glyph < end; glyph++) {
            if (rand.nextInt(remaining) < needed) {
                action.accept(glyph);
                needed--;
                if (needed == 0) {
                    break;
                }
            }
            remaining--;
        }
    }

    /**
     * Called when the atlas resized or fully reset, which means
     * texture ID changed or previous {@link ModernBakedGlyph}s become invalid.
     */
    public void addAtlasInvalidationCallback(Consumer<AtlasInvalidationInfo> callback) {
        mAtlasInvalidationCallbacks.add(Objects.requireNonNull(callback));
    }

    public void removeAtlasInvalidationCallback(Consumer<AtlasInvalidationInfo> callback) {
        mAtlasInvalidationCallbacks.remove(Objects.requireNonNull(callback));
    }

    /*@SuppressWarnings("MagicConstant")
    public void measure(@Nonnull char[] text, int contextStart, int contextEnd, @Nonnull FontPaint paint, boolean isRtl,
                        @Nonnull BiConsumer<GraphemeMetrics, FontPaint> consumer) {
        final List<FontRun> runs = paint.mTypeface.itemize(text, contextStart, contextEnd);
        float advance = 0;
        final FontMetricsInt fm = new FontMetricsInt();
        for (FontRun run : runs) {
            final Font font = run.getFont().deriveFont(paint.mFontStyle, paint.mFontSize);
            final GlyphVector vector = layoutGlyphVector(font, text, run.getStart(), run.getEnd(), isRtl);
            final int num = vector.getNumGlyphs();
            advance += vector.getGlyphPosition(num).getX();
            fm.extendBy(mGraphics.getFontMetrics(font));
        }
        consumer.accept(new GraphemeMetrics(advance, fm), paint);
    }*/
}
