package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.DamageSkinCatalog;
import org.gms.util.PacketCreator;

/**
 * RecvOpcode.DAMAGE_SKIN_PURCHASE = 0x111. 客户端请求购买某伤害皮肤。
 * Wire: int skinId. 服务端校验目录/拥有/meso 后扣费、写入拥有列表、回 0x172。
 */
public final class DamageSkinPurchaseHandler extends AbstractPacketHandler {

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }
        int skinId = p.readInt();

        if (!DamageSkinCatalog.contains(skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(2, false, skinId, player.getMeso()));
            return;
        }
        if (player.ownsDamageSkin(skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(2, false, skinId, player.getMeso()));
            return;
        }
        long price = DamageSkinCatalog.getPrice(skinId);
        if (player.getMeso() < price) {
            c.sendPacket(PacketCreator.damageSkinResult(2, false, skinId, player.getMeso()));
            return;
        }

        player.gainMeso((int) -price, true, false, true);
        player.addDamageSkinOwned(skinId);
        player.saveCharToDB();
        c.sendPacket(PacketCreator.damageSkinResult(2, true, skinId, player.getMeso()));
    }
}
