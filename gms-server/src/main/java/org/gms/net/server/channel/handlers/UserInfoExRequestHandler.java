package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.InventoryType;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.SetItemManager;
import org.gms.util.PacketCreator;

import java.util.Map;

/**
 * RecvOpcode.USERINFOEX_REQUEST = 0x3716.
 * 客户端在查看其他玩家的角色信息面板（CUIUserInfoDetail）并悬停某件装备时，
 * 发送 (type=1, charID, itemID) 请求该装备的完整增强属性（scrolls/potential 等，WZ 基础属性之外的真实数值）。
 * 服务端回应 SendOpcode.USERINFOEX_RESULT = 0x3716：
 *   - 被查看玩家 allowViewEquip=true：回该装备真实增强属性（供客户端 tooltip 完整显示）
 *   - 被查看玩家 allowViewEquip=false：回全 0 属性（客户端只能看到带了什么装备，看不到具体属性，与原生一致）
 * 仅支持同 channel 在线玩家。
 */
public final class UserInfoExRequestHandler extends AbstractPacketHandler {

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        int type = p.readByte();
        if (type != 1) {
            return;
        }
        int charID = p.readInt();
        int itemID = p.readInt();
        if (itemID <= 0) {
            return;
        }

        Character target = c.getChannelServer().getPlayerStorage().getCharacterById(charID);
        if (target == null) {
            return;
        }

        // 被查看玩家的套装件数（无论是否允许查看属性，套装件数都应下发，用于套装面板展示）
        Map<Integer, Integer> setCounts = SetItemManager.getEquippedSetCounts(target);

        // [2026-09-27 修复] 双向开关：只有【请求者】与【被查看者】双方都开启，才能看到真实属性。
        //   此前只校验被查看者 -> 自己关闭后仍能看到别人（与设计不符）。
        //   任一关闭：回全 0 属性（保留装备列表/套装件数，与"被查看者关闭"的原表现一致）。
        if (!chr.isAllowViewEquip() || !target.isAllowViewEquip()) {
            c.sendPacket(PacketCreator.userInfoExResult(charID, itemID, null, setCounts));
            return;
        }

        // 从被查看玩家装备栏找该 itemID 对应的装备（含戒5/戒6）
        Equip found = null;
        for (Item it : target.getInventory(InventoryType.EQUIPPED).list()) {
            if (it != null && it.getItemId() == itemID) {
                found = (Equip) it;
                break;
            }
        }
        c.sendPacket(PacketCreator.userInfoExResult(charID, itemID, found, setCounts));
    }
}
