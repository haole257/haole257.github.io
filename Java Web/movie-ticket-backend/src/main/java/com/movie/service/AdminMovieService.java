package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.MovieCategorySaveDTO;
import com.movie.dto.MovieSaveDTO;
import com.movie.entity.Movie;
import com.movie.entity.MovieCategory;
import com.movie.query.MovieQuery;
import com.movie.vo.AdminMovieVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 管理端电影与分类服务
 */
public interface AdminMovieService {

    PageResult<AdminMovieVO> pageMovies(MovieQuery query);

    List<MovieCategory> listCategories();

    Map<String, Object> getOptions();

    AdminMovieVO getDetail(Long id);

    AdminMovieVO createMovie(MovieSaveDTO dto);

    AdminMovieVO updateMovie(Long id, MovieSaveDTO dto);

    AdminMovieVO updateStatus(Long id, Integer status);

    AdminMovieVO updateHot(Long id, Integer hot);

    void deleteMovie(Long id);

    MovieCategory createCategory(MovieCategorySaveDTO dto);

    MovieCategory updateCategory(Long id, MovieCategorySaveDTO dto);

    void deleteCategory(Long id);

    String uploadPoster(MultipartFile file);
}
