package com.campushub.modules.file.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campushub.common.exception.BusinessException;
import com.campushub.common.utils.UserContext;
import com.campushub.modules.file.entity.FileInfo;
import com.campushub.modules.file.mapper.FileInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 文件管理服务（M9）：本地存储 + 元数据落库
 * 安全：后缀与 Content-Type 双白名单；filePath 存相对 URL（/uploads/xxx），由 WebConfig 静态映射暴露
 */
@Service
@RequiredArgsConstructor
public class FileServiceImpl {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif", "pdf");
    private static final Set<String> ALLOWED_CONTENT_TYPE = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif", "application/pdf");

    private final FileInfoMapper fileInfoMapper;

    @Value("${file.upload-dir:./uploads}")
    private String uploadDir;

    public FileInfo upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件为空");
        }
        long maxSize = 20L * 1024 * 1024;
        if (file.getSize() > maxSize) {
            throw new BusinessException("文件大小不能超过20MB");
        }
        String originalName = file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename();
        String suffix = "";
        int dot = originalName.lastIndexOf('.');
        if (dot >= 0) {
            suffix = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        // 后缀白名单：禁止 .html/.jsp/.exe/.svg 等危险类型
        if (!ALLOWED_EXT.contains(suffix)) {
            throw new BusinessException("不支持的文件类型，仅允许 jpg/jpeg/png/webp/gif/pdf");
        }
        // Content-Type 白名单
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPE.contains(contentType)) {
            throw new BusinessException("文件内容类型不合法: " + contentType);
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + suffix;
        try {
            File dir = new File(uploadDir).getAbsoluteFile();
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File target = new File(dir, storedName);
            file.transferTo(target);

            FileInfo info = new FileInfo();
            info.setFileName(originalName);
            // 存相对访问路径（不暴露服务器绝对路径）
            info.setFilePath("/uploads/" + storedName);
            info.setFileSize(file.getSize());
            info.setFileType(contentType);
            info.setUploaderId(UserContext.getUserId());
            info.setCreateTime(LocalDateTime.now());
            fileInfoMapper.insert(info);
            return info;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件保存失败: " + e.getMessage());
        }
    }

    public Page<FileInfo> page(int page, int size) {
        return fileInfoMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<FileInfo>().orderByDesc(FileInfo::getCreateTime));
    }

    public void delete(Long id) {
        FileInfo info = fileInfoMapper.selectById(id);
        if (info == null) {
            throw new BusinessException("文件不存在");
        }
        // 资源归属校验：仅上传者或管理员可删除
        if (!UserContext.isAdmin() && !info.getUploaderId().equals(UserContext.getUserId())) {
            throw new BusinessException("仅上传者或管理员可删除文件");
        }
        try {
            String name = info.getFilePath() != null && info.getFilePath().contains("/")
                    ? info.getFilePath().substring(info.getFilePath().lastIndexOf('/') + 1) : null;
            if (name != null) {
                File f = new File(new File(uploadDir).getAbsoluteFile(), name);
                if (f.exists()) {
                    f.delete();
                }
            }
        } catch (Exception ignored) {
        }
        fileInfoMapper.deleteById(id);
    }
}