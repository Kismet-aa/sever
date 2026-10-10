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
import org.gms.server.life.Monster;
import org.gms.server.maps.MapleMap;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Point;

/**
 * 地狱锁链 4341005 的拉怪包（客户端 -> 服务器，RecvOpcode.MONSTER_MAGNET = 0x3715）。
 *
 * <p>为什么要有这个包 —— 完全照 v95 原版逻辑（IDA GMS_v95.0_U_DEVM，PDB 泄露版全名）：
 * <pre>
 *   CUserLocal::DoActiveSkill_HookAndHit   (0x9412A9)
 *     -> CUserLocal::TryDoingMonsterMagnet (0x940570)
 *          nRange = 等级数据->nRange;
 *          FindHitMobInTrapezoid_Plural(... nMaxCount:15, bSortByDistance:1);
 *          for each mob:
 *              anMobMove[i] = (is4341005) + 3;        // 4341005 => 4 => 可被拖拽
 *              CMob::AddDamageInfo(...);
 *          ... GetBallUOL + RegisterHookingChainAnimation（链子钩怪） + TryRegisterSerialAttack
 *          COutPacket oPacket(103);                   // ★ magnet 包，不是普通攻击包
 *            Encode4(time); Encode4(skillID); Encode1(SLV); Encode4(count);
 *            for each mob: Encode4(mobID); Encode1(anMobMove == 3 || 4);
 *            Encode1(moveAction &amp; 1);
 * </pre>
 * 即「哪几只怪要被拉」由【客户端】算好并上报，服务端只按标志执行。v83 没有 103 号包，
 * 所以客户端自定义了 0x3715，包体字段顺序与 v95 逐字节同形（见插件 PacketDispatcher.cpp
 * 里 kMonsterMagnetOpcode 那段注释）。
 *
 * <p>本类只做"拉动"这一件事：伤害仍由近战攻击包(0x29/0x2C)走常规结算，不在这里重复计算，
 * 避免二次伤害。
 */
public final class MonsterMagnetHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(MonsterMagnetHandler.class);

    /** 只服务这一个技能，其他技能上报一律忽略。 */
    private static final int CHAINS_OF_HELL = 4341005;

    /** v95 同样是 nMobCount > 15 就整发包放弃（TryDoingMonsterMagnet 里的返回值判断）。 */
    private static final int MAX_MOBS = 15;

    /** 把怪拖到玩家左右多少像素处（怪保留原 y，只改 x）。 */
    private static final int PULL_GAP = 60;

    @Override
    public final void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }

        p.readInt();                     // time：原版的发包时间戳，这里不需要
        int skillId = p.readInt();
        byte skillLevel = p.readByte();  // 等级以服务端自己的记录为准，客户端这个字段只是占位
        int count = p.readInt();
        if (skillId != CHAINS_OF_HELL || count <= 0 || count > MAX_MOBS) {
            return;
        }

        MapleMap map = player.getMap();
        Point chrPos = player.getPosition();
        int pulled = 0;

        for (int i = 0; i < count; i++) {
            int mobOid = p.readInt();
            byte drag = p.readByte();
            if (drag == 0) {
                continue;                // 客户端标记"这只不拉"（v95 里 anMobMove 不是 3/4）
            }

            Monster monster = map.getMonsterByOid(mobOid);
            if (monster == null || !monster.isAlive() || monster.isBoss()) {
                continue;                // Boss / 已死 / 不在本图：跳过（与官方 Magnet 一致）
            }

            // (1) 先把怪拖到玩家身边。resetMobPosition = 改坐标 + 广播 moveMonster +
            //     处理 aggro 控制器（Monster.java），所以同地图其他玩家也看得到。
            Point mobPos = monster.getPosition();
            int dx = mobPos.x - chrPos.x;
            if (Math.abs(dx) > PULL_GAP) {
                int nx = (dx > 0) ? chrPos.x + PULL_GAP : chrPos.x - PULL_GAP;
                monster.resetMobPosition(new Point(nx, mobPos.y));
            }

            // (2) 再走官方 Magnet 的那一套：catchMonster 动画 + 仇恨/控制权交给玩家。
            map.broadcastMessage(player, PacketCreator.catchMonster(mobOid, (byte) 1), false);
            monster.aggroClearDamages();
            monster.aggroMonsterDamage(player, 1);
            monster.aggroSwitchController(player, true);
            pulled++;
        }

        byte moveAction = p.readByte();  // 原版末尾的 moveAction & 1，仅记录

        log.info("[MonsterMagnet] player={} skill={} level={} reported={} pulled={} moveAction={}",
                player.getId(), skillId, skillLevel, count, pulled, moveAction);
    }
}
