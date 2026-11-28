# Mağaza hazırlığı

Bu klasördeki metinler App Store Connect ve Google Play Console'a kopyalanmak içindir.

| Dosya | İçerik |
|---|---|
| [app-store.md](app-store.md) | App Store: ad, alt başlık, tanıtım metni, açıklama, anahtar kelimeler (TR + EN) |
| [google-play.md](google-play.md) | Google Play: ad, kısa ve tam açıklama (TR + EN) |
| [subscriptions.md](subscriptions.md) | Premium abonelik görünen adları ve açıklamaları |
| [age-rating.md](age-rating.md) | Yaş derecelendirme anketlerinin cevapları (18+) |
| [review-notes.md](review-notes.md) | İnceleme ekibine notlar, demo hesap, sık ret sebepleri |

## Uygulamada olanlar (inceleme ekibi bunları arar)

- **İlk açılış bilgi ekranı:** her hesap bir kez görür ("Gerçek para yok", "Krediler sanaldır", "Ödül yok", "Premium sadece lig özelliği", "18+"). Kabul sunucuda saklanır (`users.disclaimer_accepted_at`).
- **Kayıt ekranı:** "18 yaşından büyüğüm" onayı zorunludur (backend de kontrol eder, `users.age_confirmed_at`) ve altında gerçek para olmadığı notu yer alır.
- **Ayarlar → Hakkında ve kurallar:** kurallar, gerçek para olmadığı bilgisi, kumar sorunu için destek (Yeşilay 115), Kullanım Koşulları ve Gizlilik Politikası.
- **Ayarlar → Hesap → Hesabı sil:** uygulama içinden kalıcı hesap silme.

## Yazım kuralları

- "Bahis", "iddaa", "kazan", "para" gibi kelimeleri başlık, alt başlık ve anahtar kelimelerde kullanma: Apple ve Google bunları gerçek parayla kumar olarak işaretleyebilir. Açıklamada "gerçek para yok" ifadesi ise açıkça bulunmalı.
- Gerçek kulüp, lig ya da oyuncu logoları/isimleri ekran görüntülerinde marka gibi kullanılmamalı (maç listesinde veri olarak görünmeleri sorun değil).
- Ekran görüntülerinden biri ilk açılış bilgi ekranı ya da Hakkında ekranı olursa inceleme kolaylaşır.
