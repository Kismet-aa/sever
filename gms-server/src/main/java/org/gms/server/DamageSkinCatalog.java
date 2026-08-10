package org.gms.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 伤害皮肤目录：服务端是「可购买皮肤」与「价格」的唯一真相来源。
 * 目录数据外置于 classpath 下的 {@code damageskin_catalog.properties}（不要在 Java 源码里穷举 id），
 * 本类只负责加载与查询。
 *
 * 配置格式：每行一个皮肤 id，可用 {@code id=价格} 覆写单价；以 {@code #} 开头为注释。
 * id 必须与客户端 WZ(Effect/BasicEff.img/damageSkin) 下的 <id> 节点一致，
 * 否则客户端过滤逻辑会把这些 id 丢弃，导致商店不显示。
 */
public final class DamageSkinCatalog {

    private static final Logger log = LoggerFactory.getLogger(DamageSkinCatalog.class);

    private static final String CATALOG_FILE = "damageskin_catalog.properties";
    private static final long DEFAULT_PRICE = 10_000_000L;

    // 默认伤害皮肤 id，必须与客户端 damageskin.cpp 的 kDefaultDamageSkinId 保持一致。
    // 它是所有角色开箱即用的基础皮肤，无需购买/拥有即可装备（见 DamageSkinApplyHandler）。
    public static final int DEFAULT_SKIN_ID = 208;

    private static final LinkedHashMap<Integer, Long> CATALOG = new LinkedHashMap<>();
    static {
        loadCatalog();
    }

    private static void loadCatalog() {
        try (InputStream in = DamageSkinCatalog.class.getClassLoader().getResourceAsStream(CATALOG_FILE)) {
            if (in == null) {
                log.error("伤害皮肤目录配置文件 {} 未找到，商店将为空", CATALOG_FILE);
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    try {
                        long price = DEFAULT_PRICE;
                        int id;
                        int eq = line.indexOf('=');
                        if (eq >= 0) {
                            id = Integer.parseInt(line.substring(0, eq).trim());
                            price = Long.parseLong(line.substring(eq + 1).trim());
                        } else {
                            id = Integer.parseInt(line);
                        }
                        CATALOG.put(id, price);
                    } catch (NumberFormatException e) {
                        log.warn("忽略伤害皮肤目录中的无效行: {}", line);
                    }
                }
            }
        } catch (IOException e) {
            log.error("加载伤害皮肤目录 {} 失败", CATALOG_FILE, e);
        }
    }

    private DamageSkinCatalog() {
    }

    public static Map<Integer, Long> getCatalog() {
        return CATALOG;
    }

    public static boolean contains(int id) {
        return CATALOG.containsKey(id);
    }

    public static long getPrice(int id) {
        Long p = CATALOG.get(id);
        return p != null ? p : 0L;
    }
}
