package com.atguigu.xcplus2.content.api;

import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.content.service.CourseBaseService;
import com.atguigu.xcplus2.model.dto.content.CourseBaseInfoDto;
import com.atguigu.xcplus2.model.dto.content.SaveCourseDto;
import com.atguigu.xcplus2.model.entity.content.CourseBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class CourseBaseInfoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseBaseService courseBaseService;

    @Test
    public void testQueryCourseBaseList() throws Exception {
        PageResult<CourseBase> pageResult = new PageResult<>(Collections.singletonList(new CourseBase()), 10, 1, 10);

        when(courseBaseService.queryCourseBaseList(any(), any())).thenReturn(pageResult);

        mockMvc.perform(post("/course/list")
                        .param("pageNo", "1")
                        .param("pageSize", "10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    public void testCreateCourseBase() throws Exception {
        CourseBaseInfoDto courseBaseInfoDto = new CourseBaseInfoDto();
        courseBaseInfoDto.setId(1L);
        courseBaseInfoDto.setName("New Course");

        when(courseBaseService.createCourseBase(anyLong(), any())).thenReturn(courseBaseInfoDto);

        // Valid JSON adhering to JSR303 constraints
        String validJson = "{" +
                "\"name\":\"New Course\"," +
                "\"users\":\"Applicable users description must be long enough\"," +
                "\"mt\":\"1-1\"," +
                "\"st\":\"1-1-1\"," +
                "\"grade\":\"204001\"," +
                "\"teachmode\":\"200002\"," +
                "\"pic\":\"pic.jpg\"," +
                "\"charge\":\"201000\"," +
                "\"description\":\"Course description must be long enough to pass validation\"" +
                "}";

        mockMvc.perform(post("/course")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk());
    }

    @Test
    public void testGetCourseBaseById() throws Exception {
        CourseBaseInfoDto courseBaseInfoDto = new CourseBaseInfoDto();
        courseBaseInfoDto.setId(1L);
        courseBaseInfoDto.setName("Test Course");

        when(courseBaseService.getCourseBaseInfo(anyLong())).thenReturn(courseBaseInfoDto);

        mockMvc.perform(get("/course/1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    public void testUpdateCourseBase() throws Exception {
        CourseBaseInfoDto courseBaseInfoDto = new CourseBaseInfoDto();
        courseBaseInfoDto.setId(1L);
        courseBaseInfoDto.setName("Updated Course");

        when(courseBaseService.updateCourseBase(anyLong(), any())).thenReturn(courseBaseInfoDto);

        String validJson = "{" +
                "\"id\":1," +
                "\"name\":\"Updated Course\"," +
                "\"users\":\"Applicable users description must be long enough\"," +
                "\"mt\":\"1-1\"," +
                "\"st\":\"1-1-1\"," +
                "\"grade\":\"204001\"," +
                "\"teachmode\":\"200002\"," +
                "\"pic\":\"pic.jpg\"," +
                "\"charge\":\"201000\"," +
                "\"description\":\"Course description must be long enough to pass validation\"" +
                "}";

        mockMvc.perform(put("/course")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk());
    }

    @Test
    public void testDeleteCourseBase() throws Exception {
        mockMvc.perform(delete("/course/1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
