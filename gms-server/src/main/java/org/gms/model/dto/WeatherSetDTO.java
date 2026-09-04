package org.gms.model.dto;

import lombok.Data;

/**
 * 天气管理页请求体。各接口按需取其中字段：
 * - setTime / setSky：用 {@code value}（"day"/"rain"/"auto" 等）
 * - setBareSky：用 {@code on}
 * - previewLamp：用 {@code id/mapId/x/y}
 */
@Data
public class WeatherSetDTO {
    private String value;
    private Boolean on;
    private Integer id;
    private Integer mapId;
    private Integer x;
    private Integer y;
}
