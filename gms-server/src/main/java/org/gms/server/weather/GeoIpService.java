/*
    This file is part of a Maple Story Server and is redistributed under the
    licence below

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.server.weather;

import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.model.CityResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Local MaxMind GeoLite2-City mmdb lookup, used by the INDEPENDENT weather mode to resolve a
 * player's real timezone from their IP so the day/night cycle can match their local reality.
 *
 * <p>The database is memory-mapped by {@link DatabaseReader}; only a previously-unseen IP is
 * looked up from disk once and then cached, so steady-state cost is zero IO. A missing,
 * unreadable, or internally-addressed IP degrades to {@link ZoneId#of(String) UTC} and never
 * blocks login or server startup.
 */
public final class GeoIpService {

    private static final Logger log = LoggerFactory.getLogger(GeoIpService.class);

    private static final ZoneId UTC = ZoneId.of("UTC");
    private static DatabaseReader reader;
    private static volatile boolean available = false;
    private static final Map<String, ZoneId> cache = new ConcurrentHashMap<>();

    private GeoIpService() {
    }

    public static boolean isAvailable() {
        return available;
    }

    /**
     * Load the mmdb at {@code mmdbPath}. Any failure is logged and degraded to UTC; startup
     * continues. Safe to call once during server init.
     */
    public static void init(String mmdbPath) {
        cache.clear();
        available = false;
        reader = null;
        if (mmdbPath == null || mmdbPath.isEmpty()) {
            log.warn("[Weather] GeoIP mmdb path not configured; independent mode will fall back to GLOBAL.");
            return;
        }
        Path path = Path.of(mmdbPath);
        if (!Files.exists(path)) {
            log.warn("[Weather] GeoIP mmdb not found at {}; independent mode will fall back to GLOBAL.", mmdbPath);
            return;
        }
        try {
            reader = new DatabaseReader.Builder(path.toFile()).build();
            available = true;
            log.info("[Weather] GeoIP mmdb loaded from {}", mmdbPath);
        } catch (Exception e) {
            log.error("[Weather] Failed to load GeoIP mmdb at {}; independent mode will fall back to GLOBAL.", mmdbPath, e);
            reader = null;
            available = false;
        }
    }

    /** Resolve the timezone for an IP. Cached after first lookup; UTC on any failure. */
    public static ZoneId zoneOf(String ip) {
        if (ip == null || ip.isEmpty() || "null".equals(ip) || !available || reader == null) {
            return UTC;
        }
        ZoneId cached = cache.get(ip);
        if (cached != null) {
            return cached;
        }
        try {
            InetAddress addr = InetAddress.getByName(ip);
            if (addr.isSiteLocalAddress() || addr.isLoopbackAddress() || addr.isAnyLocalAddress()) {
                cache.put(ip, UTC);
                return UTC;
            }
            CityResponse resp = reader.city(addr);
            String tz = resp.getLocation() != null ? resp.getLocation().getTimeZone() : null;
            ZoneId zone = (tz != null && !tz.isEmpty()) ? ZoneId.of(tz) : UTC;
            cache.put(ip, zone);
            return zone;
        } catch (Exception e) {
            cache.put(ip, UTC);
            return UTC;
        }
    }

    public static String timezoneString(String ip) {
        return zoneOf(ip).getId();
    }

    /** Current in-game minute (0..1439) for the given timezone. */
    public static int minuteOfDayForZone(ZoneId zone) {
        ZonedDateTime now = ZonedDateTime.now(zone);
        return now.getHour() * 60 + now.getMinute();
    }

    /** Best-effort minute for an IP, UTC on failure. */
    public static int minuteOfDayForIp(String ip) {
        return minuteOfDayForZone(zoneOf(ip));
    }
}
