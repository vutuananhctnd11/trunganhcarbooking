# API lịch và chuyến đi của tài xế

Tất cả endpoint bên dưới yêu cầu `Authorization: Bearer <driverToken>` lấy từ API đăng nhập tài xế. Backend xác định tài xế từ token. Phản hồi thành công có `success: true` và dữ liệu trong `data`.

| Màn hình | Request |
| --- | --- |
| Lịch 15 ngày | `GET /api/v1/driver/my-schedule/next-15-days` |
| Lịch hôm nay | `GET /api/v1/driver/my-schedule/today` |
| Lịch theo ngày | `GET /api/v1/driver/my-schedule/by-date?date=2026-12-17` |
| Thẻ chuyến sắp khởi hành | `GET /api/v1/driver/my-schedule/next-trip` |
| Lịch sử chuyến | `GET /api/v1/driver/my-schedule/trips/history?page=0&size=20` |
| Chi tiết chuyến | `GET /api/v1/driver/my-schedule/trips/{code}` |
| Sửa chuyến | `PATCH /api/v1/driver/my-schedule/trips/{code}` |

## Lịch 15 ngày

Dùng `next-15-days` thay cho `next-30-days`. `data` có đúng 15 phần tử theo thứ tự ngày tăng dần, gồm hôm nay và 14 ngày tiếp theo. Ngày không có chuyến trả `tripCount: 0`. Chuyến đã hủy không được tính.

Mỗi phần tử của `data` có bốn trường.

```json
{
  "date": "2026-12-16",
  "dayOfWeek": "Thứ Tư",
  "tripCount": 2,
  "today": true
}
```

## Lịch hôm nay và lịch theo ngày

Hai API trả `driver`, `selected_date`, `busy_trips` và `available_slots` trong `data`. Với `by-date`, truyền `date` theo dạng `yyyy-MM-dd`. Mỗi mục trong `busy_trips` có cấu trúc như sau.

```json
{
  "trip_code": "TAC-3571",
  "route": "Nam Định -> Hà Nội",
  "time_display": "09:30 - 11:00",
  "start_time": "2026-12-17T09:30:00",
  "tralvel_time": "90",
  "busy_until": "2026-12-17T11:00:00",
  "customer_name": "Vũ Hoàng",
  "customer_phone": "0900000001",
  "zalo_url": "https://zalo.me/0900000001",
  "estimated_price": 250000,
  "status": "CONFIRMED",
  "status_description": "Tài xế đã nhận chuyến"
}
```

Dùng `trip_code` để mở chi tiết chuyến, `customer_phone` cho nút gọi điện và `zalo_url` cho nút mở Zalo. `zalo_url` có thể bằng `null` khi số điện thoại không có định dạng di động Việt Nam phù hợp. `estimated_price` là cước dự kiến bằng VND đã lưu của chuyến, có thể bằng `null` nếu chưa có cước.

## Lịch sử chuyến

`page` bắt đầu từ 0 và mặc định là 0. `size` từ 1 đến 50 và mặc định là 20. Lịch sử gồm chuyến có giờ đón đã qua, chuyến hoàn thành và chuyến đã hủy. Kết quả sắp xếp theo giờ đón từ mới đến cũ.

```json
{
  "success": true,
  "data": {
    "trips": [
      {
        "id": 101,
        "code": "TAC-3571",
        "customerName": "Vũ Hoàng",
        "customerPhone": "0900000001",
        "pickupAddress": "Cổ Lễ, Nam Định",
        "dropoffAddress": "Sân bay Nội Bài",
        "pickupTime": "2026-12-15T09:30:00",
        "status": "COMPLETED",
        "statusDescription": "Chuyến đi đã hoàn thành"
      }
    ],
    "page": 0,
    "size": 20,
    "totalTrips": 1,
    "hasNext": false
  }
}
```

Ví dụ trên chỉ liệt kê các trường để dựng danh sách. Mỗi mục trong `trips` có cùng cấu trúc với `data` của API chi tiết. FE tăng `page` khi `hasNext` là `true`. Khi lịch sử rỗng hoặc đã hết trang, `trips` là `[]`.

## Chi tiết chuyến

Gọi `GET /api/v1/driver/my-schedule/trips/TAC-3571` với `code` lấy từ thẻ chuyến sắp tới hoặc lịch sử. Endpoint dùng cho cả chuyến cũ và chuyến sắp tới đã được giao cho tài xế.

`data` là một đối tượng chuyến.

| Hiển thị | Trường |
| --- | --- |
| Mã và trạng thái | `id`, `code`, `status`, `statusDescription` |
| Khách | `customerName`, `customerPhone`, `note` |
| Hành trình | `pickupAddress`, `dropoffAddress`, `distanceKm`, `isRoundTrip`, `waitHours` |
| Thời gian | `pickupTime`, `busyUntil`, `createdAt`, `updatedAt` |
| Cước | `estimatedPrice`, `discountCode`, `discountAmount` |
| Tài xế và liên kết | `driver` và `messengerLinked` |

Các trường thời gian của chuyến dùng dạng `yyyy-MM-dd'T'HH:mm:ss` theo giờ hệ thống. Các trường tùy chọn có thể rỗng.

## Chuyến sắp khởi hành

`next-trip` lấy chuyến `CONFIRMED` của tài xế có giờ đón sớm nhất sau thời điểm hiện tại theo giờ Việt Nam. `data` gồm `id`, `code`, `customerName`, `customerPhone`, `pickupAddress`, `dropoffAddress`, `pickupTime`, `minutesUntilPickup` và `status`. FE dùng `customerPhone` cho nút **Gọi khách** và `code` để mở chi tiết. Nếu chưa có chuyến, endpoint trả HTTP 200 và bỏ trường `data`.

## Sửa chuyến

`PATCH /api/v1/driver/my-schedule/trips/{code}` nhận một hoặc nhiều trường sau và trả lại chi tiết chuyến sau khi lưu.

```json
{
  "status": "CONFIRMED",
  "estimatedPrice": 250000,
  "pickupTime": "2026-12-17T09:00:00",
  "busyUntil": "2026-12-17T11:30:00"
}
```

- `estimatedPrice` là cước dự kiến bằng VND, từ 0 trở lên và có tối đa hai chữ số thập phân.
- `pickupTime` và `busyUntil` là ngày giờ theo giờ Việt Nam. Có thể gửi `busy_until` thay cho `busyUntil`. Khi chỉ đổi giờ đón, giờ hết bận dịch theo để giữ nguyên độ dài khung giờ cũ.
- Giờ hết bận phải sau giờ đón. Lịch mới không được trùng với chuyến khác của tài xế.
- Trạng thái chuyển theo luồng hiện tại. `PENDING` có thể chuyển sang `CONFIRMED` hoặc `CANCELLED`. `CONFIRMED` có thể chuyển sang `ARRIVING`, `COMPLETED` hoặc `CANCELLED`. `ARRIVING` có thể chuyển sang `IN_TRIP`, `COMPLETED` hoặc `CANCELLED`. `IN_TRIP` có thể chuyển sang `COMPLETED` hoặc `CANCELLED`. Chỉ chuyển sang `COMPLETED` sau khi đã đến giờ đón. Chuyến hoàn thành hoặc đã hủy chỉ để xem.

## Mã lỗi

| HTTP | Trường hợp |
| --- | --- |
| `400` | Phân trang, giá hoặc thời gian không hợp lệ, trùng lịch hay chuyển trạng thái không hợp lệ |
| `401` | Thiếu Bearer token hoặc token không hợp lệ |
| `403` | Tài khoản có vai trò khác tài xế |
| `404` | Mã chuyến không tồn tại hoặc chuyến được giao cho tài xế khác |
