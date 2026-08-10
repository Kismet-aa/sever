package org.gms.service;

import com.mybatisflex.core.query.QueryWrapper;
import org.gms.client.Character;
import org.gms.client.Skill;
import org.gms.client.SkillFactory;
import org.gms.constants.skills.Beginner;
import org.gms.constants.skills.Hermit;
import org.gms.constants.skills.Noblesse;
import org.gms.dao.entity.HyperSkillPointsDO;
import org.gms.dao.mapper.HyperSkillPointsMapper;
import org.gms.util.PacketCreator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.HashSet;

@Service
public class HyperSkillService {

    private static final int RESET_MESO_COST = 100000000;

    private static final Set<Integer> HYPER_SKILL_IDS = new HashSet<>();

    static {
        HYPER_SKILL_IDS.add(Beginner.SUPER_SAIYAN);
        HYPER_SKILL_IDS.add(Beginner.KAMEHAMEHA);
        HYPER_SKILL_IDS.add(Hermit.KAMEHAMEHA);
        HYPER_SKILL_IDS.add(Hermit.SUPER_SAIYAN);
        HYPER_SKILL_IDS.add(Noblesse.SUPER_SAIYAN);
        HYPER_SKILL_IDS.add(Noblesse.KAMEHAMEHA);
    }

    @Autowired
    private HyperSkillPointsMapper hyperSkillPointsMapper;

    public static boolean isHyperSkill(int skillId) {
        return HYPER_SKILL_IDS.contains(skillId);
    }

    public int getPoints(long characterId) {
        HyperSkillPointsDO points = hyperSkillPointsMapper.selectOneByQuery(QueryWrapper.create().eq("character_id", characterId));
        return points != null ? points.getPoints() : 0;
    }

    public void setPoints(long characterId, int points) {
        HyperSkillPointsDO pointsDO = hyperSkillPointsMapper.selectOneByQuery(QueryWrapper.create().eq("character_id", characterId));
        if (pointsDO == null) {
            pointsDO = HyperSkillPointsDO.builder()
                    .characterId(characterId)
                    .points(points)
                    .build();
        } else {
            pointsDO.setPoints(points);
        }
        hyperSkillPointsMapper.insertOrUpdate(pointsDO);
    }

    public void addPoints(long characterId, int amount) {
        int current = getPoints(characterId);
        setPoints(characterId, current + amount);
    }

    public boolean spendPoints(long characterId, int amount) {
        int current = getPoints(characterId);
        if (current >= amount) {
            setPoints(characterId, current - amount);
            return true;
        }
        return false;
    }

    public boolean assignPoint(Character player, int skillId) {
        if (!isHyperSkill(skillId)) {
            return false;
        }

        Skill skill = SkillFactory.getSkill(skillId);
        int currentLevel = player.getSkillLevel(skill);
        int maxLevel = skill.getMaxLevel();

        if (currentLevel >= maxLevel) {
            return false;
        }

        if (!spendPoints(player.getId(), 1)) {
            return false;
        }

        player.changeSkillLevel(skill, (byte) (currentLevel + 1), skill.getMaxLevel(), player.getSkillExpiration(skill));
        syncPoints(player);
        return true;
    }

    public boolean resetPoints(Character player) {
        if (player.getMeso() < RESET_MESO_COST) {
            return false;
        }

        player.gainMeso(-RESET_MESO_COST);

        for (int skillId : HYPER_SKILL_IDS) {
            Skill skill = SkillFactory.getSkill(skillId);
            player.changeSkillLevel(skill, (byte) 0, skill.getMaxLevel(), player.getSkillExpiration(skill));
        }

        int totalSpent = calculateTotalSpent(player);
        setPoints(player.getId(), totalSpent);
        syncPoints(player);
        return true;
    }

    private int calculateTotalSpent(Character player) {
        int total = 0;
        for (int skillId : HYPER_SKILL_IDS) {
            Skill skill = SkillFactory.getSkill(skillId);
            total += player.getSkillLevel(skill);
        }
        return total;
    }

    public void ensureSkills(Character player) {
        for (int skillId : HYPER_SKILL_IDS) {
            Skill skill = SkillFactory.getSkill(skillId);
            if (skill != null && player.getSkillLevel(skill) == 0) {
                player.changeSkillLevel(skill, (byte) 0, skill.getMaxLevel(), -1);
            }
        }
    }

    public void syncPoints(Character player) {
        int points = getPoints(player.getId());
        player.sendPacket(PacketCreator.hyperSkillPoints(points, player));
    }
}
