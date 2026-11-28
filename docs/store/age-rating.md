# Yaş derecelendirme (hedef: 18+)

Uygulama gerçek parayla kumar içermez ama bahis kuponu mantığını taklit eder. Apple ve Google bu tür içeriği "simüle kumar" olarak sınıflandırır. Uygulama kayıtta 18+ onayı istediği için mağazada da en yüksek dereceyi seç; daha düşük derece inceleme reddi ya da sonradan kaldırılma riski taşır.

## App Store Connect → App Information → Age Rating

| Soru | Cevap |
|---|---|
| Simulated Gambling | **Frequent/Intense** |
| Gambling (gerçek parayla kumar / "Contests") | **No** |
| Cartoon/Fantasy/Realistic Violence | None |
| Profanity or Crude Humor | None |
| Mature/Suggestive Themes | None |
| Horror/Fear Themes | None |
| Medical/Treatment Information | None |
| Alcohol, Tobacco, or Drug Use | None |
| Sexual Content / Nudity | None |
| Unrestricted Web Access | No |
| User-Generated Content (kullanıcı adı, lig adı) | Yes — kullanıcıyı engelleme ve şikâyet etme var |
| Messaging and chat | No |
| Age assurance / parental controls | No (uygulama kendi 18+ onayını alır) |

Beklenen sonuç: **18+**. Apple sonucu daha düşük gösterirse "Override to higher rating" ile 18+ seç.

## Google Play Console → Policy → App content → Content rating (IARC)

| Soru | Cevap |
|---|---|
| Uygulama tipi | "Game" değil; anketin "All Other App Types" (diğer uygulamalar) bölümü |
| Violence, sexuality, language, controlled substances | No |
| Does the app simulate gambling? | **Yes** |
| Can users win real money or real-world prizes? | **No** |
| Can users purchase in-game currency? | **No** (krediler satın alınamaz) |
| Do users interact / share content? | Yes (kullanıcı adı, lig adı, arkadaşlık) |
| Shares user location | No |
| Digital purchases | Yes (abonelik) |

IARC sonucu ülkeye göre PEGI 12/16 ya da "Mature 17+" çıkabilir. Bu yüzden ek olarak **Target audience and content → yaş grupları: sadece 18 ve üzeri** seçilmeli; Play bu durumda uygulamayı çocuklara göstermez.
