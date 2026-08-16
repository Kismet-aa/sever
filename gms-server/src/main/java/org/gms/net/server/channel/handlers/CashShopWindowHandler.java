/*
    Windowed Cash Shop — server side (opcode CASH_SHOP_WINDOW_ACTION = 0x3730).

    The client DLL opens its own cash-shop window and talks to the server over a dedicated
    channel, independent of the vanilla CASHSHOP_OPERATION (0xE5) cash shop. Wire:

      client -> server (RecvOpcode.CASH_SHOP_WINDOW_ACTION = 0x3730):
        byte action
          0 REQUEST_CATALOG            (no body)            -> full catalogue
          1 BUY                        int itemId           -> single purchase
          2 BUY_CART                   byte n, n*int itemId -> all-or-nothing cart
          3 REQUEST_CATEGORY           byte tab, byte cat   -> one category's merchandise
          4 OPEN                       (no body)            -> open the windowed shop (server pushes state)

      server -> client (SendOpcode.CASH_SHOP_WINDOW_SYNC = 0x3731):
        byte resp
          0 OPEN     int nxCredit, int maplePoint, int nxPrepaid   (also sets g_bWantOpen)
          1 CATALOG  flag, tab, cat, short count, count*(itemId4 price4 count2 tab1 cat1 name)
          2 BUY      byte code, int itemId
          3 CASH     int nxCredit, int maplePoint, int nxPrepaid   (balance refresh)
          4 BUYCART  byte code, int failedItemId, byte delivered, int spent
          5 INDEX    short count, count*(byte tab, byte cat, int cnt)

    Buy result codes (indexed by client kBuyMsg):
      0 OK, 1 not enough NX, 2 unknown item, 3 inventory full, 4 not on sale,
      5 purchase in progress, 6 invalid cart.

    On OPEN the server pushes the full state sequence the client needs before the window
    becomes usable: OPEN (balance + g_bWantOpen), INDEX (per-category counts), CASH (balance
    double-write). After every successful purchase the server pushes CASH so the client's
    displayed balance stays in sync. All cash deductions are persisted immediately so a crash
    or unsaved logout cannot roll them back.
*/
package org.gms.net.server.channel.handlers;

import org.gms.client.Client;
import org.gms.client.SkinColor;
import org.gms.client.Stat;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.RecvOpcode;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.server.CashShop;
import org.gms.server.CashShopWindowCatalog;
import org.gms.util.DatabaseConnection;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CashShopWindowHandler extends AbstractPacketHandler {

    private static final Logger log = LoggerFactory.getLogger(CashShopWindowHandler.class);

    private static final int ACT_REQUEST_CATALOG = 0;
    private static final int ACT_BUY = 1;
    private static final int ACT_BUY_CART = 2;
    private static final int ACT_REQUEST_CATEGORY = 3;
    private static final int ACT_OPEN = 4;
    private static final int ACT_REQUEST_OWNED = 5;
    // 新增：商城"高级美容"下应用已购买的美发外观（发型/脸型/肤色）。
    private static final int ACT_APPLY_OWNED = 6;
    // 新增：商城"皮肤幻化"下应用/还原动漫皮肤（替代原 0x174 ACTION_APPLY_ANIME；美容院窗口已废弃）。
    private static final int ACT_APPLY_ANIME = 7;
    // 新增：商城"伤害皮肤"下应用/还原伤害皮肤（替代原独立 DamageSkinApplyHandler；融合后只走商城通道）。
    private static final int ACT_APPLY_DAMAGE = 10;

    private static final int RESP_OPEN = 0;
    private static final int RESP_CATALOG = 1;
    private static final int RESP_BUY = 2;
    private static final int RESP_CASH = 3;
    private static final int RESP_BUY_CART = 4;
    private static final int RESP_INDEX = 5;
    // 新增：在 OPEN 序列末尾推送当前商品版本号，客户端据此决定是否重拉全量（向后兼容：老客户端忽略未知 resp）。
    private static final int RESP_VERSION = 6;
    private static final int RESP_ANIME_OWNED = 7;
    // 应用已购买美发外观的结果：byte code, int itemId（0=成功 1=未拥有 2=非法外观 3=性别不符）
    private static final int RESP_APPLY_OWNED = 8;
    // 应用动漫皮肤的结果：byte code, int itemId（0=成功 1=未拥有 2=非法外观）
    private static final int RESP_APPLY_ANIME = 9;
    // 新增：在 OPEN 序列末尾推送已拥有的伤害皮肤列表（权威，持久化在 characters.damageskin_owned）。
    private static final int RESP_DAMAGE_OWNED = 10;
    // 应用已购买伤害皮肤的结果：byte code, int itemId（0=成功 1=未拥有 2=非法皮肤）
    private static final int RESP_APPLY_DAMAGE = 11;

    // buy result codes, aligned with client kBuyMsg
    private static final int CODE_OK = 0;
    private static final int CODE_NO_NX = 1;
    private static final int CODE_UNKNOWN_ITEM = 2;
    private static final int CODE_INV_FULL = 3;
    private static final int CODE_ALREADY = 7;     // 外观已拥有，禁止重复购买
    private static final int CODE_INVALID_CART = 6;

    @Override
    public void handlePacket(InPacket p, Client c) {
        var player = c.getPlayer();
        if (player == null) {
            return;
        }
        int action = p.readByte();

        switch (action) {
            case ACT_OPEN -> sendOpen(c);
            case ACT_REQUEST_CATALOG -> sendCatalog(c, 0, 0, CashShopWindowCatalog.getInstance().getAll());
            case ACT_REQUEST_CATEGORY -> {
                int tab = p.readByte();
                int cat = p.readByte();
                sendCatalog(c, tab, cat, CashShopWindowCatalog.getInstance().getByCategory(tab, cat));
            }
            case ACT_BUY -> handleBuy(c, p.readInt());
            case ACT_BUY_CART -> handleBuyCart(c, p);
            case ACT_REQUEST_OWNED -> sendAnimeOwned(c);
            case ACT_APPLY_OWNED -> handleApplyOwned(c, p.readInt());
            case ACT_APPLY_ANIME -> handleApplyAnime(c, p.readInt());
            case ACT_APPLY_DAMAGE -> handleApplyDamage(c, p.readInt());
            default -> log.warn("CashShopWindow: unknown action {}", action);
        }
    }

    // Full state push: OPEN sets the balance and raises g_bWantOpen, INDEX builds the
    // per-category count tree, CASH re-writes the balance as a safety net. Exposed as a static
    // helper so it can be triggered both by the client's OPEN action and by the GM command.
    public static void sendOpen(Client c) {
        sendOpenState(c);
        sendVersion(c);   // 必须在 Index 之前：客户端据此决定是否清空本地缓存
        sendIndex(c);
        sendCash(c);
        sendAnimeOwned(c); // 打开即下发已拥有的动漫皮肤列表（权威，持久化在 characters.anime_owned）
        sendDamageOwned(c); // 打开即下发已拥有的伤害皮肤列表（权威，持久化在 characters.damageskin_owned）
    }

    private static void sendVersion(Client c) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_VERSION);
        out.writeInt(CashShopWindowCatalog.getVersion());
        c.sendPacket(out);
    }

    private static void sendOpenState(Client c) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_OPEN);
        writeBalance(out, c);
        c.sendPacket(out);
    }

    private static void sendIndex(Client c) {
        Map<Integer, Map<Integer, Integer>> tree = new LinkedHashMap<>();
        for (CashShopWindowCatalog.Entry e : CashShopWindowCatalog.getInstance().getAll()) {
            tree.computeIfAbsent(e.tab, k -> new LinkedHashMap<>())
                .merge(e.cat, 1, Integer::sum);
        }
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_INDEX);
        int buckets = 0;
        for (Map<Integer, Integer> cats : tree.values()) {
            buckets += cats.size();
        }
        out.writeShort((short) Math.min(buckets, 0xFFFF));
        for (Map.Entry<Integer, Map<Integer, Integer>> tabEntry : tree.entrySet()) {
            int tab = tabEntry.getKey();
            for (Map.Entry<Integer, Integer> catEntry : tabEntry.getValue().entrySet()) {
                out.writeByte((byte) tab);
                out.writeByte((byte) (int) catEntry.getKey());
                out.writeInt(catEntry.getValue());
            }
        }
        c.sendPacket(out);
    }

    private static void sendCash(Client c) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_CASH);
        writeBalance(out, c);
        c.sendPacket(out);
    }

    private static void writeBalance(OutPacket out, Client c) {
        var cs = c.getPlayer().getCashShop();
        out.writeInt(cs.getCash(CashShop.NX_CREDIT));
        out.writeInt(cs.getCash(CashShop.MAPLE_POINT));
        out.writeInt(cs.getCash(CashShop.NX_PREPAID));
    }

    private static void sendCatalog(Client c, int tab, int cat, java.util.List<CashShopWindowCatalog.Entry> entries) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_CATALOG);
        out.writeByte(0);                    // flag (0 = append; 1 = clear first)
        out.writeByte((byte) tab);           // the requested tab -- the client keys its catalogue by this
        out.writeByte((byte) cat);           // the requested category -- the client keys its catalogue by this
        int n = Math.min(entries.size(), 0xFFFF);
        out.writeShort((short) n);
        for (int i = 0; i < n; i++) {
            CashShopWindowCatalog.Entry e = entries.get(i);
            out.writeInt(e.itemId);
            out.writeInt(e.price);
            out.writeShort((short) e.count);
            out.writeByte((byte) e.tab);
            out.writeByte((byte) e.cat);
            out.writeString(e.name);
            // 追加支付类型字段（放在条目尾部，老客户端只读前面旧字段，向后兼容）
            out.writeByte((byte) e.priceType);
            out.writeInt(e.payItem);
            out.writeInt(e.payQty);
            out.writeByte((byte) e.gender);
        }
        c.sendPacket(out);
    }

    private void handleBuy(Client c, int itemId) {
        CashShopWindowCatalog catalog = CashShopWindowCatalog.getInstance();
        CashShopWindowCatalog.Entry e = catalog.getByItem(itemId);
        if (e == null) {
            sendBuyResult(c, CODE_UNKNOWN_ITEM, itemId);
            return;
        }
        boolean animeOrBeauty = catalog.isAnime(itemId) || catalog.isBeauty(itemId);
        boolean damageSkin = catalog.isDamageSkin(itemId);
        // 已拥有的外观不应重复购买（避免先扣费再退款）。
        if (animeOrBeauty && c.getPlayer().ownsAnimeSkin(itemId)) {
            sendBuyResult(c, CODE_ALREADY, itemId);
            return;
        }
        // 伤害皮肤：独立 owned 列表（characters.damageskin_owned），与动漫/美发不混。
        if (damageSkin && c.getPlayer().ownsDamageSkin(itemId)) {
            sendBuyResult(c, CODE_ALREADY, itemId);
            return;
        }
        if (!tryCharge(c, e)) {
            sendBuyResult(c, CODE_NO_NX, itemId);
            return;
        }
        // 动漫皮肤（幻化）/ 美发外观（发型/脸型/肤色）：不向背包下发道具，只写 characters.anime_owned
        // 记录（两者共用同一"已拥有外观ID"列表）+ 下发给客户端。应用时再真正穿戴。
        if (animeOrBeauty) {
            c.getPlayer().addAnimeSkinOwned(itemId);
            c.getPlayer().saveCharToDB();   // 落库（含 4300020 等道具扣减）
            persistCash(c);
            sendBuyResult(c, CODE_OK, itemId);
            sendCash(c);
            sendAnimeOwned(c);
            return;
        }
        // 伤害皮肤：不向背包下发道具，只写 characters.damageskin_owned（独立列表）+ 下发。应用时再真正装备。
        if (damageSkin) {
            c.getPlayer().addDamageSkinOwned(itemId);
            c.getPlayer().saveCharToDB();   // 落库（含金币/道具扣减）
            persistCash(c);
            sendBuyResult(c, CODE_OK, itemId);
            sendCash(c);
            sendDamageOwned(c);
            return;
        }
        if (!grant(c, e)) {
            // refund on delivery failure; client treats CODE_INV_FULL as "nothing bought"
            refund(c, e);
            persistCash(c);
            sendBuyResult(c, CODE_INV_FULL, itemId);
            return;
        }
        c.getPlayer().saveCharToDB();       // 普通道具购买：显式落库背包（含指定道具扣减/下发）
        persistCash(c);
        sendBuyResult(c, CODE_OK, itemId);
        sendCash(c); // refresh client balance after a successful purchase
    }

    private void handleBuyCart(Client c, InPacket p) {
        int n = p.readByte() & 0xFF;
        if (n <= 0) {
            sendBuyCartResult(c, CODE_INVALID_CART, 0, 0, 0);
            return;
        }
        CashShopWindowCatalog.Entry[] entries = new CashShopWindowCatalog.Entry[n];
        int totalNx = 0;
        for (int i = 0; i < n; i++) {
            int id = p.readInt();
            CashShopWindowCatalog.Entry e = CashShopWindowCatalog.getInstance().getByItem(id);
            if (e == null) {
                sendBuyCartResult(c, CODE_UNKNOWN_ITEM, id, 0, 0);
                return;
            }
            entries[i] = e;
            if (e.priceType == 0) { // 仅点券(NX_CREDIT)参与购物车总价显示
                totalNx += e.price;
            }
        }
        if (!tryChargeCart(c, entries)) {
            sendBuyCartResult(c, CODE_NO_NX, 0, 0, 0);
            return;
        }
        // all-or-nothing: if any grant fails, refund everything and report the failure
        for (int i = 0; i < n; i++) {
            if (!grant(c, entries[i])) {
                refundCart(c, entries);
                persistCash(c);
                sendBuyCartResult(c, CODE_INV_FULL, entries[i].itemId, 0, 0);
                return;
            }
        }
        c.getPlayer().saveCharToDB();   // 购物车结算：显式落库背包（含指定道具扣减/下发）
        persistCash(c);
        sendBuyCartResult(c, CODE_OK, 0, n, totalNx);
        sendCash(c); // refresh client balance after a successful purchase
    }

    // 单个商品扣费（按 price_type 分支）。返回 false 表示无法支付（未扣任何东西）。
    private boolean tryCharge(Client c, CashShopWindowCatalog.Entry e) {
        var cs = c.getPlayer().getCashShop();
        switch (e.priceType) {
            case 1: // 抵用券 (MAPLE_POINT)
                if (cs.getCash(CashShop.MAPLE_POINT) < e.price) {
                    return false;
                }
                cs.gainCash(CashShop.MAPLE_POINT, -e.price);
                return true;
            case 2: // 指定道具
                if (e.payQty <= 0 || c.getPlayer().getItemQuantity(e.payItem, false) < e.payQty) {
                    return false;
                }
                c.getAbstractPlayerInteraction().gainItem(e.payItem, (short) -e.payQty, false, true);
                return true;
            default: // 0 = 点券(NX_CREDIT)
                if (cs.getCash(CashShop.NX_CREDIT) < e.price) {
                    return false;
                }
                cs.gainCash(CashShop.NX_CREDIT, -e.price);
                return true;
        }
    }

    // 购物车：逐个商品 tryCharge（任何一项失败则回滚前面已扣的）。
    private boolean tryChargeCart(Client c, CashShopWindowCatalog.Entry[] entries) {
        java.util.List<CashShopWindowCatalog.Entry> charged = new java.util.ArrayList<>();
        for (CashShopWindowCatalog.Entry e : entries) {
            if (tryCharge(c, e)) {
                charged.add(e);
            } else {
                for (CashShopWindowCatalog.Entry done : charged) {
                    refund(c, done);
                }
                return false;
            }
        }
        return true;
    }

    private void refund(Client c, CashShopWindowCatalog.Entry e) {
        var cs = c.getPlayer().getCashShop();
        if (e.priceType == 1) {
            cs.gainCash(CashShop.MAPLE_POINT, e.price);
        } else if (e.priceType == 2) {
            c.getAbstractPlayerInteraction().gainItem(e.payItem, (short) e.payQty, false, true);
        } else {
            cs.gainCash(CashShop.NX_CREDIT, e.price);
        }
    }

    private void refundCart(Client c, CashShopWindowCatalog.Entry[] entries) {
        for (CashShopWindowCatalog.Entry e : entries) {
            refund(c, e);
        }
    }

    // Persist cash balance to the accounts table immediately so a crash or an unsaved logout
    // cannot roll back a completed purchase.
    private void persistCash(Client c) {
        try (Connection con = DatabaseConnection.getConnection()) {
            c.getPlayer().getCashShop().save(con);
        } catch (Exception e) {
            log.error("CashShopWindow: failed to persist cash balance for {}", c.getPlayer().getName(), e);
        }
    }

    // returns true if the item was granted to the player's inventory
    private boolean grant(Client c, CashShopWindowCatalog.Entry e) {
        var item = c.getAbstractPlayerInteraction().gainItem(e.itemId, (short) e.count, false, true);
        return item != null;
    }

    private void sendBuyResult(Client c, int code, int itemId) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_BUY);
        out.writeByte((byte) code);
        out.writeInt(itemId);
        c.sendPacket(out);
    }

    // 下发已拥有的动漫皮肤列表：writeInt(count) + count * writeInt(itemId)。
    // 客户端 kResp_AnimeOwned=7 接收后用其填充 g_ownedAnimeSkins（权威，替代会话内本地记录）。
    private static void sendAnimeOwned(Client c) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_ANIME_OWNED);
        java.util.List<Integer> owned = c.getPlayer().getOwnedAnimeSkins();
        out.writeInt(owned.size());
        for (int id : owned) {
            out.writeInt(id);
        }
        c.sendPacket(out);
    }

    // 下发已拥有的伤害皮肤列表：writeInt(count) + count * writeInt(itemId)。
    // 客户端收到后用其填充 g_vOwnedSkins（权威，替代会话内本地记录）。
    private static void sendDamageOwned(Client c) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_DAMAGE_OWNED);
        java.util.List<Integer> owned = c.getPlayer().getOwnedDamageSkins();
        out.writeInt(owned.size());
        for (int id : owned) {
            out.writeInt(id);
        }
        c.sendPacket(out);
    }

    // 应用已购买的伤害皮肤：itemId==0 表示还原（清除伤害皮肤覆盖）；其余必须是已拥有的伤害皮肤（防作弊）。
    // 参考 handleApplyAnime：setDamageSkinActive + equipChanged 广播。
    private void handleApplyDamage(Client c, int itemId) {
        var chr = c.getPlayer();
        if (itemId != 0) {
            if (!CashShopWindowCatalog.getInstance().isDamageSkin(itemId)) {
                sendApplyDamageResult(c, 2, itemId);   // 非法皮肤
                return;
            }
            if (!chr.ownsDamageSkin(itemId)) {
                sendApplyDamageResult(c, 1, itemId);   // 未拥有
                return;
            }
        }
        chr.setDamageSkinActive(itemId);
        chr.equipChanged();  // 广播新外观给同图其他人
        sendApplyDamageResult(c, 0, itemId);
        log.info("CashShopWindow: apply damage skin itemId={} for {}", itemId, chr.getName());
    }

    private void sendApplyDamageResult(Client c, int code, int itemId) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_APPLY_DAMAGE);
        out.writeByte((byte) code);
        out.writeInt(itemId);
        c.sendPacket(out);
    }

    // 应用已购买的美发外观（发型/脸型/肤色）：校验拥有 + 合法性 + 性别，然后真正穿戴并广播。
    // 参考 BeautyHandler.handleApply 的 HAIR/FACE/SKIN 分支（setHair/setFace/setSkinColor + updateCharLook）。
    private void handleApplyOwned(Client c, int itemId) {
        var chr = c.getPlayer();
        CashShopWindowCatalog.Entry e = CashShopWindowCatalog.getInstance().getBeauty(itemId);
        if (e == null) {
            sendApplyOwnedResult(c, 2, itemId);   // 非法外观
            return;
        }
        if (!chr.ownsAnimeSkin(itemId)) {
            sendApplyOwnedResult(c, 1, itemId);   // 未拥有
            return;
        }
        // 性别校验：gender 0=男 1=女 2=通用；指定性别且不符则拒绝。
        int gender = chr.getGender();
        if (e.gender != 2 && e.gender != gender) {
            sendApplyOwnedResult(c, 3, itemId);   // 性别不符
            return;
        }
        int cat = e.cat;   // 0=发型 1=脸型 2=肤色（与 CashShopWindowCatalog BEAUTY_CAT_* 对齐）
        if (cat == 1) {
            chr.setFace(itemId);
            chr.updateSingleStat(Stat.FACE, itemId);
        } else if (cat == 2) {
            SkinColor sc = SkinColor.getById(itemId);
            if (sc == null) {
                sendApplyOwnedResult(c, 2, itemId);
                return;
            }
            chr.setSkinColor(sc);
            chr.updateSingleStat(Stat.SKIN, itemId);
        } else { // 发型（cat==0）
            chr.setHair(itemId);
            chr.updateSingleStat(Stat.HAIR, itemId);
        }
        // 广播新外观给同图其他人，并让本地客户端重建 Avatar。
        c.sendPacket(PacketCreator.updateCharLook(c, chr));
        chr.equipChanged();
        sendApplyOwnedResult(c, 0, itemId);
        log.info("CashShopWindow: apply beauty itemId={} cat={} for {}", itemId, cat, chr.getName());
    }

    private void sendApplyOwnedResult(Client c, int code, int itemId) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_APPLY_OWNED);
        out.writeByte((byte) code);
        out.writeInt(itemId);
        c.sendPacket(out);
    }

    // 应用/还原动漫皮肤（替代原 0x174 ACTION_APPLY_ANIME=5，美容院窗口已废弃、全部走商城）。
    // itemId==0 表示还原（清除动漫皮肤覆盖）；其余必须是已拥有的幻化皮肤（防作弊）。
    // 参考原 BeautyHandler.handleApplyAnime：setAnimeCapOverlay + updateCharLook + equipChanged 广播。
    private void handleApplyAnime(Client c, int itemId) {
        var chr = c.getPlayer();
        if (itemId != 0) {
            if (!CashShopWindowCatalog.getInstance().isAnime(itemId)) {
                sendApplyAnimeResult(c, 2, itemId);   // 非法外观
                return;
            }
            if (!chr.ownsAnimeSkin(itemId)) {
                sendApplyAnimeResult(c, 1, itemId);   // 未拥有
                return;
            }
        }
        chr.setAnimeCapOverlay(itemId);
        c.sendPacket(PacketCreator.updateCharLook(c, chr));
        chr.updateSingleStat(Stat.HAIR, chr.getHair());
        chr.equipChanged();  // 广播新外观给同图其他人
        sendApplyAnimeResult(c, 0, itemId);
        log.info("CashShopWindow: apply anime itemId={} for {}", itemId, chr.getName());
    }

    private void sendApplyAnimeResult(Client c, int code, int itemId) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_APPLY_ANIME);
        out.writeByte((byte) code);
        out.writeInt(itemId);
        c.sendPacket(out);
    }

    private void sendBuyCartResult(Client c, int code, int failedItemId, int delivered, int spent) {
        OutPacket out = OutPacket.create(SendOpcode.CASH_SHOP_WINDOW_SYNC);
        out.writeByte(RESP_BUY_CART);
        out.writeByte((byte) code);
        out.writeInt(failedItemId);
        out.writeByte((byte) delivered);
        out.writeInt(spent);
        c.sendPacket(out);
    }
}
