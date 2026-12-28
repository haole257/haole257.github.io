package com.movie.controller;

import com.movie.common.Result;
import com.movie.service.MemberService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.MyMemberVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端会员与积分接口（B1）
 */
@Tag(name = "用户端-会员与积分")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "查询当前用户会员等级、积分与最近流水")
    @GetMapping("/me")
    public Result<MyMemberVO> getMyMember() {
        return Result.success(memberService.getMyMember(SecurityUtils.getUserId()));
    }
}
