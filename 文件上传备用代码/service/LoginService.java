package com.atguigu.yupicture2.web.service;

import com.atguigu.yupicture2.web.vo.login.CaptchaVo;
import com.atguigu.yupicture2.web.vo.login.LoginRequestByAccount;
import com.atguigu.yupicture2.web.vo.login.LoginUserVo;

public interface LoginService {

    /**
     * 获取图形验证码
     *
     * @return 图形验证码的图片信息和key
     */
    CaptchaVo getCaptcha();

    /**
     * 登录
     *
     * @param loginRequestByAccount 登录信息
     * @return 登录成功后的token
     */
    String login(LoginRequestByAccount loginRequestByAccount);

    /**
     * 根据`userId`获取登录用户信息
     *
     * @param userId
     * @return
     */
    LoginUserVo getLoginUserInfoById(Long userId);
}