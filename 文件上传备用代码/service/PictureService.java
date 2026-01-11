package com.atguigu.yupicture2.web.service;

import com.atguigu.yupicture2.login.LoginUser;
import com.atguigu.yupicture2.model.entity.Picture;
import com.atguigu.yupicture2.web.vo.picture.*;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;

public interface PictureService extends IService<Picture> {

    // 上传图片 需要校验权限
    PictureVo uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, LoginUser loginUser) throws Exception;

    IPage<Picture> pageQueryPictureInfo(PictureQueryRequest pictureQueryRequest);

    IPage<PictureVo> pageQueryPictureVo(PictureQueryRequest pictureQueryRequest);

    PictureVo getVoById(Long id);

    // 管理员更新图片 需要校验权限
    void updatePictureByAdmin(PictureUpdateRequest pictureUpdateRequest, LoginUser loginUser);

    // 普通用户编辑图片 需要校验权限
    void editPictureByUser(PictureEditRequest pictureEditRequest, LoginUser loginUser);

    // 删除图片 需要校验权限
    void deletePicture(Long pictureId, LoginUser loginUser);

    /**
     * 图片审核
     *
     * @param pictureReviewRequest 图片审核信息
     * @param reviewUserId         审核人 id
     * @return
     */
    boolean reviewPicture(PictureReviewRequest pictureReviewRequest, Long reviewUserId);

    /**
     * 批量抓取并上传图片
     *
     * @param pictureUploadByBatchRequest 抓取图片信息
     * @param loginUser                   当前登录用户
     * @return [成功]上传的图片数量
     */
    Integer uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, LoginUser loginUser);
}