package org.gms.controller;

import com.mybatisflex.core.paginate.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.ModifiedCashItemDO;
import org.gms.model.dto.CashShopBatchOnSaleReqDTO;
import org.gms.model.dto.CashShopSearchRtnDTO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.model.pojo.CashCategory;
import org.gms.server.CashShopWindowCatalog;
import org.gms.server.ItemInformationProvider;
import org.gms.service.CashShopService;
import org.gms.util.DatabaseConnection;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cashShop")
@AllArgsConstructor
@Slf4j
public class CashShopController {
    private final CashShopService cashShopService;

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "获取商城全部分类")
    @GetMapping("/" + ApiConstant.LATEST + "/getAllCategoryList")
    public ResultBody<List<CashCategory>> getAllCategoryList() {
        return ResultBody.success(cashShopService.getAllCategoryList());
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "分页分类查询商品列表")
    @PostMapping("/" + ApiConstant.LATEST + "/getCommodityByCategory")
    public ResultBody<Page<CashShopSearchRtnDTO>> getCommodityByCategory(@RequestBody SubmitBody<CashCategory> request) {
        return ResultBody.success(cashShopService.getCommodityByCategory(request.getData()));
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "根据sn查询商品明细")
    @GetMapping("/" + ApiConstant.LATEST + "/getCommodityBySn/{sn}")
    public ResultBody<CashShopSearchRtnDTO> getCommodityBySn(@PathVariable("sn") Integer sn) {
        return ResultBody.success(cashShopService.getCommodityBySn(sn));
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "上架商品")
    @PostMapping("/" + ApiConstant.LATEST + "/onSale")
    public ResultBody<Object> onSale(@RequestBody SubmitBody<ModifiedCashItemDO> request) {
        request.getData().setOnSale(1);
        cashShopService.changeOnSale(request.getData());
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "下架商品")
    @PostMapping("/" + ApiConstant.LATEST + "/offSale")
    public ResultBody<Object> offSale(@RequestBody SubmitBody<ModifiedCashItemDO> request) {
        request.getData().setOnSale(0);
        cashShopService.changeOnSale(request.getData());
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "批量上架商品")
    @PostMapping("/" + ApiConstant.LATEST + "/batchOnSale")
    public ResultBody<Object> batchOnSale(@RequestBody SubmitBody<CashShopBatchOnSaleReqDTO> request) {
        cashShopService.batchChangeOnSale(request.getData());
        return ResultBody.success();
    }

    // ===== 窗口化商城商品货架管理（cashshop_window_item）=====
    // 后台编辑后统一调用 CashShopWindowCatalog.reload() 刷新客户端缓存并自增版本号。

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "查询窗口化商城全部商品")
    @GetMapping("/" + ApiConstant.LATEST + "/windowItems")
    public ResultBody<List<Map<String, Object>>> getWindowItems() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT id, tab, cat, item_id, item_name, price, count, period, gender, "
                + "price_type, pay_item, pay_qty, sort_order, enabled, remark "
                + "FROM cashshop_window_item ORDER BY tab, cat, sort_order, id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int itemId = rs.getInt("item_id");
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("tab", rs.getInt("tab"));
                row.put("cat", rs.getInt("cat"));
                row.put("itemId", itemId);
                row.put("itemName", resolveItemName(itemId, rs.getString("item_name")));
                row.put("price", rs.getInt("price"));
                row.put("count", rs.getInt("count"));
                row.put("period", rs.getInt("period"));
                row.put("gender", rs.getInt("gender"));
                row.put("priceType", rs.getInt("price_type"));
                row.put("payItem", rs.getInt("pay_item"));
                row.put("payQty", rs.getInt("pay_qty"));
                row.put("sortOrder", rs.getInt("sort_order"));
                row.put("enabled", rs.getInt("enabled"));
                row.put("remark", rs.getString("remark"));
                list.add(row);
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "查询失败：" + e.getMessage());
        }
        return ResultBody.success(list);
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "新增窗口化商城商品")
    @PostMapping("/" + ApiConstant.LATEST + "/windowItems")
    public ResultBody<Object> createWindowItem(@RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (windowItemExists(asInt(body.get("tab"), 2), asInt(body.get("cat"), 0), newItemId, null)) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：该分类下物品ID " + newItemId + " 已存在，请勿重复添加");
        }
        String sql = "INSERT INTO cashshop_window_item "
                + "(tab, cat, item_id, item_name, price, count, period, gender, price_type, pay_item, pay_qty, sort_order, enabled, remark) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("tab"), 2));
            ps.setInt(2, asInt(body.get("cat"), 0));
            ps.setInt(3, asInt(body.get("itemId"), 0));
            ps.setString(4, resolveItemName(newItemId, asStr(body.get("itemName"), "")));
            ps.setInt(5, asInt(body.get("price"), 0));
            ps.setInt(6, asInt(body.get("count"), 1));
            ps.setInt(7, asInt(body.get("period"), 0));
            ps.setInt(8, asInt(body.get("gender"), 2));
            ps.setInt(9, asInt(body.get("priceType"), 0));
            ps.setInt(10, asInt(body.get("payItem"), 0));
            ps.setInt(11, asInt(body.get("payQty"), 0));
            ps.setInt(12, asInt(body.get("sortOrder"), 0));
            ps.setInt(13, asInt(body.get("enabled"), 1));
            ps.setString(14, asStr(body.get("remark"), ""));
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：" + e.getMessage());
        }
        CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "更新窗口化商城商品")
    @PutMapping("/" + ApiConstant.LATEST + "/windowItems/{id}")
    public ResultBody<Object> updateWindowItem(@PathVariable("id") Long id,
                                               @RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (windowItemExists(asInt(body.get("tab"), 2), asInt(body.get("cat"), 0), newItemId, id)) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：该分类下物品ID " + newItemId + " 已被其他商品占用");
        }
        String sql = "UPDATE cashshop_window_item SET tab=?, cat=?, item_id=?, item_name=?, price=?, "
                + "count=?, period=?, gender=?, price_type=?, pay_item=?, pay_qty=?, sort_order=?, enabled=?, remark=? "
                + "WHERE id=?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("tab"), 2));
            ps.setInt(2, asInt(body.get("cat"), 0));
            ps.setInt(3, asInt(body.get("itemId"), 0));
            ps.setString(4, resolveItemName(newItemId, asStr(body.get("itemName"), "")));
            ps.setInt(5, asInt(body.get("price"), 0));
            ps.setInt(6, asInt(body.get("count"), 1));
            ps.setInt(7, asInt(body.get("period"), 0));
            ps.setInt(8, asInt(body.get("gender"), 2));
            ps.setInt(9, asInt(body.get("priceType"), 0));
            ps.setInt(10, asInt(body.get("payItem"), 0));
            ps.setInt(11, asInt(body.get("payQty"), 0));
            ps.setInt(12, asInt(body.get("sortOrder"), 0));
            ps.setInt(13, asInt(body.get("enabled"), 1));
            ps.setString(14, asStr(body.get("remark"), ""));
            ps.setLong(15, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：" + e.getMessage());
        }
        CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "删除窗口化商城商品")
    @DeleteMapping("/" + ApiConstant.LATEST + "/windowItems/{id}")
    public ResultBody<Object> deleteWindowItem(@PathVariable("id") Long id) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM cashshop_window_item WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "手动刷新窗口化商城缓存")
    @PostMapping("/" + ApiConstant.LATEST + "/windowItems/reload")
    public ResultBody<Object> reloadWindowItems() {
        CashShopWindowCatalog.reload();
        return ResultBody.success("version=" + CashShopWindowCatalog.getVersion());
    }

    private static int asInt(Object v, int def) {
        if (v == null) return def;
        if (v instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(v)); } catch (Exception e) { return def; }
    }

    private static String asStr(Object v, String def) {
        return v == null ? def : String.valueOf(v);
    }

    // 按 itemId 从服务端 WZ 解析物品真实名称（与旧版商城一致），WZ 缺失时回退到 DB 手填名。
    private static String resolveItemName(int itemId, String fallback) {
        try {
            String name = ItemInformationProvider.getInstance().getName(itemId);
            if (name != null && !name.isBlank()) {
                return name;
            }
        } catch (Exception ignored) {
            // 解析失败时回退到 fallback
        }
        return fallback != null ? fallback : "";
    }

    // ===== 动漫皮肤管理（cashshop_window_anime）=====
    // 后台编辑后调用 AppearanceOverlayStorage.reloadAnimeList() 刷新内存列表。

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "查询动漫皮肤列表")
    @GetMapping("/" + ApiConstant.LATEST + "/animeList")
    public ResultBody<List<Map<String, Object>>> getAnimeList() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT id, item_id, item_name, sort_order, on_sale, remark FROM cashshop_window_anime ORDER BY sort_order, id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int itemId = rs.getInt("item_id");
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("itemId", itemId);
                row.put("itemName", resolveItemName(itemId, rs.getString("item_name")));
                row.put("sortOrder", rs.getInt("sort_order"));
                row.put("onSale", rs.getInt("on_sale"));
                row.put("remark", rs.getString("remark"));
                list.add(row);
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "查询失败：" + e.getMessage());
        }
        return ResultBody.success(list);
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "新增动漫皮肤")
    @PostMapping("/" + ApiConstant.LATEST + "/animeList")
    public ResultBody<Object> createAnime(@RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (animeItemExists(newItemId, null)) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：物品ID " + newItemId + " 已存在，请勿重复添加");
        }
        String sql = "INSERT INTO cashshop_window_anime (item_id, item_name, sort_order, on_sale, remark) VALUES (?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setString(2, resolveItemName(newItemId, asStr(body.get("itemName"), "")));
            ps.setInt(3, asInt(body.get("sortOrder"), 0));
            ps.setInt(4, asInt(body.get("onSale"), 1));
            ps.setString(5, asStr(body.get("remark"), ""));
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：" + e.getMessage());
        }
        org.gms.server.beauty.AppearanceOverlayStorage.reloadAnimeList();
        org.gms.server.CashShopWindowCatalog.reload(); // 同步刷新购买目录，使上/下架立即生效
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "更新动漫皮肤")
    @PutMapping("/" + ApiConstant.LATEST + "/animeList/{id}")
    public ResultBody<Object> updateAnime(@PathVariable("id") Long id,
                                          @RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (animeItemExists(newItemId, id)) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：物品ID " + newItemId + " 已被其他条目占用");
        }
        String sql = "UPDATE cashshop_window_anime SET item_id=?, item_name=?, sort_order=?, on_sale=?, remark=? WHERE id=?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setString(2, resolveItemName(newItemId, asStr(body.get("itemName"), "")));
            ps.setInt(3, asInt(body.get("sortOrder"), 0));
            ps.setInt(4, asInt(body.get("onSale"), 1));
            ps.setString(5, asStr(body.get("remark"), ""));
            ps.setLong(6, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：" + e.getMessage());
        }
        org.gms.server.beauty.AppearanceOverlayStorage.reloadAnimeList();
        org.gms.server.CashShopWindowCatalog.reload(); // 同步刷新购买目录，使上/下架立即生效
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "删除动漫皮肤")
    @DeleteMapping("/" + ApiConstant.LATEST + "/animeList/{id}")
    public ResultBody<Object> deleteAnime(@PathVariable("id") Long id) {
        // 先查出该条目的 item_id，并检查是否仍被玩家引用（已拥有 / 正在装备）。
        // 若被引用则拒绝删除：避免已拥有玩家的幻化状态悬空或 APPLY 链路异常。
        int targetItemId = 0;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT item_id FROM cashshop_window_anime WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) targetItemId = rs.getInt("item_id");
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        if (targetItemId > 0) {
            String inUse = animeInUseReason(targetItemId);
            if (inUse != null) {
                return ResultBody.error((HttpServletRequest) null, inUse);
            }
        }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM cashshop_window_anime WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        org.gms.server.beauty.AppearanceOverlayStorage.reloadAnimeList();
        org.gms.server.CashShopWindowCatalog.reload(); // 同步刷新购买目录，使上/下架立即生效
        return ResultBody.success();
    }

    // ===== 美发外观管理（cashshop_window_beauty：发型/脸型/肤色）=====
    // 后台编辑后调用 CashShopWindowCatalog.reload() 刷新商城购买目录（BEAUTY_TAB=98）。
    private static final int BEAUTY_TYPE_HAIR = 0;
    private static final int BEAUTY_TYPE_FACE = 1;
    private static final int BEAUTY_TYPE_SKIN = 2;

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "查询美发外观列表")
    @GetMapping("/" + ApiConstant.LATEST + "/beautyList")
    public ResultBody<List<Map<String, Object>>> getBeautyList() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT id, item_id, type, item_name, price_type, pay_item, pay_qty, gender, sort_order, on_sale, remark "
                + "FROM cashshop_window_beauty ORDER BY type, sort_order, id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("itemId", rs.getInt("item_id"));
                row.put("type", rs.getInt("type"));
                row.put("itemName", rs.getString("item_name"));
                row.put("priceType", rs.getInt("price_type"));
                row.put("payItem", rs.getInt("pay_item"));
                row.put("payQty", rs.getInt("pay_qty"));
                row.put("gender", rs.getInt("gender"));
                row.put("sortOrder", rs.getInt("sort_order"));
                row.put("onSale", rs.getInt("on_sale"));
                row.put("remark", rs.getString("remark"));
                list.add(row);
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "查询失败：" + e.getMessage());
        }
        return ResultBody.success(list);
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "新增美发外观")
    @PostMapping("/" + ApiConstant.LATEST + "/beautyList")
    public ResultBody<Object> createBeauty(@RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        int type = asInt(body.get("type"), BEAUTY_TYPE_HAIR);
        if (beautyItemExists(newItemId, type, null)) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：外观ID " + newItemId + " 已存在同类型条目");
        }
        String sql = "INSERT INTO cashshop_window_beauty "
                + "(item_id, type, item_name, price_type, pay_item, pay_qty, gender, sort_order, on_sale, remark) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setInt(2, type);
            ps.setString(3, asStr(body.get("itemName"), ""));
            ps.setInt(4, asInt(body.get("priceType"), 2));
            ps.setInt(5, asInt(body.get("payItem"), 0));
            ps.setInt(6, asInt(body.get("payQty"), 1));
            ps.setInt(7, asInt(body.get("gender"), 2));
            ps.setInt(8, asInt(body.get("sortOrder"), 0));
            ps.setInt(9, asInt(body.get("onSale"), 1));
            ps.setString(10, asStr(body.get("remark"), ""));
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload(); // 同步刷新购买目录，使上/下架立即生效
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "更新美发外观")
    @PutMapping("/" + ApiConstant.LATEST + "/beautyList/{id}")
    public ResultBody<Object> updateBeauty(@PathVariable("id") Long id,
                                           @RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        int type = asInt(body.get("type"), BEAUTY_TYPE_HAIR);
        if (beautyItemExists(newItemId, type, id)) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：外观ID " + newItemId + " 已被同类型其他条目占用");
        }
        String sql = "UPDATE cashshop_window_beauty SET item_id=?, type=?, item_name=?, price_type=?, pay_item=?, "
                + "pay_qty=?, gender=?, sort_order=?, on_sale=?, remark=? WHERE id=?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setInt(2, type);
            ps.setString(3, asStr(body.get("itemName"), ""));
            ps.setInt(4, asInt(body.get("priceType"), 2));
            ps.setInt(5, asInt(body.get("payItem"), 0));
            ps.setInt(6, asInt(body.get("payQty"), 1));
            ps.setInt(7, asInt(body.get("gender"), 2));
            ps.setInt(8, asInt(body.get("sortOrder"), 0));
            ps.setInt(9, asInt(body.get("onSale"), 1));
            ps.setString(10, asStr(body.get("remark"), ""));
            ps.setLong(11, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "删除美发外观")
    @DeleteMapping("/" + ApiConstant.LATEST + "/beautyList/{id}")
    public ResultBody<Object> deleteBeauty(@PathVariable("id") Long id) {
        int targetItemId = 0;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT item_id FROM cashshop_window_beauty WHERE id=?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) targetItemId = rs.getInt("item_id");
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        if (targetItemId > 0) {
            String inUse = beautyInUseReason(targetItemId);
            if (inUse != null) {
                return ResultBody.error((HttpServletRequest) null, inUse);
            }
        }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM cashshop_window_beauty WHERE id=?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    // ===== 伤害皮肤管理（并入通用货架表 cashshop_window_item：tab=99 / cat=1）=====
    // 价格字段与普通商品共用同一套（price/price_type/pay_item/pay_qty），后台编辑后
    // 调用 CashShopWindowCatalog.reload() 刷新商城购买目录。伤害皮肤列表与普通商品
    // 同表管理，故本接口映射到 cashshop_window_item WHERE tab=99 AND cat=1。

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "查询伤害皮肤列表")
    @GetMapping("/" + ApiConstant.LATEST + "/damageSkinList")
    public ResultBody<List<Map<String, Object>>> getDamageSkinList() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT id, item_id, item_name, price_type, pay_item, pay_qty, gender, sort_order, enabled AS on_sale, remark "
                + "FROM cashshop_window_item WHERE tab=99 AND cat=1 ORDER BY sort_order, id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("itemId", rs.getInt("item_id"));
                row.put("itemName", rs.getString("item_name"));
                row.put("priceType", rs.getInt("price_type"));
                row.put("payItem", rs.getInt("pay_item"));
                row.put("payQty", rs.getInt("pay_qty"));
                row.put("gender", rs.getInt("gender"));
                row.put("sortOrder", rs.getInt("sort_order"));
                row.put("onSale", rs.getInt("on_sale"));
                row.put("remark", rs.getString("remark"));
                list.add(row);
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "查询失败：" + e.getMessage());
        }
        return ResultBody.success(list);
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "新增伤害皮肤")
    @PostMapping("/" + ApiConstant.LATEST + "/damageSkinList")
    public ResultBody<Object> createDamageSkin(@RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (damageSkinItemExists(newItemId, null)) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：伤害皮肤ID " + newItemId + " 已存在，请勿重复添加");
        }
        // 并入通用货架表：固定 tab=99 cat=1；价格字段与普通商品共用（默认指定道具 4300020 x1）。
        String sql = "INSERT INTO cashshop_window_item "
                + "(tab, cat, item_id, item_name, price, count, period, gender, price_type, pay_item, pay_qty, sort_order, enabled, remark) "
                + "VALUES (99, 1, ?, ?, 0, 1, 0, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setString(2, asStr(body.get("itemName"), ""));
            ps.setInt(3, asInt(body.get("gender"), 2));
            ps.setInt(4, asInt(body.get("priceType"), 2));
            ps.setInt(5, asInt(body.get("payItem"), 4300020));
            ps.setInt(6, asInt(body.get("payQty"), 1));
            ps.setInt(7, asInt(body.get("sortOrder"), 0));
            ps.setInt(8, asInt(body.get("onSale"), 1));
            ps.setString(9, asStr(body.get("remark"), ""));
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "新增失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload(); // 同步刷新购买目录，使上/下架立即生效
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "更新伤害皮肤")
    @PutMapping("/" + ApiConstant.LATEST + "/damageSkinList/{id}")
    public ResultBody<Object> updateDamageSkin(@PathVariable("id") Long id,
                                               @RequestBody Map<String, Object> body) {
        int newItemId = asInt(body.get("itemId"), 0);
        if (damageSkinItemExists(newItemId, id)) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：伤害皮肤ID " + newItemId + " 已被其他条目占用");
        }
        String sql = "UPDATE cashshop_window_item SET item_id=?, item_name=?, price_type=?, pay_item=?, "
                + "pay_qty=?, gender=?, sort_order=?, enabled=?, remark=? WHERE id=? AND tab=99 AND cat=1";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, asInt(body.get("itemId"), 0));
            ps.setString(2, asStr(body.get("itemName"), ""));
            ps.setInt(3, asInt(body.get("priceType"), 2));
            ps.setInt(4, asInt(body.get("payItem"), 4300020));
            ps.setInt(5, asInt(body.get("payQty"), 1));
            ps.setInt(6, asInt(body.get("gender"), 2));
            ps.setInt(7, asInt(body.get("sortOrder"), 0));
            ps.setInt(8, asInt(body.get("onSale"), 1));
            ps.setString(9, asStr(body.get("remark"), ""));
            ps.setLong(10, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "更新失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    @Tag(name = "/cashShop/" + ApiConstant.LATEST)
    @Operation(summary = "删除伤害皮肤")
    @DeleteMapping("/" + ApiConstant.LATEST + "/damageSkinList/{id}")
    public ResultBody<Object> deleteDamageSkin(@PathVariable("id") Long id) {
        // 先查出该条目的 item_id，并检查是否仍被玩家引用（已拥有）。
        // 若被引用则拒绝删除：避免已拥有玩家在商城点"应用"时链路异常。
        int targetItemId = 0;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT item_id FROM cashshop_window_item WHERE id=? AND tab=99 AND cat=1")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) targetItemId = rs.getInt("item_id");
            }
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        if (targetItemId > 0) {
            String inUse = damageSkinInUseReason(targetItemId);
            if (inUse != null) {
                return ResultBody.error((HttpServletRequest) null, inUse);
            }
        }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM cashshop_window_item WHERE id=? AND tab=99 AND cat=1")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (Exception e) {
            return ResultBody.error((HttpServletRequest) null, "删除失败：" + e.getMessage());
        }
        org.gms.server.CashShopWindowCatalog.reload();
        return ResultBody.success();
    }

    // 检查通用货架表中是否已存在相同 item_id（tab=99, cat=1 内伤害皮肤唯一）。
    // excludeId != null 时排除该行自身（编辑场景）。返回 true = 已存在。
    private static boolean damageSkinItemExists(int itemId, Long excludeId) {
        if (itemId <= 0) return false;
        String sql = excludeId == null
                ? "SELECT 1 FROM cashshop_window_item WHERE tab=99 AND cat=1 AND item_id=? LIMIT 1"
                : "SELECT 1 FROM cashshop_window_item WHERE tab=99 AND cat=1 AND item_id=? AND id<>? LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            if (excludeId != null) ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            log.error("damageSkinItemExists 查询失败 itemId={}", itemId, e);
            return false;
        }
    }

    // 伤害皮肤是否被玩家引用（已购买在 characters.damageskin_owned）。返回 null = 可删除。
    private static String damageSkinInUseReason(int itemId) {
        try (Connection con = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM characters WHERE damageskin_owned IS NOT NULL AND FIND_IN_SET(?, damageskin_owned) > 0")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return "删除失败：该伤害皮肤已被 " + rs.getInt(1) + " 名玩家拥有，请先下架而不是删除";
                    }
                }
            }
        } catch (SQLException e) {
            log.error("damageSkinInUseReason 查询失败 itemId={}", itemId, e);
        }
        return null;
    }

    // 检查 cashshop_window_beauty 中是否已存在相同 (item_id, type)。excludeId != null 时排除该行自身。
    private static boolean beautyItemExists(int itemId, int type, Long excludeId) {
        if (itemId < 0) return false;
        String sql = excludeId == null
                ? "SELECT 1 FROM cashshop_window_beauty WHERE item_id=? AND type=? LIMIT 1"
                : "SELECT 1 FROM cashshop_window_beauty WHERE item_id=? AND type=? AND id<>? LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            ps.setInt(2, type);
            if (excludeId != null) ps.setLong(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            log.error("beautyItemExists 查询失败 itemId={} type={}", itemId, type, e);
            return false;
        }
    }

    // 美发外观是否被玩家引用（已购买在 characters.anime_owned）。返回 null = 可删除。
    private static String beautyInUseReason(int itemId) {
        try (Connection con = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM characters WHERE anime_owned IS NOT NULL AND FIND_IN_SET(?, anime_owned) > 0")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return "删除失败：该外观已被 " + rs.getInt(1) + " 名玩家购买，请先下架而不是删除";
                    }
                }
            }
        } catch (SQLException e) {
            log.error("beautyInUseReason 查询失败 itemId={}", itemId, e);
        }
        return null;
    }

    // 检查 cashshop_window_item 中同一 (tab, cat) 下是否已存在相同 item_id（防止重复添加/编辑撞号）。
    // excludeId != null 时排除该行自身（编辑场景）。返回 true = 已存在。
    private static boolean windowItemExists(int tab, int cat, int itemId, Long excludeId) {
        if (itemId <= 0) return false;
        String sql = excludeId == null
                ? "SELECT 1 FROM cashshop_window_item WHERE tab=? AND cat=? AND item_id=? LIMIT 1"
                : "SELECT 1 FROM cashshop_window_item WHERE tab=? AND cat=? AND item_id=? AND id<>? LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tab);
            ps.setInt(2, cat);
            ps.setInt(3, itemId);
            if (excludeId != null) ps.setLong(4, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            log.error("windowItemExists 查询失败 tab={} cat={} itemId={}", tab, cat, itemId, e);
            return false;
        }
    }

    // 检查 cashshop_window_anime 是否已存在相同 item_id（动漫皮肤全表唯一）。
    // excludeId != null 时排除该行自身（编辑场景）。返回 true = 已存在。
    private static boolean animeItemExists(int itemId, Long excludeId) {
        if (itemId <= 0) return false;
        String sql = excludeId == null
                ? "SELECT 1 FROM cashshop_window_anime WHERE item_id=? LIMIT 1"
                : "SELECT 1 FROM cashshop_window_anime WHERE item_id=? AND id<>? LIMIT 1";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            if (excludeId != null) ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            log.error("animeItemExists 查询失败 itemId={}", itemId, e);
            return false;
        }
    }

    // 动漫皮肤是否被玩家引用。返回 null = 未被引用可删除；否则返回拒绝原因。
    private static String animeInUseReason(int itemId) {
        try (Connection con = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM characters WHERE anime_owned IS NOT NULL AND FIND_IN_SET(?, anime_owned) > 0")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return "删除失败：该动漫皮肤已被 " + rs.getInt(1) + " 名玩家拥有，请先下架而不是删除";
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM char_appearance WHERE anime_cap_overlay=?")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return "删除失败：该动漫皮肤正被 " + rs.getInt(1) + " 名玩家装备，请先下架而不是删除";
                    }
                }
            }
        } catch (SQLException e) {
            log.error("animeInUseReason 查询失败 itemId={}", itemId, e);
        }
        return null;
    }
}
