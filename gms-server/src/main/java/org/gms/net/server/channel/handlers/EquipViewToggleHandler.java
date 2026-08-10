package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;

/**
 * RecvOpcode.EQUIP_VIEW_TOGGLE = 0x3717.
 * 客户端（游戏内选项，类似"是否允许组队邀请"）切换"是否允许其他玩家查看本角色装备属性"。
 * 包内容：Encode1(1) 表示切换（true/false 翻转）。
 * 关闭时其他玩家只能看到带了什么装备（含戒5/戒6），看不到增强属性（scrolls/potential）。
 */
public final class EquipViewToggleHandler extends AbstractPacketHandler {

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        int cmd = p.readByte();
        if (cmd != 1) {
            return;
        }
        boolean next = !chr.isAllowViewEquip();
        chr.setAllowViewEquip(next);
        chr.saveCharToDB(); // 持久化到 characters.allow_view_equip（UPDATE 已含该列），重开游戏不回退
        // 下发最新状态给客户端（初始化/校正勾选框）
        c.sendPacket(PacketCreator.equipViewState(next));
        chr.dropMessage(5, "装备属性查看" + (next ? "已开启" : "已关闭"));
    }
}
