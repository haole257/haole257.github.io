package com.movie.service;

import com.movie.common.PageResult;
import com.movie.entity.Movie;
import com.movie.query.MovieQuery;

/**
 * 电影浏览服务
 */
public interface MovieService {

    PageResult<Movie> pageMovies(MovieQuery query);

    Movie getDetail(Long id);
}
