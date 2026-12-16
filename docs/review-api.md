# API đánh giá và hồ sơ tài xế

Dùng địa chỉ backend của môi trường hiện tại làm `baseUrl`. Mọi phản hồi thành công đặt dữ liệu trong `data` và trả `success: true`.

| Màn hình | Endpoint | Quyền truy cập |
| --- | --- | --- |
| Danh sách tài xế | `GET /api/v1/drivers` | Công khai với tài xế đang nhận đặt xe. Admin có thể xem thêm tài xế khác. |
| Chi tiết tài xế trong trang quản trị | `GET /api/v1/drivers/{id}` | Bearer token của admin. |
| Hồ sơ và đánh giá của một tài xế | `GET /api/v1/drivers/{driverId}/reviews?page=0&size=10` | Công khai với tài xế đang nhận đặt xe. Admin và chính tài xế có thể xem khi tài xế ngừng nhận đặt xe. |
| Đánh giá nổi bật trên trang chủ | `GET /api/v1/reviews/featured?limit=5` | Công khai với tài xế đang nhận đặt xe. |
| Theo dõi chuyến | `GET /api/v1/trips/{code}/review` | Công khai qua mã chuyến. |

## Dữ liệu dùng chung cho thẻ đánh giá

FE có thể dùng cùng một component cho `data.reviews[]` của API đánh giá theo tài xế, `data[]` của API đánh giá nổi bật và `featuredReview` trong dữ liệu tài xế.

```ts
type DriverReview = {
  driverId: number
  driverName: string
  rating: number
  comment?: string
  customerPhone?: string
  reviewedAt: string | null
}
```

`comment` được trả khi có nội dung. `customerPhone` chỉ giữ hai chữ số đầu và một chữ số cuối, ví dụ `09*******8`. Nếu thiếu số điện thoại hợp lệ, trường này được bỏ qua. `reviewedAt` có dạng `yyyy-MM-dd'T'HH:mm:ss` và có thể bằng `null` với dữ liệu cũ.

## Danh sách và chi tiết tài xế

`GET /api/v1/drivers` trả `data` là mảng tài xế. `GET /api/v1/drivers/{id}` trả `data` là một tài xế. Cả hai dùng cùng cấu trúc cho các trường dưới đây.

```json
{
  "id": 1,
  "fullName": "Trung Anh",
  "vehicleModel": "VinFast Limo Green",
  "licensePlate": "35H - 182.29",
  "experienceYears": 8,
  "rating": 4.5,
  "totalReviews": 2,
  "totalTrips": 18,
  "isOwner": false,
  "featuredReview": {
    "driverId": 1,
    "driverName": "Trung Anh",
    "rating": 5,
    "comment": "Tài xế đến đúng giờ, xe sạch.",
    "customerPhone": "09*******8",
    "reviewedAt": "2026-12-14T16:20:00"
  }
}
```

- `rating` là điểm trung bình từ đánh giá của các chuyến đã hoàn thành. Khi `totalReviews = 0`, API trả 5 sao mặc định.
- `totalTrips` đếm tất cả chuyến đã hoàn thành, gồm cả chuyến chưa được đánh giá.
- `featuredReview` là một đánh giá 4–5 sao. Nếu có nhiều đánh giá, API ưu tiên số sao cao hơn rồi đến thời điểm mới hơn. Nếu chưa có đánh giá đạt mức này, giá trị là `null`.
- Dùng `id` để mở màn “Xem thêm” và gọi API đánh giá theo tài xế. FE công khai có thể lấy trực tiếp `featuredReview` từ danh sách tài xế.
- `isOwner` dựa trên `app.driver.owner-phone`. Các trường hiện có như `avatarUrl`, `bio` và `isActive` dùng để hiển thị hồ sơ.

## Hồ sơ và đánh giá của một tài xế

`GET /api/v1/drivers/{driverId}/reviews?page=0&size=10`

Màn đánh giá của một tài xế dùng request này để lấy `data.driver` cho phần hồ sơ và avatar, `data.featuredReview` cho thẻ đánh giá nổi bật, và `data.reviews` cho danh sách phân trang. Khi mở màn từ một thẻ nổi bật, dùng `driverId` trên thẻ làm tham số đường dẫn.

| Tham số | Mặc định | Giá trị |
| --- | --- | --- |
| `page` | `0` | Số nguyên từ 0 |
| `size` | `10` | Số nguyên từ 1 đến 50 |

```json
{
  "success": true,
  "data": {
    "driverId": 1,
    "driver": {
      "id": 1,
      "fullName": "Trung Anh",
      "avatarUrl": "https://example.com/drivers/1.jpg",
      "bio": "Tài xế phục vụ tuyến Hà Nội",
      "experienceYears": 8,
      "vehicleModel": "VinFast Limo Green"
    },
    "averageRating": 4.5,
    "totalReviews": 2,
    "page": 0,
    "size": 10,
    "featuredReview": {
      "driverId": 1,
      "driverName": "Trung Anh",
      "rating": 5,
      "comment": "Tài xế đến đúng giờ, xe sạch.",
      "customerPhone": "09*******8",
      "reviewedAt": "2026-12-14T16:20:00"
    },
    "reviews": [
      {
        "driverId": 1,
        "driverName": "Trung Anh",
        "rating": 5,
        "comment": "Tài xế đến đúng giờ, xe sạch.",
        "customerPhone": "09*******8",
        "reviewedAt": "2026-12-14T16:20:00"
      },
      {
        "driverId": 1,
        "driverName": "Trung Anh",
        "rating": 4,
        "customerPhone": "03*******5",
        "reviewedAt": "2026-12-13T14:15:00"
      }
    ]
  }
}
```

- `driver.avatarUrl` có thể bằng `null`. FE có thể dùng avatar mặc định trong trường hợp này.
- `featuredReview` được chọn từ toàn bộ đánh giá 4–5 sao của tài xế, ưu tiên điểm cao rồi đến đánh giá mới. Trường này bằng `null` khi chưa có đánh giá đủ điều kiện. Đánh giá nổi bật vẫn có thể xuất hiện trong `reviews`.
- `reviews` gồm đánh giá 1–5 sao của chuyến đã hoàn thành, sắp xếp từ mới đến cũ. Hiển thị “Tải thêm” khi `(page + 1) * size < totalReviews`. Từ trang thứ hai, FE chỉ cần nối thêm `reviews`.
- `averageRating` và `totalReviews` tính trên toàn bộ đánh giá hợp lệ. Trang vượt quá cuối danh sách trả `reviews: []` và vẫn có dữ liệu hồ sơ cùng đánh giá nổi bật nếu có. Tài xế chưa có đánh giá trả `averageRating: 5`, `totalReviews: 0`, `reviews: []` và `featuredReview: null`.

## Đánh giá nổi bật trên trang chủ

`GET /api/v1/reviews/featured?limit=5`

API trả `data` là mảng `DriverReview`, gồm các đánh giá 4–5 sao của chuyến đã hoàn thành. Kết quả ưu tiên số sao cao rồi đến thời điểm mới. `limit` từ 1 đến 10, mặc định là 5. Dùng `driverId` để lọc theo tài xế. Với bộ lọc này, admin và chính tài xế có thể xem kết quả của tài xế ngừng nhận đặt xe. Nếu `data` là `[]`, FE có thể ẩn khối đánh giá nổi bật.

## Đánh giá theo mã chuyến

`GET /api/v1/trips/{code}/review` trả `data.tripCode` và `data.review`. Nếu có đánh giá, `review` chứa `rating`, `comment` nếu có và `reviewedAt`. `review` bằng `null` nếu chưa có đánh giá hoặc chuyến chưa hoàn thành.

## Lỗi và cách xử lý trên FE

| HTTP | `errorCode` | Tình huống |
| --- | --- | --- |
| `400` | `BAD_REQUEST` | ID hoặc tham số phân trang sai định dạng hay ngoài phạm vi. |
| `401` / `403` | `UNAUTHORIZED` / `FORBIDDEN` | Thiếu quyền gọi API chi tiết của admin. |
| `404` | `DRIVER_NOT_FOUND` | Tài xế không tồn tại hoặc tài xế không hiển thị với quyền hiện tại. |
| `404` | `TRIP_NOT_FOUND` | Mã chuyến không tồn tại. |

Phản hồi lỗi có `success: false`. Dùng `errorCode` để chọn trạng thái giao diện và `message` để hiển thị thông báo.
