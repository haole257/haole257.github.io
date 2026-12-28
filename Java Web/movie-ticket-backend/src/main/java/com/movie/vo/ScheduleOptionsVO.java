package com.movie.vo;

import com.movie.entity.Cinema;
import com.movie.entity.Hall;
import com.movie.entity.Movie;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 排片编辑弹窗所需的下拉选项：启用中的电影、影院、影厅
 */
@Data
public class ScheduleOptionsVO implements Serializable {

    private List<Movie> movies;
    private List<Cinema> cinemas;
    private List<Hall> halls;
}
