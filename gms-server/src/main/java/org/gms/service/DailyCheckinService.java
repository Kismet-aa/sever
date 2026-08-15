package org.gms.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.gms.dao.entity.DailyCheckinConfigDO;
import org.gms.dao.entity.DailyCheckinLogDO;
import org.gms.dao.entity.DailyCheckinRewardDO;
import org.gms.dao.entity.DailyCheckinRewardGrantDO;
import org.gms.dao.mapper.DailyCheckinConfigMapper;
import org.gms.dao.mapper.DailyCheckinLogMapper;
import org.gms.dao.mapper.DailyCheckinRewardGrantMapper;
import org.gms.dao.mapper.DailyCheckinRewardMapper;
import org.gms.model.dto.DailyCheckinCopyDTO;
import org.gms.model.dto.DailyCheckinQueryDTO;
import org.gms.model.dto.DailyCheckinStatus;
import org.gms.server.DailyCheckinRewards;
import org.gms.net.server.Server;
import org.gms.util.PacketCreator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DailyCheckinService {

    /** 当前生效周期（游戏端读取的 28 天配置固定取此周期）。 */
    private static final int ACTIVE_CYCLE = 1;


    @Autowired
    private DailyCheckinRewardMapper rewardMapper;
    @Autowired
    private DailyCheckinRewardGrantMapper grantMapper;
    @Autowired
    private DailyCheckinLogMapper logMapper;
    @Autowired
    private DailyCheckinConfigMapper configMapper;

    /** 是否已上架（内存镜像，与 daily_checkin_config 表一致）。 */
    private volatile boolean published = false;

    /** 启动即把数据库中的签到奖励载入运行时缓存，并读取上架状态 */
    @PostConstruct
    public void init() {
        loadConfig();
        reloadCache();
    }

    private void loadConfig() {
        try {
            DailyCheckinConfigDO cfg = configMapper.selectOneByQuery(QueryWrapper.create().eq("id", 1));
            if (cfg == null) {
                cfg = DailyCheckinConfigDO.builder().id(1).published(0).build();
                configMapper.insert(cfg);
            }
            published = cfg.getPublished() != null && cfg.getPublished() == 1;
            DailyCheckinRewards.setPublished(published);
        } catch (Exception e) {
            log.warn("[DailyCheckin] 读取上架配置失败，默认未上架", e);
            published = false;
            DailyCheckinRewards.setPublished(false);
        }
    }

    public List<DailyCheckinRewardDO> getRewards() {
        List<DailyCheckinRewardDO> rewards = rewardMapper.selectListByQuery(
                QueryWrapper.create().eq("cycle", ACTIVE_CYCLE).orderBy("day", true));
        // 统计每天奖励明细数量，供前端判断“重置”按钮是否显示
        Map<Integer, Long> counts = grantMapper.selectAll().stream()
                .collect(Collectors.groupingBy(DailyCheckinRewardGrantDO::getRewardId, Collectors.counting()));
        rewards.forEach(r -> r.setGrantCount((int) (long) counts.getOrDefault(r.getId(), 0L)));
        return rewards;
    }

    public DailyCheckinRewardDO updateReward(DailyCheckinRewardDO submit) {
        // 新建时不传周期则归入当前生效周期，确保保存后能被 getRewards(cycle=ACTIVE_CYCLE) 查到
        if (submit.getCycle() == null) {
            submit.setCycle(ACTIVE_CYCLE);
        }
        // id 为空时，先按 (day, cycle) 查是否已存在记录；存在则复用其 id 走更新，
        // 避免 INSERT 撞 UNIQUE KEY uq_day(day)，同时让前端能拿到 id 去关联奖励明细
        if (submit.getId() == null && submit.getDay() != null) {
            DailyCheckinRewardDO exist = rewardMapper.selectOneByQuery(
                    QueryWrapper.create().eq("day", submit.getDay()).eq("cycle", submit.getCycle()));
            if (exist != null) {
                submit.setId(exist.getId());
            }
        }
        // 图标未配置时自动推导：取该天第一个道具的物品ID，仍为空则置 0（客户端显示空白）
        if (submit.getIconItemId() == null) {
            int icon = 0;
            if (submit.getId() != null) {
                List<DailyCheckinRewardGrantDO> gs = grantMapper.selectListByQuery(
                        QueryWrapper.create().eq("reward_id", submit.getId()).orderBy("order_num", true));
                if (gs != null && !gs.isEmpty() && gs.getFirst().getItemId() != null) {
                    icon = gs.getFirst().getItemId();
                }
            }
            submit.setIconItemId(icon);
        }
        // 这些列在库中为 NOT NULL，未传值时不设置默认值，避免 insert 因字段为 null 失败
        if (submit.getMesos() == null) {
            submit.setMesos(0);
        }
        if (submit.getSlotType() == null) {
            submit.setSlotType(0);
        }
        if (submit.getSlotCount() == null) {
            submit.setSlotCount(0);
        }
        if (submit.getComment() == null) {
            submit.setComment("");
        }
        rewardMapper.insertOrUpdate(submit);
        // insertOrUpdate 在部分 MyBatis-Flex 版本下不会回填自增 id；这里兜底按 (day, cycle) 重新查询，
        // 保证前端能拿到新记录的 id 去关联奖励明细（否则未配置的天保存时会因 reward_id 为空报错）
        if (submit.getId() == null && submit.getDay() != null) {
            DailyCheckinRewardDO created = rewardMapper.selectOneByQuery(
                    QueryWrapper.create().eq("day", submit.getDay()).eq("cycle", submit.getCycle()));
            if (created != null) {
                submit.setId(created.getId());
            }
        }
        reloadCache();
        return submit;
    }

    @Transactional
    public void deleteReward(Integer id) {
        rewardMapper.deleteById(id);
        grantMapper.deleteByQuery(QueryWrapper.create().where("reward_id=?", id));
        reloadCache();
    }

    /**
     * 整条重置某天奖励：主奖励字段归零（保留该天记录，不删库），并清空其全部道具明细。
     * 当天从未入库（id 为 null）时视为已是默认状态，直接返回。
     */
    @Transactional
    public void resetReward(Integer id) {
        if (id == null) {
            return;
        }
        DailyCheckinRewardDO r = rewardMapper.selectOneById(id);
        if (r == null) {
            return;
        }
        r.setIconItemId(0);
        r.setMesos(0);
        r.setSlotType(0);
        r.setSlotCount(0);
        r.setComment("");
        rewardMapper.update(r);
        grantMapper.deleteByQuery(QueryWrapper.create().where("reward_id=?", id));
        reloadCache();
    }

    public List<DailyCheckinRewardGrantDO> getGrants(Integer rewardId) {
        return grantMapper.selectListByQuery(
                QueryWrapper.create().eq("reward_id", rewardId).orderBy("order_num", true));
    }

    public void updateGrant(DailyCheckinRewardGrantDO grant) {
        // 前端未带 rewardId（如未配置的天首次保存）时，按 (day, cycle) 找到或创建当天奖励记录，
        // 避免 grant 的 reward_id 为 null 触发数据库 NOT NULL 约束
        Integer rewardId = grant.getRewardId();
        if (rewardId == null && grant.getDay() != null) {
            rewardId = ensureReward(grant.getDay(), grant.getCycle()).getId();
            grant.setRewardId(rewardId);
        }
        // 这些列在库中为 NOT NULL 且部分无默认值，未传值时补 0，避免 insert 因字段为 null 失败
        if (grant.getQuantity() == null) {
            grant.setQuantity(1);
        }
        if (grant.getExpireDays() == null) {
            grant.setExpireDays(0);
        }
        if (grant.getRequireLevel() == null) {
            grant.setRequireLevel(0);
        }
        if (grant.getRequireVip() == null) {
            grant.setRequireVip(0);
        }
        if (grant.getOrderNum() == null) {
            grant.setOrderNum(0);
        }
        grantMapper.insertOrUpdate(grant);
        rederiveIcon(grant.getRewardId());
        reloadCache();
    }

    /**
     * 按 (day, cycle) 查找当天奖励记录；不存在则创建一条默认记录并返回（保证带自增 id）。
     * 用于前端未传 rewardId 时仍能正确关联奖励明细。
     */
    private DailyCheckinRewardDO ensureReward(Integer day, Integer cycle) {
        if (cycle == null) {
            cycle = ACTIVE_CYCLE;
        }
        DailyCheckinRewardDO exist = rewardMapper.selectOneByQuery(
                QueryWrapper.create().eq("day", day).eq("cycle", cycle));
        if (exist != null) {
            return exist;
        }
        DailyCheckinRewardDO r = DailyCheckinRewardDO.builder()
                .day(day)
                .cycle(cycle)
                .iconItemId(0)
                .mesos(0)
                .slotType(0)
                .slotCount(0)
                .comment("")
                .build();
        rewardMapper.insert(r);
        if (r.getId() == null) {
            DailyCheckinRewardDO created = rewardMapper.selectOneByQuery(
                    QueryWrapper.create().eq("day", day).eq("cycle", cycle));
            if (created != null) {
                r.setId(created.getId());
            }
        }
        return r;
    }


    public void deleteGrant(Integer id) {
        DailyCheckinRewardGrantDO g = grantMapper.selectOneById(id);
        grantMapper.deleteById(id);
        if (g != null) {
            rederiveIcon(g.getRewardId());
        }
        reloadCache();
    }

    /** 根据某天奖励的第一个道具重新推导其在客户端显示的图标（无道具则置 0）。 */
    private void rederiveIcon(Integer rewardId) {
        if (rewardId == null) {
            return;
        }
        DailyCheckinRewardDO r = rewardMapper.selectOneById(rewardId);
        if (r == null) {
            return;
        }
        List<DailyCheckinRewardGrantDO> gs = grantMapper.selectListByQuery(
                QueryWrapper.create().eq("reward_id", rewardId).orderBy("order_num", true));
        int icon = 0;
        if (gs != null && !gs.isEmpty() && gs.getFirst().getItemId() != null) {
            icon = gs.getFirst().getItemId();
        }
        r.setIconItemId(icon);
        rewardMapper.update(r);
    }

    /**
     * 上架：仅当当前生效周期的 28 天全部已配置奖励时才允许上架；否则抛出异常。
     * 上架后向客户端发包才会生效。
     */
    @Transactional
    public void publish() {
        List<DailyCheckinRewardDO> rewards = getRewards();
        java.util.Set<Integer> days = rewards.stream()
                .filter(this::hasRewardContent)
                .map(DailyCheckinRewardDO::getDay)
                .collect(java.util.stream.Collectors.toSet());
        for (int d = 1; d <= DailyCheckinRewards.CYCLE_DAYS; d++) {
            if (!days.contains(d)) {
                throw new IllegalStateException("第 " + d + " 天尚未配置奖励，无法上架");
            }
        }
        DailyCheckinConfigDO cfg = configMapper.selectOneByQuery(QueryWrapper.create().eq("id", 1));
        if (cfg == null) {
            cfg = DailyCheckinConfigDO.builder().id(1).build();
        }
        cfg.setPublished(1);
        cfg.setUpdatedAt(new Date());
        configMapper.insertOrUpdate(cfg);
        published = true;
        DailyCheckinRewards.setPublished(true);

        // 上架后，立即向所有在线且达等级的玩家推送快照，使签到按钮实时出现（无需重登 / 换频道）。
        Server.getInstance().getWorlds().forEach(world ->
                world.getPlayerStorage().getAllCharacters().forEach(chr -> {
                    if (chr.getLevel() >= DailyCheckinRewards.MIN_LEVEL) {
                        // 上架即向已达等级的玩家无条件推送签到快照，使按钮常驻显示（含全签完的 claimable=0 走常驻态）。
                        // 取消原先 claimable>=1 才推送的过滤，避免全签完玩家收不到快照而按钮消失。
                        int claimable = chr.refreshCheckin();
                        chr.sendPacket(PacketCreator.dailyCheckinSnapshot(claimable, chr.getCheckinClaimed(), 0));
                    }
                }));
    }

    /**
     * 下架：停止向客户端发包（保留配置）。
     */
    @Transactional
    public void unpublish() {
        DailyCheckinConfigDO cfg = configMapper.selectOneByQuery(QueryWrapper.create().eq("id", 1));
        if (cfg == null) {
            cfg = DailyCheckinConfigDO.builder().id(1).build();
        }
        cfg.setPublished(0);
        cfg.setUpdatedAt(new Date());
        configMapper.insertOrUpdate(cfg);
        published = false;
        DailyCheckinRewards.setPublished(false);

        // 下架后，立即通知所有在线玩家隐藏签到按钮（客户端收到 close 包会把 ready 置 false）。
        Server.getInstance().getWorlds().forEach(world ->
                world.getPlayerStorage().getAllCharacters().forEach(chr ->
                        chr.sendPacket(PacketCreator.dailyCheckinClose())));
    }

    /** 当前已配置的天数（当前生效周期）：仅统计真正配置了奖励的天。 */
    public int configuredDays() {
        return (int) getRewards().stream()
                .filter(this::hasRewardContent)
                .count();
    }

    /** 判断某天是否真正配置了奖励：主奖励(金币/扩容)有值，或存在道具明细。 */
    private boolean hasRewardContent(DailyCheckinRewardDO r) {
        if (r.getMesos() != null && r.getMesos() > 0) {
            return true;
        }
        if (r.getSlotType() != null && r.getSlotType() > 0) {
            return true;
        }
        return r.getGrantCount() != null && r.getGrantCount() > 0;
    }

    /** 上架状态 + 已配置天数，供后台展示。 */
    public DailyCheckinStatus status() {
        return new DailyCheckinStatus(published, configuredDays());
    }

    /**
     * 把 fromCycle 这一整期(28天)的奖励配置（含每天明细）整体复制为 toCycle。
     * 若 toCycle 已存在部分配置，复制前会先清空该周期，保证结果为整期覆盖。
     */
    @Transactional
    public void copyCycle(DailyCheckinCopyDTO dto) {
        Integer fromCycle = dto.getFromCycle() == null ? ACTIVE_CYCLE : dto.getFromCycle();
        Integer toCycle = dto.getToCycle();
        if (toCycle == null || toCycle.equals(fromCycle)) {
            throw new IllegalArgumentException("目标周期无效或与源周期相同");
        }
        // 清空目标周期旧配置
        List<DailyCheckinRewardDO> oldTargets = rewardMapper.selectListByQuery(
                QueryWrapper.create().eq("cycle", toCycle).orderBy("day", true));
        for (DailyCheckinRewardDO old : oldTargets) {
            grantMapper.deleteByQuery(QueryWrapper.create().where("reward_id=?", old.getId()));
        }
        rewardMapper.deleteByQuery(QueryWrapper.create().where("cycle=?", toCycle));

        List<DailyCheckinRewardDO> src = rewardMapper.selectListByQuery(
                QueryWrapper.create().eq("cycle", fromCycle).orderBy("day", true));
        for (DailyCheckinRewardDO r : src) {
            DailyCheckinRewardDO copy = DailyCheckinRewardDO.builder()
                    .day(r.getDay())
                    .iconItemId(r.getIconItemId())
                    .mesos(r.getMesos())
                    .slotType(r.getSlotType())
                    .slotCount(r.getSlotCount())
                    .comment(r.getComment())
                    .cycle(toCycle)
                    .build();
            rewardMapper.insert(copy);
            Integer newRewardId = copy.getId();

            List<DailyCheckinRewardGrantDO> grants = grantMapper.selectListByQuery(
                    QueryWrapper.create().eq("reward_id", r.getId()).orderBy("order_num", true));
            for (DailyCheckinRewardGrantDO g : grants) {
                DailyCheckinRewardGrantDO grantCopy = DailyCheckinRewardGrantDO.builder()
                        .rewardId(newRewardId)
                        .itemId(g.getItemId())
                        .quantity(g.getQuantity())
                        .expireDays(g.getExpireDays())
                        .requireLevel(g.getRequireLevel())
                        .requireVip(g.getRequireVip())
                        .orderNum(g.getOrderNum())
                        .build();
                grantMapper.insert(grantCopy);
            }
        }
        reloadCache();
    }

    /** 分页查询领取日志。 */
    public Page<DailyCheckinLogDO> getLogs(DailyCheckinQueryDTO q) {
        QueryWrapper qw = QueryWrapper.create();
        if (q.getCharId() != null) {
            qw.eq("char_id", q.getCharId());
        }
        if (q.getCharName() != null && !q.getCharName().isBlank()) {
            qw.like("char_name", q.getCharName());
        }
        if (q.getCycle() != null) {
            qw.eq("cycle", q.getCycle());
        }
        if (q.getStartTime() != null) {
            qw.ge("claim_time", q.getStartTime());
        }
        if (q.getEndTime() != null) {
            qw.le("claim_time", q.getEndTime());
        }
        qw.orderBy("claim_time", false);
        int page = q.getPage() <= 0 ? 1 : q.getPage();
        int size = q.getSize() <= 0 ? 20 : q.getSize();
        return logMapper.paginate(page, size, qw);
    }

    /** 领取总数（可按周期过滤）。 */
    public long countLogs(DailyCheckinQueryDTO q) {
        QueryWrapper qw = QueryWrapper.create();
        if (q.getCycle() != null) {
            qw.eq("cycle", q.getCycle());
        }
        return logMapper.selectCountByQuery(qw);
    }

    /**
     * 记录一次成功的签到领取——仅写入 daily_checkin_log，不打印控制台。
     */
    public void logClaim(int charId, String charName, String ip, int day) {
        DailyCheckinLogDO log = DailyCheckinLogDO.builder()
                .charId(charId)
                .charName(charName)
                .ip(ip)
                .day(day)
                .cycle(ACTIVE_CYCLE)
                .claimTime(new Date())
                .build();
        logMapper.insert(log);
    }

    /**
     * 把数据库中的奖励重建为 DailyCheckinRewards 运行时用的 Reward[]（28 天，缺失天用默认占位）。
     * 即使表尚未创建也会安全退化为默认配置。只加载当前生效周期(ACTIVE_CYCLE)。
     */
    public void reloadCache() {
        try {
            List<DailyCheckinRewardDO> rewards = rewardMapper.selectListByQuery(
                    QueryWrapper.create().eq("cycle", ACTIVE_CYCLE).orderBy("day", true));
            Map<Integer, DailyCheckinRewardDO> byDay = rewards.stream()
                    .collect(Collectors.toMap(DailyCheckinRewardDO::getDay, r -> r, (a, b) -> a));

            Map<Integer, List<DailyCheckinRewardGrantDO>> grantsByReward = grantMapper.selectAll().stream()
                    .collect(Collectors.groupingBy(DailyCheckinRewardGrantDO::getRewardId));

            DailyCheckinRewards.Reward[] days = new DailyCheckinRewards.Reward[DailyCheckinRewards.CYCLE_DAYS];
            for (int d = 1; d <= DailyCheckinRewards.CYCLE_DAYS; d++) {
                DailyCheckinRewardDO r = byDay.get(d);
                if (r == null) {
                    days[d - 1] = DailyCheckinRewards.defaultReward();
                    continue;
                }
                List<DailyCheckinRewardGrantDO> gs = grantsByReward
                        .getOrDefault(r.getId(), new ArrayList<>())
                        .stream()
                        .sorted(Comparator.comparingInt(g -> g.getOrderNum() == null ? 0 : g.getOrderNum()))
                        .toList();
                DailyCheckinRewards.Grant[] grants = gs.stream().map(g ->
                        new DailyCheckinRewards.Grant(
                                g.getItemId() == null ? 0 : g.getItemId(),
                                g.getQuantity() == null ? 1 : g.getQuantity(),
                                g.getExpireDays() == null ? 0 : g.getExpireDays()))
                        .toArray(DailyCheckinRewards.Grant[]::new);
                days[d - 1] = new DailyCheckinRewards.Reward(
                        r.getIconItemId() == null ? 0 : r.getIconItemId(),
                        r.getMesos() == null ? 0 : r.getMesos(),
                        grants,
                        r.getSlotType() == null ? 0 : r.getSlotType(),
                        r.getSlotCount() == null ? 0 : r.getSlotCount());
            }
            DailyCheckinRewards.setRewards(days);
        } catch (Exception e) {
            log.error("[DailyCheckin] 加载签到奖励缓存失败，保持默认配置", e);
        }
    }
}
