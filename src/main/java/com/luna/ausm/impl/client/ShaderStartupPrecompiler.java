package com.luna.ausm.impl.client;

import com.luna.ausm.impl.MainMod;
import com.luna.ausm.impl.util.MinecraftReflectionCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Starts once the title screen and the main OpenGL context are ready. */
public final class ShaderStartupPrecompiler {
    private static final ShaderStartupPrecompiler INSTANCE = new ShaderStartupPrecompiler();
    private ShaderStartupPrecompiler() {}

    public static void init() { FMLCommonHandler.instance().bus().register(INSTANCE); }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = MinecraftReflectionCompat.minecraft();
        if (mc == null || MinecraftReflectionCompat.world(mc) != null) return;
        GuiScreen screen = MinecraftReflectionCompat.currentScreen(mc);
        if (!(screen instanceof GuiMainMenu)
                && (screen == null || !screen.getClass().getName().equals("lumien.custommainmenu.gui.GuiCustom"))) return;
        FMLCommonHandler.instance().bus().unregister(this);
        if (MainMod.getShaderPackManager() != null) MainMod.getShaderPackManager().precompileAtStartup();
    }
}
