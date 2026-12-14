package com.example.trunganhcar.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.example.trunganhcar.config.CloudinaryProperties;
import com.example.trunganhcar.dto.UploadResponse;
import com.example.trunganhcar.exception.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final List<String> ALLOWED_IMAGE_TYPES = Arrays.asList(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/svg+xml"
    );

    private final Cloudinary cloudinary;
    private final CloudinaryProperties properties;

    /**
     * Tải tệp hình ảnh lên Cloudinary
     *
     * @param file   Tệp hình ảnh từ MultipartFile (tối đa 10MB)
     * @param folder Thư mục con lưu trữ trên Cloudinary (vd: drivers, banners)
     * @return UploadResponse chứa URL ảnh và publicId
     */
    public UploadResponse uploadImage(MultipartFile file, String folder) {
        validateFile(file);

        if (!properties.isConfigured()) {
            throw new CustomException("Chưa cấu hình thông tin tài khoản Cloudinary (cloud-name, api-key, api-secret)");
        }

        String targetFolder = resolveFolder(folder);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "folder", targetFolder,
                            "resource_type", "image"
                    )
            );

            log.info("Tải ảnh lên Cloudinary thành công: public_id={}, url={}", 
                    uploadResult.get("public_id"), uploadResult.get("secure_url"));

            String secureUrl = (String) uploadResult.get("secure_url");
            String publicId = (String) uploadResult.get("public_id");
            String format = (String) uploadResult.get("format");
            Integer width = uploadResult.get("width") != null ? ((Number) uploadResult.get("width")).intValue() : null;
            Integer height = uploadResult.get("height") != null ? ((Number) uploadResult.get("height")).intValue() : null;
            Long bytes = uploadResult.get("bytes") != null ? ((Number) uploadResult.get("bytes")).longValue() : file.getSize();

            return UploadResponse.builder()
                    .url(secureUrl != null ? secureUrl : (String) uploadResult.get("url"))
                    .publicId(publicId)
                    .format(format)
                    .width(width)
                    .height(height)
                    .bytes(bytes)
                    .originalFilename(file.getOriginalFilename())
                    .build();

        } catch (IOException e) {
            log.error("Lỗi khi đọc byte dữ liệu ảnh: {}", e.getMessage(), e);
            throw new CustomException("Không thể đọc tệp ảnh: " + e.getMessage());
        } catch (Exception e) {
            log.error("Lỗi khi tải ảnh lên Cloudinary: {}", e.getMessage(), e);
            throw new CustomException("Lỗi khi tải ảnh lên Cloudinary: " + e.getMessage());
        }
    }

    /**
     * Xóa ảnh trên Cloudinary theo publicId
     *
     * @param publicId Mã public_id của ảnh cần xóa (vd: trunganhcar/drivers/abc123)
     */
    public boolean deleteImage(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            throw new CustomException("Mã public_id không được để trống");
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            String resultStatus = (String) result.get("result");
            log.info("Xóa ảnh Cloudinary publicId {}: kết quả = {}", publicId, resultStatus);
            return "ok".equalsIgnoreCase(resultStatus);
        } catch (Exception e) {
            log.error("Lỗi khi xóa ảnh trên Cloudinary với publicId {}: {}", publicId, e.getMessage());
            throw new CustomException("Không thể xóa ảnh trên Cloudinary: " + e.getMessage());
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new CustomException("Vui lòng chọn tệp hình ảnh để tải lên");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new CustomException("Kích thước tệp vượt quá giới hạn cho phép (tối đa 10MB)");
        }

        String contentType = file.getContentType();
        if (contentType == null || (!ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase()) && !contentType.startsWith("image/"))) {
            throw new CustomException("Định dạng tệp không được hỗ trợ. Chỉ chấp nhận các định dạng ảnh: JPEG, PNG, WEBP, GIF, SVG");
        }
    }

    private String resolveFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return "trunganhcar/general";
        }
        String sanitized = folder.trim().replaceAll("[^a-zA-Z0-9_-]", "");
        return "trunganhcar/" + (sanitized.isBlank() ? "general" : sanitized);
    }
}

