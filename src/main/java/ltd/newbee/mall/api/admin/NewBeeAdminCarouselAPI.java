/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.admin;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import ltd.newbee.mall.api.admin.param.BatchIdParam;
import ltd.newbee.mall.api.admin.param.CarouselAddParam;
import ltd.newbee.mall.api.admin.param.CarouselEditParam;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.config.annotation.TokenToAdminUser;
import ltd.newbee.mall.entity.Carousel;
import ltd.newbee.mall.service.NewBeeMallCarouselService;
import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.util.PageQueryUtil;
import ltd.newbee.mall.entity.AdminUser;
import ltd.newbee.mall.util.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import ltd.newbee.mall.common.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.util.HashMap;
import java.util.Map;

/**
 * @author 13
 * @qq交流群 796794009
 * @email 2449207463@qq.com
 * @link https://github.com/newbee-ltd
 */
@Slf4j
@RestController
@Tag(name = "8-1.后台管理系统轮播图模块接口")
@RequestMapping("/manage-api/v1")
public class NewBeeAdminCarouselAPI {

    @Resource
    NewBeeMallCarouselService newBeeMallCarouselService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 列表
     */
    @RequestMapping(value = "/carousels", method = RequestMethod.GET)
    @Operation(summary = "轮播图列表", description = "轮播图列表")
    public Result list(@RequestParam(required = false) @Parameter(description = "页码") Integer pageNumber,
                       @RequestParam(required = false) @Parameter(description = "每页条数") Integer pageSize, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        if (pageNumber == null || pageNumber < 1 || pageSize == null || pageSize < 10) {
            return Result.fail("分页参数异常！");
        }
        Map params = new HashMap(4);
        params.put("page", pageNumber);
        params.put("limit", pageSize);
        PageQueryUtil pageUtil = new PageQueryUtil(params);
        return Result.ok(newBeeMallCarouselService.getCarouselPage(pageUtil));
    }

    /**
     * 添加
     */
    @RequestMapping(value = "/carousels", method = RequestMethod.POST)
    @Operation(summary = "新增轮播图", description = "新增轮播图")
    public Result save(@RequestBody @Valid CarouselAddParam carouselAddParam, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        Carousel carousel = new Carousel();
        BeanUtil.copyProperties(carouselAddParam, carousel);
        carousel.setCreateUser(Math.toIntExact(adminUser.getAdminUserId()));
        carousel.setUpdateUser(Math.toIntExact(adminUser.getAdminUserId()));
        String result = newBeeMallCarouselService.saveCarousel(carousel);
        if (ServiceResultEnum.SUCCESS.getResult().equals(result)) {
            clearIndexCache();
            return Result.ok();
        } else {
            return Result.fail(result);
        }
    }


    /**
     * 修改
     */
    @RequestMapping(value = "/carousels", method = RequestMethod.PUT)
    @Operation(summary = "修改轮播图信息", description = "修改轮播图信息")
    public Result update(@RequestBody CarouselEditParam carouselEditParam, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        Carousel carousel = new Carousel();
        BeanUtil.copyProperties(carouselEditParam, carousel);
        carousel.setUpdateUser(Math.toIntExact(adminUser.getAdminUserId()));
        String result = newBeeMallCarouselService.updateCarousel(carousel);
        if (ServiceResultEnum.SUCCESS.getResult().equals(result)) {
            clearIndexCache();
            return Result.ok();
        } else {
            return Result.fail(result);
        }
    }

    /**
     * 详情
     */
    @RequestMapping(value = "/carousels/{id}", method = RequestMethod.GET)
    @Operation(summary = "获取单条轮播图信息", description = "根据id查询")
    public Result info(@PathVariable("id") Integer id, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        Carousel carousel = newBeeMallCarouselService.getCarouselById(id);
        if (carousel == null) {
            return Result.fail(ServiceResultEnum.DATA_NOT_EXIST.getResult());
        }
        return Result.ok(carousel);
    }

    /**
     * 删除
     */
    @RequestMapping(value = "/carousels", method = RequestMethod.DELETE)
    @Operation(summary = "批量删除轮播图信息", description = "批量删除轮播图信息")
    public Result delete(@RequestBody BatchIdParam batchIdParam, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        if (batchIdParam == null || batchIdParam.getIds().length < 1) {
            return Result.fail("参数异常！");
        }
        if (newBeeMallCarouselService.deleteBatch(batchIdParam.getIds())) {
            clearIndexCache();
            return Result.ok();
        } else {
            return Result.fail("删除失败");
        }
    }

    /**
     * 清除首页缓存
     */
    private void clearIndexCache() {
        try {
            stringRedisTemplate.delete(RedisConstants.INDEX_INFO_KEY);
            log.debug("首页缓存已清除, key={}", RedisConstants.INDEX_INFO_KEY);
        } catch (Exception e) {
            log.warn("首页缓存清除异常, key={}", RedisConstants.INDEX_INFO_KEY, e);
        }
    }
}