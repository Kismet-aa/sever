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
package org.gms.server.maps;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.SkillFactory;
import org.gms.constants.skills.DualBlade;
import org.gms.util.PacketCreator;

import java.awt.*;

/**
 * @author Jan
 */
public class Summon extends AbstractAnimatedMapObject {
    private final Character owner;
    private final byte skillLevel;
    private final int skill;
    private int hp;
    private final SummonMovementType movementType;
    /**
     * [2026-09-24] v95 semantics: a summon carries its own expiry and the field
     * tick drops it once that passes (Summoned.expireTime + UserPool::removeSummoned).
     * <p>
     * 0 means "no self-expiry": the summon is then governed by whatever buff it was
     * attached to, which is how the pre-existing summons behave.
     */
    private long expireTime = 0;

    public Summon(Character owner, int skill, Point pos, SummonMovementType movementType) {
        this.owner = owner;
        this.skill = skill;
        this.skillLevel = owner.getSkillLevel(SkillFactory.getSkill(skill));
        if (skillLevel == 0) {
            throw new RuntimeException();
        }

        this.movementType = movementType;
        // [2026-09-24] 4341006 placement is owned by the CLIENT -- do not add an
        //   offset here.
        //
        //   The puppet has to stand where the mirror image stands: 50px to the
        //   side of the caster, opposite the facing.  summoned_avatar.cpp derives
        //   that from the owner's under-face layer flip and writes it straight
        //   into CAvatar::Init, so the server sends the plain caster position.
        //   Offsetting here as well would stack into 100px.
        //
        //   The earlier concern about CUserLocal::DoActiveSkill_Summon's
        //   drop-position search (its 15px fallback walks into
        //   CWvsPhysicalSpace2D::GetFootholdUnderneath and AVs on a null spatial
        //   table) does not apply: the client never probes for a drop position on
        //   this path, it passes the coordinates directly.
        setPosition(pos);
    }

    @Override
    public void sendSpawnData(Client client) {
        client.sendPacket(PacketCreator.spawnSummon(this, false));
    }

    @Override
    public void sendDestroyData(Client client) {
        client.sendPacket(PacketCreator.removeSummon(this, true));
    }

    public Character getOwner() {
        return owner;
    }

    public int getSkill() {
        return skill;
    }

    public int getHP() {
        return hp;
    }

    public void addHP(int delta) {
        this.hp += delta;
    }

    /**
     * Absolute expiry, on the same clock as {@code Server.getInstance().getCurrentTime()}.
     * 0 disables the self-expiry.
     */
    public long getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(long expireTime) {
        this.expireTime = expireTime;
    }

    public boolean isExpired(long now) {
        return expireTime != 0 && now >= expireTime;
    }

    public SummonMovementType getMovementType() {
        return movementType;
    }

    public boolean isStationary() {
        // 4341006 = 暗影双刀 镜像目标/傀儡召唤(v95 MIRRORED_TARGET): 原地不动、吸引怪物仇恨
        return (skill == 3111002 || skill == 3211002 || skill == 5211001 || skill == 13111004
                || skill == DualBlade.MIRRORED_TARGET);
    }

    public byte getSkillLevel() {
        return skillLevel;
    }

    @Override
    public MapObjectType getType() {
        return MapObjectType.SUMMON;
    }

    public final boolean isPuppet() {
        switch (skill) {
            case 3111002:   // Ranger.PUPPET
            case 3211002:   // Sniper.PUPPET
            case 13111004:  // WildHunter.JAGUAR_RIDER (v95 豹子)
            case DualBlade.MIRRORED_TARGET:   // 4341006 暗影双刀 傀儡召唤
                return true;
        }
        return false;
    }

    /**
     * 该召唤物是否携带"施法者外观"(v95 的 Avatar 型召唤物)。
     *
     * v95 服务端 SummonedPacket 在 nEnterType 之后写:
     *     encodeByte(avatarLook != null);              // bAvatarLook
     *     if (avatarLook != null) avatarLook.encode(outPacket);
     * 客户端 CSummoned::Init 读到该标志为真时, 会给召唤物内嵌一个用这段外观初始化的
     * CAvatar, 于是它被渲染成施法者的克隆体; 同时 CSummoned::PrepareActionLayer 因
     * "已持有一个 Avatar" 直接跳过整段 Skill.wz 取帧逻辑 —— 这正是 4341006 需要的,
     * 因为它的 summon 节点下只有 effect/effect0/repeat/repeat0, 没有任何动作帧,
     * 走原生取帧路径必然抛 CTerminateException 当场崩掉召唤。
     *
     * v83 客户端没有这条路径(已由 kaentake 的 summoned_avatar 模块按 v95 补齐),
     * 但协议字段由本服务端决定是否下发, 所以两类客户端都能安全共存:
     * 未打补丁的客户端不读这两个字段, 包尾多出的字节不会影响它。
     */
    public boolean hasAvatarLook() {
        return skill == DualBlade.MIRRORED_TARGET;
    }
}
