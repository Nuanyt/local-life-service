package com.sky.service;

import com.sky.dto.UserLoginDTO;
import com.sky.entity.User;

public interface UserService {

    /**
     * 微信登录
     * @param userLoginDTO
     * @return
     */
    User wxLogin(UserLoginDTO userLoginDTO);

    /**
     * 把登录成功的用户会话写入 Redis，供拦截器读取与续期
     * @param token 登录令牌，同时作为会话 Key 的一部分
     * @param user  登录成功的用户
     */
    void saveSession(String token, User user);
}