package com.slimegod.network;

import com.slimegod.SlimeGodMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registro de los mensajes de red del mod. */
@EventBusSubscriber(modid = SlimeGodMod.MOD_ID)
public class ModNetwork {

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("14");
        // cliente -> servidor: el boton del inventario pide bajar el slime de la cabeza
        registrar.playToServer(DismountSlimePayload.TYPE, DismountSlimePayload.STREAM_CODEC, DismountSlimePayload::handle);
        // servidor -> cliente: quien lleva el slime en la cabeza
        registrar.playToClient(HatSyncPayload.TYPE, HatSyncPayload.STREAM_CODEC, HatSyncPayload::handle);
        // interfaz: el servidor la abre y el cliente pide cambiar el nombre
        registrar.playToClient(OpenSlimeScreenPayload.TYPE, OpenSlimeScreenPayload.STREAM_CODEC, OpenSlimeScreenPayload::handle);
        registrar.playToServer(RenameSlimePayload.TYPE, RenameSlimePayload.STREAM_CODEC, RenameSlimePayload::handle);
        registrar.playToServer(CustomizeSlimePayload.TYPE, CustomizeSlimePayload.STREAM_CODEC, CustomizeSlimePayload::handle);
        registrar.playToServer(LearnSkillPayload.TYPE, LearnSkillPayload.STREAM_CODEC, LearnSkillPayload::handle);
        registrar.playToServer(AssimilationPayload.TYPE, AssimilationPayload.STREAM_CODEC, AssimilationPayload::handle);
        registrar.playToServer(MemoryPayload.TYPE, MemoryPayload.STREAM_CODEC, MemoryPayload::handle);
        registrar.playToServer(HoldStillPayload.TYPE, HoldStillPayload.STREAM_CODEC, HoldStillPayload::handle);
        registrar.playToServer(SettingsPayload.TYPE, SettingsPayload.STREAM_CODEC, SettingsPayload::handle);
        registrar.playToServer(WebPayload.TYPE, WebPayload.STREAM_CODEC, WebPayload::handle);
        registrar.playToServer(CablePayload.TYPE, CablePayload.STREAM_CODEC, CablePayload::handle);
    }
}
