package org.gms.server.beauty;

import org.gms.util.DatabaseConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 外观覆盖存储：动漫皮肤(帽槽) + 伤害皮肤，统一存一张 char_appearance 表。
 * 动漫皮肤白名单来自 9310058.js 的 ComicList（与服务端校验用，防止客户端发送任意 itemid 冒充外观）。
 */
public class AppearanceOverlayStorage {
    private static final Logger log = LoggerFactory.getLogger(AppearanceOverlayStorage.class);

    // 动漫皮肤白名单（来源：111款阿尔泰皮肤分享 GMS083适配 / scripts/npc/9310058.js ComicList）
    private static final Set<Integer> ANIME_CAP_WHITELIST = Set.of(
            1008956,
            1008955,
            1008953,
            1008950,
            1008948,
            1008946,
            1008960,
            1008942,
            1008940,
            1008939,
            1008933,
            1008959,
            1008927,
            1008926,
            1008923,
            1008918,
            1008913,
            1008910,
            1008901,
            1008900,
            1008906,
            1008929,
            1009911,
            1009912,
            1009913,
            1009914,
            1009915,
            1009916,
            1009917,
            1009918,
            1009919,
            1009920,
            1009921,
            1009923,
            1009930,
            1009943,
            1009922,
            1009924,
            1009927,
            1009937,
            1009938,
            1009939,
            1009928,
            1009929,
            1009931,
            1009932,
            1009925,
            1009926,
            1009934,
            1009933,
            1009935,
            1009936,
            1009940,
            1009941,
            1009942,
            1009944,
            1009945,
            1009946,
            1009947,
            1009948,
            1009949,
            1009950,
            1009951,
            1009952,
            1009953,
            1009954,
            1009955,
            1009956,
            1009957,
            1009958,
            1009959,
            1009960,
            1009961,
            1009962,
            1009963,
            1009964,
            1009965,
            1009966,
            1009967,
            1009968,
            1009969,
            1009970,
            1009971,
            1009972,
            1009973,
            1009974,
            1009975,
            1009976,
            1009977,
            1009978,
            1009979,
            1009980,
            1009981,
            1009982,
            1009983,
            1009984,
            1009985,
            1009986,
            1009987,
            1009988,
            1009989,
            1009990,
            1009991,
            1009992,
            1009993,
            1009994,
            1009995,
            1009996,
            1009997,
            1009998,
            1009999
    );

    private static final List<Integer> ANIME_CAP_LIST = new ArrayList<>(ANIME_CAP_WHITELIST);

    public static boolean isAnimeCapValid(int itemId) {
        return itemId == 0 || ANIME_CAP_WHITELIST.contains(itemId);
    }

    public static int getAnimeIdAt(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= ANIME_CAP_LIST.size()) {
            return 0;
        }
        return ANIME_CAP_LIST.get(slotIndex);
    }

    public static int animeWhitelistSize() {
        return ANIME_CAP_LIST.size();
    }

    public static int getAnimeCapOverlay(int charId) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT anime_cap_overlay FROM char_appearance WHERE char_id = ?")) {
            ps.setInt(1, charId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("anime_cap_overlay");
                }
            }
        } catch (SQLException e) {
            log.error("加载动漫皮肤覆盖失败 charId={}", charId, e);
        }
        return 0;
    }

    public static void setAnimeCapOverlay(int charId, int itemId) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO char_appearance (char_id, anime_cap_overlay, damage_skin) VALUES (?, ?, 0) "
                             + "ON DUPLICATE KEY UPDATE anime_cap_overlay = VALUES(anime_cap_overlay)")) {
            ps.setInt(1, charId);
            ps.setInt(2, itemId);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("保存动漫皮肤覆盖失败 charId={}", charId, e);
        }
    }

    // 伤害皮肤：预留，后续移植伤害皮肤时使用（同表 char_appearance.damage_skin）
    public static int getDamageSkin(int charId) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT damage_skin FROM char_appearance WHERE char_id = ?")) {
            ps.setInt(1, charId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("damage_skin");
                }
            }
        } catch (SQLException e) {
            log.error("加载伤害皮肤失败 charId={}", charId, e);
        }
        return 0;
    }

    public static void setDamageSkin(int charId, int value) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO char_appearance (char_id, anime_cap_overlay, damage_skin) VALUES (?, 0, ?) "
                             + "ON DUPLICATE KEY UPDATE damage_skin = VALUES(damage_skin)")) {
            ps.setInt(1, charId);
            ps.setInt(2, value);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("保存伤害皮肤失败 charId={}", charId, e);
        }
    }
}
