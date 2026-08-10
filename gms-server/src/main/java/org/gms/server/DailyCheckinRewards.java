package org.gms.server;

import org.gms.client.Client;
import org.gms.client.inventory.manipulator.InventoryManipulator;

/**
 * Daily Check-In reward table — THE ONE FILE YOU EDIT to define what each of the 28 days grants.
 *
 * ============================== MOCK / SAMPLE DATA ==============================
 * Out of the box every day grants 1 meso. Replace the DAYS table below with your own rewards.
 * Each day supports:
 *   - iconItemId : the item whose icon is drawn in that day's slot (sent to the client). Must be a
 *                  REAL item id with an icon. For meso-only days, pick any representative item.
 *   - mesos      : mesos granted on claim (0 = none).
 *   - grants     : items granted on claim (id, qty, optional expireDays for timed cash items).
 *   - slotType   : 0 = none, else an inventory type to expand on claim (1=Equip 2=Use 3=Set-up
 *                  4=Etc 5=Cash) by slotCount slots, via Character.gainSlots.
 *
 * The tooltip the client shows on hover is built from this table (item names via
 * ItemInformationProvider.getName + mesos/slot lines).
 * ===============================================================================
 */
public final class DailyCheckinRewards {

    private static final long ONE_DAY_MS = 86_400_000L;
    public static final int CYCLE_DAYS = 28;
    /** Characters below this level can't see or use the Daily Check-In window. */
    public static final int MIN_LEVEL = 15;

    /** A single item grant. expireDays 0 = permanent; >0 = expires that many days from claim. */
    public record Grant(int itemId, int qty, int expireDays) {
        public Grant(int itemId, int qty) {
            this(itemId, qty, 0);
        }
    }

    /** One day's reward. */
    public record Reward(int iconItemId, int mesos, Grant[] grants, int slotType, int slotCount) {
        Reward(int iconItemId, int mesos, Grant[] grants) {
            this(iconItemId, mesos, grants, 0, 0);
        }
    }

    private static final Grant[] NONE = new Grant[0];

    // 未配置 / 无图标时的占位：0 表示客户端不绘制图标（空白）。
    private static final int NO_ICON = 0;

    // -------- DB-DRIVEN (since BeiDou 1.10) --------
    // DAYS is now loaded from the database at server start (DailyCheckinService.reloadCache)
    // and refreshed whenever an admin edits the config in gms-ui. Days not present in the DB
    // fall back to defaultReward() so the client window still renders all 28 slots.
    private static volatile Reward[] DAYS = defaultRewards();

    private static Reward[] defaultRewards() {
        Reward[] days = new Reward[CYCLE_DAYS];
        for (int d = 0; d < CYCLE_DAYS; d++) {
            days[d] = new Reward(NO_ICON, 1, NONE);   // mock: 1 meso, 无图标
        }
        return days;
    }

    /** Replace the in-memory reward table (called by DailyCheckinService). */
    public static void setRewards(Reward[] rewards) {
        if (rewards != null && rewards.length == CYCLE_DAYS) {
            DAYS = rewards;
        }
    }

    /**
     * 是否已上架（全部 28 天配置完成且管理员在后台确认发布）。
     * 未上架时不向客户端发包（登录推送、OPEN/CLAIM、GM 命令均被拦截）。
     */
    private static volatile boolean PUBLISHED = false;

    public static boolean isPublished() {
        return PUBLISHED;
    }

    public static void setPublished(boolean published) {
        PUBLISHED = published;
    }

    /** A single no-op day used for days not configured in the database. */
    public static Reward defaultReward() {
        return new Reward(NO_ICON, 1, NONE);
    }

    private DailyCheckinRewards() {
    }

    private static String slotTabName(int t) {
        switch (t) {
            case 1:  return "Equip";
            case 2:  return "Use";
            case 3:  return "Set-up";
            case 4:  return "Etc";
            case 5:  return "Cash";
            default: return "";
        }
    }

    /** Item id whose icon the client draws for {@code day} (1-based), or 0 if out of range. */
    public static int iconItemId(int day) {
        if (day < 1 || day > DAYS.length) {
            return 0;
        }
        return DAYS[day - 1].iconItemId();
    }

    /**
     * Grant the full reward for {@code day} (1-based). Best-effort: each piece is granted
     * independently. Returns false only if the day is out of range.
     */
    public static boolean grantDay(Client c, int day) {
        if (day < 1 || day > DAYS.length) {
            return false;
        }
        Reward r = DAYS[day - 1];
        if (r.mesos() > 0) {
            c.getPlayer().gainMeso(r.mesos(), true);
        }
        for (Grant g : r.grants()) {
            long expiration = g.expireDays() > 0 ? System.currentTimeMillis() + g.expireDays() * ONE_DAY_MS : -1;
            InventoryManipulator.addById(c, g.itemId(), (short) g.qty(), expiration);
        }
        if (r.slotType() > 0 && r.slotCount() > 0) {
            c.getPlayer().gainSlots(r.slotType(), r.slotCount());
        }
        return true;
    }

    /** Human-readable multi-line breakdown for {@code day}, used as the client's hover tooltip. */
    public static String tooltip(int day) {
        if (day < 1 || day > DAYS.length) {
            return "";
        }
        Reward r = DAYS[day - 1];
        ItemInformationProvider ii = ItemInformationProvider.getInstance();
        StringBuilder sb = new StringBuilder();
        sb.append("第 ").append(day).append(" 天\n");
        for (Grant g : r.grants()) {
            String name = ii.getName(g.itemId());
            if (name == null || name.isBlank()) {
                name = "物品 " + g.itemId();
            }
            sb.append("- ").append(name);
            if (g.qty() > 1) {
                sb.append(" x").append(g.qty());
            }
            if (g.expireDays() > 0) {
                sb.append(" (").append(g.expireDays()).append(g.expireDays() == 1 ? " 天)" : " 天)");
            }
            sb.append('\n');
        }
        if (r.mesos() > 0) {
            sb.append("- ").append(String.format("%,d", r.mesos())).append(" 金币\n");
        }
        if (r.slotType() > 0 && r.slotCount() > 0) {
            sb.append("- +").append(r.slotCount()).append(" ").append(slotTabName(r.slotType())).append(" 栏位\n");
        }
        int len = sb.length();
        if (len > 0 && sb.charAt(len - 1) == '\n') {
            sb.setLength(len - 1);
        }
        return sb.toString();
    }
}
