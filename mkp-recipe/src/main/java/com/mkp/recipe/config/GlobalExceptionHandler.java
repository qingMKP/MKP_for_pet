package com.mkp.recipe.config;

import com.mkp.common.exception.BizException;
import com.mkp.common.result.R;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 只接管 BizException：翻译成前端认识的 R.fail(code, message)。
 * 其余异常保持项目原有行为（500），不在这里吞掉。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public R<Void> handleBiz(BizException e) {
        log.warn("食谱业务异常：{}", e.getMessage());
        return R.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public R<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("食谱参数异常：{}", e.getMessage());
        return R.fail(e.getMessage());
    }
}
