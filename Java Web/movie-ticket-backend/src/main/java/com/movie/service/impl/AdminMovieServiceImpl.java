package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.MovieCategorySaveDTO;
import com.movie.dto.MovieSaveDTO;
import com.movie.entity.Movie;
import com.movie.entity.MovieCategory;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MovieCategoryMapper;
import com.movie.mapper.MovieMapper;
import com.movie.query.MovieQuery;
import com.movie.service.AdminMovieService;
import com.movie.vo.AdminMovieVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理端电影与分类服务实现
 * 删除保护：存在未删除的排片/收藏/想看/评价时拒绝逻辑删除电影；
 * 分类被电影引用时拒绝删除分类。
 */
@Service
@RequiredArgsConstructor
public class AdminMovieServiceImpl implements AdminMovieService {

    private static final long MAX_POSTER_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final MovieMapper movieMapper;
    private final MovieCategoryMapper movieCategoryMapper;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @Override
    public PageResult<AdminMovieVO> pageMovies(MovieQuery query) {
        if (query.getReleaseStartDate() != null && query.getReleaseEndDate() != null
                && query.getReleaseStartDate().isAfter(query.getReleaseEndDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上映开始日期不能晚于结束日期");
        }
        // 排序字段白名单，避免 SQL 注入
        String sortBy = query.getSortBy();
        if (sortBy != null && !Set.of("name", "score", "releaseDate", "createTime").contains(sortBy)) {
            sortBy = "hot";
        }
        IPage<AdminMovieVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<AdminMovieVO> rows = movieMapper.pageAdminMovies(
                page, query.getName(), query.getCategoryId(), query.getStatus(), query.getMinScore(),
                query.getReleaseStartDate(), query.getReleaseEndDate(), sortBy, query.isAscending());
        rows.forEach(this::fillDeletable);
        return PageResult.of(rows, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<MovieCategory> listCategories() {
        List<MovieCategory> categories = movieCategoryMapper.selectList(
                Wrappers.<MovieCategory>lambdaQuery()
                        .orderByAsc(MovieCategory::getSort)
                        .orderByAsc(MovieCategory::getId));
        categories.forEach(c -> c.setMovieCount(nvl(movieMapper.countMoviesByCategory(c.getId()))));
        return categories;
    }

    @Override
    public Map<String, Object> getOptions() {
        List<Movie> movies = movieMapper.selectList(Wrappers.<Movie>lambdaQuery()
                .eq(Movie::getStatus, 1)
                .orderByDesc(Movie::getHot)
                .orderByDesc(Movie::getScore)
                .orderByAsc(Movie::getId));
        return Map.of("movies", movies, "categories", listCategories());
    }

    @Override
    public AdminMovieVO getDetail(Long id) {
        return getDetailOrThrow(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminMovieVO createMovie(MovieSaveDTO dto) {
        validateCategory(dto.getCategoryId(), true);
        Movie movie = new Movie();
        applySaveDTO(movie, dto);
        movie.setScore(dto.getScore() == null ? BigDecimal.ZERO : dto.getScore());
        movie.setHot(dto.getHot() == null ? 0 : dto.getHot());
        movieMapper.insert(movie);
        return getDetailOrThrow(movie.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminMovieVO updateMovie(Long id, MovieSaveDTO dto) {
        Movie existing = requireMovie(id);
        validateCategory(dto.getCategoryId(), !dto.getCategoryId().equals(existing.getCategoryId()));
        Movie update = new Movie();
        update.setId(id);
        applySaveDTO(update, dto);
        movieMapper.updateById(update);
        return getDetailOrThrow(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminMovieVO updateStatus(Long id, Integer status) {
        requireMovie(id);
        if (status == null || status < 0 || status > 2) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上映状态不合法（0-待上映，1-热映中，2-已下映）");
        }
        Movie update = new Movie();
        update.setId(id);
        update.setStatus(status);
        movieMapper.updateById(update);
        return getDetailOrThrow(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminMovieVO updateHot(Long id, Integer hot) {
        requireMovie(id);
        if (!Integer.valueOf(0).equals(hot) && !Integer.valueOf(1).equals(hot)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "热门标记不合法（0-否，1-是）");
        }
        Movie update = new Movie();
        update.setId(id);
        update.setHot(hot);
        movieMapper.updateById(update);
        return getDetailOrThrow(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMovie(Long id) {
        AdminMovieVO detail = getDetailOrThrow(id);
        fillDeletable(detail);
        if (Boolean.FALSE.equals(detail.getDeletable())) {
            throw new BusinessException(ResultCode.CONFLICT, detail.getDeleteLockReason());
        }
        movieMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MovieCategory createCategory(MovieCategorySaveDTO dto) {
        checkCategoryName(dto.getName(), null);
        MovieCategory category = new MovieCategory();
        applyCategory(category, dto);
        movieCategoryMapper.insert(category);
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MovieCategory updateCategory(Long id, MovieCategorySaveDTO dto) {
        MovieCategory existing = movieCategoryMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影分类不存在");
        }
        checkCategoryName(dto.getName(), id);
        MovieCategory update = new MovieCategory();
        update.setId(id);
        applyCategory(update, dto);
        movieCategoryMapper.updateById(update);
        return movieCategoryMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        MovieCategory existing = movieCategoryMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影分类不存在");
        }
        long count = nvl(movieMapper.countMoviesByCategory(id));
        if (count > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该分类下仍有 " + count + " 部电影，请先调整电影分类再删除");
        }
        movieCategoryMapper.physicalDeleteById(id);
    }

    @Override
    public String uploadPoster(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择要上传的海报图片");
        }
        if (file.getSize() > MAX_POSTER_BYTES) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "海报图片不能超过 5MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持 jpg、jpeg、png、webp 格式的图片");
        }
        String filename = "poster_" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path dest = dir.resolve(filename).normalize();
            if (!dest.startsWith(dir)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "上传路径不合法");
            }
            file.transferTo(dest.toFile());
        } catch (IOException e) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "海报上传失败，请稍后重试");
        }
        return "/upload/" + filename;
    }

    private Movie requireMovie(Long id) {
        Movie movie = movieMapper.selectById(id);
        if (movie == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
        return movie;
    }

    private AdminMovieVO getDetailOrThrow(Long id) {
        AdminMovieVO vo = movieMapper.selectAdminMovieById(id);
        if (vo == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
        fillDeletable(vo);
        return vo;
    }

    private void validateCategory(Long categoryId, boolean requireEnabled) {
        MovieCategory category = movieCategoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影分类不存在");
        }
        if (requireEnabled && !Integer.valueOf(1).equals(category.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "所选电影分类已禁用");
        }
    }

    private void checkCategoryName(String name, Long excludeId) {
        Long count = movieCategoryMapper.selectCount(
                Wrappers.<MovieCategory>lambdaQuery()
                        .eq(MovieCategory::getName, name)
                        .ne(excludeId != null, MovieCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "分类名称已存在");
        }
    }

    private void applySaveDTO(Movie movie, MovieSaveDTO dto) {
        movie.setName(dto.getName());
        movie.setOriginalName(dto.getOriginalName());
        movie.setCategoryId(dto.getCategoryId());
        movie.setDirector(dto.getDirector());
        movie.setActors(dto.getActors());
        movie.setDuration(dto.getDuration());
        movie.setLanguage(StringUtils.hasText(dto.getLanguage()) ? dto.getLanguage() : "普通话");
        movie.setRegion(dto.getRegion());
        movie.setReleaseDate(dto.getReleaseDate());
        movie.setPosterUrl(dto.getPosterUrl());
        movie.setDescription(dto.getDescription());
        movie.setScore(dto.getScore());
        movie.setStatus(dto.getStatus());
        if (dto.getHot() != null) movie.setHot(dto.getHot());
    }

    private void applyCategory(MovieCategory category, MovieCategorySaveDTO dto) {
        category.setName(dto.getName());
        category.setSort(dto.getSort() == null ? 0 : dto.getSort());
        category.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
    }

    private void fillDeletable(AdminMovieVO vo) {
        long schedules = nvl(vo.getScheduleCount());
        long favorites = nvl(vo.getFavoriteCount());
        long wishes = nvl(vo.getWishCount());
        long reviews = nvl(vo.getReviewCount());
        boolean deletable = schedules == 0 && favorites == 0 && wishes == 0 && reviews == 0;
        vo.setDeletable(deletable);
        if (deletable) {
            vo.setDeleteLockReason(null);
            return;
        }
        StringBuilder reason = new StringBuilder("该电影仍有");
        if (schedules > 0) reason.append(" ").append(schedules).append(" 个排片场次");
        if (favorites > 0) reason.append(reason.length() > 5 ? "、" : " ").append(favorites).append(" 条收藏");
        if (wishes > 0) reason.append(reason.length() > 5 ? "、" : " ").append(wishes).append(" 条想看");
        if (reviews > 0) reason.append(reason.length() > 5 ? "、" : " ").append(reviews).append(" 条评价");
        reason.append("，禁止删除");
        vo.setDeleteLockReason(reason.toString());
    }

    private long nvl(Long value) {
        return value == null ? 0 : value;
    }
}
