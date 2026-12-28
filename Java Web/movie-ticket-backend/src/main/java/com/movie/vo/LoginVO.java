package com.movie.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 登录成功返回结果
 */
@Data
public class LoginVO implements Serializable {

    private String token;
    private String tokenType = "Bearer";
    private long expiresIn;
    private UserVO user;
}
