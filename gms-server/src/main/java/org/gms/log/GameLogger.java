package org.gms.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 总控日志系统：统一管理服务端所有分类日志。
 *
 * <p>设计原则：
 * <ul>
 *     <li>每个业务分类对应 {@code log4j2.xml} 中的一个 Logger（命名 {@code org.gms.log.<分类名>}）
 *         与一个独立的 RollingFile Appender（独立文件、独立滚动/保留策略）。</li>
 *     <li>业务代码只通过本类的静态方法获取对应分类 Logger，<b>无需关心</b> logger 名称、文件路径与滚动配置。</li>
 *     <li>所有分类共用的滚动大小、保留天数、上限体积集中在 {@code log4j2.xml} 的 {@code <Properties>} 中，
 *         改一处即可统一控制所有分类，便于后续维护。</li>
 * </ul>
 *
 * <p>新增一个分类日志的步骤：
 * <ol>
 *     <li>在 {@code log4j2.xml} 的 {@code <Properties>} 中追加
 *         {@code <property name="xxx_fileName">} / {@code <property name="xxx_filePattern">}；</li>
 *     <li>在 {@code <appenders>} 中追加一个 {@code <RollingFile name="XxxFile" .../>}（复用共享属性）；</li>
 *     <li>在 {@code <loggers>} 中追加
 *         {@code <Logger name="org.gms.log.xxx" level="INFO" additivity="false"><AppenderRef ref="XxxFile"/></Logger>}；</li>
 *     <li>在本类追加分类名常量 {@code CATEGORY_XXX} 与便捷方法 {@code public static Logger xxx()}。</li>
 * </ol>
 */
public final class GameLogger {

    /** 分类名常量（须与 log4j2.xml 中 Logger name 的后缀保持一致） */
    public static final String CATEGORY_CHECKIN = "checkin";
    // 后续分类在此追加，例如：
    // public static final String CATEGORY_SQL = "sql";

    private static final Map<String, Logger> CACHE = new ConcurrentHashMap<>();

    private GameLogger() {
    }

    /**
     * 按分类名获取 Logger（内部缓存，线程安全）。
     *
     * @param category 分类名，对应 log4j2.xml 中 {@code org.gms.log.<category>} 的配置
     * @return 该分类的 Logger
     */
    public static Logger of(String category) {
        return CACHE.computeIfAbsent(category, c -> LoggerFactory.getLogger("org.gms.log." + c));
    }

    /** 签到分类日志（独立文件 logs/checkin/checkin.log，不打印控制台、不写入主日志）。 */
    public static Logger checkin() {
        return of(CATEGORY_CHECKIN);
    }

    // 后续分类在此追加便捷方法，例如：
    // public static Logger sql() { return of(CATEGORY_SQL); }
}
