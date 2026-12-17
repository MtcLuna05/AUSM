package com.luna.ausm.impl;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import net.minecraftforge.fml.relauncher.Side;
import org.jetbrains.annotations.Nullable;
import zone.rong.mixinbooter.IEarlyMixinLoader;

public class MainLoadingPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {
    private static final String[] EARLY_OPTIONAL_COMPAT_TARGETS = {
            "mrtjp/projectred/core/RenderHalo$.class",
            "mrtjp/projectred/illumination/LampRenderer$.class",
            "mrtjp/projectred/illumination/LightFactory$$anon$1.class",
            "mrtjp/projectred/illumination/ButtonItemRenderer$.class",
            "codechicken/lib/render/item/CCRenderItem.class",
            "com/shinoow/abyssalcraft/common/blocks/BlockAbyssPortal.class",
            "com/shinoow/abyssalcraft/client/render/entity/RenderShadowMonster.class",
            "com/shinoow/abyssalcraft/client/render/entity/RenderShadowCreature.class",
            "com/shinoow/abyssalcraft/client/render/entity/RenderShadowBeast.class",
            "org/dimdev/dimdoors/client/TileEntityEntranceRiftRenderer.class",
            "org/dimdev/dimdoors/client/TileEntityFloatingRiftRenderer.class",
            "journeymap/client/render/texture/TextureImpl.class",
            "gregtech/client/utils/BloomEffectUtil.class",
            "thebetweenlands/common/network/clientbound/MessageSyncChunkStorage.class",
            "li/cil/scannable/client/renderer/ScannerRenderer.class",
            "li/cil/scannable/client/renderer/OverlayRenderer.class",
            "com/elytradev/architecture/client/render/CustomBlockDispatcher.class",
            "com/elytradev/architecture/client/render/target/RenderTargetWorld.class",
            "com/elytradev/architecture/client/render/RenderingManager.class",
            "lumien/custommainmenu/gui/GuiCustom.class",
            "vazkii/botania/client/render/world/SkyblockSkyRenderer.class"
    };
    private static final Set<String> EXPOSED_COMPAT_JARS = new HashSet<>();

    @Override
    public List<String> getMixinConfigs() {
        return Arrays.asList("ausm.default.mixin.json", "ausm.mod.mixin.json");
    }

    @Override
    public @Nullable String[] getASMTransformerClass() {
        if (FMLLaunchHandler.side() != Side.CLIENT) {
            return new String[0];
        }
        return new String[]{
                "com.luna.ausm.impl.core.ProjectRedScalaModuleTransformer",
                "com.luna.ausm.impl.core.InfinityLibBakedModelTransformer",
                "com.luna.ausm.impl.core.NothiriumBypassTransformer",
                "com.luna.ausm.impl.core.LumenizedEntityRendererBloomTransformer",
                "com.luna.ausm.impl.core.BetweenlandsMessageSyncChunkStorageTransformer",
                "com.luna.ausm.impl.core.ClientPacketNullPlayerTransformer",
                "com.luna.ausm.impl.core.ParticleCullingThreadTransformer",
                "com.luna.ausm.impl.core.StorageDrawersRendererTransformer",
                "com.luna.ausm.impl.core.DraconicRenderedEmissionTransformer",
                "com.luna.ausm.impl.core.ActuallyAdditionsLaserTransformer",
                "com.luna.ausm.impl.core.ZenUtilsCleanMixTransformer"
        };
    }

    @Override
    public @Nullable String getModContainerClass() {
        return null;
    }

    @Override
    public @Nullable String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> map) {
        if (FMLLaunchHandler.side() == Side.CLIENT) {
            exposeOptionalCompatJars(map);
        }
    }

    private static void exposeOptionalCompatJars(Map<String, Object> data) {
        if (Launch.classLoader == null) {
            return;
        }

        File modsDirectory = resolveModsDirectory(data);
        if (!modsDirectory.isDirectory()) {
            return;
        }

        File[] files = modsDirectory.listFiles((dir, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".jar") || lower.endsWith(".zip");
        });
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (!containsOptionalCompatTarget(file)) {
                continue;
            }
            String path = file.getAbsolutePath();
            if (!EXPOSED_COMPAT_JARS.add(path)) {
                continue;
            }
            try {
                URL url = file.toURI().toURL();
                Launch.classLoader.addURL(url);
            } catch (Exception exception) {
                // Optional compat exposure is best effort.
            }
        }
    }

    private static File resolveModsDirectory(Map<String, Object> data) {
        Object mcLocation = data == null ? null : data.get("mcLocation");
        if (mcLocation instanceof File) {
            return new File((File) mcLocation, "mods");
        }
        return new File(System.getProperty("user.dir", "."), "mods");
    }

    private static boolean containsOptionalCompatTarget(File file) {
        try (JarFile jar = new JarFile(file)) {
            for (String target : EARLY_OPTIONAL_COMPAT_TARGETS) {
                if (jar.getEntry(target) != null) {
                    return true;
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Broken jars should not make optional compat loading fatal.
        }
        return false;
    }

    @Override
    public @Nullable String getAccessTransformerClass() {
        return null;
    }
}
