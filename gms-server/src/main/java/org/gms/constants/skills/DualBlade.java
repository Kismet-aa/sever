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
package org.gms.constants.skills;

/**
 * 暗影双刀（430系列）技能 ID 常量。
 * 技能 ID 以 gms-95 (Kinoko) 侦察真实 ID 为准，勿与 README 示意 ID 混淆。
 */
public class DualBlade {
    // 双刀客 1转 (430)
    public static final int KATARA_MASTERY = 4300000;   // 双刀精通
    public static final int TRIPLE_STAB = 4301001;      // 三段刺击
    public static final int KATARA_BOOSTER = 4301002;   // 双刀加速

    // 侠盗 2转 (431)
    // ★[2026-09-22] 4310004 暗影抗性(被动): Skill.wz 的 level/<lv> 属性 =
    //   mhpR(每级最大HP增加%, 1级=1 .. 20级=10) + asrR(异常状态抗性%) + terR(属性抗性%)
    //   目前只实现 mhpR(最大HP增加), 抗性部分(服务端抗性减免)未实现。
    public static final int SHADOW_RESISTANCE_DB = 4310004;  // 暗影抗性
    public static final int SLASH_STORM = 4311003;      // 旋风斩

    // 暗影双刀 3转 (432)
    public static final int TORNADO_SPIN = 4321000;     // 龙卷风
    // [2026-09-22 清理] 删掉 TORNADO_SPIN_ATTACK_OLD(4321001) / FLASHBANG_OLD(4321002):
    //   与下面的 TORNADO_SPIN_ATTACK / FLASHBANG **同值**, 且零引用 —— 留着只会让人选错。

    // 以下按**技能 ID 升序**排列(因此 431/432/433/434 段混在一起, 不是按转职分段)
    // ★ID 以 gms-95 客户端 DoActiveSkill 分发树为准：
    //   4331002 = 镜像分身(StatChange, rShadowPartner==4331002)，
    //   4331003 = 猫头鹰之灵，4331004 = upperStab，4331005 = 俯冲突击。
    //   旧的 4331003/4331004 命名与实际 ID 错位，会把猫头鹰当镜像分身。
    // [2026-09-22 清理] 删掉 MIRROR_IMAGE_EXTRA(4331003): 名字写着"镜像",
    //   实际是猫头鹰之灵, 与 OWL_SPIRIT 撞值 —— 引用它会把猫头鹰当成分身处理。
    public static final int MIRROR_IMAGE = 4331002;     // 幻影镜像
    public static final int BLOODY_STORM = 4331000;     // 血刃风暴
    public static final int OWL_SPIRIT = 4331003;       // 猫头鹰之灵
    public static final int UPPER_STAB = 4331004;       // 上刺
    public static final int FLYING_ASSAULTER = 4331005; // 俯冲突击
    public static final int SELF_HASTE = 4311001;       // 自我敏捷
    public static final int FATAL_BLOW = 4311002;       // 致命一击
    public static final int TORNADO_SPIN_ATTACK = 4321001; // 旋风攻击
    public static final int FLASHBANG = 4321002;        // 闪光弹
    public static final int FLASH_JUMP_DB = 4321003;    // 二段跳
    public static final int MAPLE_WARRIOR_DB = 4341000; // 勇士
    public static final int FINAL_CUT = 4341002;        // 终极斩
    public static final int SUDDEN_RAID = 4341004;      // 突袭
    public static final int CHAINS_OF_HELL = 4341005;   // 地狱锁链
    public static final int THORNS = 4341007;           // 荆棘

    // 暗隐双刀 5转 (434)
    // ★[2026-09-22] 这一段的旧命名与上面的 4转块**同值冲突**, 按 gms-95 分发树订正:
    //     4341002 终极斩 FINAL_CUT   (旧名 PHANTOM_BLOW 幻影一刀, 已删)
    //     4341004 突袭   SUDDEN_RAID (旧名 BLADE_FURY  双刀暴走, 已删)
    //     4341007 荆棘   THORNS      —— 注意 BLADE_MASTERY 也是 4341007, **同值异名**;
    //             它在 Character.java 里被当作 434 职业的"双刀奥义"使用, 保留原名不动,
    //             只是这里记一笔: 改这段前先确认服务端 WZ 里 4341007 到底是哪个技能。
    public static final int MONSTER_BOMB = 4341003;     // 怪物炸弹（三栖）
    public static final int MIRRORED_TARGET = 4341006;  // 召唤镜像
    public static final int BLADE_MASTERY = 4341007;    // 434 职业"双刀奥义"(与 THORNS 同 ID)
    public static final int HEROS_WILL_DB = 4341008;    // 英雄之意志

    // ============================================================================================
    // [2026-10-10] 终极斩 4341002 的 psdSkill 列表 —— 官方叫"部分攻击技能"。
    //   Skill.wz/434.img.xml 里 4341002 顶层有 psd=1 + psdSkill 目录, 列出的就是这些技能:
    //     4311002 致命一击 / 4311003 双刀风暴 / 4321001 旋风攻击 / 4331000 血雨腥风 /
    //     4331004 上位刺击 / 4331005 地狱锁链前段
    //   它们享受 4341002 的两份加成(v95 语义):
     //     ① 永久: 每级 damR(5%→25%)     —— 本类暂未接线(见 AbstractDealDamageHandler 注释)
    //     ② 限时: 释放终极斩后 y*蓄力/600 (142→200), 持续 time 秒(20→44)
    // ============================================================================================
    private static final int[] FINAL_CUT_BOOSTED_SKILLS = {
            4311002, 4311003, 4321001, 4331000, 4331004, 4331005,
    };

    /** 该技能是否享受终极斩 4341002 的伤害加成(psdSkill 列表成员)。 */
    public static boolean isFinalCutBoostedSkill(int skillId) {
        for (int id : FINAL_CUT_BOOSTED_SKILLS) {
            if (id == skillId) {
                return true;
            }
        }
        return false;
    }
}
