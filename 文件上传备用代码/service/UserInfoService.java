package com.atguigu.yupicture2.web.service;

import com.atguigu.yupicture2.model.entity.UserInfo;
import com.atguigu.yupicture2.web.vo.user.UserInfoQueryRequest;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @author 15858
 * @description 针对表【user_info(用户信息表)】的数据库操作Service
 * @createDate 2025-12-02 19:11:27
 */
public interface UserInfoService extends IService<UserInfo> {

    /**
     * 分页查询用户信息
     *
     * @param page    分页参数
     * @param queryVo 查询参数
     * @return
     */
    IPage<UserInfo> pageQueryUserInfo(IPage<UserInfo> page, UserInfoQueryRequest queryVo);

    /**
     * 保存或更新用户信息
     *
     * @param userInfo 用户信息
     */
    void saveOrUpdateUserInfo(UserInfo userInfo);
}
