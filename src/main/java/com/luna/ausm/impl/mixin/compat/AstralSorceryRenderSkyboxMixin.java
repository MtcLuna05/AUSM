package com.luna.ausm.impl.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.luna.ausm.impl.MainMod;
import com.luna.ausm.impl.pipeline.PipelineContext;
import com.luna.ausm.impl.util.MinecraftReflectionCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import net.minecraftforge.client.IRenderHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "hellfirepvp.astralsorcery.client.sky.RenderSkybox", remap = false)
public class AstralSorceryRenderSkyboxMixin {
    private static final int SIMPLE_VOID_WORLD_DIMENSION_ID = 43;
    private static Boolean ausm$lastCustomVoidSky;
    private static int ausm$voidSkyRouteProbes;

    @Shadow(remap = false)
    @Final
    private IRenderHandler otherSkyRenderer;

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"),
            remap = false,
            require = 1
    )
    private boolean ausm$scopeFullAstralSky(boolean weakSky, float partialTicks, WorldClient world) {
        // Preserve the pack's sky decision except where AUSM owns the void-world route.
        if (world != null && MinecraftReflectionCompat.providerDimension(MinecraftReflectionCompat.worldProvider(world))
                == SIMPLE_VOID_WORLD_DIMENSION_ID && PipelineContext.getInstance().isActive()) {
            return !PipelineContext.getInstance().isCustomVoidWorldSkyEnabled(world);
        }
        return weakSky;
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lhellfirepvp/astralsorcery/client/sky/RenderAstralSkybox;render(FLnet/minecraft/client/multiplayer/WorldClient;Lnet/minecraft/client/Minecraft;)V"
            ),
            remap = false
    )
    private void ausm$renderCustomVoidSkyLayers(@Coerce Object astralSky, float partialTicks, WorldClient world, Minecraft minecraft) {
        if (world != null
                && MinecraftReflectionCompat.providerDimension(MinecraftReflectionCompat.worldProvider(world)) == SIMPLE_VOID_WORLD_DIMENSION_ID
                && PipelineContext.getInstance().isCustomVoidWorldSkyEnabled(world)
                && otherSkyRenderer != null) {
            MinecraftReflectionCompat.invoke(
                    otherSkyRenderer,
                    new String[]{"render"},
                    new Class<?>[]{float.class, WorldClient.class, Minecraft.class},
                    partialTicks,
                    world,
                    minecraft);
        }
        MinecraftReflectionCompat.invoke(
                astralSky,
                new String[]{"render"},
                new Class<?>[]{float.class, WorldClient.class, Minecraft.class},
                partialTicks,
                world,
                minecraft);
    }

    private static void ausm$logVoidSkyMode() {
        Minecraft minecraft = MinecraftReflectionCompat.minecraft();
        World world = minecraft != null
                ? MinecraftReflectionCompat.world(minecraft)
                : null;
        boolean customSky = PipelineContext.getInstance().isCustomVoidWorldSkyEnabled(world);
        if (ausm$lastCustomVoidSky == null || ausm$lastCustomVoidSky != customSky) {
            ausm$lastCustomVoidSky = customSky;
            MainMod.LOGGER.info("[AUSMVoidSkyMode] dimension=43 route={}",
                    customSky ? "shaderpack-custom" : "botania-through-pipeline");
        }
    }
}
