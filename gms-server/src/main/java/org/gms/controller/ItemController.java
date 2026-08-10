package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.ItemInfoReq;
import org.gms.model.dto.ItemSearchReq;
import org.gms.model.dto.ItemSearchVO;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.ItemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/item")
public class ItemController {

    @Autowired
    private ItemService itemService;

    @Tag(name = "/item/" + ApiConstant.LATEST)
    @Operation(summary = "按关键词检索物品（ID片段或名称片段），返回 ID/部位/分类/名称")
    @PostMapping("/" + ApiConstant.LATEST + "/search")
    public ResultBody<List<ItemSearchVO>> search(@RequestBody SubmitBody<ItemSearchReq> request) {
        ItemSearchReq req = request.getData();
        List<ItemSearchVO> list = itemService.search(req.getKeyword(), req.getLimit());
        return ResultBody.success(request, list);
    }

    @Tag(name = "/item/" + ApiConstant.LATEST)
    @Operation(summary = "查询单个物品信息（名称/分类/部位）")
    @PostMapping("/" + ApiConstant.LATEST + "/info")
    public ResultBody<ItemSearchVO> info(@RequestBody SubmitBody<ItemInfoReq> request) {
        ItemSearchVO vo = itemService.getItemInfo(request.getData().getId());
        return ResultBody.success(request, vo);
    }
}
