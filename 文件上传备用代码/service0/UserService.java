package com.dexter.oj.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.dexter.oj.project.common.request.DeleteRequest;
import com.dexter.oj.project.model.dto.user.UserEditRequest;
import com.dexter.oj.project.model.dto.user.UserLoginRequest;
import com.dexter.oj.project.model.dto.user.UserPageQueryRequest;
import com.dexter.oj.project.model.dto.user.UserRegisterRequest;
import com.dexter.oj.project.model.entity.User;
import com.dexter.oj.project.model.vo.LoginUserVO;
import com.dexter.oj.project.model.vo.UserVO;
import jakarta.servlet.http.HttpServletRequest;

/**
 * @author 15858
 * @description 针对表【user】的数据库操作Service
 * @createDate 2025-10-31 18:08:51
 */
public interface UserService extends IService<User> {

    /**
     * 用户注册
     *
     * @param userRegisterRequest 用户注册请求参数
     * @return 注册成功后的用户id
     */
    Long userRegister(UserRegisterRequest userRegisterRequest);

    /**
     * 用户登录
     *
     * @param userLoginRequest 用户登录请求参数
     * @param request          http请求
     * @return 登录成功后的用户信息
     */
    LoginUserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request);

    /**
     * 用户登出
     *
     * @param request http请求
     */
    void userLogout(HttpServletRequest request);

    /**
     * 获取当前登录用户
     *
     * @param request http请求
     * @return 当前登录用户信息
     */
    LoginUserVO getCurrentUser(HttpServletRequest request);

    // region crud操作

    /**
     * 【管理员】删除用户
     *
     * @param deleteRequest 删除请求
     */
    void deleteUser(DeleteRequest deleteRequest);

    /**
     * 【管理员】编辑用户信息
     *
     * @param userEditRequest 编辑用户信息请求参数
     * @return 编辑成功后的用户信息 UserVO
     */
    UserVO editUser(UserEditRequest userEditRequest);

    /**
     * 【普通用户】编辑用户信息
     *
     * @param userEditRequest 编辑用户信息请求参数
     * @return 编辑成功后的用户信息 LoginUserVO
     */
    LoginUserVO editUserForNormalUser(UserEditRequest userEditRequest);

    /**
     * 【管理员】分页查询所有用户信息
     *
     * @param userPageQueryRequest 用户分页查询请求参数
     * @return 分页展示用户信息
     */
    Page<UserVO> pageListUserVO(UserPageQueryRequest userPageQueryRequest);

    // endregion
}
