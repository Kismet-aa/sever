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

import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.net.server.Server;
import org.gms.net.server.coordinator.session.Hwid;
import org.gms.util.PacketCreator;

import java.net.InetAddress;

/**
 * 游戏内(频道服)选角请求: 客户端在 ESC 主菜单"切换角色"后, 服务端下发角色列表,
 * 客户端显示选角界面并选择某角色时发来 CHAR_SELECT(0x13)。
 *
 * 复用换频道(changeChannel)的迁移机制: 设 session transition + 发 CHANNEL_CHANGE(同频道),
 * 客户端据此重连到同一频道服, 由 PlayerLoggedinHandler 消费 transition 并载入所选角色。
 * 全程无需回到登录界面、无需重输密码。
 *
 * 注意: 本处理器刻意【不】调用 SessionCoordinator.attemptGameSession —— 因为此时客户端仍连在
 * 频道服(旧角色在线), 调它会被判 REMOTE_LOGGEDIN 失败。真正的账号冲突校验在客户端
 * CHANNEL_CHANGE 重连后由 PlayerLoggedinHandler 完成(那时旧连接已断开, hwid 已释放)。
 */
public final class CharSelectFromGameHandler extends AbstractPacketHandler {

    @Override
    public final void handlePacket(InPacket p, Client c) {
        final int charId = p.readInt();
        final String macs = p.readString();
        final String hostString = p.readString();
        final Hwid hwid = Hwid.fromHostString(hostString);
        c.updateMacs(macs);
        c.updateHwid(hwid);

        final Server server = Server.getInstance();
        if (!server.haveCharacterEntry(c.getAccID(), charId)) {
            c.disconnect(true, false);
            return;
        }

        // 设 transition(写 accounts.loggedin = LOGIN_SERVER_TRANSITION), 客户端重连后据此载入角色
        c.setCharacterOnSessionTransitionState(charId);

        try {
            // 必须用 getServerIP(带 charId), 不能用 getChannelChange:
            // 换频道时客户端用"当前角色"作重连 charId(角色不变), 但本场景选的是不同角色,
            // 只有 getServerIP 把所选 charId 带回客户端, 否则重连后 PLAYER_LOGGEDIN 会拿旧角色
            // 与 transition 不匹配而断开。客户端收到 SERVER_IP 后重连到该频道服并载入所选角色。
            final String[] socket = server.getInetSocket(c, c.getWorld(), c.getChannel());
            c.sendPacket(PacketCreator.getServerIP(InetAddress.getByName(socket[0]), Integer.parseInt(socket[1]), charId));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public final boolean validateState(Client c) {
        return true;
    }
}
