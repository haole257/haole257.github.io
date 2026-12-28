package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.entity.Movie;
import com.movie.query.MovieQuery;
import com.movie.service.MovieService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 电影浏览接口（公开访问）
 */
@Tag(name = "电影浏览")
@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

    private final MovieService movieService;

    @Operation(summary = "分页查询电影", description = "支持按名称模糊搜索、分类、上映状态、评分、上映日期筛选与排序")
    @GetMapping
    public Result<PageResult<Movie>> pageMovies(@Valid MovieQuery query) {
        return Result.success(movieService.pageMovies(query));
    }

    @Operation(summary = "查看电影详情")
    @GetMapping("/{id}")
    public Result<Movie> getDetail(@PathVariable Long id) {
        return Result.success(movieService.getDetail(id));
    }
}
