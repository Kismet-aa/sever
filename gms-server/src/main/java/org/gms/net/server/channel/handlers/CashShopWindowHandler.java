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
import org.gms.net.AbstractPacketHandler;
import org.gms.net.opcodes.RecvOpcode;
import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.InPacket;
import org.gms.net.packet.OutPacket;
import org.gms.server.CashShop;
import org.gms.server.CashShopWindowCatalog;
import org.gms.util.DatabaseConnection;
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

    private static final int RESP_OPEN = 0;
    private static final int RESP_CATALOG = 1;
    private static final int RESP_BUY = 2;
    private static final int RESP_CASH = 3;
    private static final int RESP_BUY_CART = 4;
    private static final int RESP_INDEX = 5;

    // buy result codes, aligned with client kBuyMsg
    private static final int CODE_OK = 0;
    private static final int CODE_NO_NX = 1;
    private static final int CODE_UNKNOWN_ITEM = 2;
    private static final int CODE_INV_FULL = 3;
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
            default -> log.warn("CashShopWindow: unknown action {}", action);
        }
    }

    // Full state push: OPEN sets the balance and raises g_bWantOpen, INDEX builds the
    // per-category count tree, CASH re-writes the balance as a safety net. Exposed as a static
    // helper so it can be triggered both by the client's OPEN action and by the GM command.
    public static void sendOpen(Client c) {
        sendOpenState(c);
        sendIndex(c);
        sendCash(c);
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
        }
        c.sendPacket(out);
    }

    private void handleBuy(Client c, int itemId) {
        CashShopWindowCatalog.Entry e = CashShopWindowCatalog.getInstance().getByItem(itemId);
        if (e == null) {
            sendBuyResult(c, CODE_UNKNOWN_ITEM, itemId);
            return;
        }
        if (!tryCharge(c, e.price)) {
            sendBuyResult(c, CODE_NO_NX, itemId);
            return;
        }
        if (!grant(c, e)) {
            // refund on delivery failure; client treats CODE_INV_FULL as "nothing bought"
            c.getPlayer().getCashShop().gainCash(CashShop.NX_PREPAID, e.price);
            persistCash(c);
            sendBuyResult(c, CODE_INV_FULL, itemId);
            return;
        }
        persistCash(c);
        sendBuyResult(c, CODE_OK, itemId);
        sendCash(c); // refresh client balance after a successful purchase
    }

    private void handleBuyCart(Client c, InPacket p) {
        int n = p.readByte() & 0xFF;
        if (n <= 0 || n > 255) {
            sendBuyCartResult(c, CODE_INVALID_CART, 0, 0, 0);
            return;
        }
        CashShopWindowCatalog.Entry[] entries = new CashShopWindowCatalog.Entry[n];
        int total = 0;
        for (int i = 0; i < n; i++) {
            int id = p.readInt();
            CashShopWindowCatalog.Entry e = CashShopWindowCatalog.getInstance().getByItem(id);
            if (e == null) {
                sendBuyCartResult(c, CODE_UNKNOWN_ITEM, id, 0, 0);
                return;
            }
            entries[i] = e;
            total += e.price;
        }
        if (!tryCharge(c, total)) {
            sendBuyCartResult(c, CODE_NO_NX, 0, 0, 0);
            return;
        }
        // all-or-nothing: if any grant fails, refund everything and report the failure
        for (int i = 0; i < n; i++) {
            if (!grant(c, entries[i])) {
                c.getPlayer().getCashShop().gainCash(CashShop.NX_PREPAID, total);
                persistCash(c);
                sendBuyCartResult(c, CODE_INV_FULL, entries[i].itemId, 0, 0);
                return;
            }
        }
        persistCash(c);
        sendBuyCartResult(c, CODE_OK, 0, n, total);
        sendCash(c); // refresh client balance after a successful purchase
    }

    // returns false if the player cannot afford it (no charge applied)
    private boolean tryCharge(Client c, int price) {
        var cs = c.getPlayer().getCashShop();
        if (cs.getCash(CashShop.NX_PREPAID) < price) {
            return false;
        }
        cs.gainCash(CashShop.NX_PREPAID, -price);
        return true;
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
