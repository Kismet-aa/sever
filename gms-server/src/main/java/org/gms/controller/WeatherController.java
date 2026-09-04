package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.model.dto.WeatherSetDTO;
import org.gms.net.server.Server;
import org.gms.net.server.world.World;
import org.gms.server.weather.WeatherPackets;
import org.gms.server.weather.WeatherProfile;
import org.gms.server.weather.WeatherService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 天气/昼夜管理系统 WebUI 后端。
 *
 * 切换天气的唯一入口是这里的接口（前端天气管理页调用），直接驱动
 * {@link WeatherService} 改世界天空状态并广播 0x373D 给客户端，
 * 不经由任何 GM 指令。自动轮转由 {@code WeatherTask}（每 world 一个）负责。
 */
@RestController
@RequestMapping("/weather")
@Tag(name = "/weather/" + ApiConstant.LATEST)
public class WeatherController {

    /** 切换后立刻让所有 world 的在线玩家收到新的天空状态包。 */
    private static void broadcastAll() {
        for (World w : Server.getInstance().getWorlds()) {
            WeatherPackets.broadcast(w, false);
        }
    }

    @Operation(summary = "获取当前天气/昼夜状态")
    @PostMapping("/" + ApiConstant.LATEST + "/getStatus")
    public ResultBody<Map<String, Object>> getStatus(@RequestBody SubmitBody<?> request) {
        Map<String, Object> m = new LinkedHashMap<>();
        int sky = WeatherService.currentSky() & 0xFF;
        m.put("minuteOfDay", WeatherService.minuteOfDay());
        m.put("msPerGameMinute", WeatherService.msPerGameMinute());
        m.put("sky", sky);
        m.put("skyName", WeatherProfile.byId((byte) sky).profileName());
        m.put("isTimeOverridden", WeatherService.isTimeOverridden());
        m.put("isBareSky", WeatherService.isBareSky());
        m.put("isNight", WeatherService.isNight());
        m.put("nightLevel", WeatherService.nightLevel());
        return ResultBody.success(m);
    }

    @Operation(summary = "获取已有天气列表")
    @PostMapping("/" + ApiConstant.LATEST + "/getProfiles")
    public ResultBody<List<String>> getProfiles(@RequestBody SubmitBody<Void> request) {
        List<String> names = new ArrayList<>();
        for (WeatherProfile p : WeatherProfile.values()) {
            names.add(p.profileName());
        }
        return ResultBody.success(names);
    }

    @Operation(summary = "设置时间（day/noon/night/midnight/dawn/dusk/sunrise/sunset/数字分钟/auto 释放）")
    @PostMapping("/" + ApiConstant.LATEST + "/setTime")
    public ResultBody<Map<String, Object>> setTime(HttpServletRequest req,
                                                  @RequestBody SubmitBody<WeatherSetDTO> request) {
        String v = request.getData() == null ? "auto" : request.getData().getValue();
        if (v == null) {
            v = "auto";
        }
        if ("auto".equalsIgnoreCase(v)) {
            WeatherService.clearTimeOverride();
        } else {
            int minute;
            switch (v.toLowerCase()) {
                case "midnight":
                case "night":
                    minute = WeatherService.TIME_NIGHT;
                    break;
                case "day":
                case "noon":
                    minute = WeatherService.TIME_DAY;
                    break;
                case "dawn":
                case "sunrise":
                    minute = WeatherService.TIME_DAWN;
                    break;
                case "dusk":
                case "sunset":
                    minute = WeatherService.TIME_DUSK;
                    break;
                default:
                    try {
                        minute = Integer.parseInt(v);
                    } catch (NumberFormatException e) {
                        return ResultBody.error(req, "未知时间: " + v);
                    }
            }
            WeatherService.setTime(minute);
        }
        broadcastAll();
        return getStatus(request);
    }

    @Operation(summary = "设置天气（clear/rain/snow/overcast/storm/blizzard/leaves/blossom/sandstorm/auto 释放）")
    @PostMapping("/" + ApiConstant.LATEST + "/setSky")
    public ResultBody<Map<String, Object>> setSky(HttpServletRequest req,
                                                 @RequestBody SubmitBody<WeatherSetDTO> request) {
        String v = request.getData() == null ? "auto" : request.getData().getValue();
        if (v == null) {
            v = "auto";
        }
        if ("auto".equalsIgnoreCase(v)) {
            WeatherService.clearSkyOverride();
        } else {
            WeatherProfile p = WeatherProfile.byName(v);
            if (p == null) {
                return ResultBody.error(req, "未知天气: " + v);
            }
            WeatherService.setSky(p.id(), WeatherService.OVERRIDE_HOLD_MS);
        }
        broadcastAll();
        return getStatus(request);
    }

    @Operation(summary = "设置裸天（只剩月亮星空，true 开 / false 关）")
    @PostMapping("/" + ApiConstant.LATEST + "/setBareSky")
    public ResultBody<Map<String, Object>> setBareSky(@RequestBody SubmitBody<WeatherSetDTO> request) {
        boolean on = request.getData() != null && Boolean.TRUE.equals(request.getData().getOn());
        WeatherService.setBareSky(on);
        broadcastAll();
        return getStatus(request);
    }

    @Operation(summary = "获取天气模式（GLOBAL/INDEPENDENT）")
    @PostMapping("/" + ApiConstant.LATEST + "/getMode")
    public ResultBody<Map<String, Object>> getMode(@RequestBody SubmitBody<?> request) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", WeatherService.isIndependentMode() ? "INDEPENDENT" : "GLOBAL");
        m.put("effectiveMode", WeatherService.isIndependentActive() ? "INDEPENDENT" : "GLOBAL");
        m.put("geoipAvailable", org.gms.server.weather.GeoIpService.isAvailable());
        return ResultBody.success(m);
    }

    @Operation(summary = "设置天气模式（GLOBAL/INDEPENDENT），与全局模式互斥")
    @PostMapping("/" + ApiConstant.LATEST + "/setMode")
    public ResultBody<Map<String, Object>> setMode(@RequestBody SubmitBody<WeatherSetDTO> request) {
        String v = request.getData() == null ? "GLOBAL" : request.getData().getValue();
        WeatherService.setMode("INDEPENDENT".equalsIgnoreCase(v)
                ? WeatherService.MODE_INDEPENDENT : WeatherService.MODE_GLOBAL);
        broadcastAll();
        return getMode(request);
    }

    @Operation(summary = "获取每个客户端的当前天气状态（独立模式监控）")
    @PostMapping("/" + ApiConstant.LATEST + "/getClients")
    public ResultBody<List<Map<String, Object>>> getClients(@RequestBody SubmitBody<?> request) {
        // Only currently-online characters are worth showing.
        java.util.Set<Integer> online = new java.util.HashSet<>();
        for (World w : Server.getInstance().getWorlds()) {
            var st = w.getPlayerStorage();
            if (st == null) {
                continue;
            }
            for (org.gms.client.Character c : st.getAllCharacters()) {
                if (c != null && c.isLoggedInWorld()) {
                    online.add(c.getId());
                }
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (org.gms.server.weather.WeatherService.ClientWeatherState s : WeatherService.getClientStates()) {
            if (!online.contains(s.charId)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("charId", s.charId);
            m.put("ip", s.ip);
            m.put("timezone", s.timezone);
            m.put("minuteOfDay", s.minuteOfDay);
            m.put("localTime", String.format("%02d:%02d", s.minuteOfDay / 60, s.minuteOfDay % 60));
            m.put("sky", s.sky);
            m.put("skyName", WeatherProfile.byId((byte) s.sky).profileName());
            m.put("windStrength", s.windStrength);
            m.put("windDirection", s.windDirection);
            m.put("windDirDeg", (int) (s.windDirection * 360.0 / 256.0));
            m.put("lastUpdate", s.lastUpdate);
            out.add(m);
        }
        return ResultBody.success(out);
    }

    @Operation(summary = "预览某 IP 将获得的天气（GeoIP 自检）")
    @PostMapping("/" + ApiConstant.LATEST + "/weatherPreview")
    public ResultBody<Map<String, Object>> weatherPreview(@RequestBody SubmitBody<WeatherSetDTO> request) {
        String ip = request.getData() == null ? "" : request.getData().getValue();
        org.gms.server.weather.WeatherService.ClientWeatherState s = WeatherService.previewForIp(ip);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ip", s.ip);
        m.put("timezone", s.timezone);
        m.put("minuteOfDay", s.minuteOfDay);
        m.put("localTime", String.format("%02d:%02d", s.minuteOfDay / 60, s.minuteOfDay % 60));
        m.put("sky", s.sky);
        m.put("skyName", WeatherProfile.byId((byte) s.sky).profileName());
        m.put("windStrength", s.windStrength);
        m.put("windDirection", s.windDirection);
        m.put("windDirDeg", (int) (s.windDirection * 360.0 / 256.0));
        m.put("geoipAvailable", org.gms.server.weather.GeoIpService.isAvailable());
        return ResultBody.success(m);
    }
}
