package com.movie.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.entity.Movie;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MovieMapper;
import com.movie.query.MovieQuery;
import com.movie.service.MovieService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 电影浏览服务实现
 */
@Service
@RequiredArgsConstructor
public class MovieServiceImpl implements MovieService {

    private final MovieMapper movieMapper;

    @Override
    public PageResult<Movie> pageMovies(MovieQuery query) {
        LambdaQueryWrapper<Movie> wrapper = Wrappers.<Movie>lambdaQuery()
                .like(StringUtils.hasText(query.getName()), Movie::getName, query.getName())
                .eq(query.getCategoryId() != null, Movie::getCategoryId, query.getCategoryId())
                .eq(query.getStatus() != null, Movie::getStatus, query.getStatus())
                .ge(query.getMinScore() != null, Movie::getScore, query.getMinScore())
                .ge(query.getReleaseStartDate() != null, Movie::getReleaseDate, query.getReleaseStartDate())
                .le(query.getReleaseEndDate() != null, Movie::getReleaseDate, query.getReleaseEndDate());

        // 排序字段白名单，避免任意列名注入
        boolean asc = query.isAscending();
        String sortBy = query.getSortBy();
        if ("releaseDate".equals(sortBy)) {
            wrapper.orderBy(true, asc, Movie::getReleaseDate);
        } else if ("hot".equals(sortBy)) {
            wrapper.orderBy(true, asc, Movie::getHot).orderByDesc(Movie::getScore);
        } else if ("createTime".equals(sortBy)) {
            wrapper.orderBy(true, asc, Movie::getCreateTime);
        } else {
            wrapper.orderByDesc(Movie::getScore).orderByDesc(Movie::getHot);
        }

        IPage<Movie> page = movieMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public Movie getDetail(Long id) {
        Movie movie = movieMapper.selectById(id);
        if (movie == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
        return movie;
    }
}
