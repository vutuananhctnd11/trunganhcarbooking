package com.example.trunganhcar.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadResponse {

    @Schema(description = "Đường dẫn ảnh HTTPS trực tiếp (dùng để lưu vào database/hiển thị trên web)", 
            example = "https://res.cloudinary.com/trunganhcar/image/upload/v1731318000/trunganhcar/drivers/avatar_abc123.jpg")
    private String url;

    @Schema(description = "Mã định danh duy nhất của ảnh trên Cloudinary (dùng khi cần xóa ảnh)", 
            example = "trunganhcar/drivers/avatar_abc123")
    private String publicId;

    @Schema(description = "Định dạng file (jpg, png, webp...)", example = "jpg")
    private String format;

    @Schema(description = "Chiều rộng ảnh (pixel)", example = "800")
    private Integer width;

    @Schema(description = "Chiều cao ảnh (pixel)", example = "600")
    private Integer height;

    @Schema(description = "Dung lượng ảnh (bytes)", example = "104857")
    private Long bytes;

    @Schema(description = "Tên tệp gốc được tải lên", example = "driver-avatar.jpg")
    private String originalFilename;
}

