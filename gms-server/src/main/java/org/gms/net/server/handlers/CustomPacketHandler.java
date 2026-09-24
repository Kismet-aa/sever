/*
    This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
               Matthias Butz <matze@odinms.de>
               Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.net.server.handlers;

import org.gms.client.Client;
import org.gms.client.Character;
import org.gms.net.PacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;

public class CustomPacketHandler implements PacketHandler {
    private static final byte DAMAGE_RANK_OPEN = 1;
    private static final byte DAMAGE_RANK_RESET = 2;
    private static final byte DAMAGE_RANK_CLOSE = 3;
    // 客户端上报"本次攻击里影子(镜像分身/影分身)打了多少" -> u8 有效标志 + u64
    // ★ 客户端必须先发这个包、再发攻击包: 同一 TCP 流按序处理, 攻击结算时才拿得到。
    private static final byte MIRROR_SHADOW_REPORT = 6;
    // 战斗统计(左侧按钮): 7=开始(清空并计时) 8=停止(冻结保留) 9=拉取当前快照(不清空)
    private static final byte BATTLE_STATS_START = 7;
    private static final byte BATTLE_STATS_STOP = 8;
    private static final byte BATTLE_STATS_REQUEST = 9;

    @Override
    public void handlePacket(InPacket p, Client c) {
        final Character chr = c.getPlayer();
        if (chr != null && p.available() > 0) {
            final byte subType = p.readByte();
            switch (subType) {
                case DAMAGE_RANK_OPEN:
                    chr.damageRankOpen();
                    return;
                case DAMAGE_RANK_RESET:
                    chr.damageRankReset();
                    return;
                case DAMAGE_RANK_CLOSE:
                    chr.damageRankClose();
                    return;
                case MIRROR_SHADOW_REPORT:
                    // { u8 有效标志, u64 影子伤害 } —— 标志=0 也是有效上报, 表示"本次没有影子"
                    if (p.available() >= 9) {
                        final boolean shadowValid = p.readByte() != 0;
                        chr.dptReportShadowDamage(shadowValid, p.readLong());
                    }
                    return;
                case BATTLE_STATS_START:
                    chr.battleStatsStart();
                    return;
                case BATTLE_STATS_STOP:
                    chr.battleStatsStop();
                    return;
                case BATTLE_STATS_REQUEST:
                    chr.battleStatsRequest();
                    return;
                default:
                    break;
            }
        }

        if (p.available() > 0 && c.getGMLevel() >= 4) {
            c.sendPacket(PacketCreator.customPacket(p.readBytes(p.available())));
        }
    }

    @Override
    public boolean validateState(Client c) {
        return true;
    }
}
