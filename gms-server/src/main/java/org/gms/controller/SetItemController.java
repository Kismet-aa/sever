package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.SetItemDO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SetItemImportConfirmDTO;
import org.gms.model.dto.SetItemImportPreviewDTO;
import org.gms.model.dto.SetItemParseFullDTO;
import org.gms.model.dto.SubmitBody;
import org.gms.model.dto.WzTreeNodeDTO;
import org.gms.service.SetItemService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/setItem")
@AllArgsConstructor
public class SetItemController {

    private final SetItemService setItemService;

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "套装配置列表")
    @GetMapping("/" + ApiConstant.LATEST + "/list")
    public ResultBody<List<SetItemDO>> list() {
        return ResultBody.success(setItemService.list());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "套装配置明细")
    @GetMapping("/" + ApiConstant.LATEST + "/get/{id}")
    public ResultBody<SetItemDO> get(@PathVariable("id") Long id) {
        return ResultBody.success(setItemService.getById(id));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "保存套装配置（新增/编辑）")
    @PostMapping("/" + ApiConstant.LATEST + "/save")
    public ResultBody<List<String>> save(@RequestBody SubmitBody<SetItemDO> request) {
        setItemService.save(request.getData());
        return ResultBody.success(setItemService.reload());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "删除套装配置")
    @PostMapping("/" + ApiConstant.LATEST + "/delete")
    public ResultBody<List<String>> delete(@RequestBody SubmitBody<Long> request) {
        setItemService.delete(request.getData());
        return ResultBody.success(setItemService.reload());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "应用并热重载（重新加载 WZ 花名册 + DB 配置）")
    @PostMapping("/" + ApiConstant.LATEST + "/reload")
    public ResultBody<List<String>> reload() {
        return ResultBody.success(setItemService.reload());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "导入 XML 预览（不落库）")
    @PostMapping("/" + ApiConstant.LATEST + "/importPreview")
    public ResultBody<List<SetItemImportPreviewDTO>> importPreview(@RequestBody SubmitBody<String> request) {
        return ResultBody.success(setItemService.importPreview(request.getData()));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "导入 XML 确认落库（已存在且未覆盖则提示冲突）")
    @PostMapping("/" + ApiConstant.LATEST + "/importConfirm")
    public ResultBody<List<String>> importConfirm(@RequestBody SubmitBody<SetItemImportConfirmDTO> request) {
        SetItemImportConfirmDTO data = request.getData();
        return ResultBody.success(setItemService.importConfirm(data.getXml(), data.isOverwrite()));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "导出单个套装 XML")
    @GetMapping("/" + ApiConstant.LATEST + "/exportXml")
    public ResultBody<String> exportXml(@RequestParam("setId") Integer setId) {
        return ResultBody.success(setItemService.exportXml(setId));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "导出全部启用套装 XML")
    @GetMapping("/" + ApiConstant.LATEST + "/exportAllXml")
    public ResultBody<String> exportAllXml() {
        return ResultBody.success(setItemService.exportAllXml());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "一键写入服务端 WZ（合并到 wz/Etc.wz/SetItemInfo.img.xml）")
    @PostMapping("/" + ApiConstant.LATEST + "/writeWz")
    public ResultBody<List<String>> writeWz(@RequestBody SubmitBody<Integer> request) {
        return ResultBody.success(setItemService.writeWz(request.getData()));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "解析 XML 为完整结构（含每个档位全部字段），用于前端预览填充")
    @PostMapping("/" + ApiConstant.LATEST + "/parseXml")
    public ResultBody<List<SetItemParseFullDTO>> parseXml(@RequestBody SubmitBody<String> request) {
        return ResultBody.success(setItemService.parseXmlToStructure(request.getData()));
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "装备目录树（部位→具体装备，用于多级级联多选）")
    @GetMapping("/" + ApiConstant.LATEST + "/itemTree")
    public ResultBody<List<WzTreeNodeDTO>> itemTree() {
        return ResultBody.success(setItemService.buildItemTree());
    }

    @Tag(name = "/setItem/" + ApiConstant.LATEST)
    @Operation(summary = "技能目录树（职业→转数→具体技能，用于多级级联多选）")
    @GetMapping("/" + ApiConstant.LATEST + "/skillTree")
    public ResultBody<List<WzTreeNodeDTO>> skillTree() {
        return ResultBody.success(setItemService.buildSkillTree());
    }
}
