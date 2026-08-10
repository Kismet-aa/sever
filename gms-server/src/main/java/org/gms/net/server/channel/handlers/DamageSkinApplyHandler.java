package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.DamageSkinCatalog;
import org.gms.util.PacketCreator;

/**
 * RecvOpcode.DAMAGE_SKIN_APPLY = 0x110. 客户端请求装备某伤害皮肤。
 * Wire: int skinId (0 = 卸下). 服务端校验拥有后写库，回 0x172，并广播 0x173 给同图玩家。
 */
public final class DamageSkinApplyHandler extends AbstractPacketHandler {

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }
        int skinId = p.readInt();

        // 默认皮肤对所有角色视为已拥有，可直接装备，跳过目录/拥有校验。
        // 0 = 卸下，同样无需校验。
        boolean isDefault = (skinId == DamageSkinCatalog.DEFAULT_SKIN_ID);
        if (skinId != 0 && !isDefault && !DamageSkinCatalog.contains(skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(1, false, skinId, player.getMeso()));
            return;
        }
        if (skinId != 0 && !isDefault && !player.ownsDamageSkin(skinId)) {
            c.sendPacket(PacketCreator.damageSkinResult(1, false, skinId, player.getMeso()));
            return;
        }

        player.setDamageSkinActive(skinId);
        player.saveCharToDB();
        c.sendPacket(PacketCreator.damageSkinResult(1, true, skinId, player.getMeso()));

        // 广播给同图玩家，使其 CMob::OnHit 能按攻击者 cid 显示对应皮肤
        if (player.getMap() != null) {
            player.getMap().broadcastMessage(PacketCreator.damageSkinBroadcast(player.getId(), skinId));
        }
    }
}
