# İnceleme notları

App Store Connect → App Review Information → Notes ve Play Console → App access bölümüne yapıştır. Demo hesabı inceleme öncesi oluştur ve içinde birkaç kupon / lig olsun.

**Demo hesap:** review@ninetyduel.com / ŞİFRE (18+ onayı ve bilgi ekranı geçilmiş olsun ya da inceleyen ilk girişte görsün)

## Review notes (EN)

NinetyDuel is a free football prediction game. There is NO real-money gambling:

- Users build "coupons" with virtual credits that are given for free (1000 per league). Credits cannot be purchased, sold, transferred or cashed out, and no prizes of any kind are awarded. Winning coupons only earn ranking points.
- The only in-app purchase is the Premium auto-renewable subscription (monthly / yearly, 7-day free trial on yearly for new subscribers). Premium removes the free limit of one private and one public league, and adds a cosmetic profile badge, a head-to-head statistics view with friends and a view of friends' coupons (friends can turn this off in Settings > Privacy). It does not give credits, points or any gameplay advantage.
- The app is 18+. Sign-up requires confirming age 18+, and every account sees a one-time screen explaining that there is no real money (also available any time under Profile → Settings → About and rules).
- Odds and fixtures come from a licensed sports data provider (API-Football) and are shown for entertainment only. The app does not link to or promote any betting operator.
- Account deletion: Profile → Settings → Account → Delete account (immediate and permanent).
- Restore purchases: Premium screen → Restore purchases.

## Sık ret sebepleri ve karşılıkları

| Ret | Ne yapılır |
|---|---|
| 5.3.3 / Gambling: "uygulama kumar içeriyor" | Yukarıdaki notu ve bilgi ekranının ekran görüntüsünü gönder; gerçek para, ödül ve kredi satışı olmadığını vurgula. |
| 3.1.2: abonelik bilgileri eksik | Premium ekranında fiyat, süre, otomatik yenileme metni, Kullanım Koşulları ve Gizlilik linkleri var; açıklamadaki abonelik maddeleri ve Terms URL App Store Connect'te de doldurulmalı. |
| 5.1.1(v): hesap silme yok | Ayarlar → Hesap → Hesabı sil. |
| 2.1: demo hesap çalışmıyor | Demo hesabın ligleri ve oranı olan maçları olduğundan emin ol (backend production'da açık ve API-Football kotası dolmamış olmalı). |
| 4.2 / Minimum functionality | Ekran görüntülerinde ligler, sıralama ve arkadaş özellikleri görünsün. |
