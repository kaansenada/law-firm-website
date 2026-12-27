package tr.av.lawfirm.publicbff.reviews;

import java.util.List;

final class SampleReviews {

    private static final List<Review> REVIEWS = List.of(
            sample(1, 5, "2 hafta önce", "Örnek yorum: Randevu günü ve saati telefonla belirlendi."),
            sample(2, 4, "1 ay önce", "Örnek yorum: Randevu saati iletişim formu üzerinden soruldu."),
            sample(3, 3, "3 ay önce", "Örnek yorum: Görüşme, belirlenen saatten on dakika sonra başladı."),
            sample(4, 4, "5 ay önce", "Örnek yorum: Bu metin, uzun bir yorumun sayfada nasıl göründüğünü göstermek için "
                    + "yazılmıştır. Randevu için iletişim formu kullanıldı ve ertesi gün telefonla dönüş yapıldı. "
                    + "Görüşme ofiste yapıldı ve yaklaşık yarım saat sürdü. Getirilmesi gereken belgelerin listesi "
                    + "e-posta ile gönderildi. Ofise toplu taşıma ile ulaşılabiliyor; bina girişinde zil bulunuyor."),
            sample(5, 5, "1 yıl önce", "Örnek yorum: İletişim bilgileri internet sitesinde yazıyor."));

    private static final ReviewsResponse RESPONSE = new ReviewsResponse(
            ReviewsResponse.Status.OK,
            REVIEWS.stream().mapToInt(Review::rating).average().orElseThrow(),
            REVIEWS.size(),
            null,
            REVIEWS);

    private SampleReviews() {
    }

    static ReviewsResponse response() {
        return RESPONSE;
    }

    // WHY: publishTime stays null because a fixed date would stop matching the fixed relative time.
    private static Review sample(int number, int rating, String relativeTime, String text) {
        return new Review("Örnek Kullanıcı " + number, null, null, rating, relativeTime, null, text);
    }
}
