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
        // [2026-09-27 兼容修复] 旧客户端只发 opcode、不带 payload 字节时，
        //   readByte() 会抛 IndexOutOfBoundsException（ridx2/widx2），handler 早退，
        //   开关既不翻转也不保存。无数据字节时按 cmd=1（切换）处理。
        int cmd = 1;
        if (p.available() >= 1) {
            cmd = p.readByte();
        }
        // [2026-09-27 幂等修复] cmd 语义 = 目标状态（0=关闭 1=开启），不再是"翻转命令"。
        //   旧实现 next = !chr.isAllowViewEquip() 与客户端 !g_bAllowViewEquip 双重盲翻转，
        //   任一次不同步就永久错位（表现为"提示已开启却看不到 / 重开勾选状态回退"）。
        boolean next = (cmd != 0);
        if (next == chr.isAllowViewEquip()) {
            // [2026-09-27 修复回归] 状态未变化也必须回执 + 提示：
            //   玩家点了开关就必须有反馈（旧版行为），否则表现为"勾了没反应"。
            c.sendPacket(PacketCreator.equipViewState(next));
            chr.dropMessage(5, "装备属性查看" + (next ? "已开启" : "已关闭"));
            return;
        }
        chr.setAllowViewEquip(next);
        chr.saveCharToDB(); // 持久化到 characters.allow_view_equip（UPDATE 已含该列），重开游戏不回退
        // 下发最新状态给客户端（初始化/校正勾选框）
        c.sendPacket(PacketCreator.equipViewState(next));
        chr.dropMessage(5, "装备属性查看" + (next ? "已开启" : "已关闭"));
    }
}
