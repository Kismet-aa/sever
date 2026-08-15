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
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.maps.MapObject;
import org.gms.util.PacketCreator;

public final class CharInfoRequestHandler extends AbstractPacketHandler {

    @Override
    public final void handlePacket(InPacket p, Client c) {
        p.skip(4);
        int cid = p.readInt();
        MapObject target = c.getPlayer().getMap().getMapObject(cid);
        if (target != null) {
            if (target instanceof Character player) {

                if (c.getPlayer().getId() != player.getId()) {
                    player.exportExcludedItems(c);
                }
                c.sendPacket(PacketCreator.charInfo(player));
                // TODO[六戒查看面板]: 紧接着下发批量装备属性（0x3716 type=2），客户端一次拿齐全部数据。
                // 暂注释：当前客户端 DLL 的 UserInfoEx_HandleInbound 对六戒(position=-52/-53)无对应处理，
                // 角色穿六戒时一发此包即崩。待客户端 userinfodetail.cpp 支持六戒槽位解析与绘制后再打开。
                // c.sendPacket(PacketCreator.equipBatchResult(player));
            }
        }
    }
}
