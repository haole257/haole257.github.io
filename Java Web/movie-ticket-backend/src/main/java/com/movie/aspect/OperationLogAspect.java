package com.movie.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.common.UserContext;
import com.movie.entity.OperationLog;
import com.movie.mapper.OperationLogMapper;
import com.movie.utils.IpUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 操作日志切面：记录 Controller 接口调用，日志写入失败不影响主业务
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private static final int MAX_LENGTH = 2000;

    private final OperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Around("execution(* com.movie.controller..*(..))")
    public Object recordOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        OperationLog operationLog = new OperationLog();
        operationLog.setStatus(1);

        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                operationLog.setRequestUrl(request.getRequestURI());
                operationLog.setIp(IpUtils.getClientIp(request));
            }
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            operationLog.setMethod(signature.getDeclaringTypeName() + "#" + signature.getName());
            operationLog.setModule(signature.getDeclaringType().getSimpleName().replace("Controller", ""));
            operationLog.setOperation(signature.getName());
            operationLog.setRequestParams(truncate(safeParams(joinPoint.getArgs())));

            if (UserContext.isLogin()) {
                operationLog.setUserId(UserContext.get().userId());
                operationLog.setUsername(UserContext.get().username());
            }
        } catch (Exception e) {
            log.debug("构建操作日志上下文失败", e);
        }

        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            operationLog.setStatus(0);
            operationLog.setErrorMsg(truncate(ex.getMessage()));
            throw ex;
        } finally {
            operationLog.setCostTime((int) (System.currentTimeMillis() - start));
            try {
                operationLogMapper.insert(operationLog);
            } catch (Exception e) {
                log.warn("操作日志写入失败: {}", e.getMessage());
            }
        }
    }

    private String safeParams(Object[] args) {
        return Arrays.stream(args)
                .filter(arg -> !(arg instanceof HttpServletRequest) && !(arg instanceof jakarta.servlet.http.HttpServletResponse))
                .map(arg -> {
                    try {
                        String json = objectMapper.writeValueAsString(arg);
                        // 日志脱敏，禁止记录明文密码
                        return json.replaceAll("(\"(?:oldPassword|newPassword|password)\"\\s*:\\s*)\"[^\"]*\"",
                                "$1\"******\"");
                    } catch (Exception e) {
                        return String.valueOf(arg);
                    }
                })
                .collect(Collectors.joining(", ", "[", "]"));
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
    }
}
