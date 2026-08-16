/*
    Windowed Cash Shop — catalogue source.

    The price list is now served from the database table cashshop_window_item (so it can be
    managed from the gms-ui back office). The static resources/cashshop/catalog.tsv is kept as
    a fallback ONLY when the DB is empty / unreachable, to avoid wiping the shop on a DB hiccup.

    TSV format (tab-separated, '#' comments):

        itemId  price  count  tab  category  period  gender  name

    DB columns map 1:1 to the fields below (price_type / pay_item / pay_qty / gender are carried
    by the client protocol so the client can pre-validate balance / inventory before sending a buy).

    This is the dedicated channel used by CashShopWindowHandler (opcode 0x3730 / 0x3731), which
    is independent of the vanilla CASHSHOP_OPERATION (0xE5) cash shop.
*/
package org.gms.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.gms.util.DatabaseConnection;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CashShopWindowCatalog {

    private static final Logger log = LoggerFactory.getLogger(CashShopWindowCatalog.class);
    private static final String RESOURCE = "/cashshop/catalog.tsv";

    // 动漫皮肤购买（幻化）：固定以 priceType=2 扣除指定道具 x1，复用现有 tryCharge 校验。
    // 4300020 = 石榴石母矿 (ETC_EXP_BOOST_ITEM_ID)，每个动漫皮肤扣除 1 个。
    private static final int ANIME_TAB = 99;            // 独立 tab，不与普通货架冲突（客户端 anime tab 硬编码，不读此值）
    private static final int ANIME_CAT = 0;
    private static final int ANIME_PRICE_TYPE = 2;      // 指定道具支付
    private static final int ANIME_PAY_ITEM = 4300020;  // 石榴石母矿
    private static final int ANIME_PAY_QTY = 1;         // 扣除 1 个
    private static final int ANIME_BUY_COUNT = 1;       // 购买发放数量

    // 美发外观（发型/脸型/肤色）购买：目录 tab=98，cat 0/1/2 = 发型/脸型/肤色。
    // 商品来自 cashshop_window_beauty 表（后台管理），购买后写 characters.anime_owned
    // （与动漫皮肤共用同一个"已拥有外观ID"列表），应用时 setHair/setFace/setSkinColor。
    private static final int BEAUTY_TAB = 98;
    private static final int BEAUTY_CAT_HAIR = 0;       // 发型
    private static final int BEAUTY_CAT_FACE = 1;       // 脸型
    private static final int BEAUTY_CAT_SKIN = 2;       // 肤色

    // 伤害皮肤购买：目录 tab=99，cat=1（cat=0 是动漫皮肤）。商品来自 cashshop_window_damageskin
    // 表（后台管理），可配金币(price_type=0/1)或指定道具(price_type=2)支付；购买后写
    // characters.damageskin_owned（独立的已拥有列表，与 anime_owned 互不干扰），应用时 setDamageSkinActive。
    private static final int DAMAGE_TAB = 99;
    private static final int DAMAGE_CAT = 1;

    public static final class Entry {
        public final int itemId;
        public final int price;
        public final int count;
        public final int tab;
        public final int cat;
        public final String name;
        public final int priceType;   // 0=NX_PREPAID 1=点券 2=指定道具
        public final int payItem;     // price_type=2 时消耗的道具 id
        public final int payQty;      // price_type=2 时消耗的道具数量
        public final int gender;      // 0=男 1=女 2=通用

        Entry(int itemId, int price, int count, int tab, int cat, String name,
              int priceType, int payItem, int payQty, int gender) {
            this.itemId = itemId;
            this.price = price;
            this.count = count;
            this.tab = tab;
            this.cat = cat;
            this.name = name;
            this.priceType = priceType;
            this.payItem = payItem;
            this.payQty = payQty;
            this.gender = gender;
        }
    }

    private static CashShopWindowCatalog instance;
    // 全局商品版本号：后台编辑商品后自增，客户端比对本地版本决定是否重拉全量。
    private static volatile int version = 1;

    private final Map<Integer, Entry> byItem = new LinkedHashMap<>();
    private final List<Entry> all = new ArrayList<>();

    private CashShopWindowCatalog() {
        load();
    }

    public static synchronized CashShopWindowCatalog getInstance() {
        if (instance == null) {
            instance = new CashShopWindowCatalog();
        }
        return instance;
    }

    public static int getVersion() {
        return version;
    }

    // 后台编辑商品成功后调用：版本自增并重新加载（内存安全，不阻塞收包线程）。
    public static synchronized void reload() {
        CashShopWindowCatalog fresh = new CashShopWindowCatalog();
        instance = fresh;
        version++;
        log.info("CashShopWindow: catalogue reloaded, version={}, entries={}", version, fresh.all.size());
    }

    // 仅自增版本（当 reload 由调用方已处理时）。
    public static void bumpVersion() {
        version++;
    }

    private void load() {
        boolean ok = loadFromDb();
        if (!ok) {
            log.warn("CashShopWindow: DB load failed, falling back to tsv resource");
            loadFromTsv();
        }
        log.info("CashShopWindow: loaded {} catalogue entries (version={})", all.size(), version);
    }

    private boolean loadFromDb() {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT item_id, item_name, price, count, tab, cat, period, gender, "
                             + "price_type, pay_item, pay_qty FROM cashshop_window_item WHERE enabled = 1 "
                             + "ORDER BY tab, cat, sort_order, id")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Entry e = new Entry(
                            rs.getInt("item_id"),
                            rs.getInt("price"),
                            rs.getInt("count"),
                            rs.getInt("tab"),
                            rs.getInt("cat"),
                            rs.getString("item_name"),
                            rs.getInt("price_type"),
                            rs.getInt("pay_item"),
                            rs.getInt("pay_qty"),
                            rs.getInt("gender"));
                    byItem.put(e.itemId, e);
                    all.add(e);
                }
            }
            // 动漫皮肤白名单（on_sale=1）作为可购买条目：固定以 priceType=2 扣除 4300020 x1。
            // 复用现有 handleBuy / tryCharge 的道具扣除校验，不需要新增购买分支。
            try (PreparedStatement ps2 = con.prepareStatement(
                    "SELECT item_id, item_name FROM cashshop_window_anime WHERE on_sale = 1 "
                            + "ORDER BY sort_order, id")) {
                try (ResultSet rs2 = ps2.executeQuery()) {
                    while (rs2.next()) {
                        Entry e = new Entry(
                                rs2.getInt("item_id"),
                                0,                     // price(NX) 为 0，纯扣道具
                                ANIME_BUY_COUNT,
                                ANIME_TAB,
                                ANIME_CAT,
                                rs2.getString("item_name"),
                                ANIME_PRICE_TYPE,
                                ANIME_PAY_ITEM,
                                ANIME_PAY_QTY,
                                2);                    // gender: 通用
                        byItem.put(e.itemId, e);
                        all.add(e);
                    }
                }
            }
            // 美发外观（发型/脸型/肤色）：从 cashshop_window_beauty 表加载，type 映射 cat。
            // 固定以 priceType=2 扣除 payItem x payQty，复用现有 handleBuy / tryCharge 的道具扣除校验。
            try (PreparedStatement ps3 = con.prepareStatement(
                    "SELECT item_id, type, item_name, price_type, pay_item, pay_qty, gender "
                            + "FROM cashshop_window_beauty WHERE on_sale = 1 "
                            + "ORDER BY type, sort_order, id")) {
                try (ResultSet rs3 = ps3.executeQuery()) {
                    while (rs3.next()) {
                        int itemId = rs3.getInt("item_id");
                        int type = rs3.getInt("type");
                        int cat = (type == 1) ? BEAUTY_CAT_FACE : (type == 2) ? BEAUTY_CAT_SKIN : BEAUTY_CAT_HAIR;
                        Entry e = new Entry(
                                itemId,
                                0,                     // price(NX) 为 0，纯扣道具
                                ANIME_BUY_COUNT,
                                BEAUTY_TAB,
                                cat,
                                rs3.getString("item_name"),
                                rs3.getInt("price_type"),
                                rs3.getInt("pay_item"),
                                rs3.getInt("pay_qty"),
                                rs3.getInt("gender"));
                        byItem.put(itemId, e);
                        all.add(e);
                    }
                }
            }
            // 伤害皮肤已并入通用货架表 cashshop_window_item（tab=99, cat=1），
            // 与普通商品共用同一套价格字段，故此处不再单独加载。
            return true;
        } catch (Exception e) {
            log.error("CashShopWindow: failed to load catalogue from DB", e);
            return false;
        }
    }

    private void loadFromTsv() {
        try (InputStream in = CashShopWindowCatalog.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                log.error("CashShopWindow: catalogue resource not found at {}", RESOURCE);
                return;
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] f = line.split("\t");
                    if (f.length < 8) {
                        continue;
                    }
                    try {
                        int itemId = Integer.parseInt(f[0].trim());
                        int price = Integer.parseInt(f[1].trim());
                        int count = Integer.parseInt(f[2].trim());
                        int tab = Integer.parseInt(f[3].trim());
                        int cat = Integer.parseInt(f[4].trim());
                        int gender = (f.length > 6) ? Integer.parseInt(f[6].trim()) : 2;
                        String name = f[7].trim();
                        Entry e = new Entry(itemId, price, count, tab, cat, name, 0, 0, 0, gender);
                        byItem.putIfAbsent(itemId, e);
                        if (!all.contains(e)) {
                            all.add(e);
                        }
                    } catch (NumberFormatException ex) {
                        log.warn("CashShopWindow: skipping malformed catalogue line: {}", line);
                    }
                }
            }
        } catch (IOException e) {
            log.error("CashShopWindow: failed to read catalogue tsv", e);
        }
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(all);
    }

    public Entry getByItem(int itemId) {
        return byItem.get(itemId);
    }

    // 该 itemId 是否为动漫皮肤（幻化）购买条目：以 (tab=ANIME_TAB, cat=ANIME_CAT) 双判断。
    // 注意：动漫与伤害皮肤共用 tab=99，必须带 cat 区分，否则伤害皮肤会被误判为动漫。
    public boolean isAnime(int itemId) {
        Entry e = byItem.get(itemId);
        return e != null && e.tab == ANIME_TAB && e.cat == ANIME_CAT;
    }

    // 该 itemId 是否为美发外观（发型/脸型/肤色）购买条目：在目录中以独立 BEAUTY_TAB 标记。
    public boolean isBeauty(int itemId) {
        Entry e = byItem.get(itemId);
        return e != null && e.tab == BEAUTY_TAB;
    }

    // 根据美发外观 ID 返回其购买条目（应用时需要知道 type 以决定 setHair/setFace/setSkinColor）。
    public Entry getBeauty(int itemId) {
        Entry e = byItem.get(itemId);
        return (e != null && e.tab == BEAUTY_TAB) ? e : null;
    }

    // 伤害皮肤 tab/cat 常量（客户端做 tab 特判时需要与服务端对齐）。
    public static int damageTab()  { return DAMAGE_TAB; }
    public static int damageCat()  { return DAMAGE_CAT; }

    // 该 itemId 是否为伤害皮肤购买条目：以 (tab=DAMAGE_TAB, cat=DAMAGE_CAT) 双判断。
    // 与动漫皮肤共用 tab=99，必须带 cat 区分。
    public boolean isDamageSkin(int itemId) {
        Entry e = byItem.get(itemId);
        return e != null && e.tab == DAMAGE_TAB && e.cat == DAMAGE_CAT;
    }

    // 根据伤害皮肤 ID 返回其购买条目（应用时需要知道 gender 等）。
    public Entry getDamage(int itemId) {
        Entry e = byItem.get(itemId);
        return (e != null && e.tab == DAMAGE_TAB && e.cat == DAMAGE_CAT) ? e : null;
    }

    public List<Entry> getByCategory(int tab, int cat) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : all) {
            if (e.tab == tab && e.cat == cat) {
                out.add(e);
            }
        }
        return out;
    }
}
