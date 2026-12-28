package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.entity.Movie;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.UserFavoriteMapper;
import com.movie.mapper.UserWishMapper;
import com.movie.query.PageQuery;
import com.movie.service.FavoriteService;
import com.movie.vo.FavoriteVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 收藏 / 想看服务实现
 * 写入全部走自定义 SQL（ON DUPLICATE KEY UPDATE / 条件 UPDATE），保证重复调用幂等
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private final UserFavoriteMapper userFavoriteMapper;
    private final UserWishMapper userWishMapper;
    private final MovieMapper movieMapper;

    @Override
    public PageResult<FavoriteVO> pageFavorites(Long userId, PageQuery query) {
        IPage<FavoriteVO> page = userFavoriteMapper.selectFavoritePage(
                new Page<>(query.getPageNum(), query.getPageSize()), userId);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public PageResult<FavoriteVO> pageWishes(Long userId, PageQuery query) {
        IPage<FavoriteVO> page = userWishMapper.selectWishPage(
                new Page<>(query.getPageNum(), query.getPageSize()), userId);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public Map<String, Boolean> getStatus(Long userId, Long movieId) {
        Map<String, Boolean> status = new LinkedHashMap<>();
        status.put("favorited", userFavoriteMapper.countActive(userId, movieId) > 0);
        status.put("wished", userWishMapper.countActive(userId, movieId) > 0);
        return status;
    }

    @Override
    public void addFavorite(Long userId, Long movieId) {
        requireMovie(movieId);
        userFavoriteMapper.upsertFavorite(userId, movieId);
        log.debug("收藏电影: userId={}, movieId={}", userId, movieId);
    }

    @Override
    public void removeFavorite(Long userId, Long movieId) {
        userFavoriteMapper.cancelFavorite(userId, movieId);
        log.debug("取消收藏: userId={}, movieId={}", userId, movieId);
    }

    @Override
    public void addWish(Long userId, Long movieId) {
        requireMovie(movieId);
        userWishMapper.upsertWish(userId, movieId);
        log.debug("标记想看: userId={}, movieId={}", userId, movieId);
    }

    @Override
    public void removeWish(Long userId, Long movieId) {
        userWishMapper.cancelWish(userId, movieId);
        log.debug("取消想看: userId={}, movieId={}", userId, movieId);
    }

    private void requireMovie(Long movieId) {
        Movie movie = movieMapper.selectById(movieId);
        if (movie == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "电影不存在");
        }
    }
}
