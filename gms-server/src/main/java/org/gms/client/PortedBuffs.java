package org.gms.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 移植内容(buff)专用号段 ——【单一真源】+ 自检。
 *
 * <p>背景（详见 {@link BuffStat} 末尾的号段说明）：客户端 {@code CSecondaryStat::Decode}
 * (sub_781D0E) 的掩码表只覆盖 bit 0..88（73 个单 bit 常量 + 动态额外槽 82..88，仅 bit7 不解码），
 * bit 89..127 客户端【完全不认】。因此 89..127 就是移植内容的专用号段：
 * 客户端侧由插件 {@code tempstat.cpp} 的 {@code kPortedBuffs} 表在解码末尾按位消费记录、
 * 建图标(SetTemporary)、按掩码取消 —— 与客户端原生位表零耦合。
 *
 * <p>配套约束（缺一条就会整包错位，均已实证并落实）：
 * <ul>
 *   <li>{@code PacketCreator.giveBuff}/{@code giveForeignBuff} 必须按<b>客户端位号升序</b>写记录
 *       （客户端 CSecondaryStat::Decode 就是按位号升序逐位消费定长 10 字节记录）——
 *       已由 {@code PacketCreator.sortByClientBit()} 保证；</li>
 *   <li>89..127 位客户端不消费其记录，由客户端插件在解码末尾按同序逐个消费（表里没列出的也要消费，
 *       只是不建图标），否则包尾字段错位；</li>
 *   <li>图标自存的掩码 = 该位本身 ⇒ 取消由客户端原生按掩码匹配完成（ResetTemporary），无需额外代码。</li>
 * </ul>
 *
 * <p>本表 = ① 我们<b>新分配</b>的移植位；② 客户端认不出的<b>原生</b>位（如 BOOSTER=107 双刀加速、
 * SHADOWPARTNER=122 镜像分身）在客户端插件里也一并纳入同一套处理（图标由插件建），
 * 但它们不是本表分配的位，故不列入 {@link Slot}。
 *
 * <p>新增一个移植 buff 的完整步骤（不需要再做任何 IDA 选位分析）：
 * <ol>
 *   <li>在本表 {@link Slot} 里分配下一个空位（位号 = 全局掩码位，必须 ≥ {@link #SEGMENT_MIN}）；</li>
 *   <li>{@link BuffStat} 里增加同名条目，值 = {@code 1L << (位号 - 64)}（isFirst=false），
 *       声明在枚举最末尾、位号升序；</li>
 *   <li>插件 {@code tempstat.cpp} 的 {@code kPortedBuffs} 表同步加一行（位号/技能/type/效果回调）；</li>
 *   <li>服务端 {@code StatEffect} 把该 buff 加进 statups（值编码自定，插件按同一约定解码）。</li>
 * </ol>
 *
 * <p>自检：{@link #touch()}（首次使用端口 buff 时自动调用）检查 —— 位号区间、表内互不重复、
 * 与"非移植"BuffStat 不重叠、与枚举条目逐位一致。发现问题只打印 ERROR，不抛异常（不影响运行，
 * 但一定会暴露在日志里）。
 */
public final class PortedBuffs {

    private static final Logger log = LoggerFactory.getLogger(PortedBuffs.class);

    /** 号段下界：客户端掩码表覆盖到 88，89 起为客户端不识别的专用号段。 */
    public static final int SEGMENT_MIN = 89;
    /** 号段上界：掩码共 128 位。 */
    public static final int SEGMENT_MAX = 127;

    /**
     * 位分配表 —— 唯一真源。
     * <p>位号来源：退役 6 个全库从未被引用的死条目并收回其位 ——
     * BERSERK_FURY=91、HANDS=102、STUN=113、POISON=114、SEAL=115、DARKNESS=116。
     */
    public enum Slot {
        /** 4341007 荆棘：值 = (暴击率 &lt;&lt; 8) + 暴击伤害；插件读走后用于暴击计算。 */
        THORNS_EFFECT(91, 4341007, "荆棘"),
        /** 4341002 终极斩（预留，暂无效果）。 */
        FINAL_CUT(102, 4341002, "终极斩"),
        ;
        // ★ 下一个空位 = 113（113/114/115/116 = 退役位，待后续移植 buff 使用）

        private final int bit;
        private final int skillId;
        private final String displayName;

        Slot(int bit, int skillId, String displayName) {
            this.bit = bit;
            this.skillId = skillId;
            this.displayName = displayName;
        }

        /** 全局掩码位号（89..127）。 */
        public int getBit() {
            return bit;
        }

        /** 对应技能 id。 */
        public int getSkillId() {
            return skillId;
        }

        public String getDisplayName() {
            return displayName;
        }

        /** 位号 -> BuffStat 第二段掩码值（本号段恒为第二段）。 */
        public long mask() {
            return 1L << (bit - 64);
        }
    }

    private static boolean checked = false;

    /** 首次使用端口 buff 时调用一次；重复调用无副作用。 */
    public static synchronized void touch() {
        if (checked) {
            return;
        }
        checked = true;
        validate();
    }

    private static void validate() {
        long usedInTable = 0L;
        for (Slot slot : Slot.values()) {
            final int bit = slot.getBit();
            final long mask = slot.mask();

            if (bit < SEGMENT_MIN || bit > SEGMENT_MAX) {
                log.error("[PortedBuffs] {} 位号 {} 越界，必须在 {}..{}",
                        slot.name(), bit, SEGMENT_MIN, SEGMENT_MAX);
            }
            if ((usedInTable & mask) != 0) {
                log.error("[PortedBuffs] {} 位号 {} 与本表其它槽重复", slot.name(), bit);
            }
            usedInTable |= mask;

            BuffStat self = null;
            try {
                self = BuffStat.valueOf(slot.name());
            } catch (IllegalArgumentException ignored) {
                // 下面统一报错
            }
            if (self == null) {
                log.error("[PortedBuffs] BuffStat 缺少同名条目 {}（位号 {}）", slot.name(), bit);
            } else if (self.isFirst() || self.getValue() != mask) {
                log.error("[PortedBuffs] BuffStat.{} 位值 0x{} 与号段表 bit{} (0x{}) 不一致",
                        slot.name(), Long.toHexString(self.getValue()), bit, Long.toHexString(mask));
            }

            for (BuffStat other : BuffStat.values()) {
                if (other.name().equals(slot.name()) || other.isFirst()) {
                    continue;
                }
                if ((other.getValue() & mask) != 0) {
                    log.error("[PortedBuffs] 位 {} 与原生 BuffStat.{} 重叠 —— 请换位或退役该原生条目",
                            bit, other.name());
                }
            }
        }
        log.info("[PortedBuffs] 号段自检完成: {} 个移植槽，号段 {}..{}",
                Slot.values().length, SEGMENT_MIN, SEGMENT_MAX);
    }

    private PortedBuffs() {
    }
}
