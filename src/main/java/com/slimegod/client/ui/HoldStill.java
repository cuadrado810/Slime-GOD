package com.slimegod.client.ui;

import com.slimegod.entity.SlimeGodEntity;
import com.slimegod.network.HoldStillPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/** Mientras hay una pantalla del slime abierta, avisa al servidor para que no se mueva. */
final class HoldStill {
    private HoldStill() {}

    static void ping(SlimeGodEntity slime) {
        if (slime.tickCount % 10 == 0) {
            PacketDistributor.sendToServer(new HoldStillPayload(slime.getId()));
        }
    }
}
