package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.ApiResponse;
import com.example.trunganhcar.dto.UploadResponse;
import com.example.trunganhcar.service.CloudinaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Tag(name = "8. Upload APIs", description = "Các API tải tệp tin và hình ảnh lên Cloudinary phục vụ tạo tài xế, banner, gói cước...")
@RestController
@RequestMapping("/api/v1/uploads")
@RequiredArgsConstructor
public class UploadController {

    private final CloudinaryService cloudinaryService;

    @Operation(
            summary = "Tải hình ảnh lên Cloudinary (Tài xế & Admin)",
            description = "Hỗ trợ tải ảnh đại diện tài xế, hình ảnh banner... lên Cloudinary. Trả về đường dẫn ảnh HTTPS trực tiếp để gán vào avatarUrl hoặc banner image."
    )
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('DRIVER', 'ADMIN')")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadImage(
            @Parameter(
                    description = "Tệp hình ảnh cần tải lên (jpg, png, webp, gif... tối đa 10MB)",
                    required = true,
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(type = "string", format = "binary"))
            )
            @RequestParam("file") MultipartFile file,

            @Parameter(
                    description = "Thư mục phân loại lưu trữ trên Cloudinary (vd: 'drivers', 'banners', 'promotions'). Mặc định là 'general'",
                    example = "drivers"
            )
            @RequestParam(value = "folder", required = false, defaultValue = "general") String folder
    ) {
        UploadResponse response = cloudinaryService.uploadImage(file, folder);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tải ảnh lên Cloudinary thành công", response));
    }

    @Operation(
            summary = "Tải hình ảnh lên Cloudinary (Đường dẫn /image - Tài xế & Admin)",
            description = "Endpoint phụ tương tự /api/v1/uploads để tiện tích hợp Frontend"
    )
    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('DRIVER', 'ADMIN')")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadImageSpecific(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folder", required = false, defaultValue = "general") String folder
    ) {
        return uploadImage(file, folder);
    }

    @Operation(
            summary = "Xóa hình ảnh trên Cloudinary (Chỉ Admin)",
            description = "Xóa ảnh theo publicId được cấp khi upload"
    )
    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteImage(
            @Parameter(description = "Mã publicId của ảnh trên Cloudinary", example = "trunganhcar/drivers/sample_image", required = true)
            @RequestParam("publicId") String publicId
    ) {
        boolean success = cloudinaryService.deleteImage(publicId);
        return ResponseEntity.ok(ApiResponse.success(
                "Xóa ảnh thành công", 
                Map.of("publicId", publicId, "deleted", success)
        ));
    }
}
