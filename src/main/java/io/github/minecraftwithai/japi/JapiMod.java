package io.github.minecraftwithai.japi;

import io.github.minecraftwithai.japi.network.JapiNetwork;
import io.github.minecraftwithai.japi.progress.PlayerData;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(JapiMod.ID)
public final class JapiMod {
    public static final String ID = "japi";

    public JapiMod(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(JapiNetwork::register));
        bus.addListener((RegisterCapabilitiesEvent event) -> event.register(PlayerData.class));
        context.registerConfig(ModConfig.Type.SERVER, JapiConfig.SPEC);
    }
}
