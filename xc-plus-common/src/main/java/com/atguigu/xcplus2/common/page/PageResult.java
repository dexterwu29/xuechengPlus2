package com.atguigu.xcplus2.common.page;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

import java.io.Serializable;
import java.util.List;

@ApiModel(description = "分页查询结果")
@Data
@ToString
public class PageResult<T> implements Serializable {

    @ApiModelProperty("数据列表")
    private List<T> items;

    @ApiModelProperty("总记录数")
    private long counts;

    @ApiModelProperty("当前页码")
    private long page;

    @ApiModelProperty("每页记录数")
    private long pageSize;

    public PageResult(List<T> items, long counts, long page, long pageSize) {
        this.items = items;
        this.counts = counts;
        this.page = page;
        this.pageSize = pageSize;
    }


}