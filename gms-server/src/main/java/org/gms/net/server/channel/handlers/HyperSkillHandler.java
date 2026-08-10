package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.manager.ServerManager;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.service.HyperSkillService;
import org.gms.util.PacketCreator;

public class HyperSkillHandler extends AbstractPacketHandler {
    private static final int ACTION_RESET = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }

        int action = p.readByte();
        HyperSkillService hyperSkillService = ServerManager.getApplicationContext().getBean(HyperSkillService.class);

        switch (action) {
            case ACTION_RESET:
                if (hyperSkillService.resetPoints(player)) {
                    player.sendPacket(PacketCreator.enableActions());
                } else {
                    player.message("金币不足，无法重置 Hyper Skill 点数");
                }
                break;
        }
    }
}