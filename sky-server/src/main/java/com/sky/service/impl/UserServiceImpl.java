package com.sky.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.dto.UserLoginDTO;
import com.sky.entity.User;
import com.sky.exception.LoginFailedException;
import com.sky.mapper.UserMapper;
import com.sky.properties.WeChatProperties;
import com.sky.service.UserService;
import com.sky.utils.HttpClientUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class UserServiceImpl implements UserService {

    //微信服务接口地址
    public static final String WX_LOGIN = "https://api.weixin.qq.com/sns/jscode2session";

    @Autowired
    private WeChatProperties weChatProperties;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 微信登录
     * @param userLoginDTO
     * @return
     */
    public User wxLogin(UserLoginDTO userLoginDTO) {
        String openid = getOpenid(userLoginDTO.getCode());

        //判断openid是否为空，如果为空表示登录失败，抛出业务异常
        if(openid == null){
            throw new LoginFailedException(MessageConstant.LOGIN_FAILED);
        }

        //判断当前用户是否为新用户
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getOpenid, openid));

        //如果是新用户，自动完成注册
        if(user == null){
            user = User.builder()
                    .openid(openid)
                    .createTime(LocalDateTime.now())
                    .build();
            userMapper.insert(user);//后绪步骤实现
        }

        //返回这个用户对象
        return user;
    }

    /**
     * 把登录成功的用户会话写入 Redis
     * <p>
     * 会话用 Hash 保存：字段少、可以单独读写，比把整个对象序列化成一个字符串更直观；
     * 同时给整个 Key 设置过期时间，用户长时间不操作则会话自动失效
     *
     * @param token 登录令牌，同时作为会话 Key 的一部分
     * @param user  登录成功的用户
     */
    @Override
    public void saveSession(String token, User user) {
        String key = RedisConstant.LOGIN_TOKEN_PREFIX + token;

        Map<String, Object> session = new HashMap<>();
        session.put(RedisConstant.LOGIN_FIELD_ID, user.getId());
        session.put(RedisConstant.LOGIN_FIELD_OPENID, user.getOpenid());
        //新注册的用户昵称和头像为空，统一存空串，避免取出来是 null 还要额外判空
        session.put(RedisConstant.LOGIN_FIELD_NAME, user.getName() == null ? "" : user.getName());
        session.put(RedisConstant.LOGIN_FIELD_AVATAR, user.getAvatar() == null ? "" : user.getAvatar());

        redisTemplate.opsForHash().putAll(key, session);
        redisTemplate.expire(key, RedisConstant.LOGIN_TOKEN_TTL);
        log.info("用户{}的登录会话已写入Redis，Key：{}", user.getId(), key);
    }

    /**
     * 调用微信接口服务，获取微信用户的openid
     * @param code
     * @return
     */
    private String getOpenid(String code){
        //调用微信接口服务，获得当前微信用户的openid
        Map<String, String> map = new HashMap<>();
        map.put("appid",weChatProperties.getAppid());
        map.put("secret",weChatProperties.getSecret());
        map.put("js_code",code);
        map.put("grant_type","authorization_code");
        String json = HttpClientUtil.doGet(WX_LOGIN, map);

        JSONObject jsonObject = JSON.parseObject(json);
        String openid = jsonObject.getString("openid");
        return openid;
    }
}