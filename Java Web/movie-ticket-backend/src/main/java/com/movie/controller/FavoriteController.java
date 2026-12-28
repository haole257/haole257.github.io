package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.query.PageQuery;
import com.movie.service.FavoriteService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.FavoriteVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 收藏 / 想看接口（仅操作当前登录用户自己的数据）
 */
@Tag(name = "收藏与想看")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @Operation(summary = "分页查询我的收藏")
    @GetMapping("/favorites")
    public Result<PageResult<FavoriteVO>> pageFavorites(@Valid PageQuery query) {
        return Result.success(favoriteService.pageFavorites(SecurityUtils.getUserId(), query));
    }

    @Operation(summary = "查询某部电影的收藏与想看状态")
    @GetMapping("/favorites/{movieId}/status")
    public Result<Map<String, Boolean>> getStatus(@PathVariable Long movieId) {
        return Result.success(favoriteService.getStatus(SecurityUtils.getUserId(), movieId));
    }

    @Operation(summary = "收藏电影（幂等，重复调用恒成功）")
    @PostMapping("/favorites/{movieId}")
    public Result<Object> addFavorite(@PathVariable Long movieId) {
        favoriteService.addFavorite(SecurityUtils.getUserId(), movieId);
        return Result.success();
    }

    @Operation(summary = "取消收藏（幂等）")
    @DeleteMapping("/favorites/{movieId}")
    public Result<Object> removeFavorite(@PathVariable Long movieId) {
        favoriteService.removeFavorite(SecurityUtils.getUserId(), movieId);
        return Result.success();
    }

    @Operation(summary = "分页查询我的想看")
    @GetMapping("/wishes")
    public Result<PageResult<FavoriteVO>> pageWishes(@Valid PageQuery query) {
        return Result.success(favoriteService.pageWishes(SecurityUtils.getUserId(), query));
    }

    @Operation(summary = "标记想看（幂等）")
    @PostMapping("/wishes/{movieId}")
    public Result<Object> addWish(@PathVariable Long movieId) {
        favoriteService.addWish(SecurityUtils.getUserId(), movieId);
        return Result.success();
    }

    @Operation(summary = "取消想看（幂等）")
    @DeleteMapping("/wishes/{movieId}")
    public Result<Object> removeWish(@PathVariable Long movieId) {
        favoriteService.removeWish(SecurityUtils.getUserId(), movieId);
        return Result.success();
    }
}
