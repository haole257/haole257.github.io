package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.MovieCategorySaveDTO;
import com.movie.dto.MovieSaveDTO;
import com.movie.entity.MovieCategory;
import com.movie.query.MovieQuery;
import com.movie.service.AdminMovieService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.AdminMovieVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 管理员电影与分类管理接口
 */
@Tag(name = "管理员-电影管理")
@RestController
@RequestMapping("/api/admin/movies")
@RequiredArgsConstructor
public class AdminMovieController {

    private final AdminMovieService adminMovieService;

    @Operation(summary = "分页查询电影（含分类名与关联统计）")
    @GetMapping
    public Result<PageResult<AdminMovieVO>> pageMovies(@Valid MovieQuery query) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.pageMovies(query));
    }

    @Operation(summary = "获取电影与分类下拉选项")
    @GetMapping("/options")
    public Result<Map<String, Object>> getOptions() {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.getOptions());
    }

    @Operation(summary = "查询电影分类列表（含电影数量）")
    @GetMapping("/categories")
    public Result<List<MovieCategory>> listCategories() {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.listCategories());
    }

    @Operation(summary = "新增电影分类")
    @PostMapping("/categories")
    public Result<MovieCategory> createCategory(@Valid @RequestBody MovieCategorySaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.createCategory(dto));
    }

    @Operation(summary = "编辑电影分类")
    @PutMapping("/categories/{id}")
    public Result<MovieCategory> updateCategory(@PathVariable Long id,
                                                @Valid @RequestBody MovieCategorySaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.updateCategory(id, dto));
    }

    @Operation(summary = "删除未被电影引用的分类")
    @DeleteMapping("/categories/{id}")
    public Result<Object> deleteCategory(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        adminMovieService.deleteCategory(id);
        return Result.success();
    }

    @Operation(summary = "上传电影海报图片")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, String>> uploadPoster(@RequestParam("file") MultipartFile file) {
        SecurityUtils.requireAdmin();
        return Result.success(Map.of("url", adminMovieService.uploadPoster(file)));
    }

    @Operation(summary = "查询电影详情与删除影响评估")
    @GetMapping("/{id}")
    public Result<AdminMovieVO> getDetail(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.getDetail(id));
    }

    @Operation(summary = "新增电影")
    @PostMapping
    public Result<AdminMovieVO> createMovie(@Valid @RequestBody MovieSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.createMovie(dto));
    }

    @Operation(summary = "编辑电影")
    @PutMapping("/{id}")
    public Result<AdminMovieVO> updateMovie(@PathVariable Long id, @Valid @RequestBody MovieSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.updateMovie(id, dto));
    }

    @Operation(summary = "切换上映状态（0-待上映，1-热映中，2-已下映）")
    @PatchMapping("/{id}/status")
    public Result<AdminMovieVO> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.updateStatus(id, status));
    }

    @Operation(summary = "切换热门标记（0-否，1-是）")
    @PatchMapping("/{id}/hot")
    public Result<AdminMovieVO> updateHot(@PathVariable Long id, @RequestParam Integer hot) {
        SecurityUtils.requireAdmin();
        return Result.success(adminMovieService.updateHot(id, hot));
    }

    @Operation(summary = "删除无关联数据的电影")
    @DeleteMapping("/{id}")
    public Result<Object> deleteMovie(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        adminMovieService.deleteMovie(id);
        return Result.success();
    }
}
