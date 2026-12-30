# Đăng nhập, làm mới phiên và đăng xuất

- `POST /api/v1/auth/driver/login` và `POST /api/v1/auth/admin/login` nhận `phone` và `password`. Đăng nhập demo cũng tạo phiên khi tính năng demo được bật. Đăng ký tài xế tạo hồ sơ chờ duyệt.
- Phản hồi đăng nhập trả `data.token` (access token), `data.refreshToken`, `data.token_type` và `data.driver`. Gửi access token trong header `Authorization: Bearer <token>` khi gọi API cần xác thực.
- `POST /api/v1/auth/refresh` nhận JSON `{"refreshToken":"<refresh token hiện tại>"}` và trả cặp token mới. Refresh token vừa dùng mất hiệu lực. Client cần dùng chung một yêu cầu refresh cho các API bị 401 đồng thời, lưu cả hai token mới rồi thử lại từng yêu cầu tối đa một lần. Nếu refresh trả 401, xóa token và yêu cầu đăng nhập lại.
- `POST /api/v1/auth/logout` nhận cùng dạng JSON và trả `204 No Content`. Gửi refresh token mới nhất, chờ phản hồi rồi xóa cả hai token trên client. Đăng xuất thu hồi refresh token và mọi access token thuộc phiên đó, kể cả khi access token đã hết hạn. Gọi lại bằng token đã thu hồi vẫn trả 204.

Access token mặc định sống 15 phút (`jwt.access-expiration-ms`). Mỗi phiên mặc định sống tối đa 7 ngày kể từ lúc đăng nhập (`jwt.refresh-expiration-ms`). Refresh giữ nguyên hạn của phiên. Hai endpoint refresh và logout xác thực bằng refresh token trong JSON.

Liquibase tạo bảng `auth_sessions` khi triển khai. Người dùng đang giữ access token phát hành trước bản cập nhật cần đăng nhập lại một lần. Postman collection trong `src/main/resources` có sẵn các request đăng nhập, làm mới và đăng xuất tài xế.
