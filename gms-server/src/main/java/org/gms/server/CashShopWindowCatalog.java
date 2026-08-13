/*
    Windowed Cash Shop — catalogue source.

    Loads the price list from resources/cashshop/catalog.tsv. The format (tab-separated,
    '#' comments) is:

        itemId  price  count  tab  category  period  gender  name

    Only the columns the client protocol carries are surfaced here
    (itemId / price / count / tab / category / name). period & gender are parsed and ignored
    because the windowed client's CASH_SHOP_WINDOW_SYNC catalogue packet does not transport them.

    This is the dedicated channel used by CashShopWindowHandler (opcode 0x3730 / 0x3731), which
    is independent of the vanilla CASHSHOP_OPERATION (0xE5) cash shop.
*/
package org.gms.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CashShopWindowCatalog {

    private static final Logger log = LoggerFactory.getLogger(CashShopWindowCatalog.class);
    private static final String RESOURCE = "/cashshop/catalog.tsv";

    public static final class Entry {
        public final int itemId;
        public final int price;
        public final int count;
        public final int tab;
        public final int cat;
        public final String name;

        Entry(int itemId, int price, int count, int tab, int cat, String name) {
            this.itemId = itemId;
            this.price = price;
            this.count = count;
            this.tab = tab;
            this.cat = cat;
            this.name = name;
        }
    }

    private static CashShopWindowCatalog instance;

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

    private void load() {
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
                        String name = f[7].trim();
                        Entry e = new Entry(itemId, price, count, tab, cat, name);
                        byItem.put(itemId, e);
                        all.add(e);
                    } catch (NumberFormatException ex) {
                        log.warn("CashShopWindow: skipping malformed catalogue line: {}", line);
                    }
                }
            }
            log.info("CashShopWindow: loaded {} catalogue entries", all.size());
        } catch (IOException e) {
            log.error("CashShopWindow: failed to read catalogue", e);
        }
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(all);
    }

    public Entry getByItem(int itemId) {
        return byItem.get(itemId);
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
