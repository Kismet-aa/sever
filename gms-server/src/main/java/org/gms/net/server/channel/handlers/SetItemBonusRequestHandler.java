package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.SetItemManager;
import org.gms.util.PacketCreator;

/**
 * RecvOpcode.SET_ITEM_BONUS_REQUEST = 0x177.
 * 客户端在悬停套装装备 / 绘制套装框前，发送 setId 向服务端按需拉取该套装展示数据。
 * 服务端回应：
 *   - 0x175：全局最终伤害% + 伤害皮肤（供伤害数字渲染，与 refreshSetBonus 主动推送一致）
 *   - 0x176（mode=1 单条更新）：仅回该 setId 的技能加成文本与 enabled 标记。
 * enabled 由 Etc.wz/SetItemInfo.img.xml 花名册（validWzSetIds）判定：禁用套装（节点已被移除）
 * 返回 enabled=0 且文本为空 -> 客户端据此不绘制该套装加成（关闭就不绘制）。
 */
public final class SetItemBonusRequestHandler extends AbstractPacketHandler {

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        int setId = p.readInt();
        if (setId <= 0) {
            return;
        }

        // 0x175：全局最终伤害%+伤害皮肤（始终以服务端计算结果为准，幂等）
        SetItemManager.SetBonus total = SetItemManager.getTotalSetBonus(chr);
        c.sendPacket(PacketCreator.setItemFinalDamageBonus(total.finalDamagePercent, total.damageSkinId));

        // 该 setId 是否启用：依赖 Etc.wz/SetItemInfo.img.xml（禁用时已移除节点 -> 不在 validWzSetIds）
        boolean enabled = SetItemManager.getValidWzSetIds().contains(setId);
        String text = enabled ? SetItemManager.buildSetSkillText(setId, chr.getJob().getId()) : "";
        c.sendPacket(PacketCreator.setItemSkillBonusSingle(setId, enabled, text));
    }
}
