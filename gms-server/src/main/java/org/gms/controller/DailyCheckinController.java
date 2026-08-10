package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.gms.constants.api.ApiConstant;
import org.gms.dao.entity.DailyCheckinLogDO;
import org.gms.dao.entity.DailyCheckinRewardDO;
import org.gms.dao.entity.DailyCheckinRewardGrantDO;
import org.gms.model.dto.DailyCheckinCopyDTO;
import org.gms.model.dto.DailyCheckinQueryDTO;
import org.gms.model.dto.DailyCheckinStatus;
import org.gms.model.dto.ResultBody;
import org.gms.model.dto.SubmitBody;
import org.gms.service.DailyCheckinService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mybatisflex.core.paginate.Page;

import java.util.List;

@RestController
@RequestMapping("/dailyCheckin")
public class DailyCheckinController {

    @Autowired
    private DailyCheckinService dailyCheckinService;

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "获取签到奖励列表（按天）")
    @PostMapping("/" + ApiConstant.LATEST + "/getRewards")
    public ResultBody<List<DailyCheckinRewardDO>> getRewards(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        return ResultBody.success(request, dailyCheckinService.getRewards());
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "创建或更新某天签到奖励")
    @PostMapping("/" + ApiConstant.LATEST + "/updateReward")
    public ResultBody<DailyCheckinRewardDO> updateReward(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        DailyCheckinRewardDO saved = dailyCheckinService.updateReward(request.getData());
        return ResultBody.success(saved);
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "删除某天签到奖励")
    @PostMapping("/" + ApiConstant.LATEST + "/deleteReward")
    public ResultBody<Object> deleteReward(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        dailyCheckinService.deleteReward(request.getData().getId());
        return ResultBody.success();
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "整条重置某天奖励（主奖励归零+清空道具明细，保留记录）")
    @PostMapping("/" + ApiConstant.LATEST + "/resetReward")
    public ResultBody<Object> resetReward(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        dailyCheckinService.resetReward(request.getData().getId());
        return ResultBody.success();
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "获取某天奖励明细")
    @PostMapping("/" + ApiConstant.LATEST + "/getGrants")
    public ResultBody<List<DailyCheckinRewardGrantDO>> getGrants(@RequestBody SubmitBody<DailyCheckinRewardDO> request) {
        return ResultBody.success(request, dailyCheckinService.getGrants(request.getData().getId()));
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "创建或更新奖励明细")
    @PostMapping("/" + ApiConstant.LATEST + "/updateGrant")
    public ResultBody<Object> updateGrant(@RequestBody SubmitBody<DailyCheckinRewardGrantDO> request) {
        dailyCheckinService.updateGrant(request.getData());
        return ResultBody.success();
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "删除奖励明细")
    @PostMapping("/" + ApiConstant.LATEST + "/deleteGrant")
    public ResultBody<Object> deleteGrant(@RequestBody SubmitBody<DailyCheckinRewardGrantDO> request) {
        dailyCheckinService.deleteGrant(request.getData().getId());
        return ResultBody.success();
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "分页查询领取日志")
    @PostMapping("/" + ApiConstant.LATEST + "/getLogs")
    public ResultBody<Page<DailyCheckinLogDO>> getLogs(@RequestBody SubmitBody<DailyCheckinQueryDTO> request) {
        return ResultBody.success(request, dailyCheckinService.getLogs(request.getData()));
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "领取总数统计")
    @PostMapping("/" + ApiConstant.LATEST + "/countLogs")
    public ResultBody<Long> countLogs(@RequestBody SubmitBody<DailyCheckinQueryDTO> request) {
        return ResultBody.success(request, dailyCheckinService.countLogs(request.getData()));
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "整期配置复制（往期配置一键复用）")
    @PostMapping("/" + ApiConstant.LATEST + "/copyCycle")
    public ResultBody<Object> copyCycle(@RequestBody SubmitBody<DailyCheckinCopyDTO> request) {
        dailyCheckinService.copyCycle(request.getData());
        return ResultBody.success();
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "上架：仅当 28 天全部配置完成后才可上架")
    @PostMapping("/" + ApiConstant.LATEST + "/publish")
    public ResultBody<Object> publish(@RequestBody SubmitBody<Object> request) {
        dailyCheckinService.publish();
        return ResultBody.success(request);
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "下架：停止向客户端发包（保留配置）")
    @PostMapping("/" + ApiConstant.LATEST + "/unpublish")
    public ResultBody<Object> unpublish(@RequestBody SubmitBody<Object> request) {
        dailyCheckinService.unpublish();
        return ResultBody.success(request);
    }

    @Tag(name = "/dailyCheckin/" + ApiConstant.LATEST)
    @Operation(summary = "查询上架状态与已配置天数")
    @PostMapping("/" + ApiConstant.LATEST + "/getStatus")
    public ResultBody<DailyCheckinStatus> getStatus(@RequestBody SubmitBody<Object> request) {
        return ResultBody.success(request, dailyCheckinService.status());
    }
}
