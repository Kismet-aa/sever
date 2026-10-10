/*
    This file is part of the HeavenMS MapleStory Server
    Copyleft (L) 2016 - 2019 RonanLana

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
import org.gms.constants.skills.DualBlade;
import org.gms.constants.skills.Gunslinger;
import org.gms.constants.skills.NightWalker;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.gms.server.TimerManager;
import org.gms.server.life.Monster;
import org.gms.server.maps.MapleMap;
import org.gms.util.PacketCreator;

import java.awt.*;
import java.awt.Point;

/*
 * @author GabrielSin
 */
public class GrenadeEffectHandler extends AbstractPacketHandler {
    private static final Logger log = LoggerFactory.getLogger(GrenadeEffectHandler.class);

    // [2026-09-28] 怪物炸弹(4341003) 延迟爆炸参数，取自官方实现(v95/kinoko)：
    //   v95 CUser::ThrowGrenade 对 4341003 用 tLimitTime = now + 950ms；
    //   kinoko SkillConstants.MONSTER_BOMB_RANGE = Rect.of(-220, -150, 220, 0)，
    //   到点伤害 = min(calcDamageMax(user), mob.hp - 100)。
    private static final long MONSTER_BOMB_DELAY_MS = 950L;
    private static final int MONSTER_BOMB_RANGE_X = 220;
    private static final int MONSTER_BOMB_RANGE_TOP = -150;
    private static final int MONSTER_BOMB_RANGE_BOTTOM = 0;

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        Point position = new Point(p.readInt(), p.readInt());
        int keyDown = p.readInt();
        int skillId = p.readInt();

        switch (skillId) {
            // [2026-09-28] 暗影双刀投掷类技能：客户端走的就是这条弹体通道
            //   (kaentake 客户端 0x95EFC5 -> COutPacket(109=0x6D)，字段 x,y,keyDown,skillId)。
            case DualBlade.FLASHBANG:      // 4321002 闪光弹（致盲由 StatEffect 的 4321002 case 生效）
            case NightWalker.POISON_BOMB:
            case Gunslinger.GRENADE: {
                int skillLevel = chr.getSkillLevel(skillId);
                if (skillLevel > 0) {
                    chr.getMap().broadcastMessage(chr, PacketCreator.throwGrenade(chr.getId(), position, keyDown, skillId, skillLevel), position);
                }
                break;
            }
            // ★ [2026-09-28] 怪物炸弹 4341003：官方是"延迟爆炸"——
            //   弹体落地后并不立刻结算，服务端计时到点再对范围内怪物结算伤害
            //   (v95: tLimitTime = 投掷 + 950ms；kinoko: 范围 Rect(-220,-150,220,0)、
            //    伤害 = min(calcDamageMax, mob.hp - 100))。
            //   v83 没有 TimeBomb 状态位/回包，这里直接用 TimerManager 计时 + MapleMap.damageMonster；
            //   客户端本地弹体命中发来的即时攻击包由 AbstractDealDamageHandler 侧忽略（见那里的 4341003），
            //   所以不会出现"即时 + 延迟"双倍伤害。
            case DualBlade.MONSTER_BOMB: {
                int skillLevel = chr.getSkillLevel(skillId);
                if (skillLevel > 0) {
                    chr.getMap().broadcastMessage(chr, PacketCreator.throwGrenade(chr.getId(), position, keyDown, skillId, skillLevel), position);

                    final MapleMap map = chr.getMap();
                    final int baseDamage = chr.calculateMaxBaseDamage(chr.getTotalWatk());
                    final Point landing = new Point(position.x, position.y);
                    TimerManager.getInstance().schedule(() -> {
                        if (chr.getMap() != map) {
                            return;
                        }
                        int hit = 0;
                        for (Monster mob : map.getAllMonsters()) {
                            if (!mob.isAlive()) {
                                continue;
                            }
                            Point mobPos = mob.getPosition();
                            if (Math.abs(mobPos.x - landing.x) <= MONSTER_BOMB_RANGE_X
                                    && mobPos.y - landing.y >= MONSTER_BOMB_RANGE_TOP
                                    && mobPos.y - landing.y <= MONSTER_BOMB_RANGE_BOTTOM) {
                                int dmg = Math.min(baseDamage, Math.max(1, mob.getHp() - 100));
                                // ★ [2026-09-29] 必须先广播伤害包 —— Monster.damage() 只改 HP，
                                //   不发 damageMonster 包。标准攻击流程是
                                //   "monster.damage(...) + map.broadcastMessage(PacketCreator.damageMonster(oid, dmg))"
                                //   (见 AbstractDealDamageHandler:651/782)。少了广播这一步，
                                //   客户端不显示伤害数字、伤害统计也拿不到 —— 就是"没结算伤害"的现象。
                                map.broadcastMessage(PacketCreator.damageMonster(mob.getObjectId(), dmg), mob.getPosition());
                                map.damageMonster(chr, mob, dmg);
                                // ★ [2026-09-29] 伤害统计上报：原实现只有 damageMonster，
                                //   少了 dptOnDamage，所以迷你面板/伤害统计里根本看不到炸弹伤害
                                //   （对照 SummonDamageHandler:145 的写法：player.dptOnDamage(skill, dmg)）。
                                chr.dptOnDamage(skillId, dmg);
                                ++hit;
                            }
                        }
                        log.info("Monster bomb (4341003) exploded at {} by {}: {} mob(s) hit, baseDmg={}",
                                landing, chr.getName(), hit, baseDamage);
                    }, MONSTER_BOMB_DELAY_MS);
                }
                break;
            }
            default:
                log.warn("The skill id: {} is not coded in {}", skillId, getClass().getSimpleName());
        }
    }

}