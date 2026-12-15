# API đánh giá chuyến đi và tài xế

Các API dưới đây hiển thị đánh giá đã ghi nhận qua Messenger trên trang theo dõi chuyến, hồ sơ tài xế và trang chủ. Dùng địa chỉ backend của môi trường hiện tại làm `baseUrl`, ví dụ `http://localhost:8080`. Có thể thử trực tiếp trong thư mục **11. Review APIs** của [Postman collection](../src/main/resources/trunganhcar_postman_collection.json).

| Màn hình | Request | Giá trị dùng để gọi |
| --- | --- | --- |
| Theo dõi chuyến | `GET /api/v1/trips/{code}/review` | Mã chuyến `code` từ màn hình theo dõi hoặc phản hồi đặt xe |
| Hồ sơ tài xế | `GET /api/v1/drivers/{driverId}/reviews?page=0&size=10` | ID tài xế đang hiển thị |
| Khối đánh giá nổi bật | `GET /api/v1/reviews/featured?limit=5` | Thêm `driverId` nếu cần lọc theo một tài xế |

Các phản hồi thành công có `success: true` và dữ liệu trong `data`. `timestamp` là thời điểm phản hồi. `reviewedAt` là thời điểm đánh giá. Hai trường dùng dạng `yyyy-MM-dd'T'HH:mm:ss` không kèm múi giờ.

## Đánh giá chuyến đi

Gọi bằng mã chuyến, không cần Bearer token.

```bash
curl 'http://localhost:8080/api/v1/trips/aB3dE5gH7j/review'
```

### HTTP 200 · Có đánh giá

```json
{
  "status": 200,
  "success": true,
  "message": "Thành công",
  "data": {
    "tripCode": "aB3dE5gH7j",
    "review": {
      "rating": 5,
      "comment": "Tài xế đến đúng giờ, xe sạch.",
      "reviewedAt": "2026-12-14T16:20:00"
    }
  },
  "timestamp": "2026-12-15T10:00:00"
}
```

### HTTP 200 · Chưa có đánh giá

```json
{
  "status": 200,
  "success": true,
  "message": "Thành công",
  "data": {
    "tripCode": "aB3dE5gH8k",
    "review": null
  },
  "timestamp": "2026-12-15T10:00:00"
}
```

`data.review: null` cũng được trả về khi chuyến chưa hoàn thành. FE có thể hiển thị “Chưa có đánh giá”. Với góp ý cũ, `rating` và `reviewedAt` có thể bằng `null`. Nếu `comment` có giá trị, FE vẫn hiển thị nội dung góp ý và ẩn các trường thiếu dữ liệu.

## Đánh giá tài xế

| Tham số | Mặc định | Cách dùng |
| --- | --- | --- |
| `page` | `0` | Số nguyên từ 0. Tăng thêm 1 khi tải trang kế tiếp. |
| `size` | `10` | Số nguyên từ 1 đến 50. |

Khách xem điểm và ngày đánh giá của tài xế đang nhận đặt xe. Để nhận thêm `comment` khi có góp ý, gửi `Authorization: Bearer <token>` của admin hoặc của chính tài xế được đánh giá.

```bash
curl 'http://localhost:8080/api/v1/drivers/1/reviews?page=0&size=10'
curl 'http://localhost:8080/api/v1/drivers/1/reviews?page=0&size=10' \
  --header "Authorization: Bearer $TOKEN"
```

### HTTP 200 · Danh sách công khai

```json
{
  "status": 200,
  "success": true,
  "message": "Thành công",
  "data": {
    "driverId": 1,
    "averageRating": 4.5,
    "totalReviews": 2,
    "page": 0,
    "size": 10,
    "reviews": [
      {
        "rating": 5,
        "reviewedAt": "2026-12-14T16:20:00"
      },
      {
        "rating": 4,
        "reviewedAt": "2026-12-13T14:15:00"
      }
    ]
  },
  "timestamp": "2026-12-15T10:00:00"
}
```

Khi dùng token đủ quyền, từng mục trong `data.reviews` có thể có thêm trường `comment`:

```json
{
  "rating": 5,
  "comment": "Tài xế đến đúng giờ, xe sạch.",
  "reviewedAt": "2026-12-14T16:20:00"
}
```

`averageRating` và `totalReviews` được tính từ tất cả đánh giá có số sao hợp lệ của các chuyến đã hoàn thành của tài xế. `reviews` là dữ liệu của trang hiện tại, sắp xếp từ mới đến cũ. Hiện nút “Xem thêm” khi `(data.page + 1) * data.size < data.totalReviews`. Yêu cầu trang vượt quá cuối danh sách vẫn trả HTTP 200, với `reviews: []` và số liệu tổng hợp của tài xế.

### HTTP 200 · Tài xế chưa có đánh giá

```json
{
  "status": 200,
  "success": true,
  "message": "Thành công",
  "data": {
    "driverId": 2,
    "averageRating": null,
    "totalReviews": 0,
    "page": 0,
    "size": 10,
    "reviews": []
  },
  "timestamp": "2026-12-15T10:00:00"
}
```

Khi `totalReviews === 0`, hiển thị “Chưa có đánh giá”. Dùng `averageRating` từ API này làm điểm trung bình trên hồ sơ tài xế.

## Đánh giá nổi bật

Dùng API này cho khối đánh giá nổi bật trên trang chủ hoặc hồ sơ tài xế. `limit` mặc định là `5` và nhận số nguyên từ `1` đến `10`. Thêm `driverId` để chỉ lấy đánh giá của một tài xế.

```bash
curl 'http://localhost:8080/api/v1/reviews/featured?limit=5'
curl 'http://localhost:8080/api/v1/reviews/featured?driverId=1&limit=3'
```

API chọn đánh giá 4–5 sao của các chuyến đã hoàn thành, ưu tiên điểm cao rồi đến đánh giá mới. Danh sách công khai hiển thị đánh giá của tài xế đang nhận đặt xe. Khi lọc theo `driverId`, Bearer token của admin hoặc chính tài xế cho phép xem thêm `comment` nếu có. Nội dung góp ý trong danh sách chung được giữ riêng tư.

### HTTP 200 · Có đánh giá nổi bật

```json
{
  "status": 200,
  "success": true,
  "message": "Thành công",
  "data": [
    {
      "driverId": 1,
      "driverName": "Trung Anh",
      "rating": 5,
      "reviewedAt": "2026-12-14T16:20:00"
    }
  ],
  "timestamp": "2026-12-15T10:00:00"
}
```

Khi `data` là `[]`, FE có thể ẩn khối đánh giá nổi bật. `reviewedAt` có thể bằng `null` với dữ liệu cũ.

## Lỗi và cách xử lý trên FE

| HTTP | `errorCode` | Tình huống |
| --- | --- | --- |
| `400` | `BAD_REQUEST` | ID, tham số phân trang hoặc `limit` sai định dạng hoặc ngoài phạm vi. |
| `404` | `TRIP_NOT_FOUND` | Mã chuyến không tồn tại. |
| `404` | `DRIVER_NOT_FOUND` | ID tài xế không tồn tại hoặc tài xế không hiển thị với quyền hiện tại. |

Phản hồi lỗi có `success: false` và không có `data`. FE có thể dùng `errorCode` để chọn trạng thái hiển thị và `message` để báo lỗi.

```json
{
  "status": 400,
  "success": false,
  "message": "page phải từ 0 và size phải từ 1 đến 50.",
  "errorCode": "BAD_REQUEST",
  "timestamp": "2026-12-15T10:00:00"
}
```
