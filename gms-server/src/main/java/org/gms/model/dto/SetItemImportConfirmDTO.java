package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 导入确认请求：xml 文本 + 是否覆盖已存在的套装。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SetItemImportConfirmDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * SetItemInfo.img.xml 文本
     */
    private String xml;

    /**
     * 遇到已存在的 setId 时是否覆盖
     */
    private boolean overwrite;
}
