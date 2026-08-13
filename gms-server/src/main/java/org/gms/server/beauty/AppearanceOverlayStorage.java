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

/**
 * 外观覆盖存储：动漫皮肤(帽槽) + 伤害皮肤，统一存一张 char_appearance 表。
 * 动漫皮肤白名单来自 cashshop_window_anime 表（可后台上/下架管理，原写死常量已迁出）。
 * 仅改数据源，不改动幻化生效逻辑（itemeff.cpp hook / APPLY_ANIME 写入广播）。
 */
public class AppearanceOverlayStorage {
    private static final Logger log = LoggerFactory.getLogger(AppearanceOverlayStorage.class);

    // 动漫皮肤白名单（运行时从 cashshop_window_anime 表加载，仅 on_sale=1）。
    private static volatile List<Integer> animeList = loadAnimeList();

    private static List<Integer> loadAnimeList() {
        List<Integer> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT item_id FROM cashshop_window_anime WHERE on_sale = 1 ORDER BY sort_order, id")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(rs.getInt("item_id"));
                }
            }
        } catch (SQLException e) {
            log.error("加载动漫皮肤白名单失败（将使用空列表）", e);
        }
        return list;
    }

    // 后台编辑 anime 表后调用，刷新内存白名单缓存。
    public static void reloadAnimeList() {
        animeList = loadAnimeList();
        log.info("动漫皮肤白名单已重载，共 {} 项", animeList.size());
    }

    public static boolean isAnimeCapValid(int itemId) {
        return itemId == 0 || animeList.contains(itemId);
    }

    public static int getAnimeIdAt(int slotIndex) {
        List<Integer> list = animeList;
        if (slotIndex < 0 || slotIndex >= list.size()) {
            return 0;
        }
        return list.get(slotIndex);
    }

    public static int animeWhitelistSize() {
        return animeList.size();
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
