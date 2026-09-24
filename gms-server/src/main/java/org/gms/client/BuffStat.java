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
package org.gms.client;

public enum BuffStat {
    //SLOW(0x1L),
    MORPH(0x2L),
    RECOVERY(0x4L),
    MAPLE_WARRIOR(0x8L),
    STANCE(0x10L),
    SHARP_EYES(0x20L),
    MANA_REFLECTION(0x40L),
    //ALWAYS_RIGHT(0X80L),
    SHADOW_CLAW(0x100L),
    INFINITY(0x200L),
    HOLY_SHIELD(0x400L),
    HAMSTRING(0x800L),
    BLIND(0x1000L),
    CONCENTRATE(0x2000L),
    PUPPET(0x4000L),
    ECHO_OF_HERO(0x8000L),
    MESO_UP_BY_ITEM(0x10000L),
    GHOST_MORPH(0x20000L),
    AURA(0x40000L),
    CONFUSE(0x80000L),

    // ------ COUPON feature ------
    COUPON_EXP1(0x100000L),
    EXP_BUFF(0x40000000L),
    COUPON_EXP2(0x200000L),
    COUPON_EXP3(0x400000L), COUPON_EXP4(0x400000L),
    COUPON_DRP1(0x800000L),
    COUPON_DRP2(0x1000000L), COUPON_DRP3(0x1000000L),

    // ------ monster card buffs, thanks to Arnah (Vertisy) ------
    ITEM_UP_BY_ITEM(0x100000L),
    RESPECT_PIMMUNE(0x200000L),
    RESPECT_MIMMUNE(0x400000L),
    DEFENSE_ATT(0x800000L),
    DEFENSE_STATE(0x1000000L),

    HPREC(0x2000000L),
    MPREC(0x4000000L),
    DIVINE_BODY(0x10000000L),
    SPARK(0x20000000L),
    MAP_CHAIR(0x40000000L),
    FINALATTACK(0x80000000L),
    WATK(0x100000000L),
    WDEF(0x200000000L),
    MATK(0x400000000L),
    MDEF(0x800000000L),
    ACC(0x1000000000L),
    AVOID(0x2000000000L),
    SPEED(0x8000000000L),
    JUMP(0x10000000000L),
    MAGIC_GUARD(0x20000000000L),
    DARKSIGHT(0x40000000000L),
    BOOSTER(0x80000000000L),
    POWERGUARD(0x100000000000L),
    HYPERBODYHP(0x200000000000L),
    HYPERBODYMP(0x400000000000L),
    INVINCIBLE(0x800000000000L),
    SOULARROW(0x1000000000000L),
    COMBO(0x20000000000000L),
    SUMMON(0x20000000000000L),
    WK_CHARGE(0x40000000000000L),
    DRAGONBLOOD(0x80000000000000L),
    HOLY_SYMBOL(0x100000000000000L),
    MESOUP(0x200000000000000L),
    SHADOWPARTNER(0x400000000000000L),
    PICKPOCKET(0x800000000000000L),
    MESOGUARD(0x1000000000000000L),
    EXP_INCREASE(0x2000000000000000L),
    WEAKEN(0x4000000000000000L),
    MAP_PROTECTION(0x8000000000000000L),

    //all incorrect buffstats
    SLOW(0x200000000L, true),
    ELEMENTAL_RESET(0x200000000L, true),
    MAGIC_SHIELD(0x400000000L, true),
    MAGIC_RESISTANCE(0x800000000L, true),
    // needs Soul Stone
    //end incorrect buffstats

    WIND_WALK(0x400000000L, true),
    ARAN_COMBO(0x1000000000L, true),
    COMBO_DRAIN(0x2000000000L, true),
    COMBO_BARRIER(0x4000000000L, true),
    BODY_PRESSURE(0x8000000000L, true),
    SMART_KNOCKBACK(0x10000000000L, true),
    BERSERK(0x20000000000L, true),
    ENERGY_CHARGE(0x4000000000000L, true),
    DASH2(0x8000000000000L, true), // correct (speed)
    DASH(0x10000000000000L, true), // correct (jump)
    MONSTER_RIDING(0x20000000000000L, true),
    SPEED_INFUSION(0x40000000000000L, true),
    HOMING_BEACON(0x80000000000000L, true),

    // ============================================================================================
    // ★★ 【移植内容专用号段】—— 单一真源 = PortedBuffs.java（首次使用端口 buff 时自检位号）
    //
    //   为什么要号段: 客户端(CSecondaryStat::Decode = sub_781D0E)的掩码表只覆盖 bit 0..88
    //   (73 个单 bit 常量 + 动态额外槽 82..88; 仅 bit7 不解码), bit 89..127 客户端【完全不认】。
    //   所以 89..127 天然就是我们的专用号段: 客户端不解析 => 由插件侧的 PortedBuff 表在解码末尾
    //   按位消费记录 + 建图标(SetTemporary) + 按掩码取消 —— 与客户端原生位表【零耦合】,
    //   以后也不需要再做任何"选位分析"。
    //
    //   位从哪来(不再捡漏): 退役 6 个全库从未被引用的死条目, 收回它们的位作为号段初始容量 ——
    //     BERSERK_FURY=91  HANDS=102  STUN=113  POISON=114  SEAL=115  DARKNESS=116
    //     已分配: 91 = THORNS_EFFECT(荆棘), 102 = FINAL_CUT(终极斩); 113..116 留给后续移植 buff。
    //   ★ 新增移植 buff 的做法: 在 PortedBuffs.java 表里取下一个空位 + 这里加一条(位号升序、放末尾),
    //     插件 PortedBuff 表同步加一行即可。
    //
    //   排序要求(与插件"末尾消费"配合): 这些条目必须声明在枚举【最末尾】且位号升序,
    //   这样服务端写记录时它们排在最后, 插件在解码函数末尾(0x7869D0)按同样顺序消费。
    //   掩码写法: 号段都在第二段 => 值 = 1L << (位号 - 64), isFirst = false。
    // ============================================================================================
    THORNS_EFFECT(0x8000000L),    // 全局 bit91  第二段 bit27 = 4341007 荆棘, 值 = (暴击率 << 8) + 暴击伤害
    FINAL_CUT(0x4000000000L);     // 全局 bit102 第二段 bit38 = 4341002 终极斩

    private final long i;
    private final boolean isFirst;

    BuffStat(long i, boolean isFirst) {
        this.i = i;
        this.isFirst = isFirst;
    }

    BuffStat(long i) {
        this.i = i;
        this.isFirst = false;
    }

    public long getValue() {
        return i;
    }

    public boolean isFirst() {
        return isFirst;
    }

    @Override
    public String toString() {
        return name();
    }
}
