package com.movie.controller;

import com.movie.common.Result;
import com.movie.entity.Cinema;
import com.movie.service.ShowtimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 影院公开查询接口
 */
@Tag(name = "影院浏览")
@RestController
@RequestMapping("/api/cinemas")
@RequiredArgsConstructor
public class CinemaController {

    private final ShowtimeService showtimeService;

    @Operation(summary = "查询营业中的影院列表")
    @GetMapping
    public Result<List<Cinema>> listCinemas() {
        return Result.success(showtimeService.listCinemas());
    }
}
