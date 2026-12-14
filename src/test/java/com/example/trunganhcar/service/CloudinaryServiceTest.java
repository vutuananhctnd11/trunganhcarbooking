package com.example.trunganhcar.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.example.trunganhcar.config.CloudinaryProperties;
import com.example.trunganhcar.dto.UploadResponse;
import com.example.trunganhcar.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CloudinaryServiceTest {

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    @Mock
    private CloudinaryProperties properties;

    @InjectMocks
    private CloudinaryService cloudinaryService;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Ném ngoại lệ khi tệp rỗng hoặc null")
    void uploadImage_emptyFile_throwsCustomException() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "test.jpg", "image/jpeg", new byte[0]);

        CustomException exception = assertThrows(CustomException.class, () ->
                cloudinaryService.uploadImage(emptyFile, "drivers"));

        assertTrue(exception.getMessage().contains("Vui lòng chọn tệp"));
    }

    @Test
    @DisplayName("Ném ngoại lệ khi định dạng tệp không phải là ảnh")
    void uploadImage_invalidFileType_throwsCustomException() {
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", "test.txt", "text/plain", "Hello world".getBytes());

        CustomException exception = assertThrows(CustomException.class, () ->
                cloudinaryService.uploadImage(txtFile, "drivers"));

        assertTrue(exception.getMessage().contains("Định dạng tệp không được hỗ trợ"));
    }

    @Test
    @DisplayName("Ném ngoại lệ khi chưa cấu hình Cloudinary")
    void uploadImage_notConfigured_throwsCustomException() {
        MockMultipartFile imageFile = new MockMultipartFile(
                "file", "avatar.png", "image/png", new byte[]{1, 2, 3});

        when(properties.isConfigured()).thenReturn(false);

        CustomException exception = assertThrows(CustomException.class, () ->
                cloudinaryService.uploadImage(imageFile, "drivers"));

        assertTrue(exception.getMessage().contains("Chưa cấu hình"));
    }

    @Test
    @DisplayName("Tải ảnh lên thành công khi tệp hợp lệ và Cloudinary đã cấu hình")
    void uploadImage_success() throws IOException {
        MockMultipartFile imageFile = new MockMultipartFile(
                "file", "avatar.png", "image/png", new byte[]{1, 2, 3});

        when(properties.isConfigured()).thenReturn(true);
        when(cloudinary.uploader()).thenReturn(uploader);

        Map<String, Object> uploadResult = Map.of(
                "secure_url", "https://res.cloudinary.com/demo/image/upload/sample.png",
                "public_id", "trunganhcar/drivers/sample123",
                "format", "png",
                "width", 400,
                "height", 300,
                "bytes", 12345L
        );

        when(uploader.upload(any(byte[].class), anyMap())).thenReturn(uploadResult);

        UploadResponse response = cloudinaryService.uploadImage(imageFile, "drivers");

        assertNotNull(response);
        assertEquals("https://res.cloudinary.com/demo/image/upload/sample.png", response.getUrl());
        assertEquals("trunganhcar/drivers/sample123", response.getPublicId());
        assertEquals("png", response.getFormat());
        assertEquals(400, response.getWidth());
        assertEquals(300, response.getHeight());
        assertEquals("avatar.png", response.getOriginalFilename());
    }

    @Test
    @DisplayName("Xóa ảnh theo publicId thành công")
    void deleteImage_success() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(eq("trunganhcar/drivers/sample123"), anyMap()))
                .thenReturn(Map.of("result", "ok"));

        boolean result = cloudinaryService.deleteImage("trunganhcar/drivers/sample123");

        assertTrue(result);
    }
}

