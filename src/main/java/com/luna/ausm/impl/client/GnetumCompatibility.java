package com.luna.ausm.impl.client;

import com.luna.ausm.impl.pipeline.render.TextureBinder;
import com.luna.ausm.impl.util.MinecraftReflectionCompat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/** Detects Gnetum without depending on its private HUD-cache configuration. */
public final class GnetumCompatibility {
    private static final boolean INSTALLED = detectGnetum();

    private GnetumCompatibility() {
    }

    public static boolean isInstalled() {
        return INSTALLED;
    }

    /** Gnetum composites a single, already-lit color texture using the fixed-function pipeline. */
    public static void prepareHudTexture() {
        int lightmap = MinecraftReflectionCompat.lightmapTexUnit();
        MinecraftReflectionCompat.glStateSetActiveTexture(lightmap);
        GL13.glActiveTexture(lightmap);
        MinecraftReflectionCompat.glStateDisableTexture2D();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        TextureBinder.disableShaderOnlyFixedFunctionTextureUnits();
        TextureBinder.restoreDefaultTextureUnit();
        MinecraftReflectionCompat.setClientActiveTexture(MinecraftReflectionCompat.defaultTexUnit());
        MinecraftReflectionCompat.glStateDisableLighting();
        GL11.glDisable(GL11.GL_LIGHTING);
        MinecraftReflectionCompat.glStateColor(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static boolean detectGnetum() {
        try {
            Class.forName("me.decce.gnetum.Gnetum", false, GnetumCompatibility.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }
}
