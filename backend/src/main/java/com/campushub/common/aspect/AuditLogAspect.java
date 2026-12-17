package com.campushub.common.aspect;

import com.campushub.common.annotation.AuditLog;
import com.campushub.common.audit.OperationLog;
import com.campushub.common.audit.OperationLogMapper;
import com.campushub.common.utils.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 操作审计切面：在 @AuditLog 标注的方法成功返回后自动记录 operation_log
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private final OperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @AfterReturning("@annotation(auditLog)")
    public void record(JoinPoint joinPoint, AuditLog auditLog) {
        try {
            OperationLog entry = new OperationLog();
            entry.setUserId(UserContext.getUserIdOrNull());
            entry.setModule(auditLog.module());
            entry.setAction(auditLog.action());
            entry.setMethod(joinPoint.getSignature().toShortString());
            entry.setParams(serializeArgs(joinPoint.getArgs()));
            entry.setIp(currentIp());
            entry.setCreateTime(LocalDateTime.now());
            operationLogMapper.insert(entry);
        } catch (Exception e) {
            // 审计失败不能影响业务主流程
            log.warn("操作日志记录失败: {}", e.getMessage());
        }
    }

    private String serializeArgs(Object[] args) {
        try {
            List<Object> safe = new ArrayList<>();
            for (Object arg : args) {
                if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse) {
                    continue;
                }
                safe.add(arg);
            }
            String json = objectMapper.writeValueAsString(safe);
            return json.length() > 1000 ? json.substring(0, 1000) : json;
        } catch (Exception e) {
            return "";
        }
    }

    private String currentIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return "";
            }
            HttpServletRequest request = attrs.getRequest();
            String ip = request.getHeader("X-Forwarded-For");
            return (ip == null || ip.isBlank()) ? request.getRemoteAddr() : ip.split(",")[0].trim();
        } catch (Exception e) {
            return "";
        }
    }
}