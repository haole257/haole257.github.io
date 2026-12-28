package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.MemberLevelSaveDTO;
import com.movie.dto.PointAdjustDTO;
import com.movie.entity.PointRecord;
import com.movie.service.AdminMemberService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.MemberLevelVO;
import com.movie.vo.MemberOverviewVO;
import com.movie.vo.MemberUserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理员会员与积分管理接口（B1）
 */
@Tag(name = "管理员-会员与积分")
@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    @Operation(summary = "会员与积分总览统计")
    @GetMapping("/overview")
    public Result<MemberOverviewVO> getOverview() {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.getOverview());
    }

    @Operation(summary = "会员等级规则列表")
    @GetMapping("/levels")
    public Result<List<MemberLevelVO>> listLevels() {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.listLevels());
    }

    @Operation(summary = "新增会员等级")
    @PostMapping("/levels")
    public Result<MemberLevelVO> createLevel(@Valid @RequestBody MemberLevelSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.createLevel(dto));
    }

    @Operation(summary = "编辑会员等级规则")
    @PutMapping("/levels/{id}")
    public Result<MemberLevelVO> updateLevel(@PathVariable Long id, @Valid @RequestBody MemberLevelSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.updateLevel(id, dto));
    }

    @Operation(summary = "切换会员等级启用状态")
    @PatchMapping("/levels/{id}/status")
    public Result<MemberLevelVO> updateLevelStatus(@PathVariable Long id, @RequestParam Integer status) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.updateLevelStatus(id, status));
    }

    @Operation(summary = "分页查询会员用户（等级、积分与消费汇总）")
    @GetMapping("/users")
    public Result<PageResult<MemberUserVO>> pageMemberUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long levelId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.pageMemberUsers(keyword, levelId, pageNum, pageSize));
    }

    @Operation(summary = "会员详情（账户与最近积分流水）")
    @GetMapping("/users/{userId}")
    public Result<Map<String, Object>> getMemberDetail(@PathVariable Long userId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.getMemberDetail(userId));
    }

    @Operation(summary = "设置用户会员等级")
    @PatchMapping("/users/{userId}/level")
    public Result<MemberUserVO> updateUserLevel(@PathVariable Long userId, @RequestParam Long levelId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.updateUserLevel(userId, levelId));
    }

    @Operation(summary = "手工调整用户积分（乐观锁 CAS + 流水）")
    @PostMapping("/points/adjust")
    public Result<Map<String, Object>> adjustPoints(@Valid @RequestBody PointAdjustDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.adjustPoints(dto));
    }

    @Operation(summary = "分页查询积分变动流水")
    @GetMapping("/point-records")
    public Result<PageResult<PointRecord>> pagePointRecords(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer changeType,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMemberService.pagePointRecords(userId, changeType, pageNum, pageSize));
    }
}
